package fr.clementherve.memoire.content

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File

data class LoadedPack(val pack: Pack, val cards: List<Card>, val builtIn: Boolean)

/**
 * Packs shipped in assets/packs and packs the user imported (stored in files/packs). A pack the user
 * imports with the id of a built-in one is refused, so updates of the app keep control of theirs.
 */
class PackRepository(private val context: Context) {
    private val userDir = File(context.filesDir, "packs").apply { mkdirs() }

    @Volatile
    private var cache: List<LoadedPack>? = null

    fun all(): List<LoadedPack> = cache ?: load().also { cache = it }

    fun find(packId: String): LoadedPack? = all().firstOrNull { it.pack.id == packId }

    fun cardsById(): Map<String, Card> = all().flatMap { it.cards }.associateBy { it.id }

    private fun load(): List<LoadedPack> {
        val builtIn = context.assets.list("packs").orEmpty()
            .filter { it.endsWith(".json") }
            .sorted()
            .mapNotNull { name ->
                runCatching {
                    context.assets.open("packs/$name").use { parse(it.readBytes().decodeToString()) }
                }.getOrNull()
            }
        val builtInIds = builtIn.map { it.id }.toSet()
        val user = userDir.listFiles { f -> f.extension == "json" }.orEmpty()
            .sortedBy { it.name }
            .mapNotNull { file -> runCatching { parse(file.readText()) }.getOrNull() }
            .filter { it.id !in builtInIds }
        return builtIn.map { LoadedPack(it, CardFactory.cards(it), builtIn = true) } +
            user.map { LoadedPack(it, CardFactory.cards(it), builtIn = false) }
    }

    /** Parses and checks a pack without storing it. Throws [PackException]. */
    fun check(json: String): Pack {
        val pack = try {
            parse(json)
        } catch (e: Exception) {
            throw PackException(listOf(PackError(PackError.Kind.UNREADABLE, shortMessage(e))))
        }
        val errors = CardFactory.validate(pack).toMutableList()
        if (all().any { it.builtIn && it.pack.id == pack.id }) errors += PackError(PackError.Kind.BUILT_IN_ID, pack.id)
        if (errors.isNotEmpty()) throw PackException(errors)
        return pack
    }

    fun isInstalled(packId: String): Boolean = all().any { !it.builtIn && it.pack.id == packId }

    /** Parses, checks and stores a user pack, replacing one with the same id. Throws [PackException]. */
    fun importPack(json: String): Pack {
        val pack = check(json)
        File(userDir, "${pack.id}.json").writeText(json)
        cache = null
        return pack
    }

    fun deleteUserPack(packId: String) {
        File(userDir, "$packId.json").delete()
        cache = null
    }

    /** Raw JSON of the user's packs, for backups. */
    fun userPackSources(): List<String> =
        userDir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.map { it.readText() }

    /** Replaces all user packs, used when restoring a backup. Invalid packs are skipped. */
    fun replaceUserPacks(sources: List<String>) {
        userDir.listFiles()?.forEach { it.delete() }
        cache = null
        sources.forEach { runCatching { importPack(it) } }
        cache = null
    }

    companion object {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun parse(text: String): Pack = json.decodeFromString(Pack.serializer(), text)

        /** First line of a parser error, without the JSON excerpt kotlinx.serialization appends. */
        fun shortMessage(e: Throwable): String =
            e.message.orEmpty().lineSequence().firstOrNull().orEmpty().take(160)
    }
}
