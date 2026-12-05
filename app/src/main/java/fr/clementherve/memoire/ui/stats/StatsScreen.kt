package fr.clementherve.memoire.ui.stats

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
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
private fun dayLabel(day: Long) = LocalDate.ofEpochDay(day).format(dayFormat)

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

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Progrès", style = MaterialTheme.typography.headlineMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Modifier.weight(1f), "${s.currentStreak}", "jours d'affilée (record ${s.bestStreak})")
            Tile(Modifier.weight(1f), s.retention30?.let { "${(it * 100).toInt()} %" } ?: "–", "de rétention sur 30 jours")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Modifier.weight(1f), "${s.activeDays}", "jours d'entraînement")
            Tile(Modifier.weight(1f), "${s.totalMinutes} min", "au total")
        }
        Text(
            "La rétention est la part des cartes déjà connues retrouvées du premier coup. " +
                "L'algorithme vise 90 % : bien plus haut, vous révisez trop ; bien plus bas, trop peu.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Section("Réponses par jour", "30 derniers jours") {
            ColumnChart(s.reviewsPerDay, label = { "${dayLabel(it.day)} : ${it.value.toInt()} réponses" })
        }
        Section("Révisions à venir", "7 prochains jours, retards inclus aujourd'hui") {
            ColumnChart(s.forecast, label = { "${dayLabel(it.day)} : ${it.value.toInt()} cartes" })
        }

        Section("Mémoire à long terme", "Une carte est maîtrisée quand vous avez encore 90 % de chances de la retrouver après ${MASTERED_DAYS.toInt()} jours.") {
            if (s.packs.isEmpty()) Text("Aucun paquet activé.")
            s.packs.forEach { p ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.title, style = MaterialTheme.typography.titleSmall)
                    StackedProgress(p.mastered, p.learning, p.total)
                    ProgressLegend(p.mastered, p.learning, p.unseen)
                }
            }
        }

        val series = listOf(
            Triple(Warmup.DIGITS_FORWARD.id, Warmup.DIGITS_FORWARD.title, "chiffres"),
            Triple(Warmup.DIGITS_BACKWARD.id, Warmup.DIGITS_BACKWARD.title, "chiffres"),
            Triple(Warmup.CORSI.id, Warmup.CORSI.title, "blocs"),
        )
        Section("Mémoire de travail", "Empan atteint à chaque séance") {
            var any = false
            series.forEach { (id, title, unit) ->
                val points = s.exercises[id].orEmpty()
                if (points.isNotEmpty()) {
                    any = true
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    LineChart(points, unit)
                }
            }
            if (!any) Text("Pas encore de résultat.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Section("Rappel différé", "Part des mots retrouvés en fin de séance") {
            val points = s.exercises[SessionViewModel.WORD_RECALL].orEmpty().map { Point(it.day, it.value * 100) }
            if (points.isEmpty()) {
                Text("Pas encore de résultat.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
