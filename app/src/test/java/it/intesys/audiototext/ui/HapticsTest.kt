package it.intesys.audiototext.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsTest {
    // Too fast is a buzz that drains the battery, too slow stops saying "still working".
    @Test fun pulse_interval_is_between_one_and_five_seconds() =
        assertTrue(PULSE_INTERVAL_MS in 1_000L..5_000L)
}
