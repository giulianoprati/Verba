package it.intesys.audiototext

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AppVisibilityTest {
    @Before fun setUp() = AppVisibility.reset()

    @Test fun handover_between_two_activities_stays_visible() {
        AppVisibility.started()               // sheet
        AppVisibility.started()               // main starts before the sheet stops
        AppVisibility.stopped(false)          // sheet stops
        assertTrue(AppVisibility.visible)
        AppVisibility.stopped(false)          // main stops
        assertFalse(AppVisibility.visible)
    }

    @Test fun recreation_keeps_visible_and_does_not_leak_a_count() {
        AppVisibility.started()
        AppVisibility.stopped(true)           // old instance
        assertTrue(AppVisibility.visible)
        AppVisibility.started()               // new instance
        AppVisibility.stopped(false)
        assertFalse(AppVisibility.visible)
    }

    @Test fun stop_without_start_never_goes_negative() {
        AppVisibility.stopped(false)
        AppVisibility.started()
        assertTrue(AppVisibility.visible)
    }
}
