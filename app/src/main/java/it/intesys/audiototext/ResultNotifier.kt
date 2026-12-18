package it.intesys.audiototext

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import it.intesys.audiototext.history.HistoryEntry
import it.intesys.audiototext.ui.Formatters

/**
 * True while any of the app's Activities is started (main screen or share sheet). Counted, so that
 * the hand-over between two Activities (sheet onPause, main onStart, sheet onStop) never reads as
 * "app not visible".
 */
object AppVisibility {
    private var started = 0
    private var pendingRecreations = 0

    val visible: Boolean @Synchronized get() = started > 0

    /** Call from onStart. */
    @Synchronized
    fun started() {
        // The new instance after a configuration change takes over the count its predecessor kept.
        if (pendingRecreations > 0) pendingRecreations-- else started++
    }

    /** Call from onStop; a configuration change is not the user leaving, so the count is kept. */
    @Synchronized
    fun stopped(changingConfigurations: Boolean) {
        if (changingConfigurations) pendingRecreations++ else if (started > 0) started--
    }

    @Synchronized
    internal fun reset() { started = 0; pendingRecreations = 0 }
}

/** "Transcription ready" notification, shown only when the user is not looking at the app. */
class ResultNotifier(private val context: Context) {

    fun notifyIfInBackground(entry: HistoryEntry) {
        if (AppVisibility.visible) return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return

        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.notif_channel_results), NotificationManager.IMPORTANCE_DEFAULT))

        val open = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_ENTRY)
            .putExtra(EXTRA_ENTRY_ID, entry.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context, entry.id.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Only the file name and length, never the text: notifications can show on the lock screen.
        val detail = entry.audioDurationMs?.let { "${entry.fileName} · ${Formatters.duration(it)}" } ?: entry.fileName
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle(context.getString(R.string.notif_result_title))
            .setContentText(detail)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            // What the lock screen shows instead: no file name, which can reveal who wrote to the user.
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
                    .setContentTitle(context.getString(R.string.notif_result_title))
                    .build(),
            )
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        nm.notify(entry.id.hashCode(), notification)
    }

    companion object {
        /** Removes any "Transcription ready" notification still showing (never the foreground-service one). */
        fun cancelShown(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.activeNotifications
                .filter { it.notification.channelId == CHANNEL }
                .forEach { nm.cancel(it.id) }
        }

        const val CHANNEL = "results"
        const val ACTION_OPEN_ENTRY = "it.intesys.audiototext.OPEN_ENTRY"
        const val ACTION_SHOW_MAIN = "it.intesys.audiototext.SHOW_MAIN"
        const val EXTRA_ENTRY_ID = "entry_id"
    }
}
