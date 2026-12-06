package fr.clementherve.memoire.ui.exercises

import fr.clementherve.memoire.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.clementherve.memoire.content.AnswerChecker
import fr.clementherve.memoire.ui.theme.Brick
import fr.clementherve.memoire.ui.theme.Sage
import kotlinx.coroutines.delay

private const val WORD_MS = 2500L

/** Shows the words one at a time; they are recalled at the end of the session. */
@Composable
fun WordEncoding(words: List<String>, onDone: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(0) }

    if (!started) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.words_intro_title, words.size), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.words_intro_text),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
            Button(onClick = { started = true }, Modifier.height(52.dp)) { Text(stringResource(R.string.words_go)) }
        }
        return
    }

    LaunchedEffect(Unit) {
        while (index < words.size) {
            delay(WORD_MS)
            index++
        }
        onDone()
    }
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        LinearProgressIndicator(
            progress = { index.toFloat() / words.size },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                words.getOrNull(index)?.uppercase() ?: "",
                fontSize = 40.sp,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            "${(index + 1).coerceAtMost(words.size)} / ${words.size}",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Free recall of the words seen at the start of the session, in any order. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordRecall(words: List<String>, onDone: (found: Int) -> Unit) {
    val keys = remember(words) { words.associateBy { key(it) } }
    val found = remember { mutableStateListOf<String>() }
    val wrong = remember { mutableStateListOf<String>() }
    var text by remember { mutableStateOf("") }
    var finished by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun add() {
        val entry = text.trim()
        if (entry.isEmpty()) return
        val match = keys[key(entry)]
        if (match != null) {
            if (match !in found) found += match
        } else if (entry !in wrong) {
            wrong += entry
        }
        text = ""
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!finished) {
            Text(
                stringResource(R.string.recall_prompt, words.size),
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.recall_field)) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(onNext = { add() }, onDone = { add() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            // "Ajouter" is the main action; finishing is secondary and confirmed, so that it is not
            // tapped by mistake while entering words.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        add()
                        if (found.size == words.size) finished = true else confirmFinish = true
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.recall_done)) }
                Button(onClick = { add() }, enabled = text.isNotBlank(), modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.recall_add))
                }
            }
            Text(stringResource(R.string.recall_found, found.size, words.size), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                found.forEach { WordChip(it, Sage) }
                wrong.forEach { WordChip(it, Brick) }
            }
        } else {
            Text("${found.size} / ${words.size}", fontSize = 48.sp, fontFamily = FontFamily.Serif)
            Text(stringResource(R.string.recall_result_label), color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                words.forEach { WordChip(it, if (it in found) Sage else MaterialTheme.colorScheme.outline) }
            }
            if (found.size < words.size) {
                Text(
                    stringResource(R.string.recall_missed_tip),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = { onDone(found.size) }, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.continue_)) }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(stringResource(R.string.recall_finish_title)) },
            text = { Text(pluralStringResource(R.plurals.recall_finish_text, found.size, found.size, words.size)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    finished = true
                }) { Text(stringResource(R.string.recall_finish_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    runCatching { focus.requestFocus() }
                }) { Text(stringResource(R.string.recall_finish_keep)) }
            },
        )
    }
}

@Composable
private fun WordChip(word: String, color: androidx.compose.ui.graphics.Color) {
    AssistChip(
        onClick = {},
        label = { Text(word) },
        colors = AssistChipDefaults.assistChipColors(labelColor = color),
        border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = color),
    )
}

/** Accent-, case- and plural-insensitive key, so "Éléphants" matches "éléphant". */
private fun key(word: String): String =
    AnswerChecker.stripAccents(AnswerChecker.normalize(word)).removeSuffix("s").removeSuffix("x")
