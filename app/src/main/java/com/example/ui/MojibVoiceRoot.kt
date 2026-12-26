package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.service.FloatingVoiceService
import com.example.system.CompatibilityManager
import com.example.system.UpdateCheckState
import com.example.ui.components.GlassCard
import com.example.ui.components.ImportSummaryDialog
import com.example.ui.components.JsonManifestGuideDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.components.UpdateServerSetupDialog
import com.example.ui.components.YouTubeSubscribePromptDialog
import com.example.ui.screens.AboutDeveloperScreen
import com.example.ui.screens.AppSettingsScreen
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.FloatingPopupSettingsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlaylistManagerScreen
import com.example.ui.screens.RootShizukuScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.ThemeCustomizationScreen
import com.example.ui.screens.VoiceLibraryScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MojibVoiceTheme

object MojibRoutes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val PLAYLISTS = "playlists"
    const val POPUP = "popup"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
    const val COMPATIBILITY = "compatibility"
    const val THEME = "theme"
    const val ABOUT = "about"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTab(MojibRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(MojibRoutes.LIBRARY, "Library", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    NavTab(MojibRoutes.PLAYLISTS, "Playlists", Icons.AutoMirrored.Filled.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic),
    NavTab(MojibRoutes.POPUP, "Popup", Icons.Filled.PictureInPictureAlt, Icons.Outlined.PictureInPictureAlt),
    NavTab(MojibRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun MojibVoiceRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistEntries by viewModel.playlistEntries.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val isOverlayRunning by viewModel.isOverlayServiceRunning.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val importResult by viewModel.lastImportResult.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showJsonGuide by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showUpdateServerDialog by remember { mutableStateOf(false) }
    var youtubePromptShownThisSession by rememberSaveable { mutableStateOf(false) }
    var pendingCategoryForImport by remember { mutableStateOf<Long?>(null) }
    var pendingVoiceIdForImage by remember { mutableStateOf<Long?>(null) }

    val availableUpdate = (updateState as? UpdateCheckState.UpdateAvailable)?.info
    LaunchedEffect(availableUpdate?.forceUpdate) {
        if (availableUpdate?.forceUpdate == true) {
            showUpdateDialog = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh permissions whenever returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCapabilities()
                viewModel.refreshAudioRouting()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Toast messages
    LaunchedEffect(toast) {
        val current = toast ?: return@LaunchedEffect
        val message = when (current) {
            is UiToast.Success -> current.message
            is UiToast.Error -> current.message
        }
        snackbarHostState.showSnackbar(message)
        viewModel.clearToast()
    }

    // SAF Launchers
    val multiAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAudioFiles(uris, pendingCategoryForImport)
        }
    }

    val zipImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importZipPack(uri, pendingCategoryForImport)
        }
    }

    val zipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCurrentProfileToZip(uri)
        }
    }

    // Zero-permission Android Photo Picker for voice image thumbnails
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val voiceId = pendingVoiceIdForImage
        if (uri != null && voiceId != null) {
            viewModel.attachThumbnailToVoice(voiceId, uri)
        }
        pendingVoiceIdForImage = null
    }

    // Runtime notification permission launcher (API 33+)
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshCapabilities()
    }

    fun launchAudioImport(categoryId: Long?) {
        pendingCategoryForImport = categoryId
        multiAudioLauncher.launch(arrayOf("audio/*"))
    }

    fun launchZipImport(categoryId: Long?) {
        pendingCategoryForImport = categoryId
        zipImportLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }

    fun launchImagePickerForVoice(voiceId: Long) {
        pendingVoiceIdForImage = voiceId
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun toggleFloatingOverlay() {
        if (isOverlayRunning) {
            FloatingVoiceService.stopService(context)
        } else if (CompatibilityManager.canDrawOverlays(context)) {
            FloatingVoiceService.startOverlay(context)
        } else {
            CompatibilityManager.openOverlaySettings(context)
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !CompatibilityManager.hasNotificationPermission(context)) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    MojibVoiceTheme(
        accentTheme = prefs.accentTheme,
        pureBlack = prefs.amoledPureBlack,
        glassIntensity = prefs.glassIntensity
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = if (prefs.amoledPureBlack) 0.08f else 0.14f),
                            if (prefs.amoledPureBlack) AmoledBlack else DeepObsidian,
                            if (prefs.amoledPureBlack) AmoledBlack else DeepObsidian
                        )
                    )
                )
        ) {
            when {
                showSplash -> {
                    SplashScreen(onFinished = { showSplash = false })
                }

                !prefs.onboardingCompleted -> {
                    OnboardingScreen(onComplete = { viewModel.completeOnboarding() })
                }

                else -> {
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = backStackEntry?.destination?.route ?: MojibRoutes.HOME
                    val showBottomChrome = mainTabs.any { it.route == currentRoute }

                    fun navigateToTab(route: String) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isExpandedScreen = maxWidth >= 600.dp

                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (!isExpandedScreen && showBottomChrome) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.Black.copy(alpha = 0.85f))
                                            .navigationBarsPadding()
                                    ) {
                                        MiniPlayerBar(
                                            playback = playback,
                                            onOpenPlayer = { navController.navigate(MojibRoutes.PLAYER) },
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onStop = viewModel::stopPlayback
                                        )
                                        NavigationBar(
                                            containerColor = Color.Transparent,
                                            tonalElevation = 0.dp,
                                            windowInsets = WindowInsets(0, 0, 0, 0)
                                        ) {
                                            mainTabs.forEach { tab ->
                                                val selected = currentRoute == tab.route
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { navigateToTab(tab.route) },
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = tab.label
                                                        )
                                                    },
                                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                    ),
                                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                                    .padding(innerPadding)
                            ) {
                                if (isExpandedScreen && showBottomChrome) {
                                    NavigationRail(
                                        containerColor = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        mainTabs.forEach { tab ->
                                            val selected = currentRoute == tab.route
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { navigateToTab(tab.route) },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label) },
                                                colors = NavigationRailItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                )
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    NavHost(
                                        navController = navController,
                                        startDestination = MojibRoutes.HOME,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .widthIn(max = 860.dp)
                                    ) {
                                        composable(MojibRoutes.HOME) {
                                            HomeScreen(
                                                profiles = profiles,
                                                activeProfileId = prefs.activeProfileId,
                                                voices = voices,
                                                categories = categories,
                                                favorites = favorites,
                                                recentlyPlayed = recentlyPlayed,
                                                playback = playback,
                                                capabilities = capabilities,
                                                updateState = updateState,
                                                isOverlayRunning = isOverlayRunning,
                                                onSwitchProfile = viewModel::switchProfile,
                                                onImportAudio = { launchAudioImport(null) },
                                                onImportZipPack = { launchZipImport(null) },
                                                onShowJsonGuide = { showJsonGuide = true },
                                                onToggleOverlay = {
                                                    requestNotificationPermissionIfNeeded()
                                                    toggleFloatingOverlay()
                                                },
                                                onRequestOverlayPermission = { CompatibilityManager.openOverlaySettings(context) },
                                                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                                                onOpenBatterySettings = { CompatibilityManager.openBatteryOptimizationSettings(context) },
                                                onOpenCompatibility = {
                                                    viewModel.refreshCapabilities()
                                                    navController.navigate(MojibRoutes.COMPATIBILITY)
                                                },
                                                onPlayVoice = { viewModel.toggleOrPlayVoice(it) },
                                                onOpenLibrary = { navigateToTab(MojibRoutes.LIBRARY) },
                                                onOpenPlaylists = { navigateToTab(MojibRoutes.PLAYLISTS) },
                                                onOpenOverlaySettings = { navigateToTab(MojibRoutes.POPUP) },
                                                onOpenTheme = { navController.navigate(MojibRoutes.THEME) },
                                                onOpenSettings = { navigateToTab(MojibRoutes.SETTINGS) },
                                                onOpenUpdateDialog = { showUpdateDialog = true },
                                                onOpenUpdateServerSetup = { showUpdateServerDialog = true },
                                                onOpenYouTube = { CompatibilityManager.openYouTubeChannel(context) },
                                                onOpenFacebook = { CompatibilityManager.openFacebookCommunity(context) },
                                                onOpenTelegram = { CompatibilityManager.openTelegramCommunity(context) },
                                                onOpenAbout = { navController.navigate(MojibRoutes.ABOUT) }
                                            )
                                        }
                                        composable(MojibRoutes.LIBRARY) {
                                            VoiceLibraryScreen(
                                                voices = voices,
                                                categories = categories,
                                                playlists = playlists,
                                                playback = playback,
                                                viewMode = prefs.libraryViewMode,
                                                sortMode = prefs.librarySortMode,
                                                onChangeViewMode = viewModel::setLibraryViewMode,
                                                onChangeSortMode = viewModel::setLibrarySortMode,
                                                onImportAudio = { launchAudioImport(it) },
                                                onImportZipPack = { launchZipImport(it) },
                                                onShowJsonGuide = { showJsonGuide = true },
                                                onPickImageForVoice = { launchImagePickerForVoice(it) },
                                                onRemoveImageForVoice = viewModel::removeThumbnailFromVoice,
                                                onCreateCategory = { name, color -> viewModel.createCategory(name, color) },
                                                onDeleteCategory = viewModel::deleteCategory,
                                                onPlayVoice = { v, list -> viewModel.toggleOrPlayVoice(v, list) },
                                                onToggleFavorite = viewModel::toggleFavorite,
                                                onDuplicateVoice = viewModel::duplicateVoice,
                                                onDeleteVoice = viewModel::deleteVoice,
                                                onUpdateVoiceDetails = viewModel::updateVoiceDetails,
                                                onAddVoiceToPlaylist = viewModel::addVoiceToPlaylist
                                            )
                                        }
                                        composable(MojibRoutes.PLAYLISTS) {
                                            PlaylistManagerScreen(
                                                playlists = playlists,
                                                entries = playlistEntries,
                                                voices = voices,
                                                onCreatePlaylist = viewModel::createPlaylist,
                                                onRenamePlaylist = viewModel::renamePlaylist,
                                                onDeletePlaylist = viewModel::deletePlaylist,
                                                onPlayPlaylist = viewModel::playPlaylist,
                                                onPlayVoice = { v, list -> viewModel.playVoice(v, list) },
                                                onAddVoiceToPlaylist = viewModel::addVoiceToPlaylist,
                                                onRemoveVoiceFromPlaylist = viewModel::removeVoiceFromPlaylist
                                            )
                                        }
                                        composable(MojibRoutes.POPUP) {
                                            FloatingPopupSettingsScreen(
                                                prefs = prefs,
                                                capabilities = capabilities,
                                                voices = voices,
                                                isOverlayRunning = isOverlayRunning,
                                                onRequestOverlayPermission = { CompatibilityManager.openOverlaySettings(context) },
                                                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                                                onStartOverlay = {
                                                    requestNotificationPermissionIfNeeded()
                                                    FloatingVoiceService.startOverlay(context)
                                                },
                                                onStopOverlay = { FloatingVoiceService.stopService(context) },
                                                onSetPopupSize = viewModel::setPopupSizeDp,
                                                onSetPopupAlpha = viewModel::setPopupAlpha,
                                                onSetPopupTheme = viewModel::setPopupTheme,
                                                onSetShowThumbnails = viewModel::setPopupShowThumbnails,
                                                onSetAutoHide = viewModel::setPopupAutoHide,
                                                onSetCollapsedByDefault = viewModel::setPopupCollapsedByDefault,
                                                onPlayPreviewVoice = { viewModel.playVoice(it) }
                                            )
                                        }
                                        composable(MojibRoutes.SETTINGS) {
                                            AppSettingsScreen(
                                                prefs = prefs,
                                                profiles = profiles,
                                                history = history,
                                                storageStats = storageStats,
                                                updateState = updateState,
                                                onSwitchProfile = viewModel::switchProfile,
                                                onCreateProfile = viewModel::createProfile,
                                                onDeleteProfile = viewModel::deleteProfile,
                                                onExportZip = { zipExportLauncher.launch("mojib_voice_pack.zip") },
                                                onImportZip = { launchZipImport(null) },
                                                onShowJsonGuide = { showJsonGuide = true },
                                                onCleanStorage = viewModel::cleanUnusedStorage,
                                                onClearHistory = viewModel::clearHistory,
                                                onSetGlobalVolume = viewModel::setGlobalVolume,
                                                onSetRepeatEnabled = viewModel::setRepeatEnabled,
                                                onSetAutoPlayNext = viewModel::setAutoPlayNext,
                                                onSetRememberLastPlayed = viewModel::setRememberLastPlayed,
                                                onSetLowRamMode = viewModel::setLowRamMode,
                                                onSetBatteryFriendlyService = viewModel::setBatteryFriendlyService,
                                                onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                                                onCheckUpdatesNow = { viewModel.checkForUpdates() },
                                                onOpenUpdateServerSetup = { showUpdateServerDialog = true },
                                                onOpenTheme = { navController.navigate(MojibRoutes.THEME) },
                                                onOpenCompatibility = {
                                                    viewModel.refreshCapabilities()
                                                    navController.navigate(MojibRoutes.COMPATIBILITY)
                                                },
                                                onOpenAbout = { navController.navigate(MojibRoutes.ABOUT) },
                                                onOpenYouTube = { CompatibilityManager.openYouTubeChannel(context) },
                                                onOpenFacebook = { CompatibilityManager.openFacebookCommunity(context) },
                                                onOpenTelegram = { CompatibilityManager.openTelegramCommunity(context) }
                                            )
                                        }
                                        composable(MojibRoutes.PLAYER) {
                                            AudioPlayerScreen(
                                                playback = playback,
                                                onBack = { navController.popBackStack() },
                                                onPlay = viewModel::playExplicit,
                                                onPause = viewModel::pausePlayback,
                                                onStop = viewModel::stopPlayback,
                                                onPrevious = viewModel::playPrevious,
                                                onNext = viewModel::playNext,
                                                onSeek = viewModel::seekTo,
                                                onSetVolume = viewModel::setCurrentVoiceVolume,
                                                onSetSpeed = viewModel::setCurrentVoiceSpeed,
                                                onSetSleepTimer = viewModel::setSleepTimer,
                                                onToggleRepeat = { viewModel.setRepeatEnabled(!playback.repeatEnabled) },
                                                onSetOutputMode = viewModel::setAudioOutputMode,
                                                onStartTransmission = viewModel::startTransmission,
                                                onStopTransmission = viewModel::stopTransmission,
                                                onToggleFavorite = viewModel::toggleFavorite,
                                                onAttachImage = { launchImagePickerForVoice(it) }
                                            )
                                        }
                                        composable(MojibRoutes.COMPATIBILITY) {
                                            RootShizukuScreen(
                                                snapshot = capabilities,
                                                routingReport = playback.routingReport,
                                                onBack = { navController.popBackStack() },
                                                onRefresh = viewModel::refreshCapabilities,
                                                onOpenOverlaySettings = { CompatibilityManager.openOverlaySettings(context) },
                                                onOpenBatterySettings = { CompatibilityManager.openBatteryOptimizationSettings(context) },
                                                onOpenAppSettings = { CompatibilityManager.openAppDetailsSettings(context) }
                                            )
                                        }
                                        composable(MojibRoutes.THEME) {
                                            ThemeCustomizationScreen(
                                                prefs = prefs,
                                                onBack = { navController.popBackStack() },
                                                onSetAccentTheme = viewModel::setAccentTheme,
                                                onSetAmoledPureBlack = viewModel::setAmoledPureBlack,
                                                onSetGlassIntensity = viewModel::setGlassIntensity
                                            )
                                        }
                                        composable(MojibRoutes.ABOUT) {
                                            AboutDeveloperScreen(
                                                onBack = { navController.popBackStack() },
                                                onOpenYouTube = { CompatibilityManager.openYouTubeChannel(context) },
                                                onOpenFacebook = { CompatibilityManager.openFacebookCommunity(context) },
                                                onOpenTelegram = { CompatibilityManager.openTelegramCommunity(context) }
                                            )
                                        }
                                    }

                                    // Mini player floating on expanded tablet screens
                                    if (isExpandedScreen && showBottomChrome) {
                                        MiniPlayerBar(
                                            playback = playback,
                                            onOpenPlayer = { navController.navigate(MojibRoutes.PLAYER) },
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onStop = viewModel::stopPlayback,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .widthIn(max = 560.dp)
                                                .padding(bottom = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Busy Overlay for ZIP Import/Export
            AnimatedVisibility(visible = isBusy, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(shape = RoundedCornerShape(24.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text("Processing audio pack...", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            importResult?.let { result ->
                ImportSummaryDialog(result = result, onDismiss = viewModel::clearImportResult)
            }

            if (showJsonGuide) {
                JsonManifestGuideDialog(onDismiss = { showJsonGuide = false })
            }

            if (showUpdateDialog && availableUpdate != null) {
                UpdateAvailableDialog(
                    info = availableUpdate,
                    onDownload = {
                        CompatibilityManager.openExternalUrl(context, availableUpdate.downloadUrl)
                        if (!availableUpdate.forceUpdate) showUpdateDialog = false
                    },
                    onDismiss = { showUpdateDialog = false }
                )
            }

            if (showUpdateServerDialog) {
                UpdateServerSetupDialog(
                    currentUrl = prefs.updateServerUrl,
                    onSaveAndCheck = { url ->
                        viewModel.saveUpdateServerAndCheck(url)
                        showUpdateServerDialog = false
                    },
                    onDismiss = { showUpdateServerDialog = false }
                )
            }

            if (!showSplash && prefs.onboardingCompleted && !prefs.youtubePromptDismissed && !youtubePromptShownThisSession) {
                YouTubeSubscribePromptDialog(
                    onSubscribe = {
                        youtubePromptShownThisSession = true
                        viewModel.dismissYoutubePrompt()
                        CompatibilityManager.openYouTubeChannel(context)
                    },
                    onDismiss = {
                        youtubePromptShownThisSession = true
                        viewModel.dismissYoutubePrompt()
                    }
                )
            }
        }
    }
}
