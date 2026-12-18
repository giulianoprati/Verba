package it.intesys.audiototext.ui

import android.content.SharedPreferences
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay

/** Gap between two pulses while a transcription is running. */
const val PULSE_INTERVAL_MS = 2000L

/** The "haptics" switch, persisted in the "settings" preferences file. */
class HapticPrefs(private val prefs: SharedPreferences) {
    var enabled: Boolean
        get() = prefs.getBoolean(KEY, true)
        set(value) = prefs.edit().putBoolean(KEY, value).apply()

    private companion object { const val KEY = "haptics" }
}

/**
 * A short pulse every [PULSE_INTERVAL_MS] for as long as it is composed (i.e. while transcribing).
 * Whisper hands over its text in blocks, so pulsing per segment is nearly silent on short audio;
 * a steady pulse says "still working" instead. The constants are provisional, to be judged on the device.
 */
@Composable
fun HapticPulse(enabled: Boolean) {
    val view = LocalView.current
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        while (true) {
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.CONTEXT_CLICK,
            )
            delay(PULSE_INTERVAL_MS)
        }
    }
}
