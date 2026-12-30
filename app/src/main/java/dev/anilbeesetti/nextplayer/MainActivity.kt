package dev.anilbeesetti.nextplayer

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.service.system.SystemService
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.LocalTopLevelBottomBarVisibleSetter
import dev.anilbeesetti.nextplayer.core.ui.components.LocalTopLevelFabSetter
import dev.anilbeesetti.nextplayer.core.ui.components.TopLevelFabState
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.service.EXTRA_EXPAND_MINI_PLAYER
import dev.anilbeesetti.nextplayer.feature.player.ui.MiniAudioTrack
import dev.anilbeesetti.nextplayer.feature.player.ui.MiniPlayer
import dev.anilbeesetti.nextplayer.feature.player.ui.MiniPlayerFullOverlay
import dev.anilbeesetti.nextplayer.feature.player.ui.ProvideAudioPlaybackController
import dev.anilbeesetti.nextplayer.feature.player.ui.rememberAudioQueuePlayer
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.feature.videopicker.navigation.MediaPickerRoute
import dev.anilbeesetti.nextplayer.navigation.AudioPlaybackPersistenceEffect
import dev.anilbeesetti.nextplayer.navigation.NextNavigationBar
import dev.anilbeesetti.nextplayer.navigation.NextNavigationRail
import dev.anilbeesetti.nextplayer.navigation.TopLevelDestination
import dev.anilbeesetti.nextplayer.navigation.TopLevelNavState
import dev.anilbeesetti.nextplayer.navigation.audioNavGraph
import dev.anilbeesetti.nextplayer.navigation.mediaNavGraph
import dev.anilbeesetti.nextplayer.navigation.moreNavGraph
import dev.anilbeesetti.nextplayer.navigation.navigationTransition
import dev.anilbeesetti.nextplayer.navigation.navigationTransitionModifier
import dev.anilbeesetti.nextplayer.navigation.networkNavGraph
import dev.anilbeesetti.nextplayer.navigation.openPlaylist
import dev.anilbeesetti.nextplayer.navigation.playlistNavGraph
import dev.anilbeesetti.nextplayer.navigation.rememberTopLevelNavState
import dev.anilbeesetti.nextplayer.navigation.settingsNavGraph
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : FragmentActivity() {

    private val mediaOperationsService: MediaOperationsService by inject()

    private val systemService: SystemService by inject()

    private val playlistRepository: PlaylistRepository by inject()

    private val viewModel: MainViewModel by viewModel()

    private var pendingPlaylistId by mutableStateOf<Long?>(value = null)
    private var pendingExpandMiniPlayer by mutableStateOf(value = false)
    private var darkSystemBars = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingPlaylistId = PlaylistShortcut.playlistId(intent = intent)
        if (intent.getBooleanExtra(EXTRA_EXPAND_MINI_PLAYER, false)) {
            pendingExpandMiniPlayer = true
        }
    }

    @OptIn(ExperimentalPermissionsApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingPlaylistId = PlaylistShortcut.playlistId(intent = intent)
            if (intent.getBooleanExtra(EXTRA_EXPAND_MINI_PLAYER, false)) {
                pendingExpandMiniPlayer = true
            }
        }
        systemService.initialize(activity = this@MainActivity)
        mediaOperationsService.initialize(activity = this@MainActivity)

        installSplashScreen().setKeepOnScreenCondition {
            viewModel.state.value is MainActivityUiState.Loading
        }

        darkSystemBars = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
                detectDarkMode = { darkSystemBars },
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
                detectDarkMode = { darkSystemBars },
            ),
        )

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val liquidGlass = shouldUseLiquidGlass(state = state)
            val shouldUseDarkTheme = liquidGlass || shouldUseDarkTheme(state = state)

            LaunchedEffect(key1 = shouldUseDarkTheme) {
                darkSystemBars = shouldUseDarkTheme
                WindowCompat.getInsetsController(
                    window,
                    window.decorView,
                ).apply {
                    isAppearanceLightStatusBars = !shouldUseDarkTheme
                    isAppearanceLightNavigationBars = !shouldUseDarkTheme
                }
            }

            NextPlayerTheme(
                darkTheme = shouldUseDarkTheme,
                highContrastDarkTheme = shouldUseHighContrastDarkTheme(state = state),
                liquidGlassTheme = liquidGlass,
                liquidGlassAlpha = (state as? MainActivityUiState.Success)?.preferences?.liquidGlassAlpha ?: 0.72f,
                dynamicColor = shouldUseDynamicTheming(state = state),
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    val context = LocalContext.current
                    val lifecycleOwner = LocalLifecycleOwner.current
                    var hasAllFilesAccess by remember {
                        mutableStateOf(
                            Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
                                Environment.isExternalStorageManager(),
                        )
                    }
                    var dismissedAllFilesPrompt by rememberSaveable { mutableStateOf(false) }

                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                hasAllFilesAccess = Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
                                    Environment.isExternalStorageManager()
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        !hasAllFilesAccess &&
                        !dismissedAllFilesPrompt
                    ) {
                        AlertDialog(
                            onDismissRequest = { dismissedAllFilesPrompt = true },
                            title = { Text(stringResource(coreUiR.string.all_files_access_title)) },
                            text = { Text(stringResource(coreUiR.string.all_files_access_message)) },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}"),
                                        )
                                        runCatching { context.startActivity(intent) }
                                            .onFailure {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                                                )
                                            }
                                    },
                                ) {
                                    Text(stringResource(coreUiR.string.all_files_access_open_settings))
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { dismissedAllFilesPrompt = true }) {
                                    Text(stringResource(coreUiR.string.cancel))
                                }
                            },
                        )
                    }

                    val prefs = (state as? MainActivityUiState.Success)?.preferences
                    val navState = rememberTopLevelNavState(
                        tabOrder = prefs?.tabOrder.orEmpty(),
                        hiddenTabs = prefs?.hiddenTabs.orEmpty(),
                    )

                    LaunchedEffect(key1 = pendingPlaylistId) {
                        pendingPlaylistId?.let { playlistId ->
                            navState.openPlaylist(playlistId = playlistId)
                            pendingPlaylistId = null
                        }
                    }

                    val mediaStack = navState.backStacks.getValue(TopLevelDestination.MEDIA.route)
                    val audioStack = navState.backStacks.getValue(TopLevelDestination.AUDIO.route)

                    var restoredLastTab by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(prefs) {
                        val loaded = prefs ?: return@LaunchedEffect
                        if (!restoredLastTab) {
                            restoredLastTab = true
                            val targetDest = navState.destinations.firstOrNull {
                                it.name == loaded.lastTopLevelTab
                            }
                            if (targetDest != null && navState.topLevelRoute != targetDest.route) {
                                navState.switchTo(targetDest.route)
                            }
                        }
                    }
                    LaunchedEffect(navState.selectedIndex, restoredLastTab) {
                        if (!restoredLastTab) return@LaunchedEffect
                        val currentDest = navState.destinations.getOrNull(navState.selectedIndex) ?: return@LaunchedEffect
                        if (prefs?.lastTopLevelTab != currentDest.name) {
                            viewModel.updateLastTopLevelTab(currentDest.name)
                        }
                    }

                    var restoredLastVideoFolder by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(prefs) {
                        val loaded = prefs ?: return@LaunchedEffect
                        if (!restoredLastVideoFolder) {
                            restoredLastVideoFolder = true
                            val savedFolder = loaded.lastVideoFolderPath
                            if (!savedFolder.isNullOrBlank() && mediaStack.size == 1) {
                                mediaStack.add(MediaPickerRoute(folderId = savedFolder))
                            }
                        }
                    }
                    val currentMediaKey = mediaStack.lastOrNull()
                    LaunchedEffect(currentMediaKey, restoredLastVideoFolder) {
                        if (!restoredLastVideoFolder) return@LaunchedEffect
                        val route = currentMediaKey as? MediaPickerRoute ?: return@LaunchedEffect
                        if (prefs?.lastVideoFolderPath != route.folderId) {
                            viewModel.updateLastVideoFolderPath(route.folderId)
                        }
                    }
                    val playlistStack = navState.backStacks.getValue(
                        TopLevelDestination.PLAYLISTS.route,
                    )
                    val networkStack = navState.backStacks.getValue(
                        TopLevelDestination.NETWORK.route,
                    )
                    val moreStack = navState.backStacks.getValue(TopLevelDestination.MORE.route)

                    val playAudioQueue = rememberAudioQueuePlayer()
                    val appCoroutineScope = rememberCoroutineScope()
                    val provider = entryProvider {
                        mediaNavGraph(
                            context = this@MainActivity,
                            backStack = mediaStack,
                        )
                        audioNavGraph(
                            context = this@MainActivity,
                            backStack = audioStack,
                        )
                        playlistNavGraph(
                            context = this@MainActivity,
                            backStack = playlistStack,
                            onPlayAudioPlaylist = { playlistId, startUri, itemId ->
                                val uriStr = startUri.toString()
                                val mime = runCatching { contentResolver.getType(startUri) }.getOrNull()
                                val isAudio = uriStr.contains("/audio/") ||
                                    mime?.startsWith("audio/") == true ||
                                    uriStr.substringBefore('?').substringAfterLast('.', "").lowercase() in setOf(
                                        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "amr",
                                    )
                                if (isAudio) {
                                    appCoroutineScope.launch {
                                        val record = playlistRepository.observePlaylist(playlistId).firstOrNull()
                                        val items = record?.items.orEmpty()
                                        if (items.isNotEmpty()) {
                                            val startIndex = items.indexOfFirst { it.id == itemId }.coerceAtLeast(0)
                                            val tracks = items.map { rec ->
                                                val rawTitle = rec.title?.takeIf { it.isNotBlank() }
                                                    ?: Uri.parse(rec.uri).lastPathSegment.orEmpty()
                                                val parts = rawTitle.split(" — ", limit = 2)
                                                MiniAudioTrack(
                                                    uri = Uri.parse(rec.uri),
                                                    title = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: rawTitle,
                                                    artist = parts.getOrNull(1).orEmpty(),
                                                )
                                            }
                                            playAudioQueue(tracks, startIndex)
                                        } else {
                                            playAudioQueue(
                                                listOf(MiniAudioTrack(startUri, startUri.lastPathSegment.orEmpty(), "")),
                                                0,
                                            )
                                        }
                                    }
                                    true
                                } else {
                                    false
                                }
                            },
                        )
                        networkNavGraph(
                            context = this@MainActivity,
                            backStack = networkStack,
                        )
                        moreNavGraph(
                            context = this@MainActivity,
                            backStack = moreStack,
                        )
                        settingsNavGraph(backStack = navState.currentStack)
                    }

                    val topLevelFabStates =
                        remember { mutableStateMapOf<String, TopLevelFabState>() }
                    var showTopLevelBottomBar by remember { mutableStateOf(value = true) }
                    NavigationLayout(
                        state = navState,
                        fabStates = topLevelFabStates,
                        showBottomBar = showTopLevelBottomBar,
                        expandAudioPlayer = pendingExpandMiniPlayer,
                        onExpandAudioPlayerConsumed = { pendingExpandMiniPlayer = false },
                    ) { layoutPaddingValues ->
                        val railPadding = layoutPaddingValues.calculateStartPadding(
                            LocalLayoutDirection.current,
                        )
                        val navigationInsetsDecorator = remember(
                            navState,
                            railPadding,
                        ) {
                            NavEntryDecorator<NavKey> { entry ->
                                // Reserve rail space per entry without resizing the animated display.
                                Box(
                                    navState.navigationTransitionModifier(entry).thenIf(
                                        navState.topLevelContentKeys.contains(entry.contentKey),
                                    ) {
                                        padding(start = railPadding)
                                            .consumeWindowInsets(
                                                WindowInsets.displayCutout.only(
                                                    WindowInsetsSides.Start,
                                                ),
                                            )
                                    },
                                ) { entry.Content() }
                            }
                        }
                        val pagerState = rememberPagerState(
                            initialPage = navState.selectedIndex.coerceIn(
                                0,
                                (navState.destinations.size - 1).coerceAtLeast(0),
                            ),
                            pageCount = { navState.destinations.size },
                        )
                        LaunchedEffect(navState.selectedIndex, navState.destinations.size) {
                            val target = navState.selectedIndex.coerceIn(
                                0,
                                (navState.destinations.size - 1).coerceAtLeast(0),
                            )
                            if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
                                pagerState.animateScrollToPage(target)
                            }
                        }
                        LaunchedEffect(pagerState, navState.destinations) {
                            snapshotFlow { pagerState.settledPage }
                                .distinctUntilChanged()
                                .collect { page ->
                                    if (page in navState.destinations.indices && navState.selectedIndex != page) {
                                        navState.switchTo(navState.destinations[page].route)
                                    }
                                }
                        }
                        val isTv = LocalContext.current.isTelevision
                        val canSwipeTabs = !isTv && navState.currentStack.size == 1 && showTopLevelBottomBar

                        CompositionLocalProvider(
                            LocalNavigationBottomPadding provides
                                layoutPaddingValues.calculateBottomPadding(),
                            LocalTopLevelBottomBarVisibleSetter provides
                                { showTopLevelBottomBar = it },
                            LocalTopLevelFabSetter provides { key, state ->
                                if (state == null) {
                                    topLevelFabStates.remove(key = key)
                                } else {
                                    topLevelFabStates[key] = state
                                }
                            },
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = canSwipeTabs,
                                beyondViewportPageCount = 1,
                                key = { navState.destinations[it].route.toString() },
                                modifier = Modifier.fillMaxSize(),
                            ) { pageIndex ->
                                val dest = navState.destinations[pageIndex]
                                NavDisplay(
                                    entries = navState.rememberEntriesFor(
                                        route = dest.route,
                                        entryProvider = provider,
                                        entryDecorator = navigationInsetsDecorator,
                                    ),
                                    onBack = { navState.goBack() },
                                    transitionSpec = {
                                        navState.navigationTransition(
                                            initialState = initialState,
                                            targetState = targetState,
                                        )
                                    },
                                    popTransitionSpec = {
                                        navState.navigationTransition(
                                            initialState = initialState,
                                            targetState = targetState,
                                        )
                                    },
                                    predictivePopTransitionSpec = {
                                        navState.navigationTransition(
                                            initialState = initialState,
                                            targetState = targetState,
                                            isPredictive = true,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NavigationLayout(
    modifier: Modifier = Modifier,
    state: TopLevelNavState,
    fabStates: SnapshotStateMap<String, TopLevelFabState>,
    showBottomBar: Boolean,
    expandAudioPlayer: Boolean = false,
    onExpandAudioPlayerConsumed: () -> Unit = {},
    windowSizeClass: WindowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass,
    content: @Composable (PaddingValues) -> Unit,
) {
    val isTv = LocalContext.current.isTelevision
    val density = LocalDensity.current
    var railWidth by remember(density) { mutableStateOf(0.dp) }
    val contentFocusRequester = remember { FocusRequester() }
    val fabFocusRequester = remember { FocusRequester() }
    val isWideScreen = windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )
    val showNavRail = false
    val showNavigation =
        state.currentStack.lastOrNull()?.let { state.topLevelContentKeys.contains(element = it) } ==
            true
    val selectedFabState = state.destinations[state.selectedIndex].fabKey?.let(
        block = fabStates::get,
    )
    var displayedFabState by remember { mutableStateOf<TopLevelFabState?>(value = null) }
    LaunchedEffect(key1 = selectedFabState) { selectedFabState?.let { displayedFabState = it } }
    var isBottomBarCompact by remember { mutableStateOf(false) }
    var showFullAudioPlayer by remember { mutableStateOf(false) }
    LaunchedEffect(expandAudioPlayer) {
        if (expandAudioPlayer) {
            showFullAudioPlayer = true
            onExpandAudioPlayerConsumed()
        }
    }
    LaunchedEffect(state.topLevelRoute) { isBottomBarCompact = false }
    val navScrollConnection = remember {
        var accumulatedDelta = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy == 0f) return Offset.Zero
                if ((dy < 0f && accumulatedDelta > 0f) || (dy > 0f && accumulatedDelta < 0f)) {
                    accumulatedDelta = 0f
                }
                accumulatedDelta += dy
                if (accumulatedDelta < -48f) {
                    isBottomBarCompact = true
                    accumulatedDelta = 0f
                } else if (accumulatedDelta > 48f) {
                    isBottomBarCompact = false
                    accumulatedDelta = 0f
                }
                return Offset.Zero
            }
        }
    }

    ProvideAudioPlaybackController {
        AudioPlaybackPersistenceEffect()
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = modifier,
            bottomBar = {
                val navBarVisible = showNavigation && showBottomBar
                val miniPlayerNavInset by animateDpAsState(
                    targetValue = if (navBarVisible) {
                        0.dp
                    } else {
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    },
                    animationSpec = tween(240, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                    label = "miniPlayerNavInset",
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MiniPlayer(
                        modifier = Modifier
                            .thenIf(condition = isWideScreen) { widthIn(max = 680.dp) }
                            .padding(bottom = miniPlayerNavInset),
                        onOpenFullPlayer = { showFullAudioPlayer = true },
                    )
                    AnimatedVisibility(
                        visible = navBarVisible,
                        enter = fadeIn(tween(220, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) +
                            expandVertically(
                                animationSpec = tween(260, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                                expandFrom = Alignment.Top,
                            ) +
                            slideInVertically(tween(260, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) { it / 2 },
                        exit = fadeOut(tween(180)) +
                            shrinkVertically(
                                animationSpec = tween(220, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                                shrinkTowards = Alignment.Top,
                            ) +
                            slideOutVertically(tween(220, easing = FastOutLinearInEasing)) { it / 2 },
                    ) {
                        Box(
                            modifier = Modifier.thenIf(condition = isWideScreen) {
                                widthIn(max = 560.dp)
                            },
                        ) {
                            NextNavigationBar(
                                state = state,
                                fabState = displayedFabState,
                                contentFocusRequester = contentFocusRequester,
                                fabFocusRequester = fabFocusRequester,
                                showFabOnly = false,
                                isCompact = isBottomBarCompact,
                            )
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentWindowInsets = WindowInsets(0.dp),
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nestedScroll(navScrollConnection)
                        .thenIf(condition = isTv) {
                            // The FAB sits outside screen content, whose full-height focus groups
                            // overlap it. Enter the content explicitly instead of searching the rail.
                            focusRequester(focusRequester = contentFocusRequester)
                                .focusProperties {
                                    onExit = {
                                        if (requestedFocusDirection == FocusDirection.Down &&
                                            showNavigation && showBottomBar &&
                                            displayedFabState != null
                                        ) {
                                            fabFocusRequester.requestFocus()
                                        }
                                    }
                                }
                                .focusGroup()
                        },
                ) {
                    content(
                        PaddingValues(
                            start = if (showNavRail) railWidth else 0.dp,
                            bottom = it.calculateBottomPadding(),
                        ),
                    )
                }
            },
        )
        AnimatedVisibility(
            visible = showNavRail && showNavigation,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
        ) {
            NextNavigationRail(
                state = state,
                modifier = Modifier.onSizeChanged {
                    railWidth =
                        with(receiver = density) { it.width.toDp() }
                },
            )
        }
        MiniPlayerFullOverlay(
            visible = showFullAudioPlayer,
            onDismiss = { showFullAudioPlayer = false },
        )
    }
    }
}

/**
 * Returns `true` if dark theme should be used, as a function of the [state] and the
 * current system context.
 */
@Composable
fun shouldUseDarkTheme(state: MainActivityUiState): Boolean = when (state) {
    MainActivityUiState.Loading -> isSystemInDarkTheme()

    is MainActivityUiState.Success -> when (state.preferences.themeConfig) {
        ThemeConfig.SYSTEM -> isSystemInDarkTheme()
        ThemeConfig.OFF -> false
        ThemeConfig.ON -> true
    }
}

@Composable
fun shouldUseHighContrastDarkTheme(state: MainActivityUiState): Boolean = when (state) {
    MainActivityUiState.Loading -> false
    is MainActivityUiState.Success -> state.preferences.useHighContrastDarkTheme
}

/**
 * Returns `true` if the dynamic color is disabled, as a function of the [state].
 */
@Composable
fun shouldUseDynamicTheming(state: MainActivityUiState): Boolean = when (state) {
    MainActivityUiState.Loading -> false
    is MainActivityUiState.Success -> state.preferences.useDynamicColors
}

@Composable
fun shouldUseLiquidGlass(state: MainActivityUiState): Boolean = when (state) {
    MainActivityUiState.Loading -> false
    is MainActivityUiState.Success -> state.preferences.useLiquidGlass
}
