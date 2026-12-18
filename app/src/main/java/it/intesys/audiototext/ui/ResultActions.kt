package it.intesys.audiototext.ui

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.R
import kotlinx.coroutines.launch

/** Copy and share buttons for a finished transcription (used by the result and the history detail). */
@Composable
fun ResultActions(text: String, modifier: Modifier = Modifier, iconOnly: Boolean = false) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var copied by remember(text) { mutableStateOf(false) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text)))
                    copied = true
                }
            },
            modifier = Modifier.weight(1f),
        ) {
            val copyLabel = stringResource(if (copied) R.string.copied else R.string.copy)
            if (iconOnly) {
                if (copied) {
                    Icon(Icons.Filled.Check, contentDescription = copyLabel, modifier = Modifier.size(ButtonDefaults.IconSize))
                } else {
                    Icon(painterResource(R.drawable.ic_copy), contentDescription = copyLabel, modifier = Modifier.size(ButtonDefaults.IconSize))
                }
            } else {
                Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Text(copyLabel, Modifier.padding(start = ButtonDefaults.IconSpacing))
            }
        }
        FilledTonalButton(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(send, null))
            },
            modifier = Modifier.weight(1f),
        ) {
            val shareLabel = stringResource(R.string.share)
            if (iconOnly) {
                Icon(Icons.Filled.Share, contentDescription = shareLabel, modifier = Modifier.size(ButtonDefaults.IconSize))
            } else {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Text(shareLabel, Modifier.padding(start = ButtonDefaults.IconSpacing))
            }
        }
    }
}
