package fr.clementherve.memoire.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import fr.clementherve.memoire.R
import fr.clementherve.memoire.content.GitHubPacks
import fr.clementherve.memoire.ui.userMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A published version of the app: a GitHub release with a signed APK attached. */
data class Release(val version: String, val notes: String, val apkUrl: String)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    /** The system installer has been handed the APK and asks the user to confirm. */
    data class Installing(val release: Release) : UpdateState
    data class Failed(val release: Release?, val message: String) : UpdateState
}

/**
 * In-app updates from the GitHub releases of the public repository: compares the latest release
 * with the installed version, downloads its APK and hands it to the system installer. Android only
 * accepts it if it is signed with the same key as the installed app.
 */
class Updater(private val context: Context) {
    private val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updates: StateFlow<UpdateState> = state

    val currentVersion: String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    /** Local debug builds are signed with another key: the releases could not replace them. */
    val isDebugBuild: Boolean = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private var checkedAutomatically = false

    /** Checks once per launch, silently: only a newer version is shown. */
    suspend fun autoCheck() {
        if (checkedAutomatically || isDebugBuild) return
        checkedAutomatically = true
        val release = withContext(Dispatchers.IO) { runCatching { latest() }.getOrNull() } ?: return
        if (state.value is UpdateState.Idle && isNewer(release.version, currentVersion)) {
            state.value = UpdateState.Available(release)
        }
    }

    suspend fun check() {
        if (state.value is UpdateState.Checking || state.value is UpdateState.Downloading) return
        state.value = UpdateState.Checking
        state.value = withContext(Dispatchers.IO) {
            runCatching { latest() }.fold(
                onSuccess = { if (isNewer(it.version, currentVersion)) UpdateState.Available(it) else UpdateState.UpToDate },
                onFailure = { UpdateState.Failed(null, it.userMessage(context.resources)) },
            )
        }
    }

    fun dismiss() {
        if (state.value !is UpdateState.Downloading) state.value = UpdateState.Idle
    }

    /** True when the user still has to allow this app to install apps. */
    fun needsInstallPermission(): Boolean =
        !context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    suspend fun downloadAndInstall(release: Release) {
        if (state.value is UpdateState.Downloading) return
        state.value = UpdateState.Downloading(release, 0f)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val apk = download(release) { state.value = UpdateState.Downloading(release, it) }
                install(apk)
            }
        }
        state.value = result.fold(
            onSuccess = { UpdateState.Installing(release) },
            onFailure = { UpdateState.Failed(release, it.message ?: it.javaClass.simpleName) },
        )
    }

    /** Called by [InstallResultReceiver] when the installation failed or was cancelled. */
    fun installFailed(message: String?) {
        val release = (state.value as? UpdateState.Installing)?.release
        state.value = if (release != null) UpdateState.Available(release) else UpdateState.Idle
        if (!message.isNullOrBlank()) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    private fun latest(): Release = parseRelease(GitHubPacks.httpGet(LATEST_URL))

    private fun download(release: Release, progress: (Float) -> Unit): File {
        val file = File(context.cacheDir, "update.apk")
        val connection = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "memoire-android")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            var read = 0L
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (total > 0) progress(read.toFloat() / total)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        return file
    }

    private fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("memoire.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(context, sessionId, intent, flags)
            session.commit(pending.intentSender)
        }
    }

    companion object {
        const val REPOSITORY = "clementherve/memory-app"
        private const val LATEST_URL = "https://api.github.com/repos/$REPOSITORY/releases/latest"
        private val json = Json { ignoreUnknownKeys = true }

        fun parseRelease(text: String): Release {
            val obj = json.parseToJsonElement(text) as JsonObject
            val tag = obj.string("tag_name") ?: throw IOException("No tag_name")
            val apk = (obj["assets"] as? JsonArray).orEmpty()
                .filterIsInstance<JsonObject>()
                .firstOrNull { it.string("name").orEmpty().endsWith(".apk") }
                ?.string("browser_download_url")
                ?: throw IOException("No APK in release $tag")
            return Release(tag.removePrefix("v"), cleanNotes(obj.string("body").orEmpty()), apk)
        }

        /** Release notes are Markdown: keep the text, drop headings markers and emphasis. */
        fun cleanNotes(markdown: String): String =
            markdown.lines()
                .map { it.trimEnd().replace("**", "").replace("`", "") }
                .map { if (it.startsWith("#")) it.trimStart('#').trim() else it }
                .dropWhile { it.isBlank() }
                .joinToString("\n")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()

        /** Compares X.Y.Z versions numerically; anything unparsable counts as 0. */
        fun isNewer(candidate: String, current: String): Boolean {
            fun parts(v: String) = v.removePrefix("v").split('.', '-').take(3).map { it.toIntOrNull() ?: 0 }
            val a = parts(candidate)
            val b = parts(current)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }

        private fun JsonObject.string(key: String) = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
    }
}

/** Receives the installer's answers: shows its confirmation screen, or reports a failure. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as fr.clementherve.memoire.MemoireApp
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { context.startActivity(it) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // The app is restarted on its new version.
            PackageInstaller.STATUS_FAILURE_ABORTED -> app.updater.installFailed(null)
            else -> app.updater.installFailed(
                context.getString(
                    R.string.update_install_failed,
                    intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty(),
                ),
            )
        }
    }
}
