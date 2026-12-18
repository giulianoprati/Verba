@file:OptIn(ExperimentalMaterial3Api::class)

package it.intesys.audiototext.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import it.intesys.audiototext.model.ModelSpec
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.R

/**
 * The app's two switches (haptics while transcribing, audio expiry) as rows in a card. Turning
 * expiry on asks for confirmation first, because it deletes old audio straight away.
 */
@Composable
internal fun SettingsSection(
    hapticsEnabled: Boolean,
    onHapticsChanged: (Boolean) -> Unit,
    expireAudioEnabled: Boolean,
    onExpireAudioChange: (Boolean) -> Unit,
) {
    var confirmExpire by remember { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column {
            SwitchRow(
                label = stringResource(R.string.haptics_label),
                checked = hapticsEnabled,
                onCheckedChange = onHapticsChanged,
            )
            HorizontalDivider(
                Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            SwitchRow(
                label = stringResource(R.string.expire_audio_label),
                checked = expireAudioEnabled,
                onCheckedChange = { on -> if (on) confirmExpire = true else onExpireAudioChange(false) },
            )
        }
    }
    if (confirmExpire) {
        AlertDialog(
            onDismissRequest = { confirmExpire = false },
            text = { Text(stringResource(R.string.expire_audio_message)) },
            confirmButton = {
                TextButton(onClick = { confirmExpire = false; onExpireAudioChange(true) }) {
                    Text(stringResource(R.string.expire_audio_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmExpire = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** The whole row toggles (one large target, read as a single switch by TalkBack). */
@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 16.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = if (checked) {
                { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(SwitchDefaults.IconSize)) }
            } else {
                null
            },
        )
    }
}

/**
 * The Settings bottom sheet shared by the work screen and the home screen: the two switches, the
 * model picker when there is more than one model, and the app version at the bottom.
 */
@Composable
internal fun SettingsSheet(
    onDismiss: () -> Unit,
    hapticsEnabled: Boolean,
    onHapticsChanged: (Boolean) -> Unit,
    expireAudioEnabled: Boolean,
    onExpireAudioChange: (Boolean) -> Unit,
    models: List<ModelSpec>,
    selectedModel: ModelSpec,
    modelPickerEnabled: Boolean,
    onSelectModel: (ModelSpec) -> Unit,
    versionLabel: String,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.settings),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() },
            )
            SettingsSection(
                hapticsEnabled = hapticsEnabled,
                onHapticsChanged = onHapticsChanged,
                expireAudioEnabled = expireAudioEnabled,
                onExpireAudioChange = onExpireAudioChange,
            )
            if (models.size > 1) {
                ModelPicker(models, selectedModel, modelPickerEnabled, onSelectModel)
            }
            Text(
                versionLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
