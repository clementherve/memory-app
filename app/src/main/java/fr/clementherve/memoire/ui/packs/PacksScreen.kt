package fr.clementherve.memoire.ui.packs

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.R
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.stats.PackProgress
import fr.clementherve.memoire.stats.Score
import fr.clementherve.memoire.stats.Scores
import fr.clementherve.memoire.stats.StatsCalculator
import fr.clementherve.memoire.ui.rememberLoaded
import fr.clementherve.memoire.ui.stats.ProgressLegend
import fr.clementherve.memoire.ui.stats.StackedProgress
import fr.clementherve.memoire.ui.userMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PackRow(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val enabled: Boolean,
    val builtIn: Boolean,
    val progress: PackProgress,
    val score: Score?,
    val hasTimeline: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PacksScreen(repository: Repository, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rows by rememberLoaded(repository) {
        val states = repository.cardStates()
        val packs = repository.packs.all()
        val progress = StatsCalculator.compute(repository.today(), packs, states, emptyList(), emptyList(), emptyList())
            .packs.associateBy { it.packId }
        val scores = Scores.byPack(repository.reviews())
        packs.map {
            PackRow(
                it.pack.id, it.pack.title, it.pack.description, it.pack.category,
                repository.isEnabled(it), it.builtIn, progress.getValue(it.pack.id),
                scores[it.pack.id], it.pack.timeline != null,
            )
        }
    }
    var showHelp by remember { mutableStateOf(false) }
    var showGitHub by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                    val pack = repository.importPack(text)
                    context.getString(R.string.import_done, pack.title)
                }.getOrElse { it.userMessage(context.resources) }
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.packs_title), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.packs_intro),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        items(rows.orEmpty(), key = { it.id }) { row ->
            val resetMessage = stringResource(R.string.reset_confirm, row.title)
            val deleteMessage = stringResource(R.string.delete_confirm, row.title)
            PackCard(
                row,
                onOpen = { onOpen(row.id) },
                onToggle = { enabled -> scope.launch(Dispatchers.IO) { repository.setPackEnabled(row.id, enabled) } },
                onReset = {
                    confirm = resetMessage to { scope.launch(Dispatchers.IO) { repository.resetPack(row.id) } }
                },
                onDelete = if (row.builtIn) {
                    null
                } else {
                    { confirm = deleteMessage to { scope.launch(Dispatchers.IO) { repository.deleteUserPack(row.id) } } }
                },
            )
        }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = null)
                    Text("  " + stringResource(R.string.import_file))
                }
                OutlinedButton(onClick = { showGitHub = true }) {
                    Icon(Icons.Outlined.Cloud, contentDescription = null)
                    Text("  " + stringResource(R.string.import_github))
                }
                TextButton(onClick = { showHelp = true }) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null)
                    Text("  " + stringResource(R.string.format))
                }
            }
        }
    }

    if (showGitHub) GitHubImportDialog(repository, onDismiss = { showGitHub = false })

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(R.string.help_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.help_intro))
                    SelectionContainer {
                        Text(
                            EXAMPLE,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp),
                        )
                    }
                    Text(stringResource(R.string.help_modes), modifier = Modifier.padding(top = 12.dp))
                }
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.ok)) } },
        )
    }

    confirm?.let { (message, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    action()
                    confirm = null
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun PackCard(
    row: PackRow,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val label = listOfNotNull(
                        row.category.uppercase().takeIf { it.isNotBlank() },
                        if (row.builtIn) null else stringResource(R.string.pack_personal),
                    ).joinToString(" · ")
                    if (label.isNotEmpty()) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(row.title, style = MaterialTheme.typography.titleMedium)
                }
                Switch(checked = row.enabled, onCheckedChange = onToggle)
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.pack_options))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.pack_reset)) }, onClick = {
                            menu = false
                            onReset()
                        })
                        if (onDelete != null) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.pack_delete)) }, onClick = {
                                menu = false
                                onDelete()
                            })
                        }
                    }
                }
            }
            if (row.description.isNotBlank()) {
                Text(row.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val p = row.progress
            StackedProgress(p.mastered, p.learning, p.total)
            ProgressLegend(p.mastered, p.learning, p.unseen)
            GradeLine(row.score)
            TextButton(onClick = onOpen) {
                Icon(if (row.hasTimeline) Icons.Outlined.Timeline else Icons.AutoMirrored.Outlined.ViewList, contentDescription = null)
                Text("  " + stringResource(if (row.hasTimeline) R.string.pack_timeline else R.string.pack_items))
            }
        }
    }
}

private const val EXAMPLE = """{
  "id": "capitals",
  "title": "European capitals",
  "category": "Geography",
  "templates": [
    { "id": "capital",
      "prompt": "Capital of {country}?",
      "answer": "{capital}" }
  ],
  "items": [
    { "id": "it", "country": "Italy",
      "capital": "Rome" },
    { "id": "pt", "country": "Portugal",
      "capital": "Lisbon" }
  ]
}"""
