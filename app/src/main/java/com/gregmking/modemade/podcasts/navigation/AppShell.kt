package com.gregmking.modemade.podcasts.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.toSize
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.NavigationLayout
import com.gregmking.modemade.podcasts.MainActivity
import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.podcasts.core.design.SidePlayerCard
import com.gregmking.modemade.podcasts.core.design.before
import com.gregmking.modemade.podcasts.core.motion.PredictiveBack
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import com.gregmking.modemade.podcasts.core.ui.foldSeparates
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.gregmking.modemade.design.api.AppDialog
import com.gregmking.modemade.design.api.AppPlayerSheet
import com.gregmking.modemade.design.api.AppScaffold
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalDockPadding
import com.gregmking.modemade.design.api.NavDestination
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.libraryPaneWidth
import com.gregmking.modemade.design.api.rememberAppSearchState
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.motion.rememberExitFadeNavEntryDecorator
import com.gregmking.modemade.podcasts.core.ui.DownloadState
import com.gregmking.modemade.podcasts.core.ui.LocalDownloads
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.data.backup.Transfer
import com.gregmking.modemade.podcasts.data.backup.TransferProgress
import com.gregmking.modemade.podcasts.data.backup.TransferResult
import com.gregmking.modemade.podcasts.feature.discover.CategoriesScreen
import com.gregmking.modemade.podcasts.feature.discover.CategoryScreen
import com.gregmking.modemade.podcasts.feature.discover.DiscoverLinks
import com.gregmking.modemade.podcasts.feature.discover.DiscoverPageLinks
import com.gregmking.modemade.podcasts.feature.discover.ShowListScreen
import com.gregmking.modemade.podcasts.feature.discover.ShowSource
import com.gregmking.modemade.podcasts.feature.episode.EpisodeScreen
import com.gregmking.modemade.podcasts.feature.home.DownloadsScreen
import com.gregmking.modemade.podcasts.feature.home.HistoryTab
import com.gregmking.modemade.podcasts.feature.home.LocalAppSearch
import com.gregmking.modemade.podcasts.feature.home.NewTab
import com.gregmking.modemade.podcasts.feature.home.SavedScreen
import com.gregmking.modemade.podcasts.feature.home.ShowsTab
import com.gregmking.modemade.podcasts.feature.player.LocalEpisodeLevels
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import com.gregmking.modemade.podcasts.feature.player.MiniPlayer
import com.gregmking.modemade.podcasts.feature.player.NowPlayingScreen
import com.gregmking.modemade.podcasts.feature.player.PlayerActions
import com.gregmking.modemade.podcasts.feature.player.PlayerViewModel
import com.gregmking.modemade.podcasts.feature.player.rememberNowPlaying
import com.gregmking.modemade.podcasts.feature.player.rememberPlayerPages
import com.gregmking.modemade.podcasts.feature.search.PodcastSearch
import com.gregmking.modemade.podcasts.feature.search.rememberFoundShows
import com.gregmking.modemade.podcasts.feature.settings.LicensesScreen
import com.gregmking.modemade.podcasts.feature.settings.SettingsScreen
import com.gregmking.modemade.podcasts.feature.settings.TransfersViewModel
import com.gregmking.modemade.podcasts.feature.settings.message
import com.gregmking.modemade.podcasts.feature.settings.rememberTransferActions
import com.gregmking.modemade.podcasts.feature.show.ShowScreen
import com.gregmking.modemade.podcasts.feature.stats.RecapScreen
import com.gregmking.modemade.podcasts.feature.stats.StatsScreen
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptScreen
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptViewModel
import com.gregmking.modemade.podcasts.feature.welcome.WelcomeScreen
import com.gregmking.modemade.podcasts.feature.welcome.WelcomeViewModel
import com.gregmking.modemade.podcasts.playback.episodeId
import com.gregmking.modemade.podcasts.playback.isVideo
import com.gregmking.modemade.podcasts.playback.togglePlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import com.gregmking.modemade.design.api.UiMessages
import com.gregmking.modemade.design.api.UiMessage
import com.gregmking.modemade.design.api.UiMessageTimeout
import com.gregmking.modemade.design.api.LocalUiMessages
import com.gregmking.modemade.design.api.AppMessageBar

/**
 * The app frame: tabs in a bottom bar (or a rail on wide windows), the shared search, page
 * transitions with predictive back, edge-to-edge content, the mini player above the bar, and
 * Now Playing over everything.
 */
@Composable
fun AppShell(
    /** Opens Now Playing each time it goes up. */
    openNowPlaying: Int = 0,
    /** Opens search each time it goes up. */
    openSearch: Int = 0,
    sharedFeed: String? = null,
    document: android.net.Uri? = null,
    consumed: () -> Unit = {},
    /** Opens an episode page from a new-episode notification. */
    openEpisode: Pair<Int, Long>? = null,
    welcome: WelcomeViewModel = hiltViewModel(),
    playerVm: PlayerViewModel = hiltViewModel(),
    transfers: TransfersViewModel = hiltViewModel(),
) {
    LaunchedEffect(playerVm) { playerVm.connect() }
    val player by playerVm.player.collectAsStateWithLifecycle()
    val nowPlaying = rememberNowPlaying(player)
    // Read only by the rows and buttons that show it, so a new percent doesn't recompose the shell.
    val activeDownloads = playerVm.activeDownloads.collectAsStateWithLifecycle()
    val downloadState = remember(activeDownloads) { DownloadState { activeDownloads.value } }
    val transcriptReady by remember(nowPlaying.episodeId) { playerVm.transcriptReady(nowPlaying.episodeId) }.collectAsStateWithLifecycle(false)
    // Whenever the playing episode has a complete timed transcript (fetched automatically from its
    // feed or transcribed on-device) and Podcasts is on screen, make its chapters if it has none.
    LaunchedEffect(nowPlaying.episodeId, transcriptReady) {
        val id = nowPlaying.episodeId
        if (id != null && transcriptReady) playerVm.analyzeTranscript(id)
    }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    val backStack = rememberNavBackStack(NewRoute)
    val current = backStack.lastOrNull()
    // The newest tab root in the stack is the selected tab.
    val currentTab = backStack.asReversed().firstNotNullOfOrNull { key -> Tab.entries.firstOrNull { it.route == key } }
        ?: Tab.New
    // The bar stays on tabs and their pages; full-screen pages (Settings, Recap, what opens from Discover) hide it.
    val showNav = current !is SettingsRoute && current !is LicensesRoute && current !is RecapRoute &&
        current?.isDiscoverList != true
    val search = rememberAppSearchState(hasLanding = true)
    // How many pages were open when a search result was: back down to that many, the results return.
    var resultsUnder by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val haptics = rememberUiHaptics()
    val messages = remember { UiMessages() }
    UiMessageTimeout(messages)
    val resources = LocalResources.current
    /** Says what was just done, with a moment to [undo] it. */
    fun undoable(@StringRes message: Int, vararg args: Any, undo: () -> Unit) {
        messages.show(UiMessage(resources.getString(message, *args), LabeledAction(resources.getString(R.string.undo), undo)))
    }
    val playerActions = remember(playerVm, resources, backStack, search) {
        PlayerActions(
            play = { id, start -> playerVm.play(id, start) },
            togglePause = { playerVm.player.value?.togglePlay() },
            playNew = playerVm::playNew,
            playNext = { id -> scope.launch { if (playerVm.playNext(id)) messages.show(resources.getString(R.string.playing_next)) } },
            addToUpNext = { id ->
                scope.launch { if (playerVm.addToUpNext(id)) undoable(R.string.added_to_queue) { playerVm.removeFromUpNext(id) {} } }
            },
            removeFromUpNext = { id ->
                playerVm.removeFromUpNext(id) { at -> undoable(R.string.removed_from_queue) { playerVm.insertUpNext(id, at) } }
            },
            markBefore = playerVm::markBefore,
            unfollow = { id ->
                playerVm.unfollow(id) { before -> undoable(R.string.unfollowed, before.title) { playerVm.undoUnfollow(before) } }
            },
            setPlayed = { id, played ->
                playerVm.setPlayed(id, played) { before ->
                    // The row may have just left the list, so there has to be a way back.
                    if (played && !before.played) undoable(R.string.marked_played) { playerVm.undoPlayed(before) }
                }
            },
            positionOf = { id -> playerVm.player.value?.takeIf { it.currentMediaItem?.episodeId == id }?.currentPosition },
            openShow = { id ->
                // The page opens under search.
                if (backStack.lastOrNull() == ShowRoute(id)) { if (search.isOpen) search.close() } else {
                    if (search.isOpen) { resultsUnder = backStack.size; search.stepAside() }
                    backStack.add(ShowRoute(id))
                }
            },
            setSaved = { id, saved ->
                playerVm.setSaved(id, saved) { before ->
                    if (!saved && before.isSaved) undoable(R.string.removed_from_saved) { playerVm.undoSaved(before) }
                    else if (saved && !before.isSaved) messages.show(resources.getString(R.string.saved))
                }
            },
            download = { id ->
                playerVm.download(id) { waiting ->
                    if (waiting) messages.show(UiMessage(
                        resources.getString(R.string.download_waiting),
                        LabeledAction(resources.getString(R.string.download_now), { playerVm.downloadAnyway(id) }),
                    ))
                    else messages.show(resources.getString(R.string.downloading))
                }
            },
            cancelDownload = { id -> playerVm.cancelDownload(id) },
            removeDownload = { id ->
                playerVm.removeDownload(id)
                messages.show(resources.getString(R.string.download_removed))
            },
        )
    }
    // Now Playing is mostly on screen: the app underneath is hidden from TalkBack, which would
    // otherwise wander into it.
    var playerCovers by remember { mutableStateOf(false) }
    var unfinished by remember { mutableStateOf<Long?>(null) }
    // A skin may keep Now Playing beside the app instead, in a window wide enough for both. What is open in it
    // goes along when it changes place.
    val pages = rememberPlayerPages()
    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.toSize().toDpSize() }
    val floating = (LocalActivity.current as? MainActivity)?.floating == true
    val fits = PlatformWays.sidePlayer?.fits(window) == true && !foldSeparates()
    // A video that floats on its own stays where it was, though its window is small.
    var wasBeside by remember { mutableStateOf(false) }
    SideEffect { if (!floating) wasBeside = fits }
    val sidePlace = PlatformWays.sidePlayer?.takeIf { if (floating) wasBeside || !playerOpen else fits }
    val sidePlayer = sidePlace?.takeIf { nowPlaying.episodeId != null && current !is RecapRoute }
    val beside by rememberUpdatedState(sidePlayer != null)
    // Without its place, it rises over the app if you were doing something in it.
    var hadPlace by remember { mutableStateOf(false) }
    LaunchedEffect(sidePlace != null) {
        val watching = player?.currentMediaItem?.mediaMetadata?.isVideo == true
        if (hadPlace && sidePlace == null && current !is RecapRoute && (pages.inUse || watching)) playerOpen = true
        hadPlace = sidePlace != null
    }
    LaunchedEffect(openNowPlaying) {
        if (openNowPlaying == 0) return@LaunchedEffect
        // Beside the app it is in sight already.
        if (sidePlace == null) playerOpen = true
        // Recap has the window to itself, without a player beside it.
        if (sidePlace != null && backStack.size > 1 && backStack.lastOrNull() is RecapRoute) backStack.removeAt(backStack.lastIndex)
        // Search is a window of its own, over the player.
        if (search.isOpen) search.close()
        // Nothing came to play (Play new, with nothing new): don't open over a later episode.
        delay(5_000)
        if (playerVm.player.value?.currentMediaItem == null) playerOpen = false
    }
    // Page transitions: forward pages fade and grow in, back pages shrink away; during a
    // predictive back swipe the page follows the gesture.
    // Effects springs only: a page scaling with overshoot reads as a bounce, not a fade-through.
    val effects = Motion.color<Float>()
    val fastEffects = Motion.fade<Float>()

    // Each tab's place in its list, kept while the tab itself is off the stack.
    val lists = Tab.entries.map { key(it) { rememberLazyListState() } }
    // Like Google's own apps: New is the start destination, so back from another tab returns to
    // New before leaving the app.
    fun selectTab(tab: Tab) {
        if (backStack.lastOrNull() == tab.route) {
            // Already there: back to the top.
            scope.launch { lists[tab.ordinal].animateScrollToItem(0) }
            return
        }
        haptics(UiHaptic.Select)
        resultsUnder = 0
        search.forget()
        backStack.clear()
        backStack.add(NewRoute)
        if (tab != Tab.New) backStack.add(tab.route)
    }
    fun push(route: NavKey) = backStack.add(route)
    /** Opens a page from wherever you are. From the search, Back returns to that. */
    fun pushResult(route: NavKey) {
        if (search.isOpen) { resultsUnder = backStack.size; search.stepAside() }
        push(route)
    }
    // Never the last page: a second tap on a back arrow, landing before the first has finished,
    // would otherwise empty the stack, which navigation can't show.
    fun pop() { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
    fun findShow() { resultsUnder = 0; search.forget(); search.open() }
    /** From a page that Discover opened, back to the search and into its field. */
    fun searchAgain() {
        val under = backStack.underDiscoverLists()
        while (backStack.size > under) backStack.removeAt(backStack.lastIndex)
        resultsUnder = 0
        search.land()
        search.type()
    }

    LaunchedEffect(openSearch) {
        if (openSearch == 0) return@LaunchedEffect
        playerOpen = false
        if (beside || floating) pages.uncover()
        // Search opens from a tab's search bar.
        while (backStack.size > 1 && Tab.entries.none { it.route == backStack.last() }) backStack.removeAt(backStack.lastIndex)
        welcome.done()
        findShow()
        if (sharedFeed != null) { search.field.setTextAndPlaceCursorAtEnd(sharedFeed); search.show() }
        consumed()
    }
    LaunchedEffect(openEpisode) {
        val id = openEpisode?.second ?: return@LaunchedEffect
        playerOpen = false
        if (beside || floating) pages.uncover()
        // The page opens under search, and Back returns to that, as from one of its results.
        if (backStack.lastOrNull() == EpisodeRoute(id)) { if (search.isOpen) search.close() }
        else pushResult(EpisodeRoute(id))
    }

    LaunchedEffect(search) {
        snapshotFlow { resultsUnder > 0 && backStack.size <= resultsUnder }.filter { it }.collect {
            resultsUnder = 0
            search.resume()
        }
    }

    val foundShows = rememberFoundShows(place = { listOf(backStack.lastOrNull(), search.isOpen, search.isTyping, playerOpen) }, nowPlaying = { nowPlaying.episodeId }, playerActions, messages,
        onOpenShow = { pushResult(ShowRoute(it)) })
    val discoverPageLinks = DiscoverPageLinks(back = ::pop, search = ::searchAgain)
    val renderNavigation: @Composable (PaddingValues) -> Unit = { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { pop() },
            transitionSpec = {
                (fadeIn(effects) + scaleIn(effects, initialScale = 0.96f)) togetherWith ExitTransition.None
            },
            popTransitionSpec = {
                fadeIn(effects) togetherWith scaleOut(effects, targetScale = 0.96f)
            },
            // Android's predictive back design guidance for full-screen pages; see PredictiveBack.
            predictivePopTransitionSpec = { _ ->
                val back = PredictiveBack
                (fadeIn(back.fadeIn()) + scaleIn(back.scale(), initialScale = back.ENTER_SCALE)) togetherWith
                    scaleOut(back.scale(), targetScale = back.EXIT_SCALE)
            },
            // The leaving page's fade lives here, so it can let touches through once faded.
            entryDecorators = listOf(
                rememberExitFadeNavEntryDecorator(fastEffects, PredictiveBack.fadeOut()),
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<NewRoute> { NewTab(padding, onSettings = { push(SettingsRoute) }, onFindShow = ::findShow, onOpenEpisode = { push(EpisodeRoute(it)) }, listState = lists[Tab.New.ordinal],
                    onOpenPlayer = { if (!beside) playerOpen = true }, onUnfinished = { unfinished = it }) }
                entry<ShowsRoute> {
                    ShowsTab(
                        padding,
                        onSettings = { push(SettingsRoute) },
                        onFindShow = ::findShow,
                        onOpenShow = { push(ShowRoute(it)) },
                        listState = lists[Tab.Shows.ordinal],
                    )
                }
                entry<SavedRoute> { SavedScreen(padding, onBack = ::pop, onOpenEpisode = { push(EpisodeRoute(it)) }) }
                entry<DownloadsRoute> { DownloadsScreen(padding, onBack = ::pop, onOpenEpisode = { push(EpisodeRoute(it)) }) }
                entry<HistoryRoute> {
                    HistoryTab(
                        padding,
                        onSettings = { push(SettingsRoute) },
                        onOpenEpisode = { push(EpisodeRoute(it)) },
                        onOpenStats = { push(StatsRoute) },
                        onOpenSaved = { push(SavedRoute) },
                        onOpenDownloads = { push(DownloadsRoute) },
                        listState = lists[Tab.History.ordinal],
                    )
                }
                entry<StatsRoute> {
                    StatsScreen(
                        padding,
                        onBack = ::pop,
                        onOpenShow = { push(ShowRoute(it)) },
                        onRecap = { push(RecapRoute(it)) },
                    )
                }
                entry<RecapRoute> {
                    RecapScreen(
                        year = it.year,
                        onClose = ::pop,
                        onOpenShow = { id -> pop(); push(ShowRoute(id)) },
                    )
                }
                entry<ShowRoute> { route ->
                    val sidebar = rememberLazyListState()
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val pane = libraryPaneWidth(maxWidth, maxHeight, LocalDensity.current.fontScale)
                        val split = !beside && showAlongsideLibrary(maxWidth, maxHeight,
                            foldSeparates())
                        Row(Modifier.fillMaxSize()) {
                            if (split && pane != null) {
                                Box(Modifier.width(pane)) {
                                    ShowsTab(
                                        padding,
                                        listState = sidebar,
                                        onSettings = { push(SettingsRoute) },
                                        onFindShow = ::findShow,
                                        onOpenShow = { id ->
                                            if (backStack.lastOrNull() == route && route.showId != id) {
                                                backStack[backStack.lastIndex] = ShowRoute(id)
                                            }
                                        },
                                    )
                                }
                                Box(Modifier.fillMaxHeight().width(1.dp).background(Modemade.tokens.colors.line))
                            }
                            Box(Modifier.weight(1f)) {
                                ShowScreen(route.showId, padding, onBack = ::pop, onOpenEpisode = { id -> push(EpisodeRoute(id)) })
                            }
                        }
                    }
                }
                entry<EpisodeRoute> { EpisodeScreen(it.episodeId, padding, onBack = ::pop, onOpenShow = { id -> push(ShowRoute(id)) }, onOpenTranscript = { id, title -> push(TranscriptRoute(id, title)) }) }
                entry<TranscriptRoute> { TranscriptScreen(it.episodeId, it.title, padding, onBack = ::pop) }
                entry<CategoryRoute> { CategoryScreen(it.category, foundShows, padding, discoverPageLinks) }
                entry<CategoriesRoute> { CategoriesScreen(padding, discoverPageLinks, onCategory = { category -> push(CategoryRoute(category)) }) }
                entry<ShowListRoute> { ShowListScreen(if (it.rising) ShowSource.Rising else ShowSource.Top, foundShows, padding, discoverPageLinks) }
                entry<SettingsRoute> { SettingsScreen(padding, onBack = ::pop, onLicenses = { push(LicensesRoute) }) }
                entry<LicensesRoute> { LicensesScreen(padding, onBack = ::pop) }
            },
        )
    }

    CompositionLocalProvider(
        LocalAppSearch provides search,
        LocalUiMessages provides messages,
        LocalNowPlaying provides nowPlaying,
        LocalDownloads provides downloadState,
        LocalPlayerActions provides playerActions,
        LocalEpisodeLevels provides playerVm::levels,
    ) {
    val icons = listOf(UiSymbol.New, UiSymbol.Shows, UiSymbol.History)
    val currentIcons = listOf(UiSymbol.NewSelected, UiSymbol.ShowsSelected, UiSymbol.HistorySelected)
    AppScaffold(
        title = stringResource(R.string.launcher_name),
        destinations = if (showNav) Tab.entries.mapIndexed { index, tab ->
            NavDestination(stringResource(tab.label), icon = { AppSymbol(icons[index]) },
                selectedIcon = { AppSymbol(currentIcons[index]) })
        } else emptyList(),
        selectedIndex = currentTab.ordinal,
        onNavigate = { selectTab(Tab.entries[it]) },
        // The tabs stand over the page there, whether something plays or not.
        navigationLayout = if (sidePlace != null) NavigationLayout.Bottom else NavigationLayout.Auto,
        showHeader = false,
        edgeToEdge = true,
        search = if (showNav) LabeledAction(stringResource(R.string.search_hint), ::findShow) else null,
        modifier = Modifier.fillMaxSize().then(if (sidePlayer != null && !floating) Modifier.before(sidePlayer) else Modifier)
            .semantics { if (if (beside) pages.fullscreen else playerCovers) hideFromAccessibility() },
        accessory = {
            // The top of New already offers the episode that's on.
            if (!beside && current !is RecapRoute && !(current is NewRoute && unfinished != null && unfinished == nowPlaying.episodeId)) player?.let { p ->
                MiniPlayer(p, expanded = playerOpen, onOpen = { playerOpen = true })
            }
        },
    ) {
        // Pages run behind the bar at the bottom, so they need to scroll clear of it.
        val dock = LocalDockPadding.current
        Box(Modifier.fillMaxSize()) {
            renderNavigation(PaddingValues(bottom = dock))
            AppMessageBar(stringResource(R.string.close), Modifier.align(Alignment.BottomCenter).padding(bottom = dock).widthIn(max = 560.dp))
        }
    }
    PodcastSearch(
        search, foundShows, onOpenEpisode = { pushResult(EpisodeRoute(it)) },
        links = DiscoverLinks(
            topShows = { pushResult(ShowListRoute(rising = false)) }, rising = { pushResult(ShowListRoute(rising = true)) },
            categories = { pushResult(CategoriesRoute) }, category = { pushResult(CategoryRoute(it)) },
        ),
    )

    // Now Playing rises over everything; a swipe down, Back or the arrow lowers it again.
    val transcriptVm: TranscriptViewModel = hiltViewModel()
    player?.let { p ->
        val page: @Composable (Modifier, Boolean, (Boolean) -> Unit) -> Unit = { modifier, covers, onScrubbing ->
            NowPlayingScreen(
                player = p,
                vm = playerVm,
                transcriptVm = transcriptVm,
                onClose = if (beside) null else ({ playerOpen = false }),
                onOpenEpisode = { id -> playerOpen = false; if (backStack.lastOrNull() != EpisodeRoute(id)) push(EpisodeRoute(id)) },
                onOpenShow = { id -> playerOpen = false; if (backStack.lastOrNull() != ShowRoute(id)) push(ShowRoute(id)) },
                onScrubbing = onScrubbing,
                covers = covers,
                pages = pages,
                takesBack = !beside || pages.fullscreen || backStack.size == 1,
                modifier = modifier,
            )
        }
        if (sidePlayer != null) SidePlayerCard(sidePlayer, whole = pages.fullscreen || floating, typing = pages.searching) {
            // Search is a window of its own, over the card too.
            page(Modifier, !search.isOpen) {}
        }
        else {
            var scrubbing by remember(playerOpen) { mutableStateOf(false) }
            AppPlayerSheet(playerOpen && sidePlace == null, onClose = { playerOpen = false }, locked = scrubbing, onCovers = { playerCovers = it }) { modifier ->
                page(modifier, playerCovers) { scrubbing = it }
                // Closed, it opens again on the cover.
                DisposableEffect(Unit) { onDispose { if (!beside) pages.reset() } }
            }
        }
    }
    // Nothing left to show, so close it. Nothing known yet (still connecting) isn't nothing playing.
    LaunchedEffect(player, nowPlaying.episodeId) { if (player != null && nowPlaying.episodeId == null) { playerOpen = false; if (sidePlace != null) pages.reset() } }

    // First launch: the welcome covers the app until you pick a way in. Importing stays on it
    // until the shows are followed, then lands on New with their episodes.
    val welcomed by welcome.welcomed.collectAsStateWithLifecycle()
    // The welcome covers the app's messages, so it has its own.
    val welcomeMessages = remember { UiMessages() }
    UiMessageTimeout(welcomeMessages)
    val files = rememberTransferActions(transfers, welcomeMessages)
    // A finished import, which the welcome goes on showing while it fades out.
    var imported by remember { mutableStateOf<TransferProgress?>(null) }
    // A backup, restore or import can finish long after you've left the screen that started it.
    LaunchedEffect(transfers, resources) {
        transfers.results.collect { result ->
            // An import that followed nothing leaves you on the welcome, to try another way in.
            val stays = welcomed == false && !(result is TransferResult.Imported && result.followed > 0)
            if (result is TransferResult.Imported && !stays) {
                if (welcomed == false) imported = (result.followed + result.failed).let { TransferProgress(it, it) }
                welcome.done()
            }
            (if (stays) welcomeMessages else messages).show(resources.message(result))
        }
    }
    if (document != null) AppDialog(
        title = stringResource(R.string.confirm_import),
        message = stringResource(R.string.confirm_import_message),
        confirmLabel = stringResource(R.string.follow),
        dismissLabel = stringResource(R.string.cancel),
        onConfirm = { transfers.importOpml(document); consumed() },
        onDismiss = consumed,
    )
    AnimatedVisibility(visible = welcomed == false, enter = fadeIn(), exit = fadeOut(Motion.fade())) {
        BackHandler { welcome.done() }
        WelcomeScreen(
            importing = imported != null || files.running == Transfer.ImportOpml,
            onFindShow = { welcome.done(); findShow() },
            onImport = files.importOpml,
            messages = welcomeMessages,
            progress = imported ?: files.progress,
        )
    }
    }
}

/** Available width excludes the navigation rail. Keep the detail pane usable when resized. */
internal fun showAlongsideLibrary(width: Dp, height: Dp, separating: Boolean) =
    !separating && libraryPaneWidth(width, height, 1f) != null
