package fr.clementherve.memoire.ui.home

import fr.clementherve.memoire.ui.update.UpdateBanner
import fr.clementherve.memoire.update.Updater
import androidx.compose.runtime.LaunchedEffect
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
import fr.clementherve.memoire.R
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.data.Settings
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.clementherve.memoire.session.SessionPlanner
import fr.clementherve.memoire.stats.StatsCalculator
import fr.clementherve.memoire.ui.rememberLoaded
import fr.clementherve.memoire.ui.theme.Coral
import fr.clementherve.memoire.ui.theme.NumberStyle
import fr.clementherve.memoire.ui.theme.Sage
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class HomeData(
    val due: Int,
    val newAllowance: Int,
    val unseen: Int,
    val streak: Int,
    val doneToday: Boolean,
    val enabledPacks: Int,
    /** Cards of the enabled packs already seen, available for extra practice. */
    val seen: Int = 0,
)

val durations = listOf(5 to R.string.dur_short, 10 to R.string.dur_normal, 20 to R.string.dur_long)

@Composable
fun HomeScreen(repository: Repository, updater: Updater, onStart: (minutes: Int) -> Unit) {
    LaunchedEffect(Unit) { updater.autoCheck() }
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
            seen = cards.count { it.id in states },
        )
    }
    var minutes by rememberSaveable { mutableIntStateOf(repository.settings.sessionMinutes) }
    val settings by repository.settingsStore.settings.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val tip = remember { Tips.ofTheDay(LocalDate.now()) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale))
        Text(date.replaceFirstChar { it.titlecase(locale) }, style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineMedium)
        UpdateBanner(updater)

        val d = data
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Modifier.weight(1f), Icons.Outlined.LocalFireDepartment, Coral,
                value = "${d?.streak ?: 0}",
                label = pluralStringResource(R.plurals.home_streak_label, d?.streak ?: 0),
            )
            StatTile(
                Modifier.weight(1f), Icons.Outlined.CheckCircle, Sage,
                value = "${d?.due ?: 0}",
                label = pluralStringResource(R.plurals.home_due_label, d?.due ?: 0),
            )
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (d?.doneToday == true) {
                    Text(stringResource(R.string.home_done_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.home_done_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(stringResource(R.string.home_duration), style = MaterialTheme.typography.titleMedium)
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    durations.forEachIndexed { index, (value, _) ->
                        SegmentedButton(
                            selected = minutes == value,
                            onClick = { minutes = value },
                            shape = SegmentedButtonDefaults.itemShape(index, durations.size),
                        ) { Text(stringResource(R.string.minutes, value)) }
                    }
                }
                if (d != null) {
                    Text(
                        planSummary(minutes, d, settings),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (d?.doneToday == true) {
                    OutlinedButton(onClick = { onStart(minutes) }, Modifier.fillMaxWidth().height(52.dp)) {
                        Text(stringResource(R.string.home_extra))
                    }
                } else {
                    Button(onClick = { onStart(minutes) }, Modifier.fillMaxWidth().height(56.dp)) {
                        Text(stringResource(R.string.start), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        if (d != null && d.enabledPacks == 0) {
            Text(
                stringResource(R.string.home_no_packs),
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (settings.showTips) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        Icons.Outlined.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Column(Modifier.weight(1f).padding(top = 12.dp)) {
                        Text(stringResource(tip.title), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(tip.text), style = MaterialTheme.typography.bodyMedium)
                    }
                    // Hides tips for good; they can be turned back on in the settings.
                    IconButton(onClick = { repository.settingsStore.update { it.copy(showTips = false) } }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.tips_hide))
                    }
                }
            }
        }
    }
}

@Composable
private fun planSummary(minutes: Int, d: HomeData, s: Settings): String {
    val parts = mutableListOf<String>()
    if (s.wordRecallEnabled) {
        val words = SessionPlanner.wordCount(minutes)
        parts += pluralStringResource(R.plurals.plan_words, words, words)
    }
    val warmups = if (s.warmupEnabled) SessionPlanner.warmupCount(minutes) else 0
    if (warmups > 0) parts += pluralStringResource(R.plurals.plan_warmups, warmups, warmups)
    if (d.due > 0) parts += pluralStringResource(R.plurals.plan_reviews, d.due, d.due)
    val newCards = minOf(d.newAllowance, d.unseen)
    if (newCards > 0) parts += pluralStringResource(R.plurals.plan_new, newCards, newCards)
    if (d.due == 0 && newCards == 0 && d.seen > 0) parts += stringResource(R.string.plan_practice)
    return if (parts.isEmpty()) stringResource(R.string.plan_nothing) else parts.joinToString(" · ")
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
