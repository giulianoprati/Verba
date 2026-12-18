package it.intesys.audiototext.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsTest {
    @Test fun no_tick_when_disabled() = assertFalse(shouldTick("", "ciao", false))
    @Test fun no_tick_for_empty_text() = assertFalse(shouldTick("", "  ", true))
    @Test fun tick_when_new_text_appears() = assertTrue(shouldTick("ciao", "ciao a tutti", true))
    @Test fun no_tick_when_text_is_unchanged() = assertFalse(shouldTick("ciao", "ciao", true))
    @Test fun first_text_ticks() = assertTrue(shouldTick("", "ciao", true))
}
