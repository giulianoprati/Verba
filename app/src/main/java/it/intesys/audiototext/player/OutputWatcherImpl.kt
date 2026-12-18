package it.intesys.audiototext.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

object ExternalOutputs {
    private val EXTERNAL = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_HEARING_AID,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_DOCK,
        AudioDeviceInfo.TYPE_HDMI,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
    )

    fun isExternal(audioDeviceType: Int): Boolean = audioDeviceType in EXTERNAL
}

class OutputWatcherImpl(context: Context) : OutputWatcher {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var callback: AudioDeviceCallback? = null

    override val externalConnected: Boolean
        get() = try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { ExternalOutputs.isExternal(it.type) }
        } catch (_: Throwable) {
            false
        }

    override fun start(onChange: () -> Unit) {
        stop()
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = onChange()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = onChange()
        }
        try {
            audioManager.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
            callback = cb
        } catch (_: Throwable) {
            callback = null
        }
    }

    override fun stop() {
        val cb = callback ?: return
        callback = null
        try {
            audioManager.unregisterAudioDeviceCallback(cb)
        } catch (_: Throwable) {
        }
    }
}
