package fr.clementherve.memoire.ui.stats

import androidx.compose.ui.platform.LocalConfiguration
import fr.clementherve.memoire.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.session.Warmup
import fr.clementherve.memoire.stats.MASTERED_DAYS
import fr.clementherve.memoire.stats.Point
import fr.clementherve.memoire.stats.StatsCalculator
import fr.clementherve.memoire.ui.rememberLoaded
import fr.clementherve.memoire.ui.session.SessionViewModel
import fr.clementherve.memoire.ui.theme.NumberStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter


@Composable
fun StatsScreen(repository: Repository) {
    val stats by rememberLoaded(repository) {
        StatsCalculator.compute(
            today = repository.today(),
            packs = repository.enabledPacks(),
            states = repository.cardStates(),
            reviews = repository.reviews(),
            exercises = repository.exercises(),
            sessions = repository.sessions(),
        )
    }
    val s = stats ?: return
    val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", LocalConfiguration.current.locales[0])
    fun dayLabel(day: Long) = LocalDate.ofEpochDay(day).format(dayFormat)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.headlineMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Modifier.weight(1f), "${s.currentStreak}", stringResource(R.string.stats_streak_label, s.bestStreak))
            Tile(
                Modifier.weight(1f),
                s.retention30?.let { stringResource(R.string.summary_percent, (it * 100).toInt()) } ?: "–",
                stringResource(R.string.stats_retention_label),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Modifier.weight(1f), "${s.activeDays}", stringResource(R.string.stats_days_label))
            Tile(Modifier.weight(1f), stringResource(R.string.minutes, s.totalMinutes.toInt()), stringResource(R.string.stats_total_label))
        }
        Text(
            stringResource(R.string.stats_retention_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val perDayValue = stringResource(R.string.stats_per_day_value)
        Section(stringResource(R.string.stats_per_day_title), stringResource(R.string.stats_per_day_sub)) {
            ColumnChart(s.reviewsPerDay, label = { perDayValue.format(dayLabel(it.day), it.value.toInt()) })
        }
        val forecastValue = stringResource(R.string.stats_forecast_value)
        Section(stringResource(R.string.stats_forecast_title), stringResource(R.string.stats_forecast_sub)) {
            ColumnChart(s.forecast, label = { forecastValue.format(dayLabel(it.day), it.value.toInt()) })
        }

        Section(stringResource(R.string.stats_long_title), stringResource(R.string.stats_long_sub, MASTERED_DAYS.toInt())) {
            if (s.packs.isEmpty()) Text(stringResource(R.string.stats_no_pack))
            s.packs.forEach { p ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.title, style = MaterialTheme.typography.titleSmall)
                    StackedProgress(p.mastered, p.learning, p.total)
                    ProgressLegend(p.mastered, p.learning, p.unseen)
                }
            }
        }

        val series = listOf(
            Triple(Warmup.DIGITS_FORWARD.id, Warmup.DIGITS_FORWARD.title, R.string.span_unit_digits),
            Triple(Warmup.DIGITS_BACKWARD.id, Warmup.DIGITS_BACKWARD.title, R.string.span_unit_digits),
            Triple(Warmup.CORSI.id, Warmup.CORSI.title, R.string.span_unit_blocks),
        )
        Section(stringResource(R.string.stats_wm_title), stringResource(R.string.stats_wm_sub)) {
            var any = false
            series.forEach { (id, title, unit) ->
                val points = s.exercises[id].orEmpty()
                if (points.isNotEmpty()) {
                    any = true
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    LineChart(points, stringResource(unit))
                }
            }
            if (!any) Text(stringResource(R.string.stats_no_result), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Section(stringResource(R.string.stats_recall_title), stringResource(R.string.stats_recall_sub)) {
            val points = s.exercises[SessionViewModel.WORD_RECALL].orEmpty().map { Point(it.day, it.value * 100) }
            if (points.isEmpty()) {
                Text(stringResource(R.string.stats_no_result), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LineChart(points, "%", maxValue = 100.0)
            }
        }
    }
}

@Composable
private fun Tile(modifier: Modifier, value: String, label: String) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = NumberStyle)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Section(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
