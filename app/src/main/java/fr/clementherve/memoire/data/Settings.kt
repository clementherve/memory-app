package fr.clementherve.memoire.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Settings(
    /** Default length of the daily session, in minutes. */
    val sessionMinutes: Int = 10,
    /** New cards introduced per day, across all packs. */
    val newCardsPerDay: Int = 10,
    /** Computes the number of new cards from recent results, instead of [newCardsPerDay]. */
    val autoNewCards: Boolean = false,
    /** Active recall: multiple-choice options are hidden until the user asks to see them. */
    val activeRecall: Boolean = false,
    /** Working-memory warm-up exercise at the start of sessions of 10 minutes or more. */
    val warmupEnabled: Boolean = true,
    /** Word list encoded at the start of the session and recalled at the end. */
    val wordRecallEnabled: Boolean = true,
    /** Enabled pack ids; null until the user changes them, meaning each pack's default. */
    val enabledPacks: Set<String>? = null,
    /** Evidence-based tip card on the home screen. */
    val showTips: Boolean = true,
    /** Last GitHub address packs were imported from, offered again next time. */
    val githubSource: String = "",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(load())

    val settings: StateFlow<Settings> = state

    fun update(transform: (Settings) -> Settings) {
        val next = transform(state.value)
        prefs.edit().putString(KEY, json.encodeToString(Settings.serializer(), next)).apply()
        state.value = next
    }

    private fun load(): Settings =
        prefs.getString(KEY, null)
            ?.let { runCatching { json.decodeFromString(Settings.serializer(), it) }.getOrNull() }
            ?: Settings()

    private companion object {
        const val KEY = "settings"
    }
}
