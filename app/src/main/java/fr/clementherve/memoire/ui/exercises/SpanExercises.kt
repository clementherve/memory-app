package fr.clementherve.memoire.ui.exercises

import fr.clementherve.memoire.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.clementherve.memoire.session.Staircase
import fr.clementherve.memoire.ui.theme.Brick
import fr.clementherve.memoire.ui.theme.Sage
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class Phase { INTRO, SHOWING, ANSWER, FEEDBACK, DONE }

@Composable
private fun Intro(description: String, onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(description, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.span_rule),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onStart, Modifier.height(52.dp)) { Text(stringResource(R.string.start)) }
    }
}

@Composable
private fun TrialFeedback(correct: Boolean, expected: String?, onNext: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(if (correct) 900 else 2200)
        onNext()
    }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(if (correct) R.string.trial_correct else R.string.trial_wrong),
            style = MaterialTheme.typography.headlineMedium,
            color = if (correct) Sage else Brick,
        )
        if (!correct && expected != null) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.trial_expected, expected), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SpanResult(span: Int, unit: String, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.span_result_title), style = MaterialTheme.typography.titleMedium)
        Text("$span", style = MaterialTheme.typography.displayLarge.copy(fontFamily = FontFamily.Serif))
        Text(unit, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.span_norms),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onDone, Modifier.height(52.dp)) { Text(stringResource(R.string.continue_)) }
    }
}

/** Digit span: digits shown one at a time, to be typed back in order (or reversed). */
@Composable
fun DigitSpanExercise(backward: Boolean, startLength: Int, description: String, onDone: (span: Int, trials: Int) -> Unit) {
    val staircase = remember { Staircase(startLength) }
    var phase by remember { mutableStateOf(Phase.INTRO) }
    var sequence by remember { mutableStateOf(emptyList<Int>()) }
    var shown by remember { mutableIntStateOf(-1) }
    var typed by remember { mutableStateOf("") }
    var lastCorrect by remember { mutableStateOf(false) }

    fun newTrial() {
        sequence = randomDigits(staircase.length)
        typed = ""
        phase = Phase.SHOWING
    }

    when (phase) {
        Phase.INTRO -> Intro(description, ::newTrial)
        Phase.SHOWING -> {
            LaunchedEffect(sequence) {
                shown = -1
                delay(700)
                for (i in sequence.indices) {
                    shown = i
                    delay(800)
                    shown = -1
                    delay(250)
                }
                phase = Phase.ANSWER
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (shown >= 0) "${sequence[shown]}" else "",
                    fontSize = 96.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                )
            }
        }
        Phase.ANSWER -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(if (backward) R.string.digits_type_backward else R.string.digits_type, sequence.size),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                typed.map { it }.joinToString(" ").ifEmpty { "·" },
                fontSize = 40.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.height(64.dp),
            )
            Spacer(Modifier.weight(1f))
            Keypad(
                onDigit = { if (typed.length < sequence.size) typed += it },
                onErase = { typed = typed.dropLast(1) },
                onSubmit = {
                    val expected = (if (backward) sequence.reversed() else sequence).joinToString("")
                    lastCorrect = typed == expected
                    staircase.record(lastCorrect)
                    phase = Phase.FEEDBACK
                },
                canSubmit = typed.length == sequence.size,
            )
        }
        Phase.FEEDBACK -> TrialFeedback(
            correct = lastCorrect,
            expected = (if (backward) sequence.reversed() else sequence).joinToString(" "),
            onNext = { if (staircase.finished) phase = Phase.DONE else newTrial() },
        )
        Phase.DONE -> SpanResult(staircase.span, stringResource(R.string.span_unit_digits), onDone = { onDone(staircase.span, staircase.trials) })
    }
}

private fun randomDigits(n: Int): List<Int> {
    // No digit twice in a row, as in the clinical test.
    val out = mutableListOf<Int>()
    while (out.size < n) {
        val d = Random.nextInt(1, 10)
        if (out.lastOrNull() != d) out += d
    }
    return out
}

@Composable
private fun Keypad(onDigit: (Char) -> Unit, onErase: () -> Unit, onSubmit: () -> Unit, canSubmit: Boolean) {
    val rows = listOf("123", "456", "789")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c ->
                    FilledTonalButton(onClick = { onDigit(c) }, modifier = Modifier.weight(1f).height(60.dp)) {
                        Text("$c", fontSize = 24.sp)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onErase, modifier = Modifier.weight(1f).height(60.dp)) { Text("⌫", fontSize = 22.sp) }
            FilledTonalButton(onClick = { onDigit('0') }, modifier = Modifier.weight(1f).height(60.dp)) {
                Text("0", fontSize = 24.sp)
            }
            Button(onClick = onSubmit, enabled = canSubmit, modifier = Modifier.weight(1f).height(60.dp)) { Text("OK") }
        }
    }
}

/** Positions of the nine Corsi blocks in a unit square, irregular as in the original board. */
private val corsiBlocks = listOf(
    0.08f to 0.12f, 0.55f to 0.05f, 0.80f to 0.28f,
    0.30f to 0.30f, 0.62f to 0.45f, 0.10f to 0.55f,
    0.40f to 0.65f, 0.78f to 0.75f, 0.22f to 0.84f,
)

/** Corsi block-tapping: blocks light up in sequence, to be tapped back in the same order. */
@Composable
fun CorsiExercise(startLength: Int, description: String, onDone: (span: Int, trials: Int) -> Unit) {
    val staircase = remember { Staircase(startLength.coerceAtMost(9), maxLength = 9) }
    var phase by remember { mutableStateOf(Phase.INTRO) }
    var sequence by remember { mutableStateOf(emptyList<Int>()) }
    var lit by remember { mutableIntStateOf(-1) }
    val taps = remember { mutableStateListOf<Int>() }
    var lastCorrect by remember { mutableStateOf(false) }

    fun newTrial() {
        sequence = (0 until 9).shuffled().take(staircase.length)
        taps.clear()
        phase = Phase.SHOWING
    }

    when (phase) {
        Phase.INTRO -> Intro(description, ::newTrial)
        Phase.SHOWING, Phase.ANSWER -> {
            if (phase == Phase.SHOWING) {
                LaunchedEffect(sequence) {
                    lit = -1
                    delay(800)
                    for (block in sequence) {
                        lit = block
                        delay(700)
                        lit = -1
                        delay(250)
                    }
                    phase = Phase.ANSWER
                }
            }
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (phase == Phase.SHOWING) stringResource(R.string.corsi_watch) else stringResource(R.string.corsi_tap, taps.size, sequence.size),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(24.dp))
                CorsiBoard(
                    lit = lit,
                    tapped = taps.lastOrNull(),
                    enabled = phase == Phase.ANSWER,
                    onTap = { block ->
                        taps += block
                        if (taps.size == sequence.size) {
                            lastCorrect = taps.toList() == sequence
                            staircase.record(lastCorrect)
                            phase = Phase.FEEDBACK
                        }
                    },
                )
            }
        }
        Phase.FEEDBACK -> TrialFeedback(
            correct = lastCorrect,
            expected = null,
            onNext = { if (staircase.finished) phase = Phase.DONE else newTrial() },
        )
        Phase.DONE -> SpanResult(staircase.span, stringResource(R.string.span_unit_blocks), onDone = { onDone(staircase.span, staircase.trials) })
    }
}

@Composable
private fun CorsiBoard(lit: Int, tapped: Int?, enabled: Boolean, onTap: (Int) -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        val blockSize = maxWidth * 0.16f
        val area = maxWidth - blockSize
        corsiBlocks.forEachIndexed { index, (x, y) ->
            val on = index == lit
            val flash by animateFloatAsState(if (on || (enabled && index == tapped)) 1f else 0f, label = "flash")
            val color = lerp(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, flash)
            Box(
                Modifier
                    .offset(x = area * x, y = area * y)
                    .size(blockSize)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color)
                    .clickable(enabled = enabled) { onTap(index) },
            )
        }
    }
}
