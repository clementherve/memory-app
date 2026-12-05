package fr.clementherve.memoire.content

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** A location in a public GitHub repository: a folder or a single file. */
data class RepoRef(val owner: String, val repo: String, val ref: String?, val path: String)

/** A JSON file found in the repository, checked but not yet imported. */
data class PackCandidate(
    val fileName: String,
    val source: String,
    val pack: Pack?,
    val errors: List<PackError>,
) {
    val valid: Boolean get() = pack != null && errors.isEmpty()
}

class GitHubException(val reason: Reason, message: String = reason.name) : IOException(message) {
    enum class Reason { BAD_ADDRESS, NOT_FOUND, RATE_LIMITED, NETWORK }
}

/**
 * Finds packs in a public GitHub repository through the GitHub REST API (no account needed, limited
 * to 60 requests an hour per IP address). Accepts "owner/repo", a github.com link to the repository,
 * a folder (…/tree/branch/path) or a file (…/blob/branch/path.json), or a raw.githubusercontent.com
 * link. A folder is searched for .json files; if it has none but has a "packs" folder, that one is
 * searched instead.
 */
class GitHubPacks(
    private val fetch: (String) -> String = ::httpGet,
) {
    fun find(input: String, check: (String) -> Pack): List<PackCandidate> {
        val location = parse(input) ?: throw GitHubException(GitHubException.Reason.BAD_ADDRESS)
        val files = listJsonFiles(location)
        return files.take(MAX_FILES).map { (name, url) ->
            val text = fetch(url)
            try {
                PackCandidate(name, text, check(text), emptyList())
            } catch (e: PackException) {
                val pack = runCatching { PackRepository.parse(text) }.getOrNull()
                PackCandidate(name, text, pack, e.errors)
            } catch (e: Exception) {
                PackCandidate(name, text, null, listOf(PackError(PackError.Kind.UNREADABLE, PackRepository.shortMessage(e))))
            }
        }
    }

    /** (file name, download URL) of the JSON files at the location. */
    private fun listJsonFiles(location: RepoRef, descend: Boolean = true): List<Pair<String, String>> {
        val listing = json.parseToJsonElement(fetch(contentsUrl(location)))
        if (listing is JsonObject) {
            // A single file.
            val name = listing.string("name") ?: return emptyList()
            val url = listing.string("download_url") ?: return emptyList()
            return listOf(name to url)
        }
        val entries = (listing as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
        val files = entries
            .filter { it.string("type") == "file" && it.string("name").orEmpty().endsWith(".json", ignoreCase = true) }
            .mapNotNull { e -> e.string("download_url")?.let { e.string("name")!! to it } }
            .sortedBy { it.first }
        if (files.isNotEmpty() || !descend) return files
        val packsDir = entries.firstOrNull { it.string("type") == "dir" && it.string("name") == "packs" }
            ?: return emptyList()
        return listJsonFiles(location.copy(path = packsDir.string("path").orEmpty()), descend = false)
    }

    private fun contentsUrl(r: RepoRef): String {
        val path = r.path.split('/').filter { it.isNotEmpty() }.joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val ref = r.ref?.let { "?ref=" + URLEncoder.encode(it, "UTF-8") }.orEmpty()
        return "https://api.github.com/repos/${r.owner}/${r.repo}/contents/$path$ref"
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonElement)?.let {
        runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
    }

    companion object {
        const val MAX_FILES = 50
        private const val MAX_BYTES = 2_000_000
        private val json = Json { ignoreUnknownKeys = true }
        private val name = Regex("[A-Za-z0-9_.-]+")

        /** Understands the address forms listed on [GitHubPacks]; null when it is none of them. */
        fun parse(input: String): RepoRef? {
            var s = input.trim().removeSuffix("/")
            if (s.isEmpty()) return null
            s = s.removePrefix("https://").removePrefix("http://").removePrefix("www.")
            if (s.startsWith("raw.githubusercontent.com/")) {
                // raw.githubusercontent.com/owner/repo/branch/path
                val parts = s.removePrefix("raw.githubusercontent.com/").split('/')
                if (parts.size < 4) return null
                return ref(parts[0], parts[1], parts[2], parts.drop(3).joinToString("/"))
            }
            s = s.removePrefix("github.com/")
            val parts = s.split('/').filter { it.isNotEmpty() }
            if (parts.size < 2) return null
            val repo = parts[1].removeSuffix(".git")
            if (parts.size == 2) return ref(parts[0], repo, null, "")
            if ((parts[2] == "tree" || parts[2] == "blob") && parts.size >= 4) {
                return ref(parts[0], repo, parts[3], parts.drop(4).joinToString("/"))
            }
            return null
        }

        private fun ref(owner: String, repo: String, branch: String?, path: String): RepoRef? {
            if (!owner.matches(name) || !repo.matches(name)) return null
            return RepoRef(owner, repo, branch, path)
        }

        fun httpGet(url: String): String {
            val connection = try {
                (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "memoire-android")
                }
            } catch (e: IOException) {
                throw GitHubException(GitHubException.Reason.NETWORK, e.message.orEmpty())
            }
            try {
                val code = try {
                    connection.responseCode
                } catch (e: IOException) {
                    throw GitHubException(GitHubException.Reason.NETWORK, e.message.orEmpty())
                }
                when {
                    code == 404 -> throw GitHubException(GitHubException.Reason.NOT_FOUND)
                    (code == 403 || code == 429) && connection.getHeaderField("X-RateLimit-Remaining") == "0" ->
                        throw GitHubException(GitHubException.Reason.RATE_LIMITED)
                    code !in 200..299 -> throw GitHubException(GitHubException.Reason.NETWORK, "HTTP $code")
                }
                // InputStream.readNBytes needs API 33: read by hand, refusing files over the limit.
                val out = java.io.ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        if (out.size() > MAX_BYTES) throw GitHubException(GitHubException.Reason.NETWORK, "> 2 MB")
                    }
                }
                return out.toByteArray().decodeToString()
            } finally {
                connection.disconnect()
            }
        }
    }
}
