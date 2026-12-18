@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package it.intesys.audiototext.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.R
import it.intesys.audiototext.ui.asString
import java.io.File

@Composable
fun UpdateDialog(
    state: UpdateState,
    installedVersion: String,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
    onInstall: (File) -> Unit,
) {
    when (state) {
        UpdateState.None -> Unit
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(Icons.Filled.Info, contentDescription = null) },
            title = { Text(stringResource(R.string.update_title)) },
            text = { Text(stringResource(R.string.update_versions, installedVersion, state.info.versionName)) },
            confirmButton = { TextButton(onClick = onUpdate) { Text(stringResource(R.string.update_action)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) } },
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
            title = { Text(stringResource(R.string.update_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.update_downloading, (state.progress * 100).toInt()))
                    LinearWavyProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(state.progress, 0f..1f) },
                    )
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_cancel)) } },
        )
        is UpdateState.ReadyToInstall -> {
            // Opens the system installer on its own once; the button covers a first-time "unknown apps" detour.
            LaunchedEffect(state.file) { onInstall(state.file) }
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Filled.Check, contentDescription = null) },
                title = { Text(stringResource(R.string.update_title)) },
                text = { Text(stringResource(R.string.update_ready)) },
                confirmButton = { TextButton(onClick = { onInstall(state.file) }) { Text(stringResource(R.string.update_install)) } },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) } },
            )
        }
        is UpdateState.Failed -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.update_title)) },
            text = { Text(state.message.asString()) },
            confirmButton = { TextButton(onClick = onUpdate) { Text(stringResource(R.string.update_retry)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_close)) } },
        )
    }
}
