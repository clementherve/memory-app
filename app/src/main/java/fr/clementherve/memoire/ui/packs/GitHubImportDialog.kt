package fr.clementherve.memoire.ui.packs

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.R
import fr.clementherve.memoire.content.CardFactory
import fr.clementherve.memoire.content.GitHubPacks
import fr.clementherve.memoire.content.PackCandidate
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.ui.message
import fr.clementherve.memoire.ui.userMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Looks for packs at a GitHub address, lists what it found (valid or not, new or an update) and
 * imports the ones the user ticks.
 */
@Composable
fun GitHubImportDialog(repository: Repository, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf(repository.settings.githubSource) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var candidates by remember { mutableStateOf<List<PackCandidate>?>(null) }
    val selected = remember { mutableStateListOf<String>() }

    fun search() {
        if (address.isBlank() || busy) return
        busy = true
        error = null
        candidates = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { GitHubPacks().find(address) { repository.packs.check(it) } }
            }
            busy = false
            result.onSuccess { found ->
                candidates = found
                selected.clear()
                selected += found.filter { it.valid }.map { it.fileName }
                repository.settingsStore.update { it.copy(githubSource = address.trim()) }
            }.onFailure { error = it.userMessage(context.resources) }
        }
    }

    fun import() {
        val chosen = candidates.orEmpty().filter { it.valid && it.fileName in selected }
        if (chosen.isEmpty()) return
        busy = true
        scope.launch {
            val failures = withContext(Dispatchers.IO) {
                chosen.mapNotNull { c -> runCatching { repository.importPack(c.source) }.exceptionOrNull() }
            }
            busy = false
            val imported = chosen.size - failures.size
            val message = buildList {
                if (imported > 0) add(context.resources.getQuantityString(R.plurals.gh_imported, imported, imported))
                failures.forEach { add(it.userMessage(context.resources)) }
            }.joinToString("\n")
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            if (failures.isEmpty()) onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.gh_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.gh_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    singleLine = true,
                    enabled = !busy,
                    label = { Text(stringResource(R.string.gh_field)) },
                    placeholder = { Text("owner/repo") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    CircularProgressIndicator(Modifier.size(28.dp).align(Alignment.CenterHorizontally))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                candidates?.let { found ->
                    if (found.isEmpty()) {
                        Text(stringResource(R.string.gh_none))
                    } else {
                        LazyColumn(Modifier.heightIn(max = 320.dp)) {
                            items(found, key = { it.fileName }) { c -> CandidateRow(c, repository, c.fileName in selected) { on ->
                                if (on) selected += c.fileName else selected -= c.fileName
                            } }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val count = candidates.orEmpty().count { it.valid && it.fileName in selected }
            if (candidates.isNullOrEmpty()) {
                TextButton(onClick = ::search, enabled = !busy && address.isNotBlank()) { Text(stringResource(R.string.gh_search)) }
            } else {
                TextButton(onClick = ::import, enabled = !busy && count > 0) {
                    Text(pluralStringResource(R.plurals.gh_import, count, count))
                }
            }
        },
        dismissButton = {
            Row {
                if (!candidates.isNullOrEmpty()) {
                    TextButton(onClick = ::search, enabled = !busy) { Text(stringResource(R.string.gh_search)) }
                }
                TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun CandidateRow(c: PackCandidate, repository: Repository, checked: Boolean, onCheck: (Boolean) -> Unit) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked && c.valid, onCheckedChange = onCheck, enabled = c.valid)
        Column(Modifier.weight(1f)) {
            Text(c.pack?.title ?: c.fileName, style = MaterialTheme.typography.titleSmall)
            val pack = c.pack
            val detail = when {
                !c.valid -> c.errors.joinToString("\n") { it.message(context.resources) }
                pack == null -> ""
                else -> {
                    val cards = CardFactory.cards(pack).size
                    val count = pluralStringResource(R.plurals.gh_cards, cards, cards)
                    if (repository.packs.isInstalled(pack.id)) "$count · ${stringResource(R.string.gh_update)}" else count
                }
            }
            Text(
                "${c.fileName} · $detail",
                style = MaterialTheme.typography.bodySmall,
                color = if (c.valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
        }
    }
}
