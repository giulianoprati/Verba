package it.intesys.audiototext.ui

import android.content.SharedPreferences
import java.text.NumberFormat
import java.util.Locale

/** Playback speeds offered by the player. */
object PlayerSpeeds {
    val ALL: List<Float> = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
    const val DEFAULT = 1f

    fun coerce(v: Float): Float = if (v in ALL) v else DEFAULT

    fun label(v: Float, locale: Locale): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }
        return nf.format(v.toDouble()) + "×"
    }
}

/** Audio settings, persisted in the "settings" preferences file. */
class AudioPrefs(private val prefs: SharedPreferences) {
    var speed: Float
        get() = PlayerSpeeds.coerce(prefs.getFloat(KEY_SPEED, PlayerSpeeds.DEFAULT))
        set(value) = prefs.edit().putFloat(KEY_SPEED, PlayerSpeeds.coerce(value)).apply()

    /** Off by default: when on, audio older than 30 days is deleted (never the transcription). */
    var expireOld: Boolean
        get() = prefs.getBoolean(KEY_EXPIRE, false)
        set(value) = prefs.edit().putBoolean(KEY_EXPIRE, value).apply()

    private companion object {
        const val KEY_SPEED = "player_speed"
        const val KEY_EXPIRE = "expire_audio"
    }
}
