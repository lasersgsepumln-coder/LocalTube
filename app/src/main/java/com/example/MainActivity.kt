package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.VideoEntity
import com.example.data.preferences.AppTab
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.FullScreenPlayerOverlay
import com.example.ui.components.LocalTubeBackdrop
import com.example.ui.components.MetadataEditorSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.CustomizationScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LocalAiScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.LocalTubeTheme
import com.example.ui.viewmodel.MainViewModel

private enum class OverlayScreen { NONE, SEARCH, CUSTOMIZATION, BACKUP }

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as LocalTubeApp
        MainViewModel.Factory(app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch Intent BEFORE any UI or Firebase calls.
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge full-bleed layout.
        enableEdgeToEdge()

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            LocalTubeTheme(
                themeMode = prefs.themeMode,
                accentKey = prefs.accentKey,
                glassEnabled = prefs.glassEnabled,
                blurIntensity = prefs.blurIntensity,
                cornerRadiusDp = prefs.cornerRadiusDp,
                backgroundKey = prefs.backgroundKey,
                animationsEnabled = prefs.animationsEnabled,
                logoVariant = prefs.logoVariant
            ) {
                LocalTubeRoot(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.playerController.persistCurrentProgress()
    }
}

@Composable
private fun LocalTubeRoot(viewModel: MainViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val linkedFolders by viewModel.linkedFolders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlistsWithVideos.collectAsStateWithLifecycle()
    val smartCollections by viewModel.smartCollections.collectAsStateWithLifecycle()
    val duplicateGroups by viewModel.duplicateGroups.collectAsStateWithLifecycle()
    val recommendations by viewModel.localRecommendations.collectAsStateWithLifecycle()
    val stats by viewModel.libraryStats.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.activeVideoBookmarks.collectAsStateWithLifecycle()
    val aiMode by viewModel.aiMode.collectAsStateWithLifecycle()
    val geminiSessions by viewModel.geminiSessions.collectAsStateWithLifecycle()
    val offlineSessions by viewModel.offlineSessions.collectAsStateWithLifecycle()
    val aiMessages by viewModel.activeSessionMessages.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var overlayScreen by remember { mutableStateOf(OverlayScreen.NONE) }
    var editingVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var addToPlaylistVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var pendingCopyToInternal by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Real Android SAF Launchers (Zero broad storage permissions required!)
    val importVideosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importVideos(uris, copyToInternal = pendingCopyToInternal)
        }
    }

    val linkFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.linkFolder(treeUri)
        }
    }

    // Back navigation returns to Home tab from secondary tabs
    if (overlayScreen == OverlayScreen.NONE && !playerState.isFullScreen && currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val tabs = prefs.tabOrder

    LocalTubeBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && overlayScreen == OverlayScreen.NONE && !playerState.isFullScreen) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = playerState.isMiniVisible && prefs.miniPlayerEnabled && playerState.currentVideo != null,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut()
                            ) {
                                MiniPlayerBar(
                                    state = playerState,
                                    onExpand = { viewModel.playerController.setFullScreen(true) },
                                    onTogglePlay = { viewModel.playerController.togglePlayPause() },
                                    onNext = { viewModel.playerController.playNext() },
                                    onDismiss = { viewModel.playerController.dismissMiniPlayer() }
                                )
                            }

                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (prefs.glassEnabled) 0.92f else 1f),
                                tonalElevation = 0.dp,
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                tabs.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.key}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(bottom = if (!useRail) innerPadding.calculateBottomPadding() * 0.0f else 0.dp)
                ) {
                    if (useRail && overlayScreen == OverlayScreen.NONE && !playerState.isFullScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (prefs.glassEnabled) 0.88f else 1f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tabIcon(tab, selected), contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_tab_${tab.key}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val contentBlock: @Composable (AppTab) -> Unit = { tab ->
                            when (tab) {
                                AppTab.HOME -> HomeScreen(
                                    videos = videos,
                                    recommendations = recommendations,
                                    playlists = playlists,
                                    smartCollections = smartCollections,
                                    preferences = prefs,
                                    onOpenSearch = { overlayScreen = OverlayScreen.SEARCH },
                                    onOpenSettings = { overlayScreen = OverlayScreen.CUSTOMIZATION },
                                    onImportVideos = {
                                        pendingCopyToInternal = false
                                        importVideosLauncher.launch(arrayOf("video/*"))
                                    },
                                    onLinkFolder = { linkFolderLauncher.launch(null) },
                                    onGoToExplore = { currentTab = AppTab.EXPLORE },
                                    onGoToPlaylists = { currentTab = AppTab.PLAYLISTS },
                                    onPlayVideo = { vid, q -> viewModel.playVideo(vid, q) },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onToggleWatchLater = viewModel::toggleWatchLater,
                                    onEditVideo = { editingVideo = it },
                                    onAddToPlaylist = { addToPlaylistVideo = it },
                                    onDeleteVideo = viewModel::deleteVideo
                                )
                                AppTab.EXPLORE -> ExploreScreen(
                                    videos = videos,
                                    linkedFolders = linkedFolders,
                                    duplicateGroups = duplicateGroups,
                                    preferences = prefs,
                                    onImportVideos = { copyInternal ->
                                        pendingCopyToInternal = copyInternal
                                        importVideosLauncher.launch(arrayOf("video/*"))
                                    },
                                    onLinkFolder = { linkFolderLauncher.launch(null) },
                                    onRescanFolder = viewModel::rescanFolder,
                                    onDeleteFolder = viewModel::deleteLinkedFolder,
                                    onCleanDuplicateGroup = viewModel::removeDuplicatesKeepingFirst,
                                    onToggleGridView = { viewModel.updatePreferences { it.copy(isGridView = !it.isGridView) } },
                                    onPlayVideo = { vid, q -> viewModel.playVideo(vid, q) },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onToggleWatchLater = viewModel::toggleWatchLater,
                                    onEditVideo = { editingVideo = it },
                                    onAddToPlaylist = { addToPlaylistVideo = it },
                                    onDeleteVideo = viewModel::deleteVideo
                                )
                                AppTab.PLAYLISTS -> PlaylistsScreen(
                                    videos = videos,
                                    playlists = playlists,
                                    smartCollections = smartCollections,
                                    onCreatePlaylist = viewModel::createPlaylist,
                                    onUpdatePlaylist = viewModel::renameOrUpdatePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onAddVideoToPlaylist = viewModel::addVideoToPlaylist,
                                    onRemoveVideoFromPlaylist = viewModel::removeVideoFromPlaylist,
                                    onMoveVideo = viewModel::movePlaylistVideo,
                                    onAddSmartCollection = viewModel::addSmartCollection,
                                    onDeleteSmartCollection = viewModel::deleteSmartCollection,
                                    onPlayVideo = { vid, q, shuffle -> viewModel.playVideo(vid, q, shuffle) }
                                )
                                AppTab.AI -> LocalAiScreen(
                                    aiMode = aiMode,
                                    selectedModelName = prefs.geminiModelName,
                                    messages = aiMessages,
                                    sessions = if (aiMode == "GEMINI") geminiSessions else offlineSessions,
                                    streamState = aiStreamState,
                                    onSwitchMode = viewModel::switchAiMode,
                                    onSelectModel = { model -> viewModel.updatePreferences { it.copy(geminiModelName = model) } },
                                    onNewChat = viewModel::startNewChat,
                                    onSelectSession = viewModel::selectChatSession,
                                    onDeleteSession = viewModel::deleteChatSession,
                                    onSendMessage = viewModel::sendAiMessage,
                                    onStopGeneration = viewModel::stopGeneration,
                                    onConfirmOfflineAction = viewModel::confirmOfflineAction,
                                    onCancelOfflineAction = viewModel::cancelOfflineAction
                                )
                                AppTab.PROFILE -> ProfileScreen(
                                    stats = stats,
                                    backupCount = backups.size,
                                    linkedFolderCount = linkedFolders.size,
                                    onOpenCustomization = { overlayScreen = OverlayScreen.CUSTOMIZATION },
                                    onOpenBackup = { overlayScreen = OverlayScreen.BACKUP },
                                    onGoToExplore = { currentTab = AppTab.EXPLORE }
                                )
                            }
                        }

                        if (prefs.animationsEnabled) {
                            Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                                contentBlock(tab)
                            }
                        } else {
                            contentBlock(currentTab)
                        }
                    }
                }
            }

            // Secondary full-screen overlay screens
            when (overlayScreen) {
                OverlayScreen.SEARCH -> GlobalSearchScreen(
                    videos = videos,
                    playlists = playlists,
                    smartCollections = smartCollections,
                    onBack = { overlayScreen = OverlayScreen.NONE },
                    onPlayVideo = { vid, q -> viewModel.playVideo(vid, q) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleWatchLater = viewModel::toggleWatchLater,
                    onEditVideo = { editingVideo = it },
                    onAddToPlaylist = { addToPlaylistVideo = it },
                    onDeleteVideo = viewModel::deleteVideo
                )
                OverlayScreen.CUSTOMIZATION -> CustomizationScreen(
                    preferences = prefs,
                    onUpdate = viewModel::updatePreferences,
                    onToggleHomeSection = viewModel::toggleHomeSectionVisibility,
                    onMoveHomeSection = viewModel::moveHomeSection,
                    onMoveTab = viewModel::moveTab,
                    onBack = { overlayScreen = OverlayScreen.NONE }
                )
                OverlayScreen.BACKUP -> BackupScreen(
                    backups = backups,
                    onCreateBackup = viewModel::createBackup,
                    onRestoreBackup = viewModel::restoreBackup,
                    onVerifyIntegrity = viewModel::verifyBackup,
                    onDeleteRecord = viewModel::deleteBackupRecord,
                    onBack = { overlayScreen = OverlayScreen.NONE }
                )
                OverlayScreen.NONE -> Unit
            }

            // Full-screen Media3 ExoPlayer overlay
            AnimatedVisibility(
                visible = playerState.isFullScreen && playerState.currentVideo != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                FullScreenPlayerOverlay(
                    exoPlayer = viewModel.playerController.exoPlayer,
                    state = playerState,
                    bookmarks = bookmarks,
                    onMinimize = { viewModel.playerController.setFullScreen(false) },
                    onTogglePlay = { viewModel.playerController.togglePlayPause() },
                    onSeekTo = { viewModel.playerController.seekTo(it) },
                    onSeekBy = { viewModel.playerController.seekBy(it) },
                    onNext = { viewModel.playerController.playNext() },
                    onPrevious = { viewModel.playerController.playPrevious() },
                    onSetSpeed = { viewModel.playerController.setSpeed(it) },
                    onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                    onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                    onSetSleepTimer = { viewModel.playerController.setSleepTimerMinutes(it) },
                    onToggleSubtitles = { viewModel.playerController.toggleSubtitles(it) },
                    onSelectTrack = viewModel::selectTrack,
                    onDisableSubtitlesTrack = viewModel::disableSubtitlesTrack,
                    onToggleFavorite = {
                        playerState.currentVideo?.let { viewModel.toggleFavorite(it) }
                    },
                    onAddBookmark = viewModel::addBookmark,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onAddToPlaylist = {
                        addToPlaylistVideo = playerState.currentVideo
                    }
                )
            }

            // Busy progress overlay for SAF imports / backups
            if (isBusy) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "  Procesando archivos...",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingVideo?.let { video ->
        MetadataEditorSheet(
            video = video,
            onDismiss = { editingVideo = null },
            onSave = { title, desc, cat, tags, dateMs, thumbUri ->
                viewModel.updateVideoMetadata(video, title, desc, cat, tags, dateMs, thumbUri)
            }
        )
    }

    addToPlaylistVideo?.let { video ->
        AddToPlaylistSheet(
            video = video,
            playlists = playlists.map { it.playlist },
            onDismiss = { addToPlaylistVideo = null },
            onSelectPlaylist = { plId -> viewModel.addVideoToPlaylist(plId, video.id) },
            onCreateAndAdd = { name -> viewModel.createPlaylistAndAddVideo(name, video.id) }
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppTab.EXPLORE -> if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore
    AppTab.PLAYLISTS -> if (selected) Icons.Rounded.PlaylistPlay else Icons.Outlined.PlaylistPlay
    AppTab.AI -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    AppTab.PROFILE -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
}
