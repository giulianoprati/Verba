package it.intesys.audiototext.ui

import android.content.SharedPreferences
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** A tick is due when haptics are on and new, non-blank text has appeared. */
fun shouldTick(previous: String, current: String, enabled: Boolean): Boolean =
    enabled && current.isNotBlank() && current != previous

/** The "haptics" switch, persisted in the "settings" preferences file. */
class HapticPrefs(private val prefs: SharedPreferences) {
    var enabled: Boolean
        get() = prefs.getBoolean(KEY, true)
        set(value) = prefs.edit().putBoolean(KEY, value).apply()

    private companion object { const val KEY = "haptics" }
}

/** One light tick each time [text] grows. CLOCK_TICK is provisional, to be confirmed on the device. */
@Composable
fun HapticOnNewText(text: String, enabled: Boolean) {
    val view = LocalView.current
    // Seeded with the first composition's text, so a rotation with the same text does not tick again.
    val previous = remember { arrayOf(text) }
    LaunchedEffect(text) {
        if (shouldTick(previous[0], text, enabled)) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        previous[0] = text
    }
}
