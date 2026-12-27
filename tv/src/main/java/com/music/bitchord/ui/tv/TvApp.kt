package com.music.bitchord.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.session.MediaController
import com.music.bitchord.ui.components.continueWith
import com.music.bitchord.R
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.TvPerf
import com.music.bitchord.data.settings.TvPlayerStyle
import com.music.bitchord.data.settings.TvPrefs
import com.music.bitchord.data.settings.TvSettings
import com.music.bitchord.playback.SleepTimer
import com.music.bitchord.playback.toggleShuffle
import com.music.bitchord.ui.tv.components.TvAmbient
import com.music.bitchord.ui.tv.components.TvIntro
import com.music.bitchord.ui.tv.components.tvRim
import com.music.bitchord.ui.components.FhIntro
import com.music.bitchord.ui.components.behindIntro
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.tv.components.TvSky
import com.music.bitchord.ui.tv.components.clockPattern
import com.music.bitchord.ui.tv.components.rememberClock
import com.music.bitchord.ui.tv.theme.TvLook
import com.music.bitchord.ui.tv.theme.TvType
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.tv.components.LocalTvChrome
import com.music.bitchord.ui.tv.components.TvArtwork
import com.music.bitchord.ui.tv.components.TvChrome
import com.music.bitchord.ui.tv.components.TvTabIcon
import com.music.bitchord.ui.tv.components.TvTabPill
import com.music.bitchord.ui.tv.components.rememberDominantCardColor
import com.music.bitchord.ui.tv.components.tvClick
import com.music.bitchord.ui.tv.components.tvLift
import com.music.bitchord.ui.tv.dialogs.TvAccountDialog
import com.music.bitchord.ui.tv.dialogs.TvUpdateDialog
import com.music.bitchord.ui.tv.player.TvNowPlayingScreen
import com.music.bitchord.ui.tv.screens.TvDetailScreen
import com.music.bitchord.ui.tv.screens.TvExploreScreen
import com.music.bitchord.ui.tv.screens.TvHomeScreen
import com.music.bitchord.ui.tv.screens.TvLibraryScreen
import com.music.bitchord.ui.tv.screens.TvSearchScreen
import com.music.bitchord.ui.tv.screens.TvSettingsScreen
import com.music.bitchord.ui.tv.theme.TvGlass
import com.music.bitchord.ui.tv.theme.TvThemeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The tabs of the top bar. Now Playing is a tab too, but it opens the player rather than a page. */
enum class TvDestination(val label: String) {
    HOME("Główna"),
    EXPLORE("Odkrywaj"),
    LIBRARY("Biblioteka"),
    SEARCH("Szukaj"),
    SETTINGS("Ustawienia"),
    ;

    val icon: androidx.compose.ui.graphics.vector.ImageVector
        get() = when (this) {
            HOME -> BitChordIcons.Home
            EXPLORE -> BitChordIcons.TabExplore
            LIBRARY -> BitChordIcons.TabLibrary
            SEARCH -> Icons.Rounded.Search
            SETTINGS -> Icons.Rounded.Settings
        }
}

/** A pushed album, playlist or artist page. */
data class TvDetailRoute(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val type: BrowseType,
)

typealias TvOpenDetail = (browseId: String, title: String, subtitle: String, thumbnailUrl: String?, type: BrowseType) -> Unit

@Composable
fun TvApp(
    viewModel: MainViewModel,
    mediaController: MediaController?,
    playerState: PlayerState,
    modifier: Modifier = Modifier,
) {
    val setupVersionCompleted by TvSettings.tvSetupVersionCompleted.collectAsState()
    var isRunningSetup by remember(setupVersionCompleted) { mutableStateOf(setupVersionCompleted == 0) }
    var isNowPlayingOpen by remember { mutableStateOf(false) }
    val googleAccounts by viewModel.googleAccounts.collectAsState()
    val activeAccountId by viewModel.activeAccountId.collectAsState()
    val activeProfileId by viewModel.activeProfileId.collectAsState()

    val initialProfileLocked = remember {
        val profId = viewModel.activeProfileId.value
            ?: viewModel.googleAccounts.value.firstOrNull { it.accountId == viewModel.activeAccountId.value }
                ?.let { acc ->
                    if (acc.profiles.isNotEmpty()) {
                        acc.profiles.firstOrNull { !it.isBrandAccount }?.profileId
                            ?: acc.profiles.firstOrNull()?.profileId
                    } else {
                        "default:${acc.accountId}"
                    }
                }
            ?: viewModel.googleAccounts.value.firstOrNull()?.let { acc ->
                if (acc.profiles.isNotEmpty()) {
                    acc.profiles.firstOrNull { !it.isBrandAccount }?.profileId
                        ?: acc.profiles.firstOrNull()?.profileId
                } else {
                    "default:${acc.accountId}"
                }
            }
        profId != null && TvSettings.isProfileLocked(profId)
    }

    var sessionAuthenticated by remember { mutableStateOf(!initialProfileLocked) }
    var showAccountDialog by remember { mutableStateOf(initialProfileLocked) }

    val currentActiveProfileId = remember(googleAccounts, activeAccountId, activeProfileId) {
        if (activeProfileId != null) {
            activeProfileId
        } else {
            val account = googleAccounts.firstOrNull { it.accountId == activeAccountId }
                ?: googleAccounts.firstOrNull()
            if (account != null) {
                if (account.profiles.isNotEmpty()) {
                    account.profiles.firstOrNull { !it.isBrandAccount }?.profileId
                        ?: account.profiles.firstOrNull()?.profileId
                } else {
                    "default:${account.accountId}"
                }
            } else {
                null
            }
        }
    }
    val isCurrentProfileLocked = currentActiveProfileId != null && TvSettings.isProfileLocked(currentActiveProfileId)

    LaunchedEffect(isCurrentProfileLocked) {
        if (isCurrentProfileLocked && !sessionAuthenticated) {
            showAccountDialog = true
        }
    }

    // Offered once per launch, and not over first-time setup. Settings'
    // "Software Update" row reopens it after it is dismissed.
    val update by viewModel.updateAvailable.collectAsState()
    var updateDismissed by remember { mutableStateOf(false) }

    val spatialAudio by TvSettings.spatialAudioEnabled.collectAsState()
    LaunchedEffect(spatialAudio) {
        com.music.bitchord.ui.tv.audio.TvSpatialAudioEngine.setEnabled(spatialAudio)
    }

    val signedIn by viewModel.signedIn.collectAsState()
    LaunchedEffect(signedIn) {
        if (!signedIn) {
            TvSettings.wipeAllPins()
        }
    }


    // Music from the last time plays on as the app opens, where that is wanted.
    var resumed by remember { mutableStateOf(false) }
    LaunchedEffect(mediaController) {
        val player = mediaController ?: return@LaunchedEffect
        if (resumed) return@LaunchedEffect
        resumed = true
        if (!TvPrefs.resume.value || player.isPlaying) return@LaunchedEffect
        // The saved queue is put back a moment after the player connects.
        repeat(20) {
            if (player.mediaItemCount > 0) {
                player.play()
                return@LaunchedEffect
            }
            delay(150)
        }
    }

    // The shared player reads these from the phone's settings.
    val blur = TvPerf.lyricsBlur
    LaunchedEffect(blur) { if (AppSettings.lyricsBlur.value != blur) AppSettings.setLyricsBlur(blur) }
    val frames = TvPerf.canvasFrames
    LaunchedEffect(frames) { com.music.bitchord.ui.player.CanvasPlaybackLimits.maxFrameRate = frames }

    TvResting(playerState)

    val continuing = androidx.compose.runtime.rememberCoroutineScope()
    var introShown by remember { mutableStateOf(true) }
    val split = remember { TvPrefs.intro.value == "split" }
    val opened = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .tvCanvas(playerState.song?.thumbnailUrl),
    ) {
        TvSky(paused = TvRemote.ambient || (isNowPlayingOpen && TvSettings.tvPlayerStyle.collectAsState().value != TvPlayerStyle.PAGES))
        AnimatedContent(
            targetState = isRunningSetup,
            transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(160))) },
            label = "tvAppView",
            modifier = Modifier.fillMaxSize().then(
                if (!introShown || !split || !TvPerf.lively) Modifier else Modifier.graphicsLayer {
                    scaleX = behindIntro(opened.floatValue)
                    scaleY = scaleX
                },
            ),
        ) { setup ->
            if (setup) {
                com.music.bitchord.ui.tv.onboarding.TvSetupScreen(
                    viewModel = viewModel,
                    onComplete = { isRunningSetup = false },
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    // The pages stay alive under the player, so closing it comes
                    // back to the same tab, scroll position and focused card.
                    TvMainShell(
                        viewModel = viewModel,
                        mediaController = mediaController,
                        playerState = playerState,
                        covered = isNowPlayingOpen,
                        onOpenNowPlaying = { isNowPlayingOpen = true },
                        onCloseNowPlaying = { isNowPlayingOpen = false },
                        onOpenAccount = {
                            sessionAuthenticated = false
                            showAccountDialog = true
                        },
                        onRunSetupAgain = { isRunningSetup = true },
                    )
                    AnimatedVisibility(
                        visible = isNowPlayingOpen,
                        enter = if (TvPerf.lively) scaleIn(initialScale = 0.94f, animationSpec = tween(260)) + fadeIn(tween(220)) else fadeIn(tween(60)),
                        exit = if (TvPerf.lively) fadeOut(tween(180)) + scaleOut(targetScale = 0.97f, animationSpec = tween(180)) else fadeOut(tween(60)),
                    ) {
                        // The player places its own focus (scrubber or stage).
                        Box(modifier = Modifier.fillMaxSize().focusGroup()) {
                            TvNowPlayingScreen(
                                viewModel = viewModel,
                                mediaController = mediaController,
                                playerState = playerState,
                                onBack = { isNowPlayingOpen = false },
                            )
                        }
                    }
                }
            }
        }

        if (showAccountDialog && !isRunningSetup) {
            TvAccountDialog(
                viewModel = viewModel,
                onDismiss = {
                    sessionAuthenticated = true
                    showAccountDialog = false
                },
                allowPhoneSignIn = false,
            )
        }

        val pendingUpdate = update
        if (pendingUpdate != null && !updateDismissed && !isRunningSetup && !showAccountDialog) {
            TvUpdateDialog(update = pendingUpdate, onDismiss = { updateDismissed = true })
        }
        // Once as the app comes up, not while somebody is looking through it.
        val elsewhere = com.music.bitchord.ui.components.rememberContinue(playerState.isPlaying, everyMs = null)
        if (elsewhere != null && !isRunningSetup && !showAccountDialog && !introShown && (pendingUpdate == null || updateDismissed)) {
            com.music.bitchord.ui.tv.dialogs.TvContinueDialog(
                entry = elsewhere.entry,
                onPlay = {
                    continuing.launch { mediaController?.continueWith(elsewhere) }
                    isNowPlayingOpen = true
                },
                onDismiss = com.music.bitchord.data.stats.ListeningNowSync::answered,
            )
        }
        if (introShown) {
            if (split) FhIntro(opened, TvPrefs.introTime.value) { introShown = false } else TvIntro(onDone = { introShown = false })
        }
        if (TvRemote.ambient) TvAmbient(song = playerState.song, style = TvPrefs.ambientStyle.value)
    }
}

/**
 * The screen-filling background: a soft top-to-bottom gradient with a wash of the
 * playing song's artwork colour across the top, as Apple Music tints its canvas.
 * Drawn behind everything in one pass; the tint animates in the draw phase.
 */
@Composable
private fun Modifier.tvCanvas(artworkUrl: String?): Modifier {
    val palette = TvThemeColors.current
    val wanted = palette.tintsCanvas || TvPrefs.accent.value == "cover"
    val tintSource = rememberDominantCardColor(
        artworkUrl = if (wanted) artworkUrl else null,
        defaultColor = palette.canvasTop,
    )
    LaunchedEffect(tintSource, artworkUrl) { TvLook.cover = tintSource.takeIf { wanted && artworkUrl != null } }
    val strength = TvPrefs.tint.value / 100f
    val tint = animateColorAsState(tintSource, tween(900), label = "canvasTint")
    val top = palette.canvasTop
    val bottom = palette.canvasBottom
    return drawBehind {
        drawRect(Brush.verticalGradient(listOf(top, bottom)))
        if (palette.tintsCanvas && strength > 0f) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(tint.value.copy(alpha = strength), Color.Transparent),
                    center = Offset(size.width * 0.5f, -size.height * 0.15f),
                    radius = size.width * 0.75f,
                ),
            )
        }
    }
}

@Composable
private fun TvMainShell(
    viewModel: MainViewModel,
    mediaController: MediaController?,
    playerState: PlayerState,
    covered: Boolean,
    onOpenNowPlaying: () -> Unit,
    onCloseNowPlaying: () -> Unit,
    onOpenAccount: () -> Unit,
    onRunSetupAgain: () -> Unit,
) {
    val chrome = remember { TvChrome() }
    // What had focus when the player opened over this shell; it gets it back on close.
    var focusBeforePlayer by remember { mutableStateOf<FocusRequester?>(null) }
    val openNowPlaying: () -> Unit = {
        focusBeforePlayer = chrome.lastFocused
        onOpenNowPlaying()
    }
    val stateHolder = rememberSaveableStateHolder()
    var destination by remember { mutableStateOf(TvDestination.entries.firstOrNull { it.name == TvPrefs.startPage.value } ?: TvDestination.HOME) }
    val detailStack = remember { mutableStateListOf<TvDetailRoute>() }
    val tabFocus = remember { FocusRequester() }
    var barHasFocus by remember { mutableStateOf(false) }
    // The card each pushed page was opened from, so Back can hand focus back to it.
    val returnFocus = remember { mutableListOf<FocusRequester?>() }

    val signedIn by viewModel.signedIn.collectAsState()
    val activeProfileId by viewModel.activeProfileId.collectAsState()
    LaunchedEffect(signedIn, activeProfileId) {
        if (!signedIn) {
            if (detailStack.isNotEmpty()) {
                detailStack.clear()
                returnFocus.clear()
                viewModel.clearDetail()
            }
            chrome.contentScrolled = false
            if (destination == TvDestination.LIBRARY) destination = TvDestination.HOME
        } else if (detailStack.isNotEmpty()) {
            detailStack.clear()
            returnFocus.clear()
            viewModel.clearDetail()
        }
    }

    val select: (TvDestination) -> Unit = { next ->
        if (detailStack.isNotEmpty()) {
            detailStack.clear()
            returnFocus.clear()
            viewModel.clearDetail()
        }
        if (next != destination) {
            chrome.contentScrolled = false
            destination = next
        }
    }
    val openDetail: TvOpenDetail = { browseId, title, subtitle, thumb, type ->
        returnFocus.add(chrome.lastFocused)
        detailStack.add(TvDetailRoute(browseId, title, subtitle, thumb, type))
    }
    val activeDetail = detailStack.lastOrNull()
    val contentFocus = remember { FocusRequester() }
    val detailFocus = remember { FocusRequester() }
    var pendingReturn by remember { mutableStateOf<FocusRequester?>(null) }
    val popDetail: () -> Unit = {
        detailStack.removeAt(detailStack.lastIndex)
        pendingReturn = returnFocus.removeLastOrNull()
        chrome.epoch++
        viewModel.closeDetail()
    }
    // Leaving the last pushed page: put focus back on the card that opened it.
    var hadDetail by remember { mutableStateOf(false) }
    LaunchedEffect(activeDetail == null) {
        if (activeDetail != null) {
            hadDetail = true
            barHasFocus = false
        } else if (hadDetail) {
            hadDetail = false
            delay(16)
            val back = pendingReturn
            pendingReturn = null
            if (back == null || !runCatching { back.requestFocus() }.getOrDefault(false)) {
                runCatching { contentFocus.requestFocus() }
            }
        }
    }

    // tvOS Back: pop a pushed page; otherwise go back up to the tab bar; from
    // there, back to Home; from Home's tab, leave the app.
    BackHandler(enabled = !covered && (activeDetail != null || !barHasFocus || destination != TvDestination.HOME)) {
        when {
            activeDetail != null -> popDetail()
            !barHasFocus -> {
                chrome.scrollToTopRequests++
                runCatching { tabFocus.requestFocus() }
            }
            else -> select(TvDestination.HOME)
        }
    }

    // Until the first page's own tab has focus, whatever the system focuses
    // meanwhile is no choice of page: on a slow box that was Home, over the page
    // set to open first.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { tabFocus.requestFocus() }
        delay(100)
        settled = true
    }
    // From Home's tab Back leaves the app; asked twice where that is wanted.
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    var askedAt by remember { mutableStateOf(0L) }
    BackHandler(enabled = !covered && TvPrefs.confirmExit.value && activeDetail == null && barHasFocus && destination == TvDestination.HOME) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - askedAt < 2_500) activity?.finish() else {
            askedAt = now
            android.widget.Toast.makeText(activity, "Naciśnij Wstecz jeszcze raz, aby wyjść", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    // The remote's spare keys, on any page.
    val controller by androidx.compose.runtime.rememberUpdatedState(mediaController)
    val playing by androidx.compose.runtime.rememberUpdatedState(playerState.song)
    val open by androidx.compose.runtime.rememberUpdatedState(openNowPlaying)
    // A page opened by a spare key: out of the player, and focus goes to the page's tab.
    var jumps by remember { mutableStateOf(0) }
    LaunchedEffect(jumps) {
        if (jumps == 0) return@LaunchedEffect
        delay(80)
        runCatching { tabFocus.requestFocus() }
    }
    val go by androidx.compose.runtime.rememberUpdatedState { next: TvDestination ->
        focusBeforePlayer = null
        onCloseNowPlaying()
        select(next)
        jumps++
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        TvRemote.act = act@{ action ->
            val player = controller
            when (action) {
                TvKeyAction.NONE -> return@act false
                TvKeyAction.PLAY -> player?.let { if (it.isPlaying) it.pause() else it.play() }
                TvKeyAction.NEXT -> player?.seekToNextMediaItem()
                TvKeyAction.PREVIOUS -> player?.seekToPrevious()
                TvKeyAction.LIKE -> playing?.let { viewModel.toggleLike(it.videoId) }
                TvKeyAction.SHUFFLE -> player?.toggleShuffle()
                TvKeyAction.REPEAT -> player?.let {
                    val next = (it.repeatMode + 2) % 3 // off, all, one
                    AppSettings.setRepeatMode(next)
                    it.repeatMode = next
                }
                TvKeyAction.PLAYER -> open()
                TvKeyAction.LYRICS -> TvPrefs.lyricsOpen.set(!TvPrefs.lyricsOpen.value)
                TvKeyAction.HOME -> go(TvDestination.HOME)
                TvKeyAction.SEARCH -> go(TvDestination.SEARCH)
                TvKeyAction.LIBRARY -> go(TvDestination.LIBRARY)
                TvKeyAction.SETTINGS -> go(TvDestination.SETTINGS)
                TvKeyAction.SLEEP -> SleepTimer.start(30)
                TvKeyAction.AMBIENT -> TvRemote.ambient = true
            }
            true
        }
        onDispose { TvRemote.act = null }
    }
    // The tab bar only ever sits over a page at its top: taking focus sends the
    // page home, rather than leaving the bar floating over scrolled content.
    LaunchedEffect(barHasFocus) {
        if (barHasFocus) chrome.scrollToTopRequests++
    }
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) {
            wasCovered = true
        } else if (wasCovered) {
            wasCovered = false
            delay(40)
            val back = focusBeforePlayer
            focusBeforePlayer = null
            if (back == null || !runCatching { back.requestFocus() }.getOrDefault(false)) {
                runCatching { tabFocus.requestFocus() }
            }
        }
    }

    // The bar floats over pushed pages too, stepping aside as they scroll.
    val barVisible = !chrome.contentScrolled || barHasFocus || TvPrefs.barAlways.value
    val barProgress by animateFloatAsState(if (barVisible) 1f else 0f, tween(if (TvPerf.lively) 260 else 60), label = "barProgress")

    CompositionLocalProvider(LocalTvChrome provides chrome) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (covered) 0f else 1f }
                .focusProperties { onEnter = { if (covered) cancelFocusChange() } }
                .focusGroup(),
        ) {
            // The tab's page stays composed under a pushed page — not drawn, and
            // fenced off from focus — so Back lands on the card that pushed it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (activeDetail == null) 1f else 0f }
                    .focusProperties { onEnter = { if (detailStack.isNotEmpty()) cancelFocusChange() } }
                    .focusGroup(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Down from the tab bar enters the page at its top, never at
                        // a row remembered from further down.
                        .focusRequester(contentFocus)
                        .focusGroup(),
                ) {
                    stateHolder.SaveableStateProvider(destination.name) {
                    TvPageTurn {
                        when (destination) {
                            TvDestination.HOME -> TvHomeScreen(
                                viewModel = viewModel,
                                mediaController = mediaController,
                                onNavigateToDetail = openDetail,
                                onNavigateToNowPlaying = openNowPlaying,
                            )
                            TvDestination.EXPLORE -> TvExploreScreen(
                                viewModel = viewModel,
                                mediaController = mediaController,
                                onNavigateToDetail = openDetail,
                                onNavigateToNowPlaying = openNowPlaying,
                            )
                            TvDestination.LIBRARY -> TvLibraryScreen(
                                viewModel = viewModel,
                                mediaController = mediaController,
                                playerState = playerState,
                                onNavigateToDetail = openDetail,
                                onNavigateToNowPlaying = openNowPlaying,
                                onOpenAccount = onOpenAccount,
                            )
                            TvDestination.SEARCH -> TvSearchScreen(
                                viewModel = viewModel,
                                mediaController = mediaController,
                                onNavigateToDetail = openDetail,
                                onNavigateToNowPlaying = openNowPlaying,
                            )
                            TvDestination.SETTINGS -> TvSettingsScreen(
                                viewModel = viewModel,
                                onOpenAccount = onOpenAccount,
                                onRunSetupAgain = onRunSetupAgain,
                            )
                        }
                    }
                    }
                }
            }

            if (activeDetail != null) {
                androidx.compose.runtime.key(activeDetail) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(detailFocus)
                            .focusGroup(),
                    ) {
                    TvDetailScreen(
                        browseId = activeDetail.browseId,
                        initialTitle = activeDetail.title,
                        initialSubtitle = activeDetail.subtitle,
                        initialThumbnailUrl = activeDetail.thumbnailUrl,
                        type = activeDetail.type,
                        viewModel = viewModel,
                        mediaController = mediaController,
                        playerState = playerState,
                        onNavigateToDetail = openDetail,
                        onNavigateToNowPlaying = openNowPlaying,
                        onBack = popDetail,
                    )
                    }
                }
            }

            TvTopBar(
                destination = destination,
                viewModel = viewModel,
                tabFocus = tabFocus,
                // Down from the bar goes into whatever page is on top.
                contentFocus = if (activeDetail != null) detailFocus else contentFocus,
                onSelect = { if (settled) select(it) },
                onOpenNowPlaying = openNowPlaying,
                onOpenAccount = onOpenAccount,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
                    .graphicsLayer {
                        alpha = barProgress
                        translationY = -(1f - barProgress) * 72.dp.toPx()
                    }
                    .onFocusChanged { barHasFocus = it.hasFocus },
            )
        }
    }
}

/** A page on its way in, as Settings has it. One layer, moved in the draw pass. */
@Composable
private fun TvPageTurn(content: @Composable () -> Unit) {
    val kind = TvPrefs.pageTurn.value
    val shown = remember { androidx.compose.animation.core.Animatable(if (kind == "off" || !TvPerf.lively) 1f else 0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(280)) }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            val left = 1f - shown.value
            alpha = shown.value
            if (kind == "rise") translationY = 28.dp.toPx() * left
            if (kind == "slide") translationX = 70.dp.toPx() * left
        },
    ) { content() }
}

/** Counts from the last key to the resting screen, while music plays; and keeps the TV awake where wanted. */
@Composable
private fun TvResting(playerState: PlayerState) {
    val after = TvPrefs.ambientAfter.value
    val playing = playerState.isPlaying
    val view = androidx.compose.ui.platform.LocalView.current
    val awake = playing && (after > 0 || TvPrefs.keepAwake.value)
    androidx.compose.runtime.DisposableEffect(awake) {
        if (awake) view.keepScreenOn = true
        onDispose { if (awake) view.keepScreenOn = false }
    }
    LaunchedEffect(after, playing, TvRemote.lastKeyAt) {
        if (after == 0 || !playing || TvRemote.ambient) return@LaunchedEffect
        delay(after * 60_000L)
        TvRemote.ambient = true
    }
}

/**
 * The Apple Music tvOS tab bar: a translucent capsule centred at the top holding
 * the four tabs and, at its end, Search and Settings. Home, Explore and Library
 * switch as focus lands on them, the way tvOS tabs do; the rest act on select.
 */
@Composable
private fun TvTopBar(
    destination: TvDestination,
    viewModel: MainViewModel,
    tabFocus: FocusRequester,
    contentFocus: FocusRequester,
    onSelect: (TvDestination) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val googleAccounts by viewModel.googleAccounts.collectAsState()
    val activeAccountId by viewModel.activeAccountId.collectAsState()
    val activeProfileId by viewModel.activeProfileId.collectAsState()
    val account by viewModel.account.collectAsState()
    val signedIn by viewModel.signedIn.collectAsState()

    val avatarUrl = remember(googleAccounts, activeAccountId, activeProfileId, account) {
        googleAccounts.firstOrNull { it.accountId == activeAccountId }
            ?.profiles?.firstOrNull { it.profileId == activeProfileId }
            ?.avatar
            ?: account?.thumbnailUrl
    }

    // Pages fill the screen from its top edge so they can scroll under this bar,
    // which puts them outside a plain "below" search from a tab. Point Down at them.
    val downToContent = Modifier.focusProperties { down = contentFocus }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp, start = 38.dp, end = 38.dp),
    ) {
        // The mark only, as the phone's Home heading shows it.
        Icon(
            painter = painterResource(R.drawable.ic_logo),
            contentDescription = "FH Music",
            tint = TvGlass.TextPrimary,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .height(21.dp)
                .aspectRatio(730f / 484f),
        )
        TvAvatarButton(
            imageUrl = if (signedIn) avatarUrl else null,
            onClick = onOpenAccount,
            modifier = Modifier.align(Alignment.CenterEnd).then(downToContent),
        )
        if (TvPrefs.clock.value != "off") {
            androidx.compose.material3.Text(
                text = rememberClock(clockPattern(TvPrefs.clock.value)),
                style = TvType.Tab,
                color = TvGlass.TextSecondary,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 46.dp),
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(TvGlass.Bar)
                .tvRim(CircleShape)
                .padding(4.dp)
                .focusRestorer(tabFocus)
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOfNotNull(
                TvDestination.HOME,
                TvDestination.EXPLORE.takeIf { TvPrefs.showExplore.value || destination == it },
                TvDestination.LIBRARY.takeIf { TvPrefs.showLibrary.value || destination == it },
            ).forEach { tab ->
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                LaunchedEffect(focused) {
                    if (focused && destination != tab && TvPrefs.switchOnFocus.value) {
                        delay(140)
                        onSelect(tab)
                    }
                }
                TvTabPill(
                    label = tab.label,
                    selected = destination == tab,
                    interactionSource = interaction,
                    leading = tab.icon.takeIf { TvPrefs.barIcons.value }?.let { glyph ->
                        {
                            Icon(
                                glyph, contentDescription = null, modifier = Modifier.size(13.dp),
                                tint = if (focused) TvGlass.OnPlatter else TvGlass.TextPrimary.copy(alpha = if (destination == tab) 1f else 0.66f),
                            )
                        }
                    },
                    onClick = { onSelect(tab) },
                    modifier = downToContent.then(if (destination == tab) Modifier.focusRequester(tabFocus) else Modifier),
                )
            }
            val nowPlaying = remember { MutableInteractionSource() }
            val onNowPlaying by nowPlaying.collectIsFocusedAsState()
            if (TvPrefs.showNowPlaying.value) TvTabPill(
                label = "Teraz odtwarzane",
                interactionSource = nowPlaying,
                selected = false,
                leading = if (!TvPrefs.barIcons.value) null else {
                    { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(15.dp), if (onNowPlaying) TvGlass.OnPlatter else TvGlass.TextPrimary.copy(alpha = 0.66f)) }
                },
                modifier = downToContent,
                onClick = onOpenNowPlaying,
            )
            TvTabIcon(
                icon = Icons.Rounded.Search,
                contentDescription = "Szukaj",
                selected = destination == TvDestination.SEARCH,
                onClick = { onSelect(TvDestination.SEARCH) },
                modifier = downToContent.then(if (destination == TvDestination.SEARCH) Modifier.focusRequester(tabFocus) else Modifier),
            )
            TvTabIcon(
                icon = Icons.Rounded.Settings,
                contentDescription = "Ustawienia",
                selected = destination == TvDestination.SETTINGS,
                onClick = { onSelect(TvDestination.SETTINGS) },
                modifier = downToContent.then(if (destination == TvDestination.SETTINGS) Modifier.focusRequester(tabFocus) else Modifier),
            )
        }
    }
}

/** The account's picture at the bar's leading edge; opens Account. */
@Composable
private fun TvAvatarButton(
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(32.dp)
            .tvLift(interaction, CircleShape, focusedScale = 1.15f, elevation = 8.dp)
            .tvClick(interaction, onClick = onClick)
            .background(TvGlass.Fill),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isNullOrBlank()) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = "Konto",
                tint = TvGlass.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        } else {
            TvArtwork(url = imageUrl, px = 256, shape = CircleShape, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The BitChord mark, for the few places that show the app itself. */
@Composable
fun TvAppMark(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 96.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(size * 0.225f))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_logo),
            contentDescription = "FH Music",
            tint = Color.White,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}
