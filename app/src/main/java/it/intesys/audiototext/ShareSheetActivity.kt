package it.intesys.audiototext

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.activity.compose.BackHandler
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.ui.HapticPrefs
import it.intesys.audiototext.ui.MainViewModel
import it.intesys.audiototext.ui.ShareOutcome
import it.intesys.audiototext.ui.ShareSheetContent
import it.intesys.audiototext.ui.UiState
import it.intesys.audiototext.ui.theme.SbobinaTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Bottom sheet shown over the sending app (e.g. WhatsApp) when an audio is shared: starts the
 * transcription right away and shows it. Dismissing only hides the sheet; the work goes on in the
 * process-wide [MainViewModel].
 */
class ShareSheetActivity : ComponentActivity() {
    private val vm: MainViewModel by lazy { (application as SbobinaApp).mainViewModel() }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // The share is processed only on first creation: a recreation (rotation, dark mode) must not
        // start the same audio again.
        var initialBusyWithOther = false
        if (savedInstanceState == null) {
            val audio = if (intent.action == Intent.ACTION_SEND) readSharedAudio(this, intent) else null
            if (audio == null) {
                finish()
                return
            }
            initialBusyWithOther = vm.onAudioShared(audio) == ShareOutcome.BUSY_WITH_OTHER
            // The duration can take a while for some providers; if this Activity dies first it is
            // simply filled in after decoding.
            lifecycleScope.launch {
                val duration = sharedAudioDurationMs(this@ShareSheetActivity, audio.handle as android.net.Uri)
                    ?: return@launch
                vm.onAudioDurationKnown(audio.handle, duration)
            }
        }

        setContent {
            SbobinaTheme {
                val state by vm.state.collectAsState()
                // Saved so that it survives a recreation, where the share is not processed again.
                val busyWithOther by rememberSaveable { mutableStateOf(initialBusyWithOther) }
                val hapticPrefs = remember { HapticPrefs(getSharedPreferences("settings", MODE_PRIVATE)) }
                val audio by vm.audio.collectAsState()
                // Swipe-down and scrim taps are refused (the sheet snaps back); only Close and Back end it.
                ModalBottomSheet(
                    onDismissRequest = { finish() },
                    sheetState = rememberModalBottomSheetState(
                        skipPartiallyExpanded = true,
                        confirmValueChange = { it != SheetValue.Hidden },
                    ),
                    // No drag at all: the sheet would otherwise steal the text's scroll and bounce.
                    sheetGesturesEnabled = false,
                    properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                    shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    dragHandle = { BottomSheetDefaults.DragHandle() },
                ) {
                    // Inside the sheet: Back is delivered to its dialog window, not to the Activity.
                    BackHandler { finish() }
                    ShareSheetContent(
                        state = state,
                        audio = audio,
                        busyWithOther = busyWithOther,
                        hapticsEnabled = hapticPrefs.enabled,
                        memoryWarning = vm.memoryWarning(),
                        onCancel = vm::onCancelClicked,
                        onRetry = vm::onTranscribeClicked,
                        onOpenInApp = { openInApp(state) },
                        onClose = { finish() },
                    )
                }
            }
        }

        // Screen stays on only while work is running, same as MainActivity.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                vm.state.map {
                    it is UiState.Transcribing || it is UiState.Downloading || it is UiState.Verifying
                }.distinctUntilChanged().collect { busy ->
                    if (busy) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    /** Brings the full app to the front (on the entry's detail when the result is ready), then closes the sheet. */
    private fun openInApp(state: UiState) {
        val launch = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val entryId = (state as? UiState.Done)?.entryId
            if (entryId != null) {
                action = ResultNotifier.ACTION_OPEN_ENTRY
                putExtra(ResultNotifier.EXTRA_ENTRY_ID, entryId)
            } else {
                action = ResultNotifier.ACTION_SHOW_MAIN
            }
            // The sender's read grant belongs to this Activity and dies with it: pass it on, since
            // the main screen may read the audio again (after a model download, retry...).
            readSharedAudio(this@ShareSheetActivity, this@ShareSheetActivity.intent)?.let {
                clipData = ClipData.newRawUri("audio", it.handle as Uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        startActivity(launch)
        finish()
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.started()
        ResultNotifier.cancelShown(this)
    }

    override fun onStop() {
        // A recreation (dark mode, font size...) is not the user leaving: the count is kept.
        AppVisibility.stopped(isChangingConfigurations)
        super.onStop()
    }
}
