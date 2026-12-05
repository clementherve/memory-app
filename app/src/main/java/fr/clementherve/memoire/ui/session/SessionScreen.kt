package fr.clementherve.memoire.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.clementherve.memoire.MemoireApp
import fr.clementherve.memoire.session.Warmup
import fr.clementherve.memoire.ui.exercises.CorsiExercise
import fr.clementherve.memoire.ui.exercises.DigitSpanExercise
import fr.clementherve.memoire.ui.exercises.WordEncoding
import fr.clementherve.memoire.ui.exercises.WordRecall
import fr.clementherve.memoire.ui.theme.NumberStyle

@Composable
fun SessionScreen(app: MemoireApp, minutes: Int, onExit: () -> Unit) {
    val vm: SessionViewModel = viewModel { SessionViewModel(app.repository, minutes, app.words) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var confirmExit by remember { mutableStateOf(false) }

    val leave = {
        if (ui is SessionUi.Done || ui is SessionUi.Empty || ui is SessionUi.Loading) {
            onExit()
        } else {
            confirmExit = true
        }
    }
    BackHandler(onBack = leave)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = leave) { Icon(Icons.Default.Close, contentDescription = "Quitter") }
            Text(stepTitle(ui), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        val review = ui as? SessionUi.Review
        if (review != null && review.progress.total > 0) {
            LinearProgressIndicator(
                progress = { review.progress.done.toFloat() / review.progress.total },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val s = ui) {
                SessionUi.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                SessionUi.Empty -> EmptySession(onExit)
                is SessionUi.Encode -> WordEncoding(s.words, onDone = vm::wordsMemorized)
                is SessionUi.DoWarmup -> when (s.warmup) {
                    Warmup.DIGITS_FORWARD, Warmup.DIGITS_BACKWARD -> DigitSpanExercise(
                        backward = s.warmup == Warmup.DIGITS_BACKWARD,
                        startLength = s.startLevel,
                        description = s.warmup.description,
                        onDone = { span, trials -> vm.warmupDone(s.warmup, span, trials) },
                    )
                    Warmup.CORSI -> CorsiExercise(
                        startLength = s.startLevel,
                        description = s.warmup.description,
                        onDone = { span, trials -> vm.warmupDone(s.warmup, span, trials) },
                    )
                }
                is SessionUi.Review -> ReviewCard(
                    question = s.question,
                    onSubmit = vm::submit,
                    onChoose = vm::choose,
                    onGiveUp = vm::giveUp,
                    onOverride = vm::overrideCorrect,
                    onNext = vm::next,
                )
                is SessionUi.Recall -> WordRecall(s.words, onDone = { found -> vm.recallDone(s.words, found) })
                is SessionUi.Done -> Summary(s.summary, onExit)
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Arrêter la séance ?") },
            text = { Text("Les réponses déjà données sont enregistrées.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    vm.abandon()
                    onExit()
                }) { Text("Arrêter") }
            },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Continuer") } },
        )
    }
}

private fun stepTitle(ui: SessionUi) = when (ui) {
    SessionUi.Loading, SessionUi.Empty -> ""
    is SessionUi.Encode -> "Mots à retenir"
    is SessionUi.DoWarmup -> ui.warmup.title
    is SessionUi.Review -> "Révisions · ${ui.progress.done + 1} / ${ui.progress.total}"
    is SessionUi.Recall -> "Rappel des mots"
    is SessionUi.Done -> "Séance terminée"
}

@Composable
private fun EmptySession(onExit: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Rien à faire pour l'instant", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(
            "Toutes les révisions sont à jour et la limite de nouvelles cartes du jour est atteinte. " +
                "Activez un paquet ou augmentez la limite dans les réglages pour aller plus loin.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onExit) { Text("Retour") }
    }
}

@Composable
private fun Summary(summary: SessionSummary, onExit: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Bien joué !", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Figure(Modifier.weight(1f), "${summary.minutes} min", "de séance")
            Figure(Modifier.weight(1f), "${summary.reviewed}", "cartes vues")
        }
        if (summary.reviewed > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Figure(Modifier.weight(1f), "${summary.correct * 100 / summary.reviewed} %", "de bonnes réponses")
                Figure(Modifier.weight(1f), "${summary.newCards}", "nouvelles")
            }
        }
        if (summary.exercises.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.exercises.forEachIndexed { i, (name, result) ->
                        if (i > 0) HorizontalDivider()
                        Row {
                            Text(name, Modifier.weight(1f))
                            Text(result, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
        Text(
            "Les cartes ratées reviendront dès demain ; les autres, juste avant que vous ne les oubliiez.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onExit, Modifier.fillMaxWidth().height(52.dp)) { Text("Terminer") }
    }
}

@Composable
private fun Figure(modifier: Modifier, value: String, label: String) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = NumberStyle)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
