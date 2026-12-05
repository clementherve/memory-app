@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package fr.clementherve.memoire.ui.settings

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
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(repository: Repository, onAbout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by repository.settingsStore.settings.collectAsStateWithLifecycle()
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var pickTime by remember { mutableStateOf(false) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(repository.exportJson().toByteArray()) }
                }
            }
            toast(if (result.isSuccess) "Sauvegarde exportée." else "Échec de l'export : ${result.exceptionOrNull()?.message}")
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
            if (pendingImport == null) toast("Fichier illisible.")
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast("Sans autorisation, le rappel ne pourra pas s'afficher.")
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
        Text("Réglages", style = MaterialTheme.typography.headlineMedium)

        Group("Séance") {
            Text("Durée par défaut", style = MaterialTheme.typography.titleSmall)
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
                    ) { Text("$label\n$minutes min", textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                }
            }
            HorizontalDivider()
            Text("Nouvelles cartes par jour : ${settings.newCardsPerDay}", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = settings.newCardsPerDay.toFloat(),
                onValueChange = { v -> repository.settingsStore.update { it.copy(newCardsPerDay = v.roundToInt()) } },
                valueRange = 0f..30f,
                steps = 29,
            )
            Text(
                "Chaque nouvelle carte demande ensuite des révisions pendant des semaines : 10 par jour " +
                    "représentent environ 50 à 100 révisions quotidiennes une fois le rythme installé.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            ToggleRow(
                "Échauffement mémoire de travail",
                "Empan de chiffres ou blocs de Corsi, pour les séances de 10 minutes et plus.",
                settings.warmupEnabled,
            ) { v -> repository.settingsStore.update { it.copy(warmupEnabled = v) } }
            ToggleRow(
                "Liste de mots à rappeler",
                "Mémoriser des mots en début de séance et les retrouver à la fin.",
                settings.wordRecallEnabled,
            ) { v -> repository.settingsStore.update { it.copy(wordRecallEnabled = v) } }
        }

        Group("Rappel") {
            ToggleRow(
                "Rappel quotidien",
                "Une notification à %02dh%02d si la séance n'est pas faite.".format(settings.reminderHour, settings.reminderMinute),
                settings.reminderEnabled,
            ) { v -> setReminder(v) }
            if (settings.reminderEnabled) {
                TextButton(onClick = { pickTime = true }) { Text("Changer l'heure") }
            }
        }

        Group("Données") {
            Text(
                "Tout reste sur ce téléphone. Exportez régulièrement une sauvegarde pour ne rien perdre : " +
                    "progression, historique, réglages et paquets personnels.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("memoire-${LocalDate.now()}.json") },
                    modifier = Modifier.weight(1f),
                ) { Text("Exporter") }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                    modifier = Modifier.weight(1f),
                ) { Text("Importer") }
            }
        }

        Text(
            "À propos et références scientifiques",
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onAbout).padding(vertical = 8.dp),
        )
    }

    pendingImport?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Restaurer cette sauvegarde ?") },
            text = { Text("Toutes les données actuelles seront remplacées par celles du fichier.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { repository.importJson(text) } }
                        result.onSuccess { backup ->
                            val s = backup.settings
                            if (s.reminderEnabled) Reminder.schedule(context, s.reminderHour, s.reminderMinute) else Reminder.cancel(context)
                            toast("Sauvegarde restaurée : ${backup.reviews.size} réponses, ${backup.cardStates.size} cartes.")
                        }.onFailure { toast(it.message ?: "Import impossible.") }
                    }
                }) { Text("Restaurer") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Annuler") } },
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
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Annuler") } },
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