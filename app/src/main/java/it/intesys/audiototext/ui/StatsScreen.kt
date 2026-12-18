@file:OptIn(ExperimentalMaterial3Api::class)

package it.intesys.audiototext.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.intesys.audiototext.R
import it.intesys.audiototext.history.HistoryEntry

@Composable
fun StatsScreen(entries: List<HistoryEntry>, onBack: () -> Unit) {
    val stats = remember(entries) { HistoryStats.from(entries) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.statistics)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_description))
                    }
                },
            )
        },
    ) { inner ->
        if (stats.transcriptions == 0) {
            Box(Modifier.fillMaxSize().padding(inner).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.stats_empty),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        val scheme = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatCard(stringResource(R.string.stats_transcriptions), Formatters.count(stats.transcriptions), scheme.primaryContainer, scheme.onPrimaryContainer)
            StatCard(stringResource(R.string.stats_audio), Formatters.approx(stats.audioMs).asString(), scheme.secondaryContainer, scheme.onSecondaryContainer)
            StatCard(stringResource(R.string.stats_words), Formatters.count(stats.words), scheme.tertiaryContainer, scheme.onTertiaryContainer)
            StatCard(
                stringResource(R.string.stats_typing_saved),
                stringResource(R.string.stats_about, Formatters.approx(stats.typingSavedMs).asString()),
                scheme.surfaceContainerHigh,
                scheme.onSurface,
            )
            Text(
                stringResource(R.string.stats_footnote, HistoryStats.TYPING_WORDS_PER_MIN),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, container: Color, content: Color) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(value, style = MaterialTheme.typography.displaySmall)
        }
    }
}
