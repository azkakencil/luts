package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AppThemeMode
import com.example.ui.MainViewModel
import com.example.ui.adaptive.LocalLutWindowInfo
import com.example.ui.adaptive.computeLutWindowInfo
import com.example.ui.components.AdaptiveGlassNavRail
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.components.FluidLabBackground
import com.example.ui.components.LensOpeningSplashOverlay
import com.example.ui.components.NavTabItem
import com.example.ui.components.ThemeRevealHost
import com.example.ui.components.rememberThemeRevealState
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.CollectionScreen
import com.example.ui.screens.CreatorScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.EditorHubMode
import com.example.ui.screens.EditorHubScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.strings.AppLanguage
import com.example.ui.strings.stringsFor
import com.example.data.local.BootFlags
import com.example.ui.theme.LutStudioTheme

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val STUDIO = "studio"
    const val CREATOR = "creator"
    const val COLLECTION = "collection"
    const val SETTINGS = "settings"
    const val ADMIN = "admin"
    const val DETAIL = "detail/{lutId}"

    fun detail(lutId: String) = "detail/$lutId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = runCatching { installSplashScreen() }.getOrNull()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Never block OnPreDrawListener on async DataStore — hand off cleanly to Compose on #F4F7FC
        splashScreen?.setOnExitAnimationListener { provider ->
            runCatching { provider.remove() }
        }

        val app = application as LutStudioApp
        val bootFlags = app.container.preferencesManager.readBootFlags()
        setContent {
            val vm: MainViewModel = viewModel(factory = MainViewModel.factory(app.container))
            LutStudioRoot(vm = vm, bootFlags = bootFlags)
        }
    }
}

@Composable
private fun LutStudioRoot(vm: MainViewModel, bootFlags: BootFlags) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val allLuts by vm.allLuts.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val references by vm.references.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val isLoadingSeed by vm.isLoadingSeed.collectAsStateWithLifecycle()
    val filter by vm.exploreFilter.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()
    val studioLutIds by vm.studioSelectedLutIds.collectAsStateWithLifecycle()
    val studioIntensity by vm.studioIntensity.collectAsStateWithLifecycle()
    val studioSampleScene by vm.studioSampleScene.collectAsStateWithLifecycle()
    val studioPhotoUri by vm.studioPhotoUri.collectAsStateWithLifecycle()
    val studioVideoUri by vm.studioVideoUri.collectAsStateWithLifecycle()
    val pendingColorMatchRef by vm.pendingColorMatchRef.collectAsStateWithLifecycle()
    val creatorState by vm.creatorState.collectAsStateWithLifecycle()
    val editorAdjustState by vm.editorAdjustState.collectAsStateWithLifecycle()
    val adminSession by vm.adminSession.collectAsStateWithLifecycle()
    val cloudSyncState by vm.cloudSyncState.collectAsStateWithLifecycle()
    val cacheSizeBytes by vm.cacheSizeBytes.collectAsStateWithLifecycle()

    val isIndonesian = prefs.language == AppLanguage.ID
    val strings = remember(prefs.language) { stringsFor(prefs.language) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: Routes.HOME

    var showLensSplash by rememberSaveable { mutableStateOf(true) }
    val splashIsFirstLaunch = rememberSaveable { !bootFlags.splashIntroSeen }
    val startDestination = rememberSaveable {
        if (bootFlags.onboardingDone) Routes.HOME else Routes.ONBOARDING
    }

    val topLevelTabs = remember(strings) {
        listOf(
            NavTabItem(Routes.HOME, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            NavTabItem(Routes.STUDIO, strings.navStudio, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_editor"),
            NavTabItem(Routes.EXPLORE, strings.navExplore, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_luts"),
            NavTabItem(Routes.COLLECTION, strings.navCollection, Icons.Rounded.CollectionsBookmark, Icons.Outlined.CollectionsBookmark, "nav_my_luts"),
            NavTabItem(Routes.SETTINGS, strings.navProfile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
        )
    }

    var editorHubMode by rememberSaveable { mutableStateOf(EditorHubMode.HUB) }
    var pendingEditorLaunchMode by rememberSaveable { mutableStateOf(EditorHubMode.HUB) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != Routes.STUDIO && editorHubMode != EditorHubMode.HUB) {
            editorHubMode = EditorHubMode.HUB
            pendingEditorLaunchMode = EditorHubMode.HUB
        }
    }

    val showChrome = currentRoute in topLevelTabs.map { it.route } &&
        !(currentRoute == Routes.STUDIO && editorHubMode != EditorHubMode.HUB)

    val persistedDarkMode = prefs.themeMode == AppThemeMode.DARK
    var displayedDarkMode by remember { mutableStateOf(persistedDarkMode) }
    val (themeRevealState, themeCaptureLayer) = rememberThemeRevealState()

    LaunchedEffect(persistedDarkMode) {
        if (!themeRevealState.isAnimating) {
            displayedDarkMode = persistedDarkMode
        }
    }

    val switchTheme: (Boolean) -> Unit = { toDark ->
        themeRevealState.revealThemeChange(
            fromDark = displayedDarkMode,
            toDark = toDark,
            reduceMotion = prefs.reduceMotion,
            onApplyTheme = {
                displayedDarkMode = toDark
                vm.setThemeMode(if (toDark) AppThemeMode.DARK else AppThemeMode.LIGHT)
            }
        )
    }

    ThemeRevealHost(
        state = themeRevealState,
        captureLayer = themeCaptureLayer
    ) {
        LutStudioTheme(
            darkTheme = displayedDarkMode,
            glassMode = prefs.glassMode,
            reduceMotion = prefs.reduceMotion
        ) {
            FluidLabBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val windowInfo = computeLutWindowInfo(maxWidth, maxHeight)
                val useNavRail = windowInfo.useNavRail
                var selectedDetailLutId by rememberSaveable { mutableStateOf<String?>(null) }

                CompositionLocalProvider(LocalLutWindowInfo provides windowInfo) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showChrome && useNavRail) {
                        AdaptiveGlassNavRail(
                            items = topLevelTabs,
                            selectedRoute = currentRoute,
                            onSelect = { route ->
                                navController.navigate(route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.padding(bottom = if (showChrome && !useNavRail) 86.dp else 16.dp)
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = startDestination
                            ) {
                                composable(
                                    route = Routes.ONBOARDING,
                                    exitTransition = { ExitTransition.None }
                                ) {
                                    OnboardingScreen(
                                        strings = strings,
                                        onFinish = { originFraction ->
                                            themeRevealState.revealFromPoint(
                                                originFraction = originFraction,
                                                isDarkBackdrop = displayedDarkMode,
                                                reduceMotion = prefs.reduceMotion,
                                                onApply = {
                                                    vm.setOnboardingDone()
                                                    navController.navigate(Routes.HOME) {
                                                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                                                    }
                                                }
                                            )
                                        }
                                    )
                                }

                                composable(
                                    route = Routes.HOME,
                                    enterTransition = {
                                        if (initialState.destination.route == Routes.ONBOARDING) {
                                            EnterTransition.None
                                        } else {
                                            null
                                        }
                                    }
                                ) {
                                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                                        HomeScreen(
                                            luts = allLuts,
                                            projects = projects,
                                            isLoading = isLoadingSeed,
                                            isOnline = isOnline,
                                            isIndonesian = isIndonesian,
                                            strings = strings,
                                            previewEngine = vm.previewEngine,
                                            lutProvider = { vm.loadCubeLut(it) },
                                            onOpenLut = { id ->
                                                vm.markViewed(id)
                                                navController.navigate(Routes.detail(id))
                                            },
                                            onOpenProject = { proj ->
                                                vm.openProject(proj)
                                                navController.navigate(Routes.STUDIO)
                                            },
                                            onRenameProject = vm::renameProject,
                                            onDeleteProject = vm::deleteProject,
                                            onOpenCategory = { cat ->
                                                vm.selectCategory(cat)
                                                navController.navigate(Routes.EXPLORE)
                                            },
                                            onSeeAllExplore = { navController.navigate(Routes.EXPLORE) },
                                            onOpenSettings = {
                                                vm.refreshCacheSize()
                                                navController.navigate(Routes.SETTINGS)
                                            },
                                            isDarkMode = displayedDarkMode,
                                            onToggleTheme = { switchTheme(!displayedDarkMode) },
                                            onOpenEditor = {
                                                pendingEditorLaunchMode = EditorHubMode.PHOTO
                                                navController.navigate(Routes.STUDIO)
                                            },
                                            onOpenVideoEditor = {
                                                pendingEditorLaunchMode = EditorHubMode.VIDEO
                                                navController.navigate(Routes.STUDIO)
                                            },
                                            onOpenCreator = { navController.navigate(Routes.CREATOR) },
                                            onToggleFavorite = { vm.toggleFavorite(it) },
                                            onDownload = { vm.downloadLut(it, it.recommendedIntensity) },
                                            onCancelDownload = { vm.cancelDownload(it) },
                                            contentPadding = PaddingValues(bottom = if (useNavRail) 28.dp else 110.dp)
                                        )
                                    }
                                }

                                composable(Routes.EXPLORE) {
                                    val visibleForPane = remember(allLuts) { allLuts.filter { !it.isHidden } }
                                    val activeDetailItem = remember(visibleForPane, selectedDetailLutId) {
                                        visibleForPane.find { it.id == selectedDetailLutId } ?: visibleForPane.firstOrNull()
                                    }
                                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                                        if (windowInfo.useListDetail && activeDetailItem != null) {
                                            Row(modifier = Modifier.fillMaxSize()) {
                                                Box(modifier = Modifier.weight(1.05f).fillMaxSize()) {
                                                    ExploreScreen(
                                                        luts = allLuts,
                                                        filter = filter,
                                                        isLoading = isLoadingSeed,
                                                        isOnline = isOnline,
                                                        isIndonesian = isIndonesian,
                                                        strings = strings,
                                                        previewEngine = vm.previewEngine,
                                                        lutProvider = { vm.loadCubeLut(it) },
                                                        onQueryChange = vm::updateSearchQuery,
                                                        onCategoryChange = vm::selectCategory,
                                                        onProfileChange = vm::selectProfile,
                                                        onSortChange = vm::selectSortOrder,
                                                        onClearFilters = vm::clearFilters,
                                                        onOpenLut = { id ->
                                                            vm.markViewed(id)
                                                            selectedDetailLutId = id
                                                        },
                                                        onToggleFavorite = { vm.toggleFavorite(it) },
                                                        onDownload = { vm.downloadLut(it, it.recommendedIntensity) },
                                                        onCancelDownload = { vm.cancelDownload(it) },
                                                        onBatchDownloadZip = { list -> vm.downloadBatchZip(list, "lutstudio_explore.zip") },
                                                        onOpenInStudio = { id ->
                                                            vm.openLutInStudio(id)
                                                            navController.navigate(Routes.STUDIO)
                                                        },
                                                        onSaveCollage = { bmp, names -> vm.saveMultiLutCollage(context, bmp, names) },
                                                        contentPadding = PaddingValues(bottom = 28.dp)
                                                    )
                                                }
                                                VerticalDivider(thickness = 1.dp, color = Color(0x180E1530))
                                                val similar = remember(allLuts, activeDetailItem.id) {
                                                    allLuts.filter { it.id != activeDetailItem.id && !it.isHidden && it.category == activeDetailItem.category }.take(6)
                                                }
                                                Box(modifier = Modifier.weight(0.95f).fillMaxSize()) {
                                                    DetailScreen(
                                                        item = activeDetailItem,
                                                        similarLuts = similar,
                                                        folders = folders,
                                                        isIndonesian = isIndonesian,
                                                        strings = strings,
                                                        previewEngine = vm.previewEngine,
                                                        lutProvider = { vm.loadCubeLut(it) },
                                                        onBack = { selectedDetailLutId = null },
                                                        onToggleFavorite = { vm.toggleFavorite(it) },
                                                        onDownload = { l, pct -> vm.downloadLut(l, pct) },
                                                        onCancelDownload = { vm.cancelDownload(it) },
                                                        onShareSmoothCam = { l, pct ->
                                                            vm.shareToSmoothCam(context, l, pct, strings.smoothCamSheetTitle)
                                                        },
                                                        onExportSaf = { uri, l, pct -> vm.exportLutToSaf(context, uri, l, pct) },
                                                        onOpenInStudio = { id ->
                                                            vm.openLutInStudio(id)
                                                            navController.navigate(Routes.STUDIO)
                                                        },
                                                        onOpenSimilar = { id ->
                                                            vm.markViewed(id)
                                                            selectedDetailLutId = id
                                                        },
                                                        onToggleFolderMembership = { folder, id -> vm.toggleLutInFolder(folder, id) },
                                                        allLuts = allLuts,
                                                        onSaveGeneratedLut = vm::saveGeneratedCubeLut,
                                                        embeddedInPane = true
                                                    )
                                                }
                                            }
                                        } else {
                                            ExploreScreen(
                                                luts = allLuts,
                                                filter = filter,
                                                isLoading = isLoadingSeed,
                                                isOnline = isOnline,
                                                isIndonesian = isIndonesian,
                                                strings = strings,
                                                previewEngine = vm.previewEngine,
                                                lutProvider = { vm.loadCubeLut(it) },
                                                onQueryChange = vm::updateSearchQuery,
                                                onCategoryChange = vm::selectCategory,
                                                onProfileChange = vm::selectProfile,
                                                onSortChange = vm::selectSortOrder,
                                                onClearFilters = vm::clearFilters,
                                                onOpenLut = { id ->
                                                    vm.markViewed(id)
                                                    selectedDetailLutId = id
                                                    navController.navigate(Routes.detail(id))
                                                },
                                                onToggleFavorite = { vm.toggleFavorite(it) },
                                                onDownload = { vm.downloadLut(it, it.recommendedIntensity) },
                                                onCancelDownload = { vm.cancelDownload(it) },
                                                onBatchDownloadZip = { list -> vm.downloadBatchZip(list, "lutstudio_explore.zip") },
                                                onOpenInStudio = { id ->
                                                    vm.openLutInStudio(id)
                                                    navController.navigate(Routes.STUDIO)
                                                },
                                                onSaveCollage = { bmp, names -> vm.saveMultiLutCollage(context, bmp, names) },
                                                contentPadding = PaddingValues(bottom = if (useNavRail) 28.dp else 110.dp)
                                            )
                                        }
                                    }
                                }

                                composable(
                                    route = Routes.DETAIL,
                                    arguments = listOf(navArgument("lutId") { type = NavType.StringType })
                                ) { entry ->
                                    val lutId = entry.arguments?.getString("lutId")
                                    val item = allLuts.find { it.id == lutId }
                                    if (item != null) {
                                        val similar = remember(allLuts, item.id) {
                                            allLuts.filter { it.id != item.id && !it.isHidden && it.category == item.category }.take(6)
                                        }
                                        DetailScreen(
                                            item = item,
                                            similarLuts = similar,
                                            folders = folders,
                                            isIndonesian = isIndonesian,
                                            strings = strings,
                                            previewEngine = vm.previewEngine,
                                            lutProvider = { vm.loadCubeLut(it) },
                                            onBack = { navController.popBackStack() },
                                            onToggleFavorite = { vm.toggleFavorite(it) },
                                            onDownload = { l, pct -> vm.downloadLut(l, pct) },
                                            onCancelDownload = { vm.cancelDownload(it) },
                                            onShareSmoothCam = { l, pct ->
                                                vm.shareToSmoothCam(context, l, pct, strings.smoothCamSheetTitle)
                                            },
                                            onExportSaf = { uri, l, pct -> vm.exportLutToSaf(context, uri, l, pct) },
                                            onOpenInStudio = { id ->
                                                vm.openLutInStudio(id)
                                                navController.navigate(Routes.STUDIO)
                                            },
                                            onOpenSimilar = { id ->
                                                vm.markViewed(id)
                                                navController.navigate(Routes.detail(id))
                                            },
                                            onToggleFolderMembership = { folder, id -> vm.toggleLutInFolder(folder, id) },
                                            allLuts = allLuts,
                                            onSaveGeneratedLut = vm::saveGeneratedCubeLut
                                        )
                                    }
                                }

                                composable(Routes.STUDIO) {
                                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                                        EditorHubScreen(
                                            allLuts = allLuts,
                                            selectedLutIds = studioLutIds,
                                            intensity = studioIntensity,
                                            pickedPhotoUri = studioPhotoUri,
                                            pickedVideoUri = studioVideoUri,
                                            references = references,
                                            isIndonesian = isIndonesian,
                                            isExporting = editorAdjustState.isExporting,
                                            previewEngine = vm.previewEngine,
                                            lutProvider = { vm.loadCubeLut(it) },
                                            loadUserBitmap = { uri, w -> vm.loadUserBitmap(context, uri, w) },
                                            loadReferenceBitmap = { vm.loadReferenceBitmap(it) },
                                            onPhotoPicked = vm::setStudioPhoto,
                                            onVideoPicked = vm::setStudioVideo,
                                            onImportLutUri = { uri ->
                                                vm.importLutFromUri(uri, uri.lastPathSegment ?: "imported.cube")
                                            },
                                            onIntensityChange = vm::setStudioIntensity,
                                            onApplyLutItem = { vm.openLutInStudio(it.id) },
                                            onToggleFavorite = { vm.toggleFavorite(it) },
                                            onOpenLutDetail = { id ->
                                                vm.markViewed(id)
                                                selectedDetailLutId = id
                                                navController.navigate(Routes.detail(id))
                                            },
                                            onSyncAdjustmentsToVm = { newAdj ->
                                                vm.updateEditorAdjustments { newAdj }
                                            },
                                            onSaveGeneratedLut = vm::saveGeneratedCubeLut,
                                            onImportReference = vm::importReferencePhoto,
                                            onDeleteReference = vm::deleteReferencePhoto,
                                            onSaveCollage = { bmp, names -> vm.saveMultiLutCollage(context, bmp, names) },
                                            onExportPhoto = { options, shareAfter, lut ->
                                                vm.exportEditorPhoto(
                                                    context = context,
                                                    photoUri = studioPhotoUri,
                                                    sampleScene = studioSampleScene,
                                                    item = lut,
                                                    intensity = studioIntensity.toInt(),
                                                    options = options,
                                                    shareAfter = shareAfter,
                                                    chooserTitle = if (isIndonesian) "Bagikan Foto" else "Share Photo"
                                                )
                                            },
                                            onCancelExport = vm::cancelExport,
                                            onSaveCustomLut = { name, category, gridSize, baseLut ->
                                                vm.saveEditorAsCubeLut(
                                                    name = name,
                                                    category = category,
                                                    gridSize = gridSize,
                                                    baseLutItem = baseLut,
                                                    intensity = studioIntensity
                                                )
                                            },
                                            initialMode = pendingEditorLaunchMode,
                                            onModeChanged = {
                                                editorHubMode = it
                                                if (it == EditorHubMode.HUB) pendingEditorLaunchMode = EditorHubMode.HUB
                                            },
                                            contentPadding = PaddingValues(bottom = if (useNavRail) 24.dp else 110.dp)
                                        )
                                    }
                                }

                                composable(Routes.CREATOR) {
                                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                                        CreatorScreen(
                                            state = creatorState,
                                            isIndonesian = isIndonesian,
                                            strings = strings,
                                            previewEngine = vm.previewEngine,
                                            onUpdateRecipe = vm::updateCreatorRecipe,
                                            onUndo = vm::creatorUndo,
                                            onRedo = vm::creatorRedo,
                                            onReset = vm::creatorReset,
                                            onNameChange = vm::setCreatorName,
                                            onCategoryChange = vm::setCreatorCategory,
                                            onSampleSceneChange = vm::setCreatorSampleScene,
                                            onSaveLut = vm::saveCreatorLut,
                                            onBack = { navController.popBackStack() },
                                            contentPadding = PaddingValues(bottom = if (useNavRail) 28.dp else 110.dp)
                                        )
                                    }
                                }

                                composable(Routes.COLLECTION) {
                                    val visibleForPane = remember(allLuts) { allLuts.filter { !it.isHidden } }
                                    val activeDetailItem = remember(visibleForPane, selectedDetailLutId) {
                                        visibleForPane.find { it.id == selectedDetailLutId } ?: visibleForPane.firstOrNull()
                                    }
                                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                                        if (windowInfo.useListDetail && activeDetailItem != null) {
                                            Row(modifier = Modifier.fillMaxSize()) {
                                                Box(modifier = Modifier.weight(1.05f).fillMaxSize()) {
                                                    CollectionScreen(
                                                        allLuts = allLuts,
                                                        folders = folders,
                                                        isIndonesian = isIndonesian,
                                                        strings = strings,
                                                        previewEngine = vm.previewEngine,
                                                        lutProvider = { vm.loadCubeLut(it) },
                                                        onOpenLut = { id ->
                                                            vm.markViewed(id)
                                                            selectedDetailLutId = id
                                                        },
                                                        onToggleFavorite = { vm.toggleFavorite(it) },
                                                        onDownload = { vm.downloadLut(it, it.recommendedIntensity) },
                                                        onCancelDownload = { vm.cancelDownload(it) },
                                                        onImportUri = vm::importLutFromUri,
                                                        onExportZip = vm::downloadBatchZip,
                                                        onCreateFolder = vm::createFolder,
                                                        onDeleteFolder = vm::deleteFolder,
                                                        references = references,
                                                        onImportReference = vm::importReferencePhoto,
                                                        onDeleteReference = vm::deleteReferencePhoto,
                                                        loadReferenceBitmap = { vm.loadReferenceBitmap(it) },
                                                        onSaveGeneratedLut = vm::saveGeneratedCubeLut,
                                                        onOpenColorMatch = { ref ->
                                                            vm.openColorMatchWithReference(ref)
                                                            navController.navigate(Routes.STUDIO)
                                                        },
                                                        contentPadding = PaddingValues(bottom = 28.dp)
                                                    )
                                                }
                                                VerticalDivider(thickness = 1.dp, color = Color(0x180E1530))
                                                val similar = remember(allLuts, activeDetailItem.id) {
                                                    allLuts.filter { it.id != activeDetailItem.id && !it.isHidden && it.category == activeDetailItem.category }.take(6)
                                                }
                                                Box(modifier = Modifier.weight(0.95f).fillMaxSize()) {
                                                    DetailScreen(
                                                        item = activeDetailItem,
                                                        similarLuts = similar,
                                                        folders = folders,
                                                        isIndonesian = isIndonesian,
                                                        strings = strings,
                                                        previewEngine = vm.previewEngine,
                                                        lutProvider = { vm.loadCubeLut(it) },
                                                        onBack = { selectedDetailLutId = null },
                                                        onToggleFavorite = { vm.toggleFavorite(it) },
                                                        onDownload = { l, pct -> vm.downloadLut(l, pct) },
                                                        onCancelDownload = { vm.cancelDownload(it) },
                                                        onShareSmoothCam = { l, pct ->
                                                            vm.shareToSmoothCam(context, l, pct, strings.smoothCamSheetTitle)
                                                        },
                                                        onExportSaf = { uri, l, pct -> vm.exportLutToSaf(context, uri, l, pct) },
                                                        onOpenInStudio = { id ->
                                                            vm.openLutInStudio(id)
                                                            navController.navigate(Routes.STUDIO)
                                                        },
                                                        onOpenSimilar = { id ->
                                                            vm.markViewed(id)
                                                            selectedDetailLutId = id
                                                        },
                                                        onToggleFolderMembership = { folder, id -> vm.toggleLutInFolder(folder, id) },
                                                        allLuts = allLuts,
                                                        onSaveGeneratedLut = vm::saveGeneratedCubeLut,
                                                        embeddedInPane = true
                                                    )
                                                }
                                            }
                                        } else {
                                            CollectionScreen(
                                                allLuts = allLuts,
                                                folders = folders,
                                                isIndonesian = isIndonesian,
                                                strings = strings,
                                                previewEngine = vm.previewEngine,
                                                lutProvider = { vm.loadCubeLut(it) },
                                                onOpenLut = { id ->
                                                    vm.markViewed(id)
                                                    selectedDetailLutId = id
                                                    navController.navigate(Routes.detail(id))
                                                },
                                                onToggleFavorite = { vm.toggleFavorite(it) },
                                                onDownload = { vm.downloadLut(it, it.recommendedIntensity) },
                                                onCancelDownload = { vm.cancelDownload(it) },
                                                onImportUri = vm::importLutFromUri,
                                                onExportZip = vm::downloadBatchZip,
                                                onCreateFolder = vm::createFolder,
                                                onDeleteFolder = vm::deleteFolder,
                                                references = references,
                                                onImportReference = vm::importReferencePhoto,
                                                onDeleteReference = vm::deleteReferencePhoto,
                                                loadReferenceBitmap = { vm.loadReferenceBitmap(it) },
                                                onSaveGeneratedLut = vm::saveGeneratedCubeLut,
                                                onOpenColorMatch = { ref ->
                                                    vm.openColorMatchWithReference(ref)
                                                    navController.navigate(Routes.STUDIO)
                                                },
                                                contentPadding = PaddingValues(bottom = if (useNavRail) 28.dp else 110.dp)
                                            )
                                        }
                                    }
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        prefs = prefs,
                                        cacheSizeBytes = cacheSizeBytes,
                                        strings = strings,
                                        adminSession = adminSession,
                                        onBack = { navController.popBackStack() },
                                        onThemeModeChange = { mode -> switchTheme(mode == AppThemeMode.DARK) },
                                        onLanguageChange = vm::setLanguage,
                                        onGlassModeChange = vm::setGlassMode,
                                        onReduceMotionChange = vm::setReduceMotion,
                                        onHighQualityChange = vm::setHighQualityPreview,
                                        onExportFolderPicked = { uri, label -> vm.setExportFolder(uri.toString(), label) },
                                        onClearCache = vm::clearPreviewCache,
                                        onVerifyAdminCode = vm::verifyAdminCode,
                                        onClearAdminError = vm::clearAdminError,
                                        onOpenAdminPanel = { navController.navigate(Routes.ADMIN) },
                                        showBackButton = false,
                                        contentPadding = PaddingValues(
                                            start = windowInfo.horizontalPadding,
                                            end = windowInfo.horizontalPadding,
                                            top = 12.dp,
                                            bottom = if (useNavRail) 28.dp else 110.dp
                                        )
                                    )
                                }

                                composable(Routes.ADMIN) {
                                    AdminPanelScreen(
                                        allLuts = allLuts,
                                        adminSession = adminSession,
                                        cloudSyncState = cloudSyncState,
                                        previewEngine = vm.previewEngine,
                                        lutProvider = { vm.loadCubeLut(it) },
                                        isIndonesian = isIndonesian,
                                        strings = strings,
                                        onBack = { navController.popBackStack() },
                                        onLockAdmin = vm::lockAdminSession,
                                        onRefreshSync = { vm.refreshCloudSync(notify = true) },
                                        onSignInGoogle = { vm.signInAdminGoogle(context) },
                                        onSignOutGoogle = { vm.signOutAdminGoogle(context) },
                                        onSaveLut = vm::adminSaveLut,
                                        onPublishToCloud = vm::adminPublishToCloud,
                                        onToggleHidden = vm::adminToggleHidden,
                                        onDeleteLut = vm::adminDeleteLut
                                    )
                                }
                            }

                            if (showChrome && !useNavRail) {
                                FloatingGlassBottomBar(
                                    items = topLevelTabs,
                                    selectedRoute = currentRoute,
                                    onSelect = { route ->
                                        navController.navigate(route) {
                                            popUpTo(Routes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
                if (showLensSplash) {
                    LensOpeningSplashOverlay(
                        isFirstLaunch = splashIsFirstLaunch,
                        reduceMotion = bootFlags.reduceMotion || prefs.reduceMotion,
                        appName = strings.appName,
                        onFinished = {
                            if (showLensSplash) {
                                showLensSplash = false
                                if (splashIsFirstLaunch) {
                                    vm.markSplashIntroSeen()
                                }
                            }
                        }
                    )
                }
                }
            }
        }
    }
    }
}
