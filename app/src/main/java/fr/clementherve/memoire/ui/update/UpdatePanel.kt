package fr.clementherve.memoire.ui.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.clementherve.memoire.R
import fr.clementherve.memoire.update.Release
import fr.clementherve.memoire.update.UpdateState
import fr.clementherve.memoire.update.Updater
import kotlinx.coroutines.launch

/** Starts the download, asking first for the permission to install apps if needed. */
@Composable
private fun rememberInstaller(updater: Updater): (Release) -> Unit {
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf<Release?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val release = waiting
        waiting = null
        if (release != null && !updater.needsInstallPermission()) scope.launch { updater.downloadAndInstall(release) }
    }
    return { release ->
        if (updater.needsInstallPermission()) {
            waiting = release
            permission.launch(updater.installPermissionIntent())
        } else {
            scope.launch { updater.downloadAndInstall(release) }
        }
    }
}

/** Home screen card, shown only when a newer version is available or being installed. */
@Composable
fun UpdateBanner(updater: Updater) {
    val state by updater.updates.collectAsStateWithLifecycle()
    val release = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.Installing -> s.release
        is UpdateState.Failed -> s.release
        else -> null
    } ?: return
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.update_available, release.version), style = MaterialTheme.typography.titleMedium)
            UpdateBody(updater, state, release, maxNotesLines = 6)
        }
    }
}

/** Settings section: installed version, manual check and, when there is one, the new version. */
@Composable
fun UpdateSection(updater: Updater) {
    val scope = rememberCoroutineScope()
    val state by updater.updates.collectAsStateWithLifecycle()
    Text(
        stringResource(R.string.update_installed, updater.currentVersion),
        style = MaterialTheme.typography.bodyMedium,
    )
    when (val s = state) {
        is UpdateState.Idle, is UpdateState.UpToDate, is UpdateState.Checking -> {
            if (s is UpdateState.UpToDate) {
                Text(stringResource(R.string.update_up_to_date), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { scope.launch { updater.check() } }, enabled = s !is UpdateState.Checking) {
                Text(stringResource(if (s is UpdateState.Checking) R.string.update_checking else R.string.update_check))
            }
        }
        is UpdateState.Failed -> if (s.release == null) {
            Text(s.message, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { scope.launch { updater.check() } }) { Text(stringResource(R.string.update_check)) }
        } else {
            Text(stringResource(R.string.update_available, s.release.version), style = MaterialTheme.typography.titleSmall)
            UpdateBody(updater, s, s.release, maxNotesLines = Int.MAX_VALUE)
        }
        is UpdateState.Available, is UpdateState.Downloading, is UpdateState.Installing -> {
            val release = when (s) {
                is UpdateState.Available -> s.release
                is UpdateState.Downloading -> s.release
                is UpdateState.Installing -> s.release
                else -> return
            }
            Text(stringResource(R.string.update_available, release.version), style = MaterialTheme.typography.titleSmall)
            UpdateBody(updater, s, release, maxNotesLines = Int.MAX_VALUE)
        }
    }
    if (updater.isDebugBuild) {
        Text(
            stringResource(R.string.update_debug_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpdateBody(updater: Updater, state: UpdateState, release: Release, maxNotesLines: Int) {
    val install = rememberInstaller(updater)
    if (release.notes.isNotBlank()) {
        Text(
            release.notes,
            style = MaterialTheme.typography.bodySmall,
            maxLines = maxNotesLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
    when (state) {
        is UpdateState.Downloading -> {
            Text(stringResource(R.string.update_downloading), style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
        }
        is UpdateState.Installing -> Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.bodySmall)
        else -> {
            if (state is UpdateState.Failed) {
                Text(stringResource(R.string.update_download_failed, state.message), color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = updater::dismiss) { Text(stringResource(R.string.update_later)) }
                Button(onClick = { install(release) }) { Text(stringResource(R.string.update_install)) }
            }
        }
    }
}
