package fr.clementherve.memoire.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.session.SessionPlanner
import fr.clementherve.memoire.stats.StatsCalculator
import fr.clementherve.memoire.ui.rememberLoaded
import fr.clementherve.memoire.ui.theme.Coral
import fr.clementherve.memoire.ui.theme.NumberStyle
import fr.clementherve.memoire.ui.theme.Sage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class HomeData(
    val due: Int,
    val newAllowance: Int,
    val unseen: Int,
    val streak: Int,
    val doneToday: Boolean,
    val enabledPacks: Int,
)

val durations = listOf(5 to "Court", 10 to "Normal", 20 to "Long")

@Composable
fun HomeScreen(repository: Repository, onStart: (minutes: Int) -> Unit) {
    val data by rememberLoaded(repository) {
        val today = repository.today()
        val states = repository.cardStates()
        val cards = repository.enabledPacks().flatMap { it.cards }
        val days = (repository.sessions().map { it.day } + repository.reviews(today - 400).map { it.day }).toSet()
        HomeData(
            due = SessionPlanner.dueCards(cards, states, today).size,
            newAllowance = repository.newAllowance(today),
            unseen = cards.count { it.id !in states },
            streak = StatsCalculator.streaks(days, today).first,
            doneToday = repository.sessions().any { it.day == today },
            enabledPacks = repository.enabledPacks().size,
        )
    }
    var minutes by rememberSaveable { mutableIntStateOf(repository.settings.sessionMinutes) }
    val tip = remember { Tips.ofTheDay(LocalDate.now()) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH))
        Text(date.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Entraînement du jour", style = MaterialTheme.typography.headlineMedium)

        val d = data
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Modifier.weight(1f), Icons.Outlined.LocalFireDepartment, Coral,
                value = "${d?.streak ?: 0}",
                label = if ((d?.streak ?: 0) > 1) "jours d'affilée" else "jour d'affilée",
            )
            StatTile(
                Modifier.weight(1f), Icons.Outlined.CheckCircle, Sage,
                value = "${d?.due ?: 0}",
                label = "révisions dues",
            )
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (d?.doneToday == true) {
                    Text("Séance du jour terminée. Bravo !", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Vous pouvez en refaire une : elle reprendra ce qui reste à réviser.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("Durée de la séance", style = MaterialTheme.typography.titleMedium)
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    durations.forEachIndexed { index, (value, _) ->
                        SegmentedButton(
                            selected = minutes == value,
                            onClick = { minutes = value },
                            shape = SegmentedButtonDefaults.itemShape(index, durations.size),
                        ) { Text("$value min") }
                    }
                }
                if (d != null) {
                    Text(
                        planSummary(minutes, d, repository),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (d?.doneToday == true) {
                    OutlinedButton(onClick = { onStart(minutes) }, Modifier.fillMaxWidth().height(52.dp)) {
                        Text("Séance supplémentaire")
                    }
                } else {
                    Button(onClick = { onStart(minutes) }, Modifier.fillMaxWidth().height(56.dp)) {
                        Text("Commencer", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        if (d != null && d.enabledPacks == 0) {
            Text(
                "Aucun paquet activé : choisissez quoi apprendre dans l'onglet Paquets.",
                color = MaterialTheme.colorScheme.error,
            )
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Column {
                    Text(tip.title, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(tip.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private fun planSummary(minutes: Int, d: HomeData, repository: Repository): String {
    val s = repository.settings
    val parts = mutableListOf<String>()
    if (s.wordRecallEnabled) parts += "${SessionPlanner.wordCount(minutes)} mots à retenir"
    val warmups = if (s.warmupEnabled) SessionPlanner.warmupCount(minutes) else 0
    if (warmups > 0) parts += if (warmups == 1) "1 exercice de mémoire de travail" else "$warmups exercices de mémoire de travail"
    if (d.due > 0) parts += "${d.due} révision${if (d.due > 1) "s" else ""}"
    val newCards = minOf(d.newAllowance, d.unseen)
    if (newCards > 0) parts += "jusqu'à $newCards nouvelle${if (newCards > 1) "s" else ""} carte${if (newCards > 1) "s" else ""}"
    return if (parts.isEmpty()) "Rien à réviser pour l'instant." else parts.joinToString(" · ")
}

@Composable
private fun StatTile(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    value: String,
    label: String,
) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Text(value, style = NumberStyle)
            }
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
