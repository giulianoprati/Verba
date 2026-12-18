package it.intesys.audiototext.ui

import android.content.SharedPreferences
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay

/** Rhythm while a transcription is running: two quick taps, then a rest (a soft "heartbeat"). */
const val PULSE_TAP_GAP_MS = 150L
const val PULSE_REST_MS = 650L

/** The "haptics" switch, persisted in the "settings" preferences file. */
class HapticPrefs(private val prefs: SharedPreferences) {
    var enabled: Boolean
        get() = prefs.getBoolean(KEY, true)
        set(value) = prefs.edit().putBoolean(KEY, value).apply()

    private companion object { const val KEY = "haptics" }
}

/**
 * A double tap ([PULSE_TAP_GAP_MS] apart) then [PULSE_REST_MS] of rest, repeated for as long as it is composed (i.e. while transcribing).
 * Whisper hands over its text in blocks, so pulsing per segment is nearly silent on short audio;
 * a steady pulse says "still working" instead. The constants are provisional, to be judged on the device.
 */
@Composable
fun HapticPulse(enabled: Boolean) {
    val view = LocalView.current
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        while (true) {
            view.performHapticFeedback(tap())
            delay(PULSE_TAP_GAP_MS)
            view.performHapticFeedback(tap())
            delay(PULSE_REST_MS)
        }
    }
}

private fun tap(): Int =
    if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
