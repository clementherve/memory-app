package fr.clementherve.memoire.ui.session

import fr.clementherve.memoire.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.clementherve.memoire.content.AnswerChecker
import fr.clementherve.memoire.content.Card as PackCard
import fr.clementherve.memoire.content.Keyboard
import fr.clementherve.memoire.content.Verdict
import fr.clementherve.memoire.ui.theme.Brick
import fr.clementherve.memoire.ui.theme.Sage

@Composable
fun ReviewCard(
    question: Question,
    onSubmit: (String) -> Unit,
    onChoose: (String) -> Unit,
    onGiveUp: () -> Unit,
    onOverride: () -> Unit,
    onNext: () -> Unit,
    onReveal: () -> Unit,
) {
    val card = question.card
    val answered = question.verdict != null
    val scroll = rememberScrollState()
    // Bring the feedback and the "Suivant" button into view once answered.
    LaunchedEffect(answered, question.card.id) {
        if (answered) {
            withFrameNanos { } // wait for the feedback to be laid out, so maxValue includes it
            scroll.animateScrollTo(scroll.maxValue)
        } else {
            scroll.scrollTo(0)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(scroll)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (question.isNew) {
            SuggestionChip(onClick = {}, label = { Text(stringResource(R.string.new_card)) })
        } else if (question.practice) {
            SuggestionChip(onClick = {}, label = { Text(stringResource(R.string.practice_card)) })
        }
        Card(
            Modifier.fillMaxWidth().heightIn(min = 140.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                Text(
                    card.prompt,
                    style = if (card.largePrompt) LargeStyle else MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (question.recall && !question.revealed && !answered) {
            HiddenOptions(onReveal, onGiveUp)
        } else if (question.options != null) {
            question.options.forEach { option ->
                val isRight = AnswerChecker.normalize(option) == AnswerChecker.normalize(card.displayAnswer)
                val isChosen = option == question.given
                val color = when {
                    !answered -> MaterialTheme.colorScheme.outline
                    isRight -> Sage
                    isChosen -> Brick
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                }
                OutlinedButton(
                    onClick = { onChoose(option) },
                    enabled = !answered,
                    border = BorderStroke(if (answered && (isRight || isChosen)) 2.dp else 1.dp, color),
                    colors = ButtonDefaults.outlinedButtonColors(
                        disabledContentColor = if (isRight || isChosen) color else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        option,
                        textAlign = TextAlign.Center,
                        style = if (card.largeAnswer) LargeOptionStyle else MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            if (!answered) {
                TextButton(onClick = onGiveUp, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.dont_know)) }
            }
        } else {
            TypedAnswer(question, onSubmit, onGiveUp)
        }

        if (answered) {
            Feedback(question, onOverride)
            Button(
                onClick = onNext,
                enabled = !question.locked,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(R.string.next)) }
        }
    }
}

@Composable
private fun TypedAnswer(question: Question, onSubmit: (String) -> Unit, onGiveUp: () -> Unit) {
    var text by remember(question.card.id, question.shownAt) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val answered = question.verdict != null
    LaunchedEffect(question.card.id, question.shownAt) {
        runCatching { focus.requestFocus() }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        enabled = !answered,
        singleLine = true,
        label = { Text(stringResource(R.string.your_answer)) },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (question.card.keyboard == Keyboard.NUMBER) KeyboardType.Number else KeyboardType.Text,
            capitalization = KeyboardCapitalization.Sentences,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onSubmit(text) }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
    if (!answered) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onGiveUp, modifier = Modifier.weight(1f).height(52.dp)) { Text(stringResource(R.string.dont_know)) }
            Button(
                onClick = { onSubmit(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text(stringResource(R.string.check)) }
        }
    }
}

/** Active recall: the options are hidden so the answer is first recalled, not recognised. */
@Composable
private fun HiddenOptions(onReveal: () -> Unit, onGiveUp: () -> Unit) {
    Text(
        stringResource(R.string.recall_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onGiveUp, modifier = Modifier.weight(1f).height(52.dp)) { Text(stringResource(R.string.dont_know)) }
        Button(onClick = onReveal, modifier = Modifier.weight(1f).height(52.dp)) { Text(stringResource(R.string.recall_show)) }
    }
}

@Composable
private fun Feedback(question: Question, onOverride: () -> Unit) {
    val card = question.card
    val (title, color) = when (question.verdict) {
        Verdict.CORRECT -> stringResource(R.string.fb_correct) to Sage
        Verdict.ALMOST -> stringResource(R.string.fb_almost) to Color(0xFFB7791F)
        else -> stringResource(if (question.given.isNullOrBlank()) R.string.fb_answer_was else R.string.fb_wrong) to Brick
    }
    Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = color)
            if (question.verdict != Verdict.CORRECT || question.options == null) {
                Text(
                    card.displayAnswer,
                    style = if (card.largeAnswer) LargeOptionStyle else MaterialTheme.typography.headlineSmall,
                )
            }
            if (card.answers.size > 1 && question.options == null) {
                Text(
                    stringResource(R.string.fb_also, card.answers.drop(1).joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            card.hook?.let { MemoryHook(it) }
            card.info?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (question.verdict == Verdict.WRONG && question.options == null && !question.given.isNullOrBlank()) {
                TextButton(onClick = onOverride) { Text(stringResource(R.string.fb_override)) }
            }
        }
    }
}

/** A new card, shown with its answer so that it is learned before being asked. */
@Composable
fun StudyCard(card: PackCard, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SuggestionChip(onClick = {}, label = { Text(stringResource(R.string.new_card)) })
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    card.prompt,
                    style = if (card.largePrompt) LargeStyle else MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    card.displayAnswer,
                    style = if (card.largeAnswer) LargeStyle else MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                card.hook?.let { MemoryHook(it) }
                card.info?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            stringResource(R.string.study_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(stringResource(R.string.study_done))
        }
    }
}

@Composable
fun MemoryHook(text: String) {
    Column {
        Text(
            stringResource(R.string.hook_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Questions or answers that are a single symbol, such as a flag emoji. */
private val LargeStyle = TextStyle(fontSize = 88.sp, lineHeight = 100.sp)
private val LargeOptionStyle = TextStyle(fontSize = 44.sp, lineHeight = 52.sp)
