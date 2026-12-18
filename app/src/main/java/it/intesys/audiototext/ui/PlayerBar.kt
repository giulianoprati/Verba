package it.intesys.audiototext.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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

@Composable
fun PlayerBar(file: File, modifier: Modifier = Modifier) {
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

    if (state.status == PlayerStatus.Failed) {
        Text(
            stringResource(R.string.player_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = modifier,
        )
        return
    }

    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val duration = state.durationMs.coerceAtLeast(0L)
    val shownMs = if (dragging) dragValue.toLong() else state.positionMs
    val ready = state.status != PlayerStatus.Loading && duration > 0

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { controller.togglePlay() }, enabled = ready) {
                Text(stringResource(if (playing) R.string.player_pause else R.string.player_play))
            }
            Slider(
                value = shownMs.coerceIn(0L, duration).toFloat(),
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = {
                    controller.seekTo(dragValue.toLong())
                    dragging = false
                },
                valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                enabled = ready,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Formatters.duration(shownMs), style = MaterialTheme.typography.bodySmall)
            Text(Formatters.duration(duration), style = MaterialTheme.typography.bodySmall)
        }
        Text(
            stringResource(R.string.player_speed),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerSpeeds.ALL.forEach { v ->
                FilterChip(
                    selected = state.speed == v,
                    onClick = { controller.setSpeed(v) },
                    label = { Text(PlayerSpeeds.label(v, Locale.getDefault())) },
                )
            }
        }
    }
}
