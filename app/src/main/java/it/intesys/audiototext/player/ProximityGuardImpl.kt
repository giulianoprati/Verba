package it.intesys.audiototext.player

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager

class ProximityGuardImpl(context: Context) : ProximityGuard {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager

    private var listener: SensorEventListener? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun start(onNear: (Boolean) -> Unit) {
        stop()
        try {
            val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY) ?: return
            val threshold = minOf(sensor.maximumRange, 5f)
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.values.isNotEmpty()) onNear(event.values[0] < threshold)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (sensorManager.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)) {
                listener = l
            }
            if (powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                val wl = powerManager.newWakeLock(
                    PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                    "AudioToText:proximity",
                )
                wl.setReferenceCounted(false)
                wl.acquire(FOUR_HOURS_MS)
                wakeLock = wl
            }
        } catch (_: Throwable) {
            stop()
        }
    }

    override fun stop() {
        listener?.let { runCatching { sensorManager.unregisterListener(it) } }
        listener = null
        wakeLock?.let { runCatching { if (it.isHeld) it.release() } }
        wakeLock = null
    }

    private companion object {
        const val FOUR_HOURS_MS = 4L * 60 * 60 * 1000
    }
}
