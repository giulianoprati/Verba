package it.intesys.audiototext.player

import it.intesys.audiototext.ui.PlayerSpeeds
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PlayerStatus { Loading, Paused, Playing, Failed }

data class PlayerState(
    val status: PlayerStatus = PlayerStatus.Loading,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val earpiece: Boolean = false,
)

interface PlaybackEngine {
    /** Returns the duration in ms; throws if the file cannot be played. */
    fun open(file: File): Long
    fun play()
    fun pause()
    fun seekTo(ms: Long)
    var speed: Float
    val positionMs: Long
    /** Keeps position and play state. */
    fun setEarpiece(on: Boolean)
    fun release()
    var onCompleted: () -> Unit
    var onError: () -> Unit
}

interface ProximityGuard {
    fun start(onNear: (Boolean) -> Unit)
    fun stop()
}

interface PlaybackFocus {
    fun request(onLost: () -> Unit): Boolean
    fun abandon()
}

interface OutputWatcher {
    val externalConnected: Boolean
    fun start(onChange: () -> Unit)
    fun stop()
}

class PlayerController(
    private val engine: PlaybackEngine,
    private val proximity: ProximityGuard,
    private val focus: PlaybackFocus,
    private val output: OutputWatcher,
    initialSpeed: Float,
    private val onSpeedChosen: (Float) -> Unit,
) {
    private val _state = MutableStateFlow(PlayerState(speed = PlayerSpeeds.coerce(initialSpeed)))
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var nearNow = false
    private var released = false

    init {
        engine.onCompleted = { onCompleted() }
        engine.onError = { fail() }
    }

    fun open(file: File) {
        if (released) return
        try {
            val duration = engine.open(file)
            if (duration <= 0) error("unplayable: duration $duration")
            engine.speed = _state.value.speed
            _state.value = _state.value.copy(
                status = PlayerStatus.Paused,
                positionMs = 0,
                durationMs = duration,
            )
        } catch (_: Throwable) {
            fail()
        }
    }

    fun togglePlay() {
        when (_state.value.status) {
            PlayerStatus.Playing -> pause()
            PlayerStatus.Paused -> play()
            else -> Unit
        }
    }

    private fun play() {
        if (released) return
        try {
            if (!focus.request { onFocusLost() }) return
            engine.play()
            _state.value = _state.value.copy(status = PlayerStatus.Playing, speed = engine.speed)
            proximity.start { near -> onNear(near) }
            output.start { applyRoute() }
            applyRoute()
        } catch (_: Throwable) {
            fail()
        }
    }

    private fun pause() {
        try {
            engine.pause()
            val pos = engine.positionMs
            _state.value = _state.value.copy(status = PlayerStatus.Paused, positionMs = pos)
        } catch (_: Throwable) {
            fail()
            return
        }
        stopSession()
    }

    fun seekTo(ms: Long) {
        if (released || _state.value.status == PlayerStatus.Failed || _state.value.status == PlayerStatus.Loading) return
        val target = ms.coerceIn(0L, _state.value.durationMs)
        try {
            engine.seekTo(target)
            _state.value = _state.value.copy(positionMs = target)
        } catch (_: Throwable) {
            fail()
        }
    }

    /** Moves the position by [deltaMs] (negative goes back); limits and errors are handled by [seekTo]. */
    fun skipBy(deltaMs: Long) {
        val s = _state.value
        val base = if (s.status == PlayerStatus.Playing) {
            try {
                engine.positionMs
            } catch (_: Throwable) {
                fail()
                return
            }
        } else {
            s.positionMs
        }
        seekTo(base + deltaMs)
    }

    fun setSpeed(speed: Float) {
        if (released || speed !in PlayerSpeeds.ALL) return
        try {
            engine.speed = speed
        } catch (_: Throwable) {
            fail()
            return
        }
        // the engine may have fallen back (platform refused this speed for this file)
        val effective = engine.speed
        _state.value = _state.value.copy(speed = effective)
        if (effective == speed) onSpeedChosen(speed)
    }

    fun refreshPosition() {
        if (released || _state.value.status != PlayerStatus.Playing) return
        try {
            _state.value = _state.value.copy(positionMs = engine.positionMs)
        } catch (_: Throwable) {
            fail()
        }
    }

    /** Screen-off caused by the proximity sensor must not stop playback. */
    fun onHostStopped() {
        if (_state.value.status != PlayerStatus.Playing) return
        if (nearNow) return // screen-off caused by the proximity lock
        pause()
    }

    fun release() {
        if (released) return
        released = true
        stopSession()
        runCatching { engine.release() }
    }

    private fun onNear(near: Boolean) {
        nearNow = near
        applyRoute()
    }

    private fun onFocusLost() {
        if (_state.value.status == PlayerStatus.Playing) pause()
    }

    private fun onCompleted() {
        if (released || _state.value.status != PlayerStatus.Playing) return
        try {
            engine.seekTo(0)
        } catch (_: Throwable) {
            fail()
            return
        }
        _state.value = _state.value.copy(status = PlayerStatus.Paused, positionMs = 0)
        stopSession()
    }

    private fun fail() {
        runCatching { engine.pause() }
        _state.value = _state.value.copy(status = PlayerStatus.Failed, earpiece = false)
        stopSession()
    }

    private fun applyRoute() {
        val playing = _state.value.status == PlayerStatus.Playing
        val want = nearNow && playing && !output.externalConnected
        if (want == _state.value.earpiece) return
        try {
            engine.setEarpiece(want)
            _state.value = _state.value.copy(earpiece = want, speed = engine.speed)
        } catch (_: Throwable) {
            fail()
        }
    }

    /** Releases sensor, output watcher and focus; restores the speaker. Safe to call repeatedly. */
    private fun stopSession() {
        runCatching { proximity.stop() }
        runCatching { output.stop() }
        runCatching { focus.abandon() }
        nearNow = false
        if (_state.value.earpiece) {
            runCatching { engine.setEarpiece(false) }
            _state.value = _state.value.copy(earpiece = false)
        }
    }
}
