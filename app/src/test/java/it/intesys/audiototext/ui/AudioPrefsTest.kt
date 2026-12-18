package it.intesys.audiototext.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AudioPrefsTest {
    @Test fun coerce_accepts_the_five_speeds() {
        for (v in listOf(0.75f, 1f, 1.25f, 1.5f, 2f)) assertEquals(v, PlayerSpeeds.coerce(v), 0f)
        assertEquals(5, PlayerSpeeds.ALL.size)
    }

    @Test fun coerce_falls_back_to_default() {
        for (v in listOf(0.3f, 3f, Float.NaN)) assertEquals(1f, PlayerSpeeds.coerce(v), 0f)
    }

    @Test fun label_is_localized() {
        assertEquals("0,75×", PlayerSpeeds.label(0.75f, Locale.ITALY))
        assertEquals("1.5×", PlayerSpeeds.label(1.5f, Locale.ENGLISH))
        assertEquals("1×", PlayerSpeeds.label(1f, Locale.ITALY))
        assertEquals("1×", PlayerSpeeds.label(1f, Locale.ENGLISH))
    }
}
