package com.example

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.WavUtils
import com.example.data.model.TtsEngineState
import com.example.ui.AppTab
import com.example.ui.StudioViewModel
import com.example.ui.UiEvent
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VoicePickerSheet
import com.example.ui.theme.SuaraKuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SuaraKuApplication

        setContent {
            val viewModel: StudioViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return StudioViewModel(app, app.container) as T
                    }
                },
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            SuaraKuTheme(darkTheme = settings.darkMode) {
                SuaraKuAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SuaraKuAppShell(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val previewState by viewModel.previewState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.ShareAudioFile -> {
                    val shareIntent = WavUtils.buildShareIntent(context, event.file, event.title)
                    if (shareIntent != null) {
                        val chooser = Intent.createChooser(shareIntent, "Bagikan Voice Over")
                        runCatching { context.startActivity(chooser) }
                    } else {
                        snackbarHostState.showSnackbar("Gagal menyiapkan file untuk dibagikan.")
                    }
                }
            }
        }
    }

    // Back gesture from secondary tabs returns to Studio tab
    BackHandler(enabled = uiState.currentTab != AppTab.STUDIO) {
        viewModel.selectTab(AppTab.STUDIO)
    }

    val openTtsSettings: () -> Unit = {
        val intent = Intent("com.android.settings.TTS_SETTINGS")
        val opened = runCatching { context.startActivity(intent) }.isSuccess
        if (!opened) {
            runCatching {
                context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
            }
        }
    }

    val installTtsVoices: () -> Unit = {
        val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
        val launched = runCatching { context.startActivity(installIntent) }.isSuccess
        if (!launched) {
            openTtsSettings()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    Column(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        AnimatedVisibility(
                            visible = playbackState.activeRecordId != null,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                        ) {
                            FloatingMiniPlayer(
                                playbackState = playbackState,
                                onTogglePlay = {
                                    if (playbackState.isPlaying) {
                                        viewModel.pauseActiveAudio()
                                    } else {
                                        viewModel.resumeActiveAudio()
                                    }
                                },
                                onClose = viewModel::stopActiveAudio,
                            )
                        }
                        SuaraKuBottomBar(
                            currentTab = uiState.currentTab,
                            onSelectTab = viewModel::selectTab,
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    SuaraKuNavRail(
                        currentTab = uiState.currentTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.currentTab) {
                        AppTab.STUDIO -> StudioScreen(
                            uiState = uiState,
                            engineState = engineState,
                            previewState = previewState,
                            onTitleChange = viewModel::updateTitle,
                            onScriptChange = viewModel::updateScript,
                            onAppendPause = viewModel::appendPauseMarker,
                            onClearScript = viewModel::clearScript,
                            onApplyTemplate = viewModel::applyTemplate,
                            onOpenVoicePicker = viewModel::openVoicePicker,
                            onApplyPreset = viewModel::applyPreset,
                            onPitchChange = viewModel::updatePitch,
                            onSpeedChange = viewModel::updateSpeechRate,
                            onResetTuning = viewModel::resetTuning,
                            onSaveDefaultTuning = viewModel::saveCurrentAsDefaultTuning,
                            onTogglePreview = viewModel::togglePreview,
                            onExportWav = viewModel::exportAndSaveAudio,
                            onRetryEngine = viewModel::retryTtsEngine,
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            records = records,
                            searchQuery = uiState.searchQuery,
                            activeFilter = uiState.libraryFilter,
                            playbackState = playbackState,
                            onSearchChange = viewModel::updateSearchQuery,
                            onFilterChange = viewModel::selectLibraryFilter,
                            onTogglePlay = viewModel::togglePlayRecord,
                            onSeek = viewModel::seekActiveAudio,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onLoadToStudio = viewModel::loadRecordIntoStudio,
                            onExportMusic = viewModel::exportRecordToMusic,
                            onShare = viewModel::shareRecord,
                            onDelete = viewModel::deleteRecord,
                            onOpenStudio = { viewModel.selectTab(AppTab.STUDIO) },
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            engineState = engineState,
                            records = records,
                            onToggleDarkMode = viewModel::toggleDarkMode,
                            onRefreshVoices = viewModel::refreshTtsVoices,
                            onRetryEngine = viewModel::retryTtsEngine,
                            onOpenTtsSettings = openTtsSettings,
                            onInstallVoices = installTtsVoices,
                            onCleanupMissing = viewModel::cleanupMissingRecords,
                        )
                    }
                }
            }
        }

        if (uiState.showVoicePickerSheet) {
            val voices = (engineState as? TtsEngineState.Ready)?.voices.orEmpty()
            VoicePickerSheet(
                voices = voices,
                selectedVoice = uiState.selectedVoice,
                onSelectVoice = viewModel::selectVoice,
                onInstallVoices = installTtsVoices,
                onDismiss = viewModel::closeVoicePicker,
            )
        }
    }
}

@Composable
private fun SuaraKuBottomBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
    ) {
        AppTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val (labelRes, activeIcon, inactiveIcon, tag) = when (tab) {
                AppTab.STUDIO -> NavSpec(
                    R.string.nav_studio,
                    Icons.Rounded.Mic,
                    Icons.Outlined.Mic,
                    "nav_studio",
                )
                AppTab.LIBRARY -> NavSpec(
                    R.string.nav_library,
                    Icons.Rounded.LibraryMusic,
                    Icons.Outlined.LibraryMusic,
                    "nav_library",
                )
                AppTab.SETTINGS -> NavSpec(
                    R.string.nav_settings,
                    Icons.Rounded.Tune,
                    Icons.Outlined.Tune,
                    "nav_settings",
                )
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) activeIcon else inactiveIcon,
                        contentDescription = stringResource(labelRes),
                    )
                },
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag(tag),
            )
        }
    }
}

@Composable
private fun SuaraKuNavRail(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        AppTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val (labelRes, activeIcon, inactiveIcon, tag) = when (tab) {
                AppTab.STUDIO -> NavSpec(
                    R.string.nav_studio,
                    Icons.Rounded.Mic,
                    Icons.Outlined.Mic,
                    "nav_rail_studio",
                )
                AppTab.LIBRARY -> NavSpec(
                    R.string.nav_library,
                    Icons.Rounded.LibraryMusic,
                    Icons.Outlined.LibraryMusic,
                    "nav_rail_library",
                )
                AppTab.SETTINGS -> NavSpec(
                    R.string.nav_settings,
                    Icons.Rounded.Tune,
                    Icons.Outlined.Tune,
                    "nav_rail_settings",
                )
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) activeIcon else inactiveIcon,
                        contentDescription = stringResource(labelRes),
                    )
                },
                label = { Text(stringResource(labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier.testTag(tag),
            )
        }
    }
}

private data class NavSpec(
    val labelRes: Int,
    val activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val testTag: String,
)
