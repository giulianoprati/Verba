@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package it.intesys.audiototext.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.R
import it.intesys.audiototext.text.UiText

/**
 * Content of the bottom sheet shown over the app that shared an audio. Holds no state of its own:
 * everything comes from [UiState] (and the shared [audio], for the file card). It scrolls as a
 * whole, so it stays usable at large font sizes; the result text has an explicit bound.
 */
@Composable
fun ShareSheetContent(
    state: UiState,
    busyWithOther: Boolean,
    hapticsEnabled: Boolean,
    memoryWarning: UiText?,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onOpenInApp: () -> Unit,
    onClose: () -> Unit,
    audio: AudioInfo? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
            .navigationBarsPadding()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // The sheet is closed only on purpose (this button or Back): swiping or tapping outside
        // must not make a long text disappear while it is being read.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.sheet_close))
            }
        }
        val jobRunning = state is UiState.Transcribing || state == UiState.Cancelling ||
            state is UiState.Downloading || state == UiState.Verifying
        // While another job runs, `audio` belongs to that job: don't show it as this share's file.
        if (audio != null && !(busyWithOther && jobRunning)) AudioCard(audio)
        if (busyWithOther && jobRunning) {
            SheetNote(stringResource(R.string.sheet_busy_other))
        }
        if (memoryWarning != null) {
            SheetNote(memoryWarning.asString())
        }
        when (state) {
            is UiState.Transcribing ->
                TranscribingBlock(state, onCancel, hapticsEnabled, Modifier.fillMaxWidth(), compact = true)
            UiState.Cancelling -> StatusBlock {
                Text(stringResource(R.string.cancelling), style = MaterialTheme.typography.titleMedium)
                IndeterminateWavy()
            }
            is UiState.Downloading -> {
                StatusBlock {
                    val p = state.progress
                    Text(stringResource(R.string.downloading_model, (p * 100).toInt()), style = MaterialTheme.typography.titleMedium)
                    LinearWavyProgressIndicator(
                        progress = { p },
                        modifier = Modifier.fillMaxWidth().semantics { progressBarRangeInfo = ProgressBarRangeInfo(p, 0f..1f) },
                    )
                }
                OpenInAppButton(onOpenInApp, primary = false)
            }
            UiState.Verifying -> {
                StatusBlock {
                    Text(stringResource(R.string.verifying_downloaded_model), style = MaterialTheme.typography.titleMedium)
                    IndeterminateWavy()
                }
                OpenInAppButton(onOpenInApp, primary = false)
            }
            // Nothing running and no result (e.g. after Cancel): never an endless spinner.
            is UiState.Ready -> {
                StatusBlock {
                    Text(stringResource(R.string.sheet_cancelled), style = MaterialTheme.typography.bodyLarge)
                }
                SheetButton(onRetry, stringResource(R.string.sheet_retry), primary = true)
                OpenInAppButton(onOpenInApp, primary = false)
            }
            UiState.Idle -> OpenInAppButton(onOpenInApp, primary = true)
            is UiState.Done -> {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SelectionContainer(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                            Text(state.text, style = MaterialTheme.typography.bodyLarge)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ResultActions(state.text, Modifier.fillMaxWidth())
                    }
                }
                OpenInAppButton(onOpenInApp, primary = true)
            }
            UiState.NeedsModel -> {
                StatusBlock {
                    Text(stringResource(R.string.sheet_needs_model), style = MaterialTheme.typography.bodyLarge)
                }
                OpenInAppButton(onOpenInApp, primary = true)
            }
            is UiState.Error -> {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null)
                        Text(state.message.asString(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    }
                }
                OpenInAppButton(onOpenInApp, primary = false)
            }
        }
    }
}

/** Short hint above the main block (busy with another message, low memory). */
@Composable
private fun SheetNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatusBlock(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun OpenInAppButton(onOpenInApp: () -> Unit, primary: Boolean) =
    SheetButton(onOpenInApp, stringResource(R.string.sheet_open_in_app), primary)

/** Full-width button with the same height and shapes as the main screen's actions. */
@Composable
private fun SheetButton(onClick: () -> Unit, label: String, primary: Boolean) {
    val height = ButtonDefaults.MediumContainerHeight
    val modifier = Modifier.fillMaxWidth().heightIn(min = height)
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier,
            shapes = ButtonDefaults.shapesFor(height),
            contentPadding = ButtonDefaults.contentPaddingFor(height),
        ) { Text(label, style = ButtonDefaults.textStyleFor(height)) }
    } else {
        FilledTonalButton(
            onClick = onClick,
            modifier = modifier,
            shapes = ButtonDefaults.shapesFor(height),
            contentPadding = ButtonDefaults.contentPaddingFor(height),
        ) { Text(label, style = ButtonDefaults.textStyleFor(height)) }
    }
}
