@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package it.intesys.audiototext.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import it.intesys.audiototext.R
import it.intesys.audiototext.player.MediaPlayerEngine
import it.intesys.audiototext.player.OutputWatcherImpl
import it.intesys.audiototext.player.PlaybackFocusImpl
import it.intesys.audiototext.player.PlayerController
import it.intesys.audiototext.player.PlayerStatus
import it.intesys.audiototext.player.ProximityGuardImpl
import java.io.File
import java.util.Locale
import kotlinx.coroutines.delay

private const val SKIP_MS = 10_000L

/**
 * Audio player in a tonal card: wavy seek bar (the wave flattens when paused), elapsed/total time,
 * ±10 s, a large play/pause button whose shape morphs between round and square, and a speed menu.
 */
@Composable
fun PlayerCard(file: File, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val controller = remember(file) {
        val prefs = AudioPrefs(context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE))
        PlayerController(
            engine = MediaPlayerEngine(context),
            proximity = ProximityGuardImpl(context),
            focus = PlaybackFocusImpl(context),
            output = OutputWatcherImpl(context),
            initialSpeed = prefs.speed,
            onSpeedChosen = { prefs.speed = it },
        ).also { it.open(file) }
    }
    DisposableEffect(controller) { onDispose { controller.release() } }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(controller, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.onHostStopped()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val state by controller.state.collectAsState()
    val playing = state.status == PlayerStatus.Playing
    LaunchedEffect(controller, playing) {
        while (playing) {
            controller.refreshPosition()
            delay(250)
        }
    }

    val cardShape = MaterialTheme.shapes.extraLarge
    val cardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

    if (state.status == PlayerStatus.Failed) {
        Card(modifier.fillMaxWidth(), shape = cardShape, colors = cardColors) {
            Text(
                stringResource(R.string.player_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
        return
    }

    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val duration = state.durationMs.coerceAtLeast(0L)
    val shownMs = if (dragging) dragValue.toLong() else state.positionMs
    val loading = state.status == PlayerStatus.Loading
    val ready = !loading && duration > 0

    Card(modifier.fillMaxWidth(), shape = cardShape, colors = cardColors) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WavySeekBar(
                positionMs = shownMs.coerceIn(0L, duration),
                durationMs = duration,
                playing = playing && !dragging,
                enabled = ready,
                onSeeking = { dragging = true; dragValue = it },
                onSeekFinished = {
                    controller.seekTo(dragValue.toLong())
                    dragging = false
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val timeStyle = MaterialTheme.typography.labelLarge
                val timeColor = MaterialTheme.colorScheme.onSurfaceVariant
                Text(Formatters.duration(shownMs), style = timeStyle, color = timeColor)
                Text(Formatters.duration(duration), style = timeStyle, color = timeColor)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkipButton(
                    iconRes = R.drawable.ic_replay_10,
                    description = stringResource(R.string.player_skip_back),
                    enabled = ready,
                    onClick = { controller.skipBy(-SKIP_MS) },
                )
                if (loading) {
                    Box(Modifier.size(IconButtonDefaults.largeContainerSize()), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                } else {
                    PlayPauseButton(playing = playing, enabled = ready, onToggle = { controller.togglePlay() })
                }
                SkipButton(
                    iconRes = R.drawable.ic_forward_10,
                    description = stringResource(R.string.player_skip_forward),
                    enabled = ready,
                    onClick = { controller.skipBy(SKIP_MS) },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                SpeedButton(
                    speed = state.speed,
                    enabled = !loading,
                    onSpeedSelected = { controller.setSpeed(it) },
                )
            }
        }
    }
}

/** M3 Slider whose track is a wavy progress indicator; same drag contract as the plain Slider. */
@Composable
private fun WavySeekBar(
    positionMs: Long,
    durationMs: Long,
    playing: Boolean,
    enabled: Boolean,
    onSeeking: (Float) -> Unit,
    onSeekFinished: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val max = durationMs.coerceAtLeast(1L).toFloat()
    val fraction = (positionMs / max).coerceIn(0f, 1f)
    val colors = SliderDefaults.colors()
    val positionLabel = stringResource(R.string.player_position)
    val valueText = "${Formatters.duration(positionMs)} / ${Formatters.duration(durationMs)}"
    val scheme = MaterialTheme.colorScheme
    val activeColor = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.38f)
    val trackColor = if (enabled) scheme.secondaryContainer else scheme.onSurface.copy(alpha = 0.12f)
    Slider(
        value = positionMs.toFloat(),
        onValueChange = onSeeking,
        onValueChangeFinished = onSeekFinished,
        valueRange = 0f..max,
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource,
        thumb = {
            SliderDefaults.Thumb(interactionSource = interactionSource, colors = colors, enabled = enabled)
        },
        track = {
            LinearWavyProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
                color = activeColor,
                trackColor = trackColor,
                gapSize = 6.dp,
                // Flat line when paused, waves while playing (the indicator animates the change).
                amplitude = { p -> if (playing) WavyProgressIndicatorDefaults.indicatorAmplitude(p) else 0f },
            )
        },
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = positionLabel
            stateDescription = valueText
        },
    )
}

@Composable
private fun PlayPauseButton(playing: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val actionLabel = stringResource(if (playing) R.string.player_pause else R.string.player_play)
    // The toggle is used only for its round-to-square shape morph. For accessibility it is a plain
    // button whose label names the action ("Pause, button"), with no checked state.
    FilledIconToggleButton(
        checked = playing,
        onCheckedChange = { onToggle() },
        enabled = enabled,
        shapes = IconButtonDefaults.toggleableShapes(
            shape = IconButtonDefaults.largeRoundShape,
            pressedShape = IconButtonDefaults.largePressedShape,
            checkedShape = IconButtonDefaults.largeSquareShape,
        ),
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = scheme.primary,
            contentColor = scheme.onPrimary,
            checkedContainerColor = scheme.primary,
            checkedContentColor = scheme.onPrimary,
        ),
        modifier = Modifier
            .size(IconButtonDefaults.largeContainerSize())
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = actionLabel
                onClick(label = actionLabel) {
                    onToggle()
                    true
                }
                if (!enabled) disabled()
            },
    ) {
        val iconModifier = Modifier.size(IconButtonDefaults.largeIconSize)
        if (playing) {
            Icon(painterResource(R.drawable.ic_pause), null, iconModifier)
        } else {
            Icon(Icons.Filled.PlayArrow, null, iconModifier)
        }
    }
}

@Composable
private fun SkipButton(iconRes: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        enabled = enabled,
        modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
    ) {
        Icon(painterResource(iconRes), description, Modifier.size(IconButtonDefaults.mediumIconSize))
    }
}

@Composable
private fun SpeedButton(speed: Float, enabled: Boolean, onSpeedSelected: (Float) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val locale = Locale.getDefault()
    val label = PlayerSpeeds.label(speed, locale)
    val menuDescription = stringResource(R.string.player_speed_menu)
    Box {
        FilledTonalButton(
            onClick = { expanded = true },
            enabled = enabled,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.minimumInteractiveComponentSize().semantics {
                contentDescription = menuDescription
                stateDescription = label
            },
        ) {
            Text(label, Modifier.clearAndSetSemantics {})
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PlayerSpeeds.ALL.forEach { v ->
                val selected = v == speed
                DropdownMenuItem(
                    text = { Text(PlayerSpeeds.label(v, locale)) },
                    onClick = {
                        expanded = false
                        onSpeedSelected(v)
                    },
                    leadingIcon = {
                        if (selected) Icon(Icons.Filled.Check, contentDescription = null)
                    },
                    modifier = Modifier.semantics { this.selected = selected },
                )
            }
        }
    }
}
