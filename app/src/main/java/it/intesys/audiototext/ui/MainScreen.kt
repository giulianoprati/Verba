@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package it.intesys.audiototext.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.R
import it.intesys.audiototext.model.ModelSpec
import it.intesys.audiototext.text.UiText
import kotlinx.coroutines.delay

/** The button at the bottom of the screen: what the user can do next in the current state. */
private enum class PrimaryAction { TRANSCRIBE, TRANSCRIBE_AGAIN, DOWNLOAD, RETRY_DOWNLOAD }

private fun primaryActionFor(state: UiState, audio: AudioInfo?): PrimaryAction? = when (state) {
    is UiState.Ready -> if (audio != null) PrimaryAction.TRANSCRIBE else null
    is UiState.Done -> if (audio != null) PrimaryAction.TRANSCRIBE_AGAIN else null
    is UiState.Error -> when (state.retry) {
        Retry.TRANSCRIBE -> if (audio != null) PrimaryAction.TRANSCRIBE_AGAIN else null
        Retry.DOWNLOAD -> PrimaryAction.RETRY_DOWNLOAD
    }
    UiState.NeedsModel -> PrimaryAction.DOWNLOAD
    // Transcribing: Cancel lives in TranscribingBlock; the other states have nothing to start.
    else -> null
}

@Composable
fun MainScreen(
    state: UiState,
    audio: AudioInfo?,
    versionLabel: String,
    historyCount: Int,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onDownload: () -> Unit,
    onTranscribe: () -> Unit,
    onCancel: () -> Unit,
    models: List<ModelSpec>,
    selectedModel: ModelSpec,
    onSelectModel: (ModelSpec) -> Unit,
    memoryWarning: UiText?,
    pickerOpen: Boolean,
    onModelLabelClick: () -> Unit,
    hapticsEnabled: Boolean,
    onHapticsChanged: (Boolean) -> Unit,
    expireAudioEnabled: Boolean = false,
    onExpireAudioChange: (Boolean) -> Unit = {},
) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val pickerEnabled = state is UiState.Idle || state is UiState.Ready || state is UiState.NeedsModel ||
        state is UiState.Done || state is UiState.Error
    val action = primaryActionFor(state, audio)

    Scaffold(
        topBar = {
            MainTopBar(
                historyCount = historyCount,
                onOpenHistory = onOpenHistory,
                onOpenStats = onOpenStats,
                onOpenSettings = { settingsOpen = true },
            )
        },
        bottomBar = {
            BottomActions(
                action = action,
                tonal = state is UiState.Done,
                onTranscribe = onTranscribe,
                onDownload = onDownload,
                versionLabel = versionLabel,
                modelLabel = if (models.size > 1 && pickerEnabled) selectedModel.title.asString() else null,
                onModelLabelClick = onModelLabelClick,
            )
        },
    ) { inner ->
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
            modifier = Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner),
            label = "mainState",
        ) { s ->
            val header: @Composable ColumnScope.() -> Unit = {
                if (audio != null) AudioCard(audio) else EmptyState()
                if (pickerOpen && models.size > 1 && s !is UiState.Transcribing && s !is UiState.Cancelling) {
                    ModelPicker(models, selectedModel, pickerEnabled, onSelectModel)
                }
                if (memoryWarning != null && (s is UiState.Ready || s is UiState.Error)) {
                    WarningCard(memoryWarning.asString())
                }
            }
            if (s is UiState.Transcribing || s is UiState.Done) {
                // The streaming text / result owns the weight, so a very long text can never push
                // Cancel, Copy/Share or Transcribe off screen. The header is capped and scrolls.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val headerMax = maxHeight * 0.4f
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = headerMax).verticalScroll(rememberScrollState())
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            content = header,
                        )
                        if (s is UiState.Transcribing) {
                            TranscribingBlock(s, onCancel, hapticsEnabled, Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp))
                        } else if (s is UiState.Done) {
                            ResultCard(s, Modifier.weight(1f).fillMaxWidth())
                        }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    header()
                    StateCard(s, selectedModel)
                }
            }
        }
    }

    if (settingsOpen) {
        ModalBottomSheet(onDismissRequest = { settingsOpen = false }) {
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
            }
        }
    }
}

@Composable
private fun MainTopBar(
    historyCount: Int,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    TopAppBar(
        title = { Text("Sbobina") },
        actions = {
            IconButton(onClick = onOpenHistory) {
                val description = if (historyCount > 0) {
                    stringResource(R.string.history_count, historyCount)
                } else {
                    stringResource(R.string.history)
                }
                BadgedBox(
                    badge = {
                        if (historyCount > 0) {
                            // Tiny decoration of fixed size: ignore the system font scale so the digits are never
                            // clipped at large text sizes (the count is already in the content description).
                            val density = LocalDensity.current
                            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
                                Badge(Modifier.clearAndSetSemantics {}) {
                                    Text(if (historyCount > 999) "999+" else historyCount.toString())
                                }
                            }
                        }
                    },
                ) {
                    Icon(painterResource(R.drawable.ic_history), contentDescription = description)
                }
            }
            IconButton(onClick = onOpenStats) {
                Icon(painterResource(R.drawable.ic_stats), contentDescription = stringResource(R.string.statistics))
            }
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings)) },
                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        onClick = { menuOpen = false; onOpenSettings() },
                    )
                }
            }
        },
    )
}

/** Primary action (large Expressive button) plus the discreet version / model footer. */
@Composable
private fun BottomActions(
    action: PrimaryAction?,
    tonal: Boolean,
    onTranscribe: () -> Unit,
    onDownload: () -> Unit,
    versionLabel: String,
    modelLabel: String?,
    onModelLabelClick: () -> Unit,
) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 16.dp)
            .animateContentSize(spatial),
    ) {
        if (action != null) {
            val height = ButtonDefaults.MediumContainerHeight
            val onClick = when (action) {
                PrimaryAction.TRANSCRIBE, PrimaryAction.TRANSCRIBE_AGAIN -> onTranscribe
                PrimaryAction.DOWNLOAD, PrimaryAction.RETRY_DOWNLOAD -> onDownload
            }
            val label = stringResource(
                when (action) {
                    PrimaryAction.TRANSCRIBE -> R.string.transcribe
                    PrimaryAction.TRANSCRIBE_AGAIN -> R.string.transcribe_again
                    PrimaryAction.DOWNLOAD -> R.string.download_model
                    PrimaryAction.RETRY_DOWNLOAD -> R.string.retry_download
                },
            )
            val content: @Composable () -> Unit = {
                when (action) {
                    PrimaryAction.TRANSCRIBE -> ButtonIcon(painter = R.drawable.ic_graphic_eq, height = height)
                    PrimaryAction.TRANSCRIBE_AGAIN, PrimaryAction.RETRY_DOWNLOAD ->
                        ButtonIcon(vector = Icons.Filled.Refresh, height = height)
                    PrimaryAction.DOWNLOAD -> {}
                }
                Text(label, style = ButtonDefaults.textStyleFor(height))
            }
            val modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = height)
            if (tonal) {
                FilledTonalButton(
                    onClick = onClick,
                    modifier = modifier,
                    shapes = ButtonDefaults.shapesFor(height),
                    contentPadding = ButtonDefaults.contentPaddingFor(height),
                ) { content() }
            } else {
                Button(
                    onClick = onClick,
                    modifier = modifier,
                    shapes = ButtonDefaults.shapesFor(height),
                    contentPadding = ButtonDefaults.contentPaddingFor(height),
                ) { content() }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                versionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.weight(1f),
            )
            if (modelLabel != null) {
                TextButton(onClick = onModelLabelClick) {
                    Text(stringResource(R.string.model_footer, modelLabel), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ButtonIcon(height: Dp,painter: Int? = null, vector: ImageVector? = null) {
    val size = ButtonDefaults.iconSizeFor(height)
    if (painter != null) Icon(painterResource(painter), contentDescription = null, Modifier.size(size))
    else if (vector != null) Icon(vector, contentDescription = null, Modifier.size(size))
    Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
}

/** "voice.opus · 00:52 · 16 Nov 2026, 11:42" in a tonal card with an audio glyph. */
@Composable
internal fun AudioCard(audio: AudioInfo) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_graphic_eq),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondary,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(audio.name, style = MaterialTheme.typography.titleMedium)
                Text(audioDetails(audio), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** No audio yet: a friendly hint instead of an empty screen. */
@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Box(
            Modifier
                .size(120.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_graphic_eq),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(48.dp),
            )
        }
        Text(
            stringResource(R.string.share_audio_hint),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WarningCard(text: String) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
}

/** Download, verification, cancelling and error, each as a card; Idle/Ready need nothing more. */
@Composable
private fun StateCard(state: UiState, selectedModel: ModelSpec) {
    when (state) {
        UiState.Idle, is UiState.Ready, is UiState.Transcribing, is UiState.Done -> {}
        UiState.NeedsModel -> StatusCard {
            Text(
                stringResource(R.string.model_needs_download, selectedModel.title.asString()),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        is UiState.Downloading -> StatusCard {
            val p = state.progress
            Text(stringResource(R.string.downloading_model, (p * 100).toInt()), style = MaterialTheme.typography.titleMedium)
            LinearWavyProgressIndicator(
                progress = { p },
                modifier = Modifier.fillMaxWidth().semantics { progressBarRangeInfo = ProgressBarRangeInfo(p, 0f..1f) },
            )
            Text(
                stringResource(R.string.keep_app_open),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        UiState.Verifying -> StatusCard {
            Text(stringResource(R.string.verifying_downloaded_model), style = MaterialTheme.typography.titleMedium)
            IndeterminateWavy()
        }
        UiState.Cancelling -> StatusCard {
            Text(stringResource(R.string.cancelling), style = MaterialTheme.typography.titleMedium)
            IndeterminateWavy()
        }
        is UiState.Error -> Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        ) {
            // The retry (transcribe again / download again) is the primary button at the bottom.
            Row(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null)
                Text(state.message.asString(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatusCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun IndeterminateWavy() {
    LinearWavyProgressIndicator(
        Modifier.fillMaxWidth().semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    )
}

@Composable
private fun ResultCard(state: UiState.Done, modifier: Modifier) {
    Card(
        modifier.padding(bottom = 8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The Box owns the weight so a very long text can never push Copy/Share off screen.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SelectionContainer(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Text(state.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                Formatters.stats(state.elapsedMs, state.audioMs).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ResultActions(state.text, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ModelPicker(
    models: List<ModelSpec>,
    selected: ModelSpec,
    enabled: Boolean,
    onSelect: (ModelSpec) -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).selectableGroup()) {
            Text(
                stringResource(R.string.model_picker_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).semantics { heading() },
            )
            models.forEach { m ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(
                            selected = m == selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(m) },
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = m == selected, onClick = null, enabled = enabled)
                    Column(Modifier.padding(start = 16.dp).weight(1f)) {
                        Text(m.title.asString(), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            m.summary.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** "00:52 · 16 Nov 2026, 11:42": length and the moment the file was shared with Sbobina. */
@Composable
private fun audioDetails(audio: AudioInfo): String = listOfNotNull(
    audio.durationMs?.let { Formatters.duration(it) },
    Formatters.dateTime(audio.sharedAtMs),
).joinToString(" · ")

@Composable
internal fun TranscribingBlock(state: UiState.Transcribing, onCancel: () -> Unit, hapticsEnabled: Boolean, modifier: Modifier, compact: Boolean = false) {
    HapticPulse(hapticsEnabled)
    val elapsed by produceState(0L, state.startedAtMs) {
        while (true) {
            value = System.currentTimeMillis() - state.startedAtMs
            delay(500)
        }
    }
    val label = when (state.phase) {
        Phase.PREPARING -> stringResource(R.string.phase_preparing)
        Phase.VERIFYING_MODEL -> stringResource(R.string.phase_verifying_model)
        Phase.LOADING_MODEL -> stringResource(R.string.phase_loading_model)
        Phase.TRANSCRIBING -> state.progress
            ?.let { stringResource(R.string.phase_transcribing_percent, (it * 100).toInt()) }
            ?: stringResource(R.string.phase_transcribing)
    }
    val waiting = stringArrayResource(R.array.waiting_messages).toList()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                Formatters.duration(elapsed),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val p = state.progress
        if (p == null) {
            IndeterminateWavy()
        } else {
            LinearWavyProgressIndicator(
                progress = { p },
                modifier = Modifier.fillMaxWidth().semantics { progressBarRangeInfo = ProgressBarRangeInfo(p, 0f..1f) },
            )
        }
        if (state.phase == Phase.TRANSCRIBING) {
            Text(
                WaitingMessages.at(waiting, state.startedAtMs, elapsed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val scroll = rememberScrollState()
        // keep the newest text in view while it streams in
        LaunchedEffect(state.partialText) { scroll.animateScrollTo(scroll.maxValue) }
        val text = state.partialText.trim()
        Card(
            (if (compact) Modifier.heightIn(max = 200.dp) else Modifier.weight(1f)).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            if (text.isEmpty()) {
                // Nothing transcribed yet: a calm loading shape instead of an empty box.
                Box(
                    (if (compact) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) { LoadingIndicator() }
            } else {
                SelectionContainer(Modifier.fillMaxWidth().verticalScroll(scroll).padding(16.dp)) {
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        val height = ButtonDefaults.MediumContainerHeight
        FilledTonalButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().heightIn(min = height),
            shapes = ButtonDefaults.shapesFor(height),
            contentPadding = ButtonDefaults.contentPaddingFor(height),
        ) {
            ButtonIcon(vector = Icons.Filled.Close, height = height)
            Text(stringResource(R.string.cancel), style = ButtonDefaults.textStyleFor(height))
        }
    }
}
