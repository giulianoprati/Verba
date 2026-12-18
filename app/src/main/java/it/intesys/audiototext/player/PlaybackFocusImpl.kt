package it.intesys.audiototext.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

class PlaybackFocusImpl(context: Context) : PlaybackFocus {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var request: AudioFocusRequest? = null

    override fun request(onLost: () -> Unit): Boolean {
        abandon()
        return try {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                // Any loss, also transient or duck, is reported: the controller pauses.
                .setOnAudioFocusChangeListener(
                    { change ->
                        if (change == AudioManager.AUDIOFOCUS_LOSS ||
                            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
                            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
                        ) {
                            onLost()
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )
                .build()
            val granted = audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (granted) request = req
            granted
        } catch (_: Throwable) {
            false
        }
    }

    override fun abandon() {
        val req = request ?: return
        request = null
        try {
            audioManager.abandonAudioFocusRequest(req)
        } catch (_: Throwable) {
        }
    }
}
