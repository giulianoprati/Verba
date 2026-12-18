package it.intesys.audiototext.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.R
import it.intesys.audiototext.text.UiText

/**
 * Content of the bottom sheet shown over the app that shared an audio. Holds no state of its own:
 * everything comes from [UiState]. Sized by its content (the sheet gives unbounded height), so the
 * scrolling areas have explicit bounds.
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
) {
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (busyWithOther) {
            Text(stringResource(R.string.sheet_busy_other), style = MaterialTheme.typography.bodyMedium)
        }
        if (memoryWarning != null) {
            Text(
                memoryWarning.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        when (state) {
            is UiState.Transcribing ->
                // TranscribingBlock weights its text area, so it needs a bounded height.
                TranscribingBlock(state, onCancel, hapticsEnabled, Modifier.fillMaxWidth().height(360.dp))
            UiState.Cancelling ->
                Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            is UiState.Downloading, UiState.Verifying -> {
                Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                OpenInAppButton(onOpenInApp)
            }
            // Nothing running and no result (e.g. after Cancel): never an endless spinner.
            is UiState.Ready -> {
                Text(stringResource(R.string.sheet_cancelled), style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.sheet_retry))
                }
                OpenInAppButton(onOpenInApp)
            }
            UiState.Idle -> OpenInAppButton(onOpenInApp)
            is UiState.Done -> {
                SelectionContainer(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(state.text, style = MaterialTheme.typography.bodyLarge)
                }
                ResultActions(state.text, Modifier.fillMaxWidth())
                Button(onClick = onOpenInApp, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.sheet_open_in_app))
                }
            }
            UiState.NeedsModel -> {
                Text(stringResource(R.string.sheet_needs_model))
                Button(onClick = onOpenInApp, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.sheet_open_in_app))
                }
            }
            is UiState.Error -> {
                Text(state.message.asString(), color = MaterialTheme.colorScheme.error)
                if (state.retry == Retry.TRANSCRIBE) {
                    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sheet_retry))
                    }
                } else {
                    Button(onClick = onOpenInApp, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sheet_open_in_app))
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenInAppButton(onOpenInApp: () -> Unit) {
    Button(onClick = onOpenInApp, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.sheet_open_in_app))
    }
}
