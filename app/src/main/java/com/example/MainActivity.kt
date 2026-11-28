package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.lrc.LrcCodec
import com.example.model.LrcMetadata
import com.example.ui.StudioPlayerViewModel
import com.example.ui.StudioUiEvent
import com.example.ui.components.LrcPreviewDialog
import com.example.ui.components.LyricsSearchSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PasteLyricsDialog
import com.example.ui.components.SavedLrcFilesSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerLyricsScreen
import com.example.ui.screens.SyncStudioScreen
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DeepAmberContainer
import com.example.ui.theme.GlowGold
import com.example.ui.theme.InkMuted
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.LyricSyncTheme

const val ROUTE_LIBRARY = "library"
const val ROUTE_PLAYER = "player"
const val ROUTE_SYNC_STUDIO = "sync_studio"

private enum class StudioNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    LIBRARY(
        route = ROUTE_LIBRARY,
        label = "Library",
        selectedIcon = Icons.Filled.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
    ),
    PLAYER(
        route = ROUTE_PLAYER,
        label = "Player",
        selectedIcon = Icons.Filled.Lyrics,
        unselectedIcon = Icons.Outlined.Lyrics,
    ),
    SYNC_STUDIO(
        route = ROUTE_SYNC_STUDIO,
        label = "Sync Studio",
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
    ),
}

class MainActivity : ComponentActivity() {

    private val viewModel: StudioPlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            LyricSyncTheme {
                LyricSyncApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun LyricSyncApp(viewModel: StudioPlayerViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSearchSheet by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var showSavedFilesSheet by remember { mutableStateOf(false) }

    val requiredAudioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onAudioPermissionResult(granted)
    }

    val pickAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        uri?.let { viewModel.importPickedAudio(it) }
    }

    val saveAsLrcLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        uri?.let { viewModel.exportLrcToPickedUri(it) }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onAudioPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is StudioUiEvent.Snackbar -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is StudioUiEvent.OpenBrowser -> {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(event.url))
                        context.startActivity(intent)
                    }
                }
                is StudioUiEvent.ShareText -> {
                    runCatching {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                            putExtra(Intent.EXTRA_TEXT, event.content)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share ${event.title}"))
                    }
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    Column {
                        val activeTrack = uiState.playback.currentTrack
                        if (activeTrack != null && currentRoute == ROUTE_LIBRARY) {
                            MiniPlayerBar(
                                track = activeTrack,
                                isPlaying = uiState.playback.isPlaying,
                                positionMs = uiState.playback.positionMs,
                                durationMs = uiState.playback.durationMs,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                onOpenPlayer = { navigateToTab(ROUTE_PLAYER) },
                            )
                        }
                        NavigationBar(containerColor = CharcoalSurface) {
                            StudioNavTab.entries.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = GlowGold,
                                        selectedTextColor = GlowGold,
                                        indicatorColor = DeepAmberContainer,
                                        unselectedIconColor = InkMuted,
                                        unselectedTextColor = InkMuted,
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = CharcoalSurface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        StudioNavTab.entries.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = GlowGold,
                                    selectedTextColor = GlowGold,
                                    indicatorColor = DeepAmberContainer,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkMuted,
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_LIBRARY,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                ) {
                    composable(ROUTE_LIBRARY) {
                        LibraryScreen(
                            uiState = uiState,
                            onRequestAudioPermission = {
                                audioPermissionLauncher.launch(requiredAudioPermission)
                            },
                            onRefreshScan = { viewModel.refreshDeviceLibrary() },
                            onPickAudioFile = {
                                pickAudioLauncher.launch(arrayOf("audio/*"))
                            },
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onFilterSelected = viewModel::updateLibraryFilter,
                            onTrackClick = { track ->
                                viewModel.playTrack(track)
                                navigateToTab(ROUTE_PLAYER)
                            },
                        )
                    }

                    composable(ROUTE_PLAYER) {
                        PlayerLyricsScreen(
                            uiState = uiState,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeekTo = viewModel::seekTo,
                            onSeekRelative = viewModel::seekRelative,
                            onSkipPrevious = viewModel::skipPrevious,
                            onSkipNext = viewModel::skipNext,
                            onSetSpeed = viewModel::setPlaybackSpeed,
                            onToggleKaraokeMode = viewModel::toggleKaraokeMode,
                            onVocalReductionChange = viewModel::setVocalReductionStrength,
                            onPitchChange = viewModel::setPitchSemitones,
                            onToggleKaraokeStage = viewModel::toggleKaraokeStage,
                            onOpenLyricsSearch = {
                                viewModel.prepareSearchForActiveTrack()
                                showSearchSheet = true
                            },
                            onOpenGoogleSearch = viewModel::openGoogleLyricsSearch,
                            onOpenPasteLyrics = { showPasteDialog = true },
                            onOpenSyncStudio = { navigateToTab(ROUTE_SYNC_STUDIO) },
                            onOpenDownloadPreview = { showPreviewDialog = true },
                            onOpenLibrary = { navigateToTab(ROUTE_LIBRARY) },
                        )
                    }

                    composable(ROUTE_SYNC_STUDIO) {
                        SyncStudioScreen(
                            uiState = uiState,
                            onModeChange = viewModel::setSyncEditorMode,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeekTo = viewModel::seekTo,
                            onSeekRelative = viewModel::seekRelative,
                            onSetSpeed = viewModel::setPlaybackSpeed,
                            onStampLine = viewModel::stampCurrentLine,
                            onUndoStamp = viewModel::undoLastStamp,
                            onSelectCursorIndex = viewModel::setSyncCursorIndex,
                            onNudgeLine = viewModel::nudgeLineTimestamp,
                            onStampSpecificLine = viewModel::stampSpecificLineNow,
                            onShiftAll = viewModel::shiftAllTimestamps,
                            onUpdateLineText = viewModel::updateLineText,
                            onInsertLineAfter = { id -> viewModel.insertLineAfter(id) },
                            onDeleteLine = viewModel::deleteLine,
                            onClearTimestamps = viewModel::clearAllTimestamps,
                            onOpenSearch = {
                                viewModel.prepareSearchForActiveTrack()
                                showSearchSheet = true
                            },
                            onOpenPaste = { showPasteDialog = true },
                            onSaveToInternal = viewModel::saveLrcToInternalStorage,
                            onOpenSavedFiles = {
                                viewModel.refreshInternalLrcFiles()
                                showSavedFilesSheet = true
                            },
                            onOpenPreview = { showPreviewDialog = true },
                            onOpenLibrary = { navigateToTab(ROUTE_LIBRARY) },
                        )
                    }
                }
            }
        }
    }

    if (showSearchSheet) {
        LyricsSearchSheet(
            trackQuery = uiState.searchTrackInput,
            artistQuery = uiState.searchArtistInput,
            isSearching = uiState.isSearchingLyrics,
            errorMessage = uiState.lyricsSearchError,
            results = uiState.lyricsSearchResults,
            onQueryChanged = viewModel::updateSearchInputs,
            onSearchSubmit = viewModel::searchOnlineLyrics,
            onSearchGoogle = viewModel::openGoogleLyricsSearch,
            onOpenPasteLyrics = { showPasteDialog = true },
            onApplyCandidate = viewModel::applyCandidate,
            onDismiss = { showSearchSheet = false },
        )
    }

    if (showPasteDialog) {
        val currentText = remember(uiState.lines) {
            if (uiState.lines.isEmpty()) {
                ""
            } else if (uiState.lines.any { it.timestampMs != null }) {
                LrcCodec.serializeLrc(LrcMetadata(), uiState.lines)
            } else {
                uiState.lines.joinToString("\n") { it.text }
            }
        }
        PasteLyricsDialog(
            initialText = currentText,
            onConfirm = viewModel::applyManualLyricsText,
            onDismiss = { showPasteDialog = false },
        )
    }

    if (showPreviewDialog) {
        val lrcContent = viewModel.buildLrcDocumentText()
        val fileName = viewModel.suggestedLrcFileName()
        LrcPreviewDialog(
            fileName = fileName,
            lrcContent = lrcContent,
            onSaveToInternal = viewModel::saveLrcToInternalStorage,
            onSaveToDownloads = viewModel::downloadLrcToDownloads,
            onSaveAs = { saveAsLrcLauncher.launch(fileName) },
            onShare = viewModel::shareLrc,
            onDismiss = { showPreviewDialog = false },
        )
    }

    if (showSavedFilesSheet) {
        SavedLrcFilesSheet(
            files = uiState.savedInternalLrcFiles,
            onExportToDownloads = viewModel::exportSavedFileToDownloads,
            onShareFile = { file -> viewModel.shareLrcContent(file.fileName, file.content) },
            onDeleteFile = viewModel::deleteInternalLrcFile,
            onDismiss = { showSavedFilesSheet = false },
        )
    }
}
