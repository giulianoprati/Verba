package it.intesys.audiototext

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import it.intesys.audiototext.ui.theme.SbobinaTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import it.intesys.audiototext.audio.AudioMaintenance
import it.intesys.audiototext.audio.AudioVault
import it.intesys.audiototext.ui.AudioPrefs
import it.intesys.audiototext.ui.Formatters
import kotlinx.coroutines.Dispatchers
import it.intesys.audiototext.ui.HapticPrefs
import it.intesys.audiototext.ui.HistoryDetailScreen
import it.intesys.audiototext.ui.HistoryListScreen
import it.intesys.audiototext.ui.HistoryViewModel
import it.intesys.audiototext.ui.HomeActions
import it.intesys.audiototext.ui.SettingsSheet
import it.intesys.audiototext.ui.MainScreen
import it.intesys.audiototext.ui.MainViewModel
import it.intesys.audiototext.ui.Screen
import it.intesys.audiototext.ui.StatsScreen
import it.intesys.audiototext.ui.UiState
import it.intesys.audiototext.update.UpdateDialog
import it.intesys.audiototext.update.UpdateViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by lazy { (application as SbobinaApp).mainViewModel() }
    private val history: HistoryViewModel by viewModels { HistoryViewModel.Factory(application) }
    private val updates: UpdateViewModel by viewModels { UpdateViewModel.Factory(application) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        if (savedInstanceState == null) handleIntent(intent)

        val versionBase = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · ${BuildConfig.GIT_HASH}"

        setContent {
            SbobinaTheme {
                val crashReport by vm.crashReport.collectAsState()
                crashReport?.let { report ->
                    AlertDialog(
                        onDismissRequest = { vm.onCrashReportHandled(delete = true) },
                        icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        title = { Text(stringResource(R.string.crash_title)) },
                        text = { Text(stringResource(R.string.crash_message)) },
                        confirmButton = {
                            TextButton(onClick = { shareCrashReport(report); vm.onCrashReportHandled(delete = false) }) {
                                Text(stringResource(R.string.crash_send))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { vm.onCrashReportHandled(delete = true) }) { Text(stringResource(R.string.crash_close)) }
                        },
                    )
                }
                val updateState by updates.state.collectAsState()
                UpdateDialog(
                    state = updateState,
                    installedVersion = updates.installedVersion,
                    onUpdate = updates::onUpdateClicked,
                    onDismiss = updates::onDismissed,
                    onInstall = ::installApk,
                )
                val screen by history.screen.collectAsState()
                val entries by history.entries.collectAsState()
                // Predictive back: the content shrinks with the gesture; committing it goes back one screen.
                var backProgress by remember { mutableStateOf(0f) }
                PredictiveBackHandler(enabled = screen != Screen.Main) { progress ->
                    try {
                        progress.collect { backProgress = it.progress }
                        history.back()
                    } finally {
                        backProgress = 0f
                    }
                }

                // Keeps each screen's remembered state (search text, scroll position) while another is shown.
                val holder = rememberSaveableStateHolder()
                val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                AnimatedContent(
                    targetState = screen,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val scale = 1f - 0.1f * backProgress
                        scaleX = scale
                        scaleY = scale
                    },
                    transitionSpec = {
                        val dir = if (depth(targetState) > depth(initialState)) 1 else -1
                        (slideInHorizontally(spatial) { it * dir / 4 } + fadeIn(effects)) togetherWith
                            (slideOutHorizontally(spatial) { -it * dir / 4 } + fadeOut(effects))
                    },
                    contentKey = { screenKey(it) },
                    label = "screens",
                ) { s ->
                holder.SaveableStateProvider(screenKey(s)) { when (s) {
                    Screen.Main -> {
                        val state by vm.state.collectAsState()
                        val audio by vm.audio.collectAsState()
                        val spec by vm.spec.collectAsState()
                        val pickerOpen by vm.pickerOpen.collectAsState()
                        val hapticPrefs = remember { HapticPrefs(getSharedPreferences("settings", MODE_PRIVATE)) }
                        var haptics by remember { mutableStateOf(hapticPrefs.enabled) }
                        val audioPrefs = remember { AudioPrefs(getSharedPreferences("settings", MODE_PRIVATE)) }
                        var expireAudio by remember { mutableStateOf(audioPrefs.expireOld) }
                        val onHapticsChanged: (Boolean) -> Unit = { haptics = it; hapticPrefs.enabled = it }
                        val onExpireAudioChange: (Boolean) -> Unit = { on ->
                            expireAudio = on
                            audioPrefs.expireOld = on
                            if (on) {
                                val snapshot = entries
                                lifecycleScope.launch(Dispatchers.IO) {
                                    AudioMaintenance.expireNow(AudioVault.get(applicationContext), snapshot, System.currentTimeMillis())
                                }
                            }
                        }
                        if (state is UiState.Idle && audio == null) {
                            // At rest the home screen is the history list; every work state keeps MainScreen.
                            var settingsOpen by rememberSaveable { mutableStateOf(false) }
                            HistoryListScreen(
                                entries = entries,
                                onOpen = history::openEntry,
                                onClearAll = history::clearAll,
                                home = HomeActions(
                                    onOpenStats = history::openStats,
                                    onOpenSettings = { settingsOpen = true },
                                ),
                            )
                            if (settingsOpen) {
                                SettingsSheet(
                                    onDismiss = { settingsOpen = false },
                                    hapticsEnabled = haptics,
                                    onHapticsChanged = onHapticsChanged,
                                    expireAudioEnabled = expireAudio,
                                    onExpireAudioChange = onExpireAudioChange,
                                    models = vm.choices,
                                    selectedModel = spec,
                                    modelPickerEnabled = true,
                                    onSelectModel = vm::onModelChosen,
                                    versionLabel = versionBase,
                                )
                            }
                        } else {
                            MainScreen(
                                state = state,
                                audio = audio,
                                versionLabel = versionBase,
                                pickerOpen = pickerOpen,
                                onModelLabelClick = vm::onModelLabelClicked,
                                models = vm.choices,
                                selectedModel = spec,
                                onSelectModel = vm::onModelChosen,
                                memoryWarning = vm.memoryWarning(),
                                historyCount = entries.size,
                                onOpenHistory = history::openHistory,
                                onOpenStats = history::openStats,
                                onDownload = vm::onDownloadModelClicked,
                                onTranscribe = vm::onTranscribeClicked,
                                onCancel = vm::onCancelClicked,
                                hapticsEnabled = haptics,
                                onHapticsChanged = onHapticsChanged,
                                expireAudioEnabled = expireAudio,
                                onExpireAudioChange = onExpireAudioChange,
                            )
                        }
                    }
                    Screen.History -> HistoryListScreen(
                        entries = entries,
                        onOpen = history::openEntry,
                        onClearAll = history::clearAll,
                        onBack = { history.back() },
                    )
                    Screen.Stats -> StatsScreen(entries = entries, onBack = { history.back() })
                    is Screen.Detail -> HistoryDetailScreen(
                        entry = entries.firstOrNull { it.id == s.id },
                        onBack = { history.back() },
                        onDelete = history::delete,
                        audioFile = remember(s.id) { AudioVault.get(applicationContext).fileFor(s.id) },
                    )
                } }
                }
            }
        }

        // Screen stays on only while work is running (the foreground service is started and
        // stopped by the ViewModel's work, not by the Activity).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                vm.state.map {
                    it is UiState.Transcribing || it is UiState.Downloading || it is UiState.Verifying
                }.distinctUntilChanged().collect { busy ->
                    if (busy) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    private fun depth(s: Screen): Int = when (s) {
        Screen.Main -> 0
        Screen.History, Screen.Stats -> 1
        is Screen.Detail -> 2
    }

    private fun screenKey(s: Screen): String = when (s) {
        Screen.Main -> "main"
        Screen.History -> "history"
        Screen.Stats -> "stats"
        is Screen.Detail -> "detail-${s.id}"
    }

    /** Hands the .log file to whatever app the user picks (mail, chat, Drive...). */
    private fun shareCrashReport(report: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.logs", report)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.crash_subject))
            clipData = ClipData.newRawUri(report.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(send, getString(R.string.crash_send)))
    }

    /** Hands the verified APK to the system installer; the user always confirms there. */
    private fun installApk(apk: File) {
        if (!packageManager.canRequestPackageInstalls()) {
            // First time only: the user must allow this app to install packages, then taps Install again.
            startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
            )
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.logs", apk)
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(install)
        } catch (e: ActivityNotFoundException) {
            // No package installer: nothing more to do, the dialog stays for another try.
        }
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.started()
        ResultNotifier.cancelShown(this)  // the user is here now: stale "ready" notifications are noise
    }

    override fun onStop() {
        // A recreation (dark mode, font size...) is not the user leaving: the count is kept.
        AppVisibility.stopped(isChangingConfigurations)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        // Relaunched from Recents: the old notification intent must not run a second time.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        when (intent.action) {
            ResultNotifier.ACTION_OPEN_ENTRY ->
                intent.getStringExtra(ResultNotifier.EXTRA_ENTRY_ID)?.let { id ->
                    vm.dismissFinishedOutcome()  // Back from the entry returns to the home, not a stale result
                    history.openEntry(id)
                }
            ResultNotifier.ACTION_SHOW_MAIN -> history.goMain()
            Intent.ACTION_MAIN ->
                if (Intent.CATEGORY_LAUNCHER in (intent.categories ?: emptySet())) vm.dismissFinishedOutcome()
        }
    }
}
