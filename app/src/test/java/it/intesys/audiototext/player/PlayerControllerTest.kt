package it.intesys.audiototext.player

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeEngine : PlaybackEngine {
    var duration = 60_000L
    var openFails = false
    var playFails = false
    var earpieceFails = false
    var speedFails = false
    var refuseSpeedsAbove = Float.MAX_VALUE
    val calls = mutableListOf<String>()
    var earpieceCalls = mutableListOf<Boolean>()
    var currentPos = 0L
    var released = 0
    override fun open(file: File): Long {
        if (openFails) throw IllegalStateException("bad")
        calls += "open"
        return duration
    }
    override fun play() {
        if (playFails) throw IllegalStateException("bad")
        if (speed > refuseSpeedsAbove) speed = 1f // refused when applied at start
        calls += "play"
    }
    override fun pause() { calls += "pause" }
    override fun seekTo(ms: Long) { calls += "seek:$ms"; currentPos = ms }
    override var speed: Float = 1f
        set(v) {
            if (speedFails) throw IllegalStateException("bad")
            field = if (v > refuseSpeedsAbove) 1f else v
        }
    override val positionMs: Long get() = currentPos
    override fun setEarpiece(on: Boolean) { if (earpieceFails && on) throw IllegalStateException("bad"); earpieceCalls += on }
    override fun release() { released++ }
    override var onCompleted: () -> Unit = {}
    override var onError: () -> Unit = {}
}

private class FakeProximity : ProximityGuard {
    var starts = 0
    var stops = 0
    var cb: ((Boolean) -> Unit)? = null
    override fun start(onNear: (Boolean) -> Unit) { starts++; cb = onNear }
    override fun stop() { stops++; cb = null }
    fun near(v: Boolean) = cb?.invoke(v)
}

private class FakeFocus : PlaybackFocus {
    var grant = true
    var requests = 0
    var abandons = 0
    var lost: (() -> Unit)? = null
    override fun request(onLost: () -> Unit): Boolean { requests++; lost = onLost; return grant }
    override fun abandon() { abandons++ }
}

private class FakeOutput : OutputWatcher {
    override var externalConnected = false
    var starts = 0
    var stops = 0
    var cb: (() -> Unit)? = null
    override fun start(onChange: () -> Unit) { starts++; cb = onChange }
    override fun stop() { stops++; cb = null }
    fun change(connected: Boolean) { externalConnected = connected; cb?.invoke() }
}

class PlayerControllerTest {
    private val engine = FakeEngine()
    private val prox = FakeProximity()
    private val focus = FakeFocus()
    private val out = FakeOutput()
    private val chosen = mutableListOf<Float>()

    private fun controller(initialSpeed: Float = 1f) =
        PlayerController(engine, prox, focus, out, initialSpeed) { chosen += it }

    private fun opened(initialSpeed: Float = 1f): PlayerController =
        controller(initialSpeed).also { it.open(File("a.m4a")) }

    private fun playing(): PlayerController = opened().also { it.togglePlay() }

    @Test fun open_gives_paused_at_zero_with_the_duration() {
        val c = opened()
        val s = c.state.value
        assertEquals(PlayerStatus.Paused, s.status)
        assertEquals(0L, s.positionMs)
        assertEquals(60_000L, s.durationMs)
    }

    @Test fun open_failure_gives_Failed_and_never_throws() {
        engine.openFails = true
        val c = controller()
        c.open(File("a.m4a"))
        assertEquals(PlayerStatus.Failed, c.state.value.status)
    }

    @Test fun play_requests_focus_starts_engine_and_proximity() {
        val c = playing()
        assertEquals(PlayerStatus.Playing, c.state.value.status)
        assertEquals(1, focus.requests)
        assertTrue(engine.calls.contains("play"))
        assertEquals(1, prox.starts)
        assertEquals(1, out.starts)
    }

    @Test fun play_refused_by_focus_stays_paused() {
        focus.grant = false
        val c = opened()
        c.togglePlay()
        assertEquals(PlayerStatus.Paused, c.state.value.status)
        assertFalse(engine.calls.contains("play"))
        assertEquals(0, prox.starts)
    }

    @Test fun pause_releases_proximity_output_and_focus() {
        val c = playing()
        c.togglePlay()
        assertEquals(PlayerStatus.Paused, c.state.value.status)
        assertTrue(engine.calls.contains("pause"))
        assertEquals(1, prox.stops)
        assertEquals(1, out.stops)
        assertEquals(1, focus.abandons)
    }

    @Test fun completion_returns_to_zero_paused_and_releases_everything() {
        val c = playing()
        engine.currentPos = 59_000
        engine.onCompleted()
        val s = c.state.value
        assertEquals(PlayerStatus.Paused, s.status)
        assertEquals(0L, s.positionMs)
        assertTrue(engine.calls.contains("seek:0"))
        assertEquals(1, prox.stops)
        assertEquals(1, out.stops)
        assertEquals(1, focus.abandons)
    }

    @Test fun seek_is_clamped_to_the_duration_and_updates_position() {
        val c = opened()
        c.seekTo(999_999)
        assertEquals(60_000L, c.state.value.positionMs)
        c.seekTo(-5)
        assertEquals(0L, c.state.value.positionMs)
        c.seekTo(12_000)
        assertEquals(12_000L, c.state.value.positionMs)
        assertTrue(engine.calls.contains("seek:12000"))
    }

    @Test fun speed_change_is_applied_to_the_engine_even_while_playing_keeps_position_and_is_reported_once() {
        val c = opened(initialSpeed = 1.5f)
        assertEquals(1.5f, engine.speed)
        assertEquals(1.5f, c.state.value.speed)
        c.togglePlay()
        c.seekTo(10_000)
        c.setSpeed(2f)
        assertEquals(2f, engine.speed)
        assertEquals(2f, c.state.value.speed)
        assertEquals(10_000L, c.state.value.positionMs)
        assertEquals(PlayerStatus.Playing, c.state.value.status)
        assertEquals(listOf(2f), chosen)
        c.setSpeed(3f)
        assertEquals(2f, engine.speed)
        assertEquals(listOf(2f), chosen)
    }

    @Test fun near_while_playing_switches_to_earpiece_keeping_position() {
        val c = playing()
        c.seekTo(5_000)
        prox.near(true)
        assertEquals(listOf(true), engine.earpieceCalls)
        assertTrue(c.state.value.earpiece)
        assertEquals(5_000L, c.state.value.positionMs)
        prox.near(false)
        assertEquals(listOf(true, false), engine.earpieceCalls)
        assertFalse(c.state.value.earpiece)
    }

    @Test fun near_while_paused_does_not_touch_the_route() {
        val c = opened()
        prox.near(true)
        assertTrue(engine.earpieceCalls.isEmpty())
        assertFalse(c.state.value.earpiece)
    }

    @Test fun near_is_ignored_while_an_external_output_is_connected() {
        out.externalConnected = true
        val c = playing()
        prox.near(true)
        assertTrue(engine.earpieceCalls.isEmpty())
        assertFalse(c.state.value.earpiece)
    }

    @Test fun external_output_appearing_while_on_earpiece_returns_to_speaker() {
        val c = playing()
        prox.near(true)
        assertTrue(c.state.value.earpiece)
        out.change(true)
        assertFalse(c.state.value.earpiece)
        assertEquals(listOf(true, false), engine.earpieceCalls)
        assertEquals(PlayerStatus.Playing, c.state.value.status)
    }

    @Test fun first_reading_near_right_after_play_moves_to_earpiece() {
        val c = opened()
        c.togglePlay()
        assertFalse(c.state.value.earpiece)
        prox.near(true)
        assertTrue(c.state.value.earpiece)
        assertEquals(listOf(true), engine.earpieceCalls)
    }

    @Test fun pause_while_on_earpiece_restores_the_speaker_for_the_next_play() {
        val c = playing()
        prox.near(true)
        c.togglePlay()
        assertFalse(c.state.value.earpiece)
        assertEquals(listOf(true, false), engine.earpieceCalls)
        c.togglePlay()
        assertFalse(c.state.value.earpiece)
        assertEquals(listOf(true, false), engine.earpieceCalls)
    }

    @Test fun host_stopped_while_not_near_pauses() {
        val c = playing()
        c.onHostStopped()
        assertEquals(PlayerStatus.Paused, c.state.value.status)
        assertEquals(1, prox.stops)
    }

    @Test fun host_stopped_while_near_keeps_playing() {
        val c = playing()
        prox.near(true)
        c.onHostStopped()
        assertEquals(PlayerStatus.Playing, c.state.value.status)
        assertEquals(0, prox.stops)
    }

    @Test fun host_stopped_while_near_keeps_playing_even_with_headphones_connected() {
        out.externalConnected = true
        val c = playing()
        prox.near(true)
        c.onHostStopped()
        assertEquals(PlayerStatus.Playing, c.state.value.status)
        assertEquals(0, prox.stops)
    }

    @Test fun focus_lost_pauses() {
        val c = playing()
        focus.lost!!.invoke()
        assertEquals(PlayerStatus.Paused, c.state.value.status)
        assertEquals(1, prox.stops)
        assertEquals(1, out.stops)
        assertEquals(1, focus.abandons)
    }

    @Test fun engine_error_gives_Failed_and_releases_everything() {
        val c = playing()
        engine.onError()
        assertEquals(PlayerStatus.Failed, c.state.value.status)
        assertEquals(1, prox.stops)
        assertEquals(1, out.stops)
        assertEquals(1, focus.abandons)
    }

    @Test fun engine_failure_on_play_gives_Failed_and_never_throws() {
        engine.playFails = true
        val c = opened()
        c.togglePlay()
        assertEquals(PlayerStatus.Failed, c.state.value.status)
        assertEquals(1, focus.abandons)
    }

    @Test fun fail_pauses_the_engine_when_the_earpiece_switch_throws() {
        val c = playing()
        engine.earpieceFails = true
        prox.near(true)
        assertEquals(PlayerStatus.Failed, c.state.value.status)
        assertEquals("pause", engine.calls.last())
    }

    @Test fun fail_pauses_the_engine_when_the_speed_setter_throws_during_play() {
        val c = playing()
        engine.speedFails = true
        c.setSpeed(2f)
        assertEquals(PlayerStatus.Failed, c.state.value.status)
        assertEquals("pause", engine.calls.last())
    }

    @Test fun a_refused_speed_falls_back_without_failing_and_is_not_saved() {
        engine.refuseSpeedsAbove = 1.5f
        val c = playing()
        c.setSpeed(2f)
        assertEquals(1f, c.state.value.speed)
        assertEquals(PlayerStatus.Playing, c.state.value.status)
        assertTrue(chosen.isEmpty())
    }

    @Test fun a_stored_speed_refused_at_play_ends_playing_at_1x() {
        val c = opened(initialSpeed = 2f)
        engine.refuseSpeedsAbove = 1.5f
        c.togglePlay()
        assertEquals(PlayerStatus.Playing, c.state.value.status)
        assertEquals(1f, c.state.value.speed)
        assertTrue(chosen.isEmpty())
    }

    @Test fun an_accepted_speed_is_applied_and_saved() {
        val c = playing()
        c.setSpeed(1.5f)
        assertEquals(1.5f, c.state.value.speed)
        assertEquals(listOf(1.5f), chosen)
    }

    @Test fun non_positive_duration_gives_Failed() {
        listOf(0L, -1L).forEach { d ->
            engine.duration = d
            val c = controller()
            c.open(File("a.m4a"))
            assertEquals("duration $d", PlayerStatus.Failed, c.state.value.status)
        }
    }

    @Test fun release_is_idempotent_and_stops_sensor_output_focus_and_engine() {
        val c = playing()
        c.release()
        c.release()
        assertEquals(1, prox.stops)
        assertEquals(1, out.stops)
        assertEquals(1, focus.abandons)
        assertEquals(1, engine.released)
    }

    @Test fun refreshPosition_reads_the_engine_position_only_while_playing() {
        val c = opened()
        engine.currentPos = 7_000
        c.refreshPosition()
        assertEquals(0L, c.state.value.positionMs)
        c.togglePlay()
        engine.currentPos = 8_000
        c.refreshPosition()
        assertEquals(8_000L, c.state.value.positionMs)
    }

    @Test fun `skipBy forward moves position`() {
        val c = opened()
        c.seekTo(20_000)
        c.skipBy(10_000)
        assertEquals(30_000L, c.state.value.positionMs)
        assertTrue(engine.calls.contains("seek:30000"))
    }

    @Test fun `skipBy backward clamps at zero`() {
        val c = opened()
        c.seekTo(4_000)
        c.skipBy(-10_000)
        assertEquals(0L, c.state.value.positionMs)
        assertTrue(engine.calls.contains("seek:0"))
    }

    @Test fun `skipBy forward clamps at duration`() {
        val c = opened()
        c.seekTo(55_000)
        c.skipBy(10_000)
        assertEquals(60_000L, c.state.value.positionMs)
        assertTrue(engine.calls.contains("seek:60000"))
    }

    @Test fun `skipBy while playing uses engine position`() {
        val c = playing()
        engine.currentPos = 30_000
        c.skipBy(10_000)
        assertTrue(engine.calls.contains("seek:40000"))
        assertEquals(40_000L, c.state.value.positionMs)
    }

    @Test fun `skipBy does nothing when failed`() {
        engine.openFails = true
        val c = controller()
        c.open(File("a.m4a"))
        c.skipBy(10_000)
        assertEquals(PlayerStatus.Failed, c.state.value.status)
        assertEquals(0L, c.state.value.positionMs)
        assertTrue(engine.calls.none { it.startsWith("seek:") })
    }
}
