package it.intesys.audiototext.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsTest {
    // Too fast is a buzz that drains the battery, too slow stops saying "still working".
    @Test fun one_beat_lasts_between_half_a_second_and_two_seconds() =
        assertTrue(PULSE_TAP_GAP_MS + PULSE_REST_MS in 500L..2_000L)

    @Test fun the_two_taps_are_closer_than_the_rest() = assertTrue(PULSE_TAP_GAP_MS < PULSE_REST_MS)
}
