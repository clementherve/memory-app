package fr.clementherve.memoire.ui.packs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.R
import fr.clementherve.memoire.content.PackEntries
import fr.clementherve.memoire.content.PackEntry
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.stats.Grade
import fr.clementherve.memoire.stats.Score
import fr.clementherve.memoire.stats.Scores
import fr.clementherve.memoire.ui.rememberLoaded
import fr.clementherve.memoire.ui.session.MemoryHook
import fr.clementherve.memoire.ui.theme.Amber
import fr.clementherve.memoire.ui.theme.Brick
import fr.clementherve.memoire.ui.theme.Sage

private data class PackDetail(
    val title: String,
    val score: Score?,
    val entries: List<PackEntry>,
    val scores: Map<String, Score>,
)

/** Every item of a pack with its score: a timeline for dated events, a plain list otherwise. */
@Composable
fun PackDetailScreen(repository: Repository, packId: String, onBack: () -> Unit) {
    val detail by rememberLoaded(repository) {
        repository.packs.find(packId)?.let { loaded ->
            val reviews = repository.reviews()
            PackDetail(
                title = loaded.pack.title,
                score = Scores.byPack(reviews)[packId],
                entries = PackEntries.timeline(loaded.pack, loaded.cards).ifEmpty { PackEntries.list(loaded.cards) },
                scores = Scores.byItem(loaded.cards, reviews),
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(detail?.title.orEmpty(), style = MaterialTheme.typography.titleLarge)
        }
        val d = detail ?: return@Column
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            item {
                Column(Modifier.padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GradeLine(d.score)
                    Text(
                        stringResource(R.string.grade_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(d.entries, key = { _, e -> e.itemKey }) { i, entry ->
                val score = d.scores[entry.itemKey]
                if (entry.yearLabel != null) {
                    TimelineRow(entry, entry.yearLabel, score, first = i == 0, last = i == d.entries.lastIndex)
                } else {
                    Column(Modifier.padding(vertical = 12.dp)) { EntryText(entry, score) }
                    HorizontalDivider()
                }
            }
        }
    }
}

/** Grade of a pack, from A (very easy) to E, or how many answers are still needed to get one. */
@Composable
fun GradeLine(score: Score?) {
    val grade = Scores.grade(score)
    if (score == null || grade == null) {
        Text(
            stringResource(R.string.grade_pending, score?.total ?: 0, Scores.MIN_ANSWERS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).background(gradeColor(grade), CircleShape), contentAlignment = Alignment.Center) {
            Text(grade.name, style = MaterialTheme.typography.titleMedium, color = Color(0xFF1E1B16))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.grade_line, stringResource(grade.label), score.percent),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private val YearWidth = 76.dp
private val RailWidth = 28.dp
private val DotSize = 12.dp
private val DotTop = 6.dp

@Composable
private fun TimelineRow(entry: PackEntry, yearLabel: String, score: Score?, first: Boolean, last: Boolean) {
    val line = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    Row(
        Modifier.fillMaxWidth().drawBehind {
            val x = (YearWidth + RailWidth / 2).toPx()
            val middle = (DotTop + DotSize / 2).toPx()
            drawLine(
                line,
                Offset(x, if (first) middle else 0f),
                Offset(x, if (last) middle else size.height),
                strokeWidth = 2.dp.toPx(),
            )
        },
    ) {
        Text(
            yearLabel,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(YearWidth),
        )
        Box(Modifier.width(RailWidth).padding(top = DotTop), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.size(DotSize).background(scoreColor(score), CircleShape))
        }
        Column(Modifier.weight(1f).padding(bottom = 24.dp)) { EntryText(entry, score) }
    }
}

@Composable
private fun EntryText(entry: PackEntry, score: Score?) {
    Text(entry.title, style = MaterialTheme.typography.titleMedium)
    entry.detail?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    entry.hook?.let {
        Spacer(Modifier.size(4.dp))
        MemoryHook(it)
    }
    Spacer(Modifier.size(4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        // On a timeline the dot on the rail already carries the colour.
        if (entry.yearLabel == null) {
            Box(Modifier.size(DotSize).background(scoreColor(score), CircleShape))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            if (score == null) {
                stringResource(R.string.item_unscored)
            } else {
                stringResource(R.string.item_score, score.percent, score.correct, score.total)
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun scoreColor(score: Score?): Color =
    if (score == null) MaterialTheme.colorScheme.outline else gradeColor(Grade.of(score.percent))

private fun gradeColor(grade: Grade): Color = when (grade) {
    Grade.A, Grade.B -> Sage
    Grade.C -> Amber
    Grade.D, Grade.E -> Brick
}
