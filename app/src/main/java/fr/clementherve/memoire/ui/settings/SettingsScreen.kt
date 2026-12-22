@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package fr.clementherve.memoire.ui.settings

import fr.clementherve.memoire.session.Pace
import fr.clementherve.memoire.session.NewCardPace
import fr.clementherve.memoire.data.Settings
import androidx.compose.runtime.produceState
import fr.clementherve.memoire.ui.update.UpdateSection
import fr.clementherve.memoire.update.Updater
import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.reminder.Reminder
import fr.clementherve.memoire.ui.home.durations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import android.app.LocaleManager
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import fr.clementherve.memoire.R
import fr.clementherve.memoire.ui.userMessage
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(repository: Repository, updater: Updater, onAbout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by repository.settingsStore.settings.collectAsStateWithLifecycle()
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var pickTime by remember { mutableStateOf(false) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    val res = context.resources
    val locale = LocalConfiguration.current.locales[0]

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(repository.exportJson().toByteArray()) }
                }
            }
            toast(
                if (result.isSuccess) {
                    res.getString(R.string.export_done)
                } else {
                    res.getString(R.string.export_failed, result.exceptionOrNull()?.message.orEmpty())
                },
            )
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            pendingImport = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                }.getOrNull()
            }
            if (pendingImport == null) toast(res.getString(R.string.file_unreadable))
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast(res.getString(R.string.notif_denied))
    }

    fun setReminder(enabled: Boolean, hour: Int = settings.reminderHour, minute: Int = settings.reminderMinute) {
        repository.settingsStore.update { it.copy(reminderEnabled = enabled, reminderHour = hour, reminderMinute = minute) }
        if (enabled) {
            if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            Reminder.schedule(context, hour, minute)
        } else {
            Reminder.cancel(context)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)

        Group(stringResource(R.string.group_session)) {
            Text(stringResource(R.string.default_duration), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                durations.forEach { (minutes, label) ->
                    val selected = settings.sessionMinutes == minutes
                    OutlinedButton(
                        onClick = { repository.settingsStore.update { it.copy(sessionMinutes = minutes) } },
                        modifier = Modifier.weight(1f),
                        colors = if (selected) {
                            androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                            )
                        } else {
                            androidx.compose.material3.ButtonDefaults.outlinedButtonColors()
                        },
                    ) { Text(stringResource(label) + "\n" + stringResource(R.string.minutes, minutes), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                }
            }
            HorizontalDivider()
            NewCardsSetting(repository, settings)
            HorizontalDivider()
            ToggleRow(
                stringResource(R.string.recall_toggle),
                stringResource(R.string.recall_toggle_desc),
                settings.activeRecall,
            ) { v -> repository.settingsStore.update { it.copy(activeRecall = v) } }
            ToggleRow(
                stringResource(R.string.warmup_toggle),
                stringResource(R.string.warmup_toggle_desc),
                settings.warmupEnabled,
            ) { v -> repository.settingsStore.update { it.copy(warmupEnabled = v) } }
            ToggleRow(
                stringResource(R.string.words_toggle),
                stringResource(R.string.words_toggle_desc),
                settings.wordRecallEnabled,
            ) { v -> repository.settingsStore.update { it.copy(wordRecallEnabled = v) } }
            ToggleRow(
                stringResource(R.string.tips_toggle),
                stringResource(R.string.tips_toggle_desc),
                settings.showTips,
            ) { v -> repository.settingsStore.update { it.copy(showTips = v) } }
        }

        Group(stringResource(R.string.group_reminder)) {
            val time = LocalTime.of(settings.reminderHour, settings.reminderMinute)
                .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
            ToggleRow(
                stringResource(R.string.reminder_toggle),
                stringResource(R.string.reminder_desc, time),
                settings.reminderEnabled,
            ) { v -> setReminder(v) }
            if (settings.reminderEnabled) {
                TextButton(onClick = { pickTime = true }) { Text(stringResource(R.string.reminder_change)) }
            }
        }

        if (Build.VERSION.SDK_INT >= 33) {
            Group(stringResource(R.string.group_language)) { LanguagePicker() }
        }

        Group(stringResource(R.string.group_updates)) { UpdateSection(updater) }

        Group(stringResource(R.string.group_data)) {
            Text(
                stringResource(R.string.data_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("memoire-${LocalDate.now()}.json") },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.export_)) }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.import_)) }
            }
        }

        Text(
            stringResource(R.string.about_link),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onAbout).padding(vertical = 8.dp),
        )
    }

    pendingImport?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_text)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { repository.importJson(text) } }
                        result.onSuccess { backup ->
                            val s = backup.settings
                            if (s.reminderEnabled) Reminder.schedule(context, s.reminderHour, s.reminderMinute) else Reminder.cancel(context)
                            toast(res.getString(R.string.restore_done, backup.reviews.size, backup.cardStates.size))
                        }.onFailure { toast(it.userMessage(res)) }
                    }
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (pickTime) {
        val state = rememberTimePickerState(settings.reminderHour, settings.reminderMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    pickTime = false
                    setReminder(true, state.hour, state.minute)
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
/** Per-app language (Android 13+): the system remembers it and restarts the activity. */
@RequiresApi(33)
@Composable
private fun LanguagePicker() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(LocaleManager::class.java) }
    var current by remember { mutableStateOf(manager.applicationLocales.get(0)?.language.orEmpty()) }
    val options = listOf("" to stringResource(R.string.lang_system), "en" to "English", "fr" to "Français", "es" to "Español")
    Column {
        options.forEach { (tag, name) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = current == tag) {
                        current = tag
                        manager.applicationLocales = if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
                    },
            ) {
                RadioButton(selected = current == tag, onClick = null)
                Text(name, modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp))
            }
        }
    }
}

/** New cards per day: a fixed number, or one computed from recent results. */
@Composable
private fun NewCardsSetting(repository: Repository, settings: Settings) {
    val revision by repository.changes.collectAsStateWithLifecycle()
    // Also depends on the session length and exercises, set on this same screen.
    val pace by produceState<Pace?>(null, settings, revision) {
        value = if (settings.autoNewCards) withContext(Dispatchers.IO) { repository.newCardPace() } else null
    }
    ToggleRow(
        stringResource(R.string.new_auto_toggle),
        stringResource(R.string.new_auto_toggle_desc),
        settings.autoNewCards,
    ) { v -> repository.settingsStore.update { it.copy(autoNewCards = v) } }
    if (settings.autoNewCards) {
        val p = pace ?: return
        Text(stringResource(R.string.new_auto_today, p.newCards), style = MaterialTheme.typography.titleSmall)
        Text(
            p.successPercent?.let { stringResource(R.string.new_auto_why, it, NewCardPace.DAYS, p.loadPercent) }
                ?: stringResource(R.string.new_auto_why_start, p.loadPercent),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Text(stringResource(R.string.new_per_day, settings.newCardsPerDay), style = MaterialTheme.typography.titleSmall)
        Slider(
            value = settings.newCardsPerDay.toFloat(),
            onValueChange = { v -> repository.settingsStore.update { it.copy(newCardsPerDay = v.roundToInt()) } },
            valueRange = 0f..30f,
            steps = 29,
        )
        Text(
            stringResource(R.string.new_per_day_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
