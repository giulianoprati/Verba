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
        get() = try {
            player?.currentPosition?.toLong() ?: 0L
        } catch (_: Throwable) {
            0L
        }

    override fun open(file: File): Long {
        check(!released) { "released" }
        this.file = file
        discardPlayer()
        playing = false
        val mp = build(earpiece)
        player = mp
        return mp.duration.toLong()
    }

    override fun play() {
        val mp = player ?: return
        guard {
            mp.start()
            playing = true
            applySpeed()
        }
    }

    override fun pause() {
        val mp = player ?: return
        guard {
            if (mp.isPlaying) mp.pause()
            playing = false
        }
    }

    override fun seekTo(ms: Long) {
        val mp = player ?: return
        guard { mp.seekTo(ms.toInt()) }
    }

    override fun setEarpiece(on: Boolean) {
        if (released || on == earpiece) return
        if (on && findEarpiece() == null) return // no earpiece on this phone
        val src = file ?: return
        val old = player ?: run { earpiece = on; return }
        guard {
            val pos = old.currentPosition
            val wasPlaying = playing
            val fresh = build(on, src)
            fresh.seekTo(pos)
            discardPlayer()
            player = fresh
            earpiece = on
            if (wasPlaying) {
                fresh.start()
                applySpeed()
            }
        }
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
            mp.setOnCompletionListener { guard { playing = false; onCompleted() } }
            mp.setOnErrorListener { _, _, _ -> playing = false; onError(); true }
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

    /** Only called right after start() / while playing. */
    private fun applySpeed() {
        val mp = player ?: return
        guard { mp.playbackParams = PlaybackParams().setSpeed(storedSpeed) }
    }

    private fun discardPlayer() {
        val mp = player ?: return
        player = null
        runCatching { mp.setOnCompletionListener(null) }
        runCatching { mp.setOnErrorListener(null) }
        runCatching { mp.release() }
    }

    private inline fun guard(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            playing = false
            onError()
        }
    }
}
