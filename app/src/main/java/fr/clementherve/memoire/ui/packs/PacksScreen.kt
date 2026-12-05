package fr.clementherve.memoire.ui.packs

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.MoreVert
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.stats.PackProgress
import fr.clementherve.memoire.stats.StatsCalculator
import fr.clementherve.memoire.ui.rememberLoaded
import fr.clementherve.memoire.ui.stats.ProgressLegend
import fr.clementherve.memoire.ui.stats.StackedProgress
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
)

@Composable
fun PacksScreen(repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rows by rememberLoaded(repository) {
        val states = repository.cardStates()
        val packs = repository.packs.all()
        val progress = StatsCalculator.compute(repository.today(), packs, states, emptyList(), emptyList(), emptyList())
            .packs.associateBy { it.packId }
        packs.map {
            PackRow(
                it.pack.id, it.pack.title, it.pack.description, it.pack.category,
                repository.isEnabled(it), it.builtIn, progress.getValue(it.pack.id),
            )
        }
    }
    var showHelp by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                    val pack = repository.importPack(text)
                    "Paquet « ${pack.title} » importé et activé."
                }.getOrElse { it.message ?: "Import impossible." }
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Paquets", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Activez ce que vous voulez apprendre. Les nouvelles cartes sont introduites peu à peu, " +
                    "en alternant entre les paquets actifs.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        items(rows.orEmpty(), key = { it.id }) { row ->
            PackCard(
                row,
                onToggle = { enabled -> scope.launch(Dispatchers.IO) { repository.setPackEnabled(row.id, enabled) } },
                onReset = {
                    confirm = "Remettre à zéro la progression de « ${row.title} » ?" to {
                        scope.launch(Dispatchers.IO) { repository.resetPack(row.id) }
                    }
                },
                onDelete = if (row.builtIn) {
                    null
                } else {
                    {
                        confirm = "Supprimer le paquet « ${row.title} » et sa progression ?" to {
                            scope.launch(Dispatchers.IO) { repository.deleteUserPack(row.id) }
                        }
                    }
                },
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = null)
                    Text("  Importer un paquet")
                }
                TextButton(onClick = { showHelp = true }) {
                    Icon(Icons.Outlined.HelpOutline, contentDescription = null)
                    Text("  Format")
                }
            }
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Créer un paquet") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Un paquet est un fichier JSON : une liste d'éléments (les lignes d'un tableau) et des " +
                            "modèles de questions où {champ} est remplacé par la valeur de chaque élément. " +
                            "Séparez les réponses acceptées par « | ».",
                    )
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
                    Text(
                        "\"mode\" : auto (QCM puis saisie), choice (toujours QCM) ou input (toujours saisie). " +
                            "\"keyboard\" : text ou number. Voir docs/PACKS.md dans le dépôt pour le détail.",
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("OK") } },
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
                }) { Text("Confirmer") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun PackCard(row: PackRow, onToggle: (Boolean) -> Unit, onReset: () -> Unit, onDelete: (() -> Unit)?) {
    var menu by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (row.category.isNotBlank()) {
                        Text(
                            row.category.uppercase() + if (row.builtIn) "" else " · PERSONNEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(row.title, style = MaterialTheme.typography.titleMedium)
                }
                Switch(checked = row.enabled, onCheckedChange = onToggle)
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "Options") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Remettre à zéro") }, onClick = {
                            menu = false
                            onReset()
                        })
                        if (onDelete != null) {
                            DropdownMenuItem(text = { Text("Supprimer") }, onClick = {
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
        }
    }
}

private const val EXAMPLE = """{
  "id": "capitales",
  "title": "Capitales d'Europe",
  "category": "Géographie",
  "templates": [
    { "id": "capitale",
      "prompt": "Capitale de {pays} ?",
      "answer": "{capitale}" }
  ],
  "items": [
    { "id": "it", "pays": "l'Italie",
      "capitale": "Rome" },
    { "id": "pt", "pays": "le Portugal",
      "capitale": "Lisbonne" }
  ]
}"""
