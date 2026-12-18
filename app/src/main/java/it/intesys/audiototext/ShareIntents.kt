package it.intesys.audiototext

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import it.intesys.audiototext.ui.SharedAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Confused-deputy guard: a share is a content:// grant from the sender. Never open file:// paths
 * or our own FileProvider (crash logs) with this app's own permissions.
 */
fun isAcceptableShareUri(scheme: String?, authority: String?, packageName: String): Boolean =
    scheme == "content" && authority != "$packageName.logs"

/** The shared audio of an ACTION_SEND intent, or null if there is no URI or the guard rejects it. */
fun readSharedAudio(context: Context, intent: Intent): SharedAudio? {
    val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: return null
    if (!isAcceptableShareUri(uri.scheme, uri.authority, context.packageName)) return null
    return SharedAudio(uri, displayName(context, uri))
}

private fun displayName(context: Context, uri: Uri): String = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
} catch (e: Exception) {
    null
} ?: context.getString(R.string.shared_audio_default)

/** Duration from the file's metadata (no decoding); null if the format does not expose it. Runs off the main thread. */
suspend fun sharedAudioDurationMs(context: Context, uri: Uri): Long? = withContext(Dispatchers.IO) {
    val r = MediaMetadataRetriever()
    try {
        r.setDataSource(context, uri)
        r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
    } catch (e: Exception) {
        null
    } finally {
        r.release()
    }
}
