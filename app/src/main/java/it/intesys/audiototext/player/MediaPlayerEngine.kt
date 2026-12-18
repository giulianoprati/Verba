package it.intesys.audiototext.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import java.io.File

/**
 * One MediaPlayer at a time, synchronous prepare (files are small). Main thread only.
 * Synchronous methods let MediaPlayer exceptions propagate to the caller (PlayerController
 * catches them and fails); onError is only for asynchronous MediaPlayer error callbacks.
 * Earpiece routing uses setPreferredDevice. If it does not really route to the earpiece on
 * the phone, the plan documents a fallback (MODE_IN_COMMUNICATION + setCommunicationDevice on
 * API 31+, isSpeakerphoneOn=false on 29-30), which also needs MODIFY_AUDIO_SETTINGS: not done now.
 */
class MediaPlayerEngine(context: Context) : PlaybackEngine {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var player: MediaPlayer? = null
    private var file: File? = null
    private var earpiece = false
    private var playing = false
    private var released = false
    private var storedSpeed = 1f
    private var lastPositionMs = 0L

    override var onCompleted: () -> Unit = {}
    override var onError: () -> Unit = {}

    override var speed: Float
        get() = storedSpeed
        set(value) {
            storedSpeed = value
            // Never touch PlaybackParams while paused: on some versions it starts playback.
            if (playing) applySpeed()
        }

    override val positionMs: Long
        get() {
            val mp = player ?: return lastPositionMs
            return try {
                mp.currentPosition.toLong().also { lastPositionMs = it }
            } catch (_: Throwable) {
                lastPositionMs
            }
        }

    override fun open(file: File): Long {
        check(!released) { "released" }
        this.file = file
        discardPlayer()
        playing = false
        lastPositionMs = 0L
        val mp = build(earpiece)
        player = mp
        return mp.duration.toLong()
    }

    override fun play() {
        val mp = player ?: return
        mp.start()
        playing = true
        applySpeed()
    }

    override fun pause() {
        val mp = player ?: return
        playing = false
        if (mp.isPlaying) mp.pause()
    }

    override fun seekTo(ms: Long) {
        val mp = player ?: return
        mp.seekTo(ms.toInt())
        lastPositionMs = ms
    }

    override fun setEarpiece(on: Boolean) {
        if (released || on == earpiece) return
        if (on && findEarpiece() == null) return // no earpiece on this phone
        val src = file ?: return
        val old = player ?: run { earpiece = on; return }
        val pos = old.currentPosition
        val wasPlaying = playing
        val fresh = build(on, src)
        try {
            fresh.seekTo(pos)
            if (wasPlaying) {
                fresh.start()
                // keep the stored speed on the new player (falls back to 1x if refused)
                applySpeedTo(fresh)
            }
        } catch (t: Throwable) {
            runCatching { fresh.release() }
            throw t
        }
        discardPlayer()
        player = fresh
        earpiece = on
    }

    override fun release() {
        released = true
        playing = false
        discardPlayer()
    }

    private fun build(earpiece: Boolean, src: File? = file): MediaPlayer {
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(if (earpiece) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(requireNotNull(src).path)
            if (earpiece) mp.setPreferredDevice(findEarpiece())
            mp.setOnCompletionListener {
                playing = false
                onCompleted()
            }
            mp.setOnErrorListener { _, _, _ ->
                playing = false
                onError()
                true
            }
            mp.prepare()
        } catch (t: Throwable) {
            runCatching { mp.release() }
            throw t
        }
        return mp
    }

    private fun findEarpiece(): AudioDeviceInfo? = try {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
    } catch (_: Throwable) {
        null
    }

    /** Only called right after start() / while playing. Never throws. */
    private fun applySpeed() {
        applySpeedTo(player ?: return)
    }

    /**
     * The platform can refuse a speed for some files (e.g. low sample rates: AudioTrack
     * "setPlaybackRate failed (buffer size)"). Then fall back to 1x, so storedSpeed is always
     * the speed really in effect. Never throws.
     */
    private fun applySpeedTo(mp: MediaPlayer) {
        try {
            mp.playbackParams = PlaybackParams().setSpeed(storedSpeed)
        } catch (_: Throwable) {
            storedSpeed = 1f
            runCatching { mp.playbackParams = PlaybackParams().setSpeed(1f) }
        }
    }

    private fun discardPlayer() {
        val mp = player ?: return
        player = null
        runCatching { mp.setOnCompletionListener(null) }
        runCatching { mp.setOnErrorListener(null) }
        runCatching { mp.release() }
    }
}
