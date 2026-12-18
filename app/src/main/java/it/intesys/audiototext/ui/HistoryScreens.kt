@file:OptIn(ExperimentalMaterial3Api::class)

package it.intesys.audiototext.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import it.intesys.audiototext.R
import it.intesys.audiototext.history.HistoryEntry
import it.intesys.audiototext.history.HistoryFilter
import java.time.LocalDate
import java.time.ZoneId

/** The actions the history list offers when it is the app's home screen (statistics, settings). */
class HomeActions(val onOpenStats: () -> Unit, val onOpenSettings: () -> Unit)

/**
 * The history list. With [home] it is the home screen at rest: "Sbobina" title, no back arrow,
 * statistics and a menu with Settings; otherwise it is the history reached from the work screens.
 */
@Composable
fun HistoryListScreen(
    entries: List<HistoryEntry>,
    onOpen: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: (() -> Unit)? = null,
    home: HomeActions? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val filtered = remember(entries, query) { HistoryFilter.filter(entries, query) }
    // Zone and "today" are refreshed on resume so Oggi/Ieri stay right after midnight or a timezone change.
    var zone by remember { mutableStateOf(ZoneId.systemDefault()) }
    var today by remember { mutableStateOf(LocalDate.now(zone)) }
    LifecycleResumeEffect(Unit) {
        zone = ZoneId.systemDefault()
        today = LocalDate.now(zone)
        onPauseOrDispose { }
    }
    val groups = remember(filtered, zone) { HistoryGrouping.group(filtered, zone) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    if (home != null) {
                        Column {
                            Text(stringResource(R.string.app_name))
                            Text(
                                stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(stringResource(R.string.history))
                    }
                },
                navigationIcon = { if (onBack != null) BackButton(onBack) },
                actions = {
                    if (home != null) {
                        IconButton(onClick = home.onOpenStats) {
                            Icon(painterResource(R.drawable.ic_stats), contentDescription = stringResource(R.string.statistics))
                        }
                    }
                    if (home != null || entries.isNotEmpty()) {
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                if (home != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.settings)) },
                                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                        onClick = { menuOpen = false; home.onOpenSettings() },
                                    )
                                }
                                if (entries.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.history_clear_all), color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = { menuOpen = false; confirmClear = true },
                                    )
                                }
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (entries.isNotEmpty()) {
                item(key = "search") {
                    SearchBar(
                        inputField = {
                            SearchBarDefaults.InputField(
                                query = query,
                                onQueryChange = { query = it },
                                onSearch = {},
                                expanded = false,
                                onExpandedChange = {},
                                placeholder = { Text(stringResource(R.string.history_search)) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            )
                        },
                        expanded = false,
                        onExpandedChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        content = {},
                    )
                }
            }
            when {
                entries.isEmpty() -> item(key = "empty") {
                    if (home != null) EmptyState() else CenteredMessage(stringResource(R.string.history_empty))
                }
                filtered.isEmpty() -> item(key = "noresults") {
                    CenteredMessage(stringResource(R.string.history_no_results, query.trim()))
                }
                else -> groups.forEach { g ->
                    item(key = "day-${g.day}") { DayHeader(g.day, today) }
                    items(g.entries, key = { it.id }) { e -> HistoryCard(e) { onOpen(e.id) } }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = {
                val n = entries.size
                Text(pluralStringResource(R.plurals.history_clear_message, n, n))
            },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onClearAll() }) {
                    Text(stringResource(R.string.history_clear_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_description))
    }
}

/** "Today", "Yesterday" or the date, above that day's cards; a heading for TalkBack navigation. */
@Composable
private fun DayHeader(day: LocalDate, today: LocalDate) {
    val label = when (day) {
        today -> stringResource(R.string.history_today)
        today.minusDays(1) -> stringResource(R.string.history_yesterday)
        else -> Formatters.day(day)
    }
    Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp).semantics { heading() },
    )
}

@Composable
private fun CenteredMessage(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun HistoryCard(e: HistoryEntry, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Formatters.dateTime(e.sharedAtMs),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                e.audioDurationMs?.let { ms ->
                    val spoken = stringResource(R.string.entry_duration, Formatters.duration(ms))
                    Text(
                        Formatters.duration(ms),
                        Modifier.clearAndSetSemantics { contentDescription = spoken },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(e.text.trim(), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun HistoryDetailScreen(
    entry: HistoryEntry?,
    onBack: () -> Unit,
    onDelete: (String) -> Unit,
    audioFile: java.io.File? = null,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    // Keep the last non-null entry: after a delete the screen is still visible during the exit
    // animation and must not flash "entry missing". A never-existing entry still shows the message.
    var lastEntry by remember { mutableStateOf(entry) }
    if (entry != null) lastEntry = entry
    val shown = entry ?: lastEntry

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(shown?.fileName ?: stringResource(R.string.history), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (shown != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (shown != null) {
                ResultActions(
                    shown.text.trim(),
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    iconOnly = true,
                )
            }
        },
    ) { inner ->
        if (shown == null) {
            Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                CenteredMessage(stringResource(R.string.entry_missing))
            }
            return@Scaffold
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner)) {
            val metadataMax = maxHeight * 0.3f
            Column(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Only the metadata is capped and scrolls; the player is always fully visible.
                Column(Modifier.fillMaxWidth().heightIn(max = metadataMax).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                    MetadataCard(shown)
                }
                if (audioFile != null && audioFile.exists()) PlayerCard(audioFile)
                // The Box owns the weight so a very long text can never push Copy/Share off screen.
                Card(
                    Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        SelectionContainer(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                            Text(shown.text.trim(), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && shown != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_entry_title)) },
            text = { Text(stringResource(R.string.cannot_undo)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(shown.id) }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun MetadataCard(entry: HistoryEntry) {
    val statsLine = entry.elapsedMs?.let { Formatters.stats(it, entry.audioDurationMs ?: 0L).asString() }
        ?: entry.stats.takeIf { it.isNotBlank() }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.entry_transcribed, Formatters.dateTime(entry.transcribedAtMs)), style = MaterialTheme.typography.bodyMedium)
            entry.audioDurationMs?.let {
                Text(stringResource(R.string.entry_duration, Formatters.duration(it)), style = MaterialTheme.typography.bodyMedium)
            }
            statsLine?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
