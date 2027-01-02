package com.gregmking.modemade.podcasts.feature.show

import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.podcasts.core.design.SkinText
import com.gregmking.modemade.podcasts.core.design.rememberTapHaptics
import com.gregmking.modemade.podcasts.core.ui.Text
import com.gregmking.modemade.design.api.AppLoadingPage
import com.gregmking.modemade.podcasts.core.ui.PullToRefresh
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppPageTop
import com.gregmking.modemade.design.api.AppPanel
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalPageTop
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.decisions
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.core.design.CoverTheme
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.ShowSide
import com.gregmking.modemade.podcasts.core.design.rememberCoverSeed
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.stringArrayResource
import androidx.activity.compose.BackHandler
import com.gregmking.modemade.design.api.AppDialog
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import com.gregmking.modemade.podcasts.core.ui.openSafely
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.animateFloatAsState
import com.gregmking.modemade.podcasts.core.motion.Motion
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.gregmking.modemade.podcasts.core.ui.FilterChip
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.gregmking.modemade.podcasts.core.ui.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.authorIfNotTitle
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.rememberMagneticStackState
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.feature.episodes.EpisodeRow
import com.gregmking.modemade.podcasts.feature.home.EmptyState
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import com.gregmking.modemade.design.api.LocalUiMessages

/** What the top of a show's page has to say, for the skin to lay out. */
@Immutable
internal class ShowHeadParts(
    val title: String,
    /** Who makes it, unless the title says so already, and how often: "June Ashby, new on Mondays". */
    val author: String?,
    val byline: String?,
    /** What it is about and how often it comes, whoever makes it. */
    val kind: String?,
    val about: AnnotatedString?,
    val pictureUrl: String?,
    /** Plays the episode to start with. Null when there are none. */
    val play: LabeledAction?,
    val playing: Boolean,
    val following: Boolean,
    val followLabel: String,
    val onFollow: () -> Unit,
    val onAbout: () -> Unit,
    /** How many episodes stand under this, and their order. */
    val listed: Int,
    val oldestFirst: Boolean,
    val onOrder: () -> Unit,
    /** Under the bar at the top of the page, which then says the title. */
    val passed: Boolean,
    /** Goes on the title. */
    val titleModifier: Modifier,
)

/**
 * A show's page: its cover and name, Latest and Follow, then its episodes, newest first. Pull down to
 * check the feed again. Everything rarely wanted is behind More.
 */
@Composable
fun ShowScreen(
    showId: Long,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenEpisode: (Long) -> Unit,
    vm: ShowViewModel = hiltViewModel<ShowViewModel, ShowViewModel.Factory>(key = "show-$showId") { it.create(showId) },
) {
    val state by vm.state.collectAsStateWithLifecycle()
    // The page behind the rows takes the cover's colors too, not only what is on it.
    CoverTheme(rememberCoverSeed(state?.show?.imageUrl)) {
        AppSurface(Modifier.fillMaxSize(), SurfaceTone.Page) { ShowPage(showId, state, contentPadding, onBack, onOpenEpisode, vm) }
    }
}

@Composable
private fun ShowPage(showId: Long, state: ShowState?, contentPadding: PaddingValues, onBack: () -> Unit, onOpenEpisode: (Long) -> Unit, vm: ShowViewModel) {
    val prompt by vm.prompt.collectAsStateWithLifecycle()
    prompt?.let { request ->
        com.gregmking.modemade.podcasts.feature.search.FeedLoginDialog(request, { vm.prompt.value = null }) {
            vm.prompt.value = null
            vm.refresh(it)
        }
    }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val refreshFailed by vm.refreshFailed.collectAsStateWithLifecycle()
    val show = state?.show
    val listState = rememberLazyListState()
    // The title joins the bar once the page's own title has scrolled away.
    val stack = rememberMagneticStackState()
    var titleBottom by remember(showId) { mutableStateOf(Float.POSITIVE_INFINITY) }
    var barBottom by remember { mutableStateOf(0f) }
    val titleInBar by remember(showId) { derivedStateOf { listState.firstVisibleItemIndex > 0 || titleBottom <= barBottom } }
    val titleAlpha by animateFloatAsState(if (titleInBar) 1f else 0f, Motion.fade(), label = "show-title")
    val layoutDirection = LocalLayoutDirection.current
    val playerActions = LocalPlayerActions.current
    var mark by remember { mutableStateOf<Long?>(null) }
    var aboutOpen by rememberSaveable(showId) { mutableStateOf(false) }
    var searching by rememberSaveable(showId) { mutableStateOf(false) }
    val search by vm.search.collectAsStateWithLifecycle()
    val season by vm.season.collectAsStateWithLifecycle()
    val searchField = rememberTextFieldState(initialText = search)
    val searchFocus = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    LaunchedEffect(searchField.text) { vm.search.value = searchField.text.toString() }
    LaunchedEffect(searching) { if (searching) searchFocus.requestFocus() }
    fun closeSearch() {
        searchField.clearText()
        vm.search.value = ""
        focus.clearFocus()
        searching = false
    }
    BackHandler(enabled = searching) { closeSearch() }
    mark?.let { before ->
        val all = before == Long.MAX_VALUE
        AppDialog(
            stringResource(if (all) R.string.mark_show else R.string.mark_older),
            stringResource(if (all) R.string.confirm_show else R.string.confirm_older),
            stringResource(R.string.mark_played), stringResource(R.string.cancel),
            onConfirm = { playerActions.markBefore(showId, before); mark = null }, onDismiss = { mark = null },
        )
    }
    var menuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val messages = LocalUiMessages.current
    val haptics = rememberUiHaptics()
    val taps = rememberTapHaptics()
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val s = show ?: return@rememberLauncherForActivityResult
        if (granted) {
            haptics(UiHaptic.Select)
            vm.setNotifyNew(true)
            messages?.show(resources.getString(R.string.notifications_enabled, s.title))
        } else {
            messages?.show(resources.getString(R.string.notifications_permission_denied))
        }
    }

    val pictureUrl = show?.imageUrl
    AppPageTop(
        Modifier.fillMaxSize().padding(start = contentPadding.calculateStartPadding(layoutDirection), end = contentPadding.calculateEndPadding(layoutDirection)),
        fade = titleInBar || searching,
        header = {
            Row(
                Modifier.fillMaxWidth().onGloballyPositioned { barBottom = it.positionInWindow().y + it.size.height }.padding(horizontal = if (Modemade.decisions.titleInBar) 4.dp else PageSide, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (Modemade.decisions.titleInBar) 4.dp else 12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PlatformShowAction(UiSymbol.Back, stringResource(R.string.back), pictureUrl) { if (searching) closeSearch() else onBack() }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searching) {
                        val onSurface = Modemade.tokens.colors.onPage
                        BasicTextField(
                            state = searchField,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = Modemade.tokens.typography.body.copy(color = onSurface),
                            cursorBrush = SolidColor(Modemade.tokens.colors.accent),
                            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                            decorator = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (searchField.text.isEmpty()) {
                                        Text(
                                            stringResource(R.string.show_search),
                                            style = Modemade.tokens.typography.body,
                                            color = Modemade.tokens.colors.secondaryText,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                    } else Text(
                        show?.title.orEmpty(),
                        style = SkinText.name,
                        color = Modemade.tokens.colors.onPage,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(titleAlpha).then(if (titleInBar) Modifier.semantics { heading() } else Modifier.clearAndSetSemantics {}),
                    )
                }
                if (searching) {
                    if (searchField.text.isNotEmpty()) PlatformShowAction(UiSymbol.Close, stringResource(R.string.clear), pictureUrl) { searchField.clearText() }
                } else if (state != null && show != null && PlatformWays.toolsInPage) PlatformShowAction(UiSymbol.Search, stringResource(R.string.show_search), pictureUrl) { searching = true }
                if (!searching && state != null && show != null) Box {
                    val notifyChange: (Boolean) -> Unit = { enable ->
                        if (!enable) {
                            taps(UiHaptic.Select)
                            vm.setNotifyNew(false)
                            messages?.show(resources.getString(R.string.notifications_disabled, show.title))
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                taps(UiHaptic.Select)
                                vm.setNotifyNew(true)
                                messages?.show(resources.getString(R.string.notifications_enabled, show.title))
                            } else {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                    PlatformShowAction(UiSymbol.More, stringResource(R.string.more_options), pictureUrl) { menuOpen = true }
                    val autoOn = state.autoDownloadEffective && !show.autoDownloadPaused
                    GroupedMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        groups = listOf(
                            listOfNotNull(
                                MenuAction(R.string.show_search, AppIcons.Search) { searching = true }.takeIf { !PlatformWays.toolsInPage },
                                MenuAction(R.string.sort_oldest, AppIcons.Check.takeIf { state.oldestFirst }, toggles = true) { taps(UiHaptic.Select); vm.setOldestFirst(!state.oldestFirst) },
                                MenuAction(R.string.hide_played, AppIcons.Check.takeIf { state.hidePlayed }, toggles = true) { taps(UiHaptic.Select); vm.setHidePlayed(!state.hidePlayed) },
                            ),
                            if (!show.followed) emptyList() else listOf(
                                MenuAction(if (show.notifyNew) R.string.notifications_on else R.string.notifications_off,
                                    if (show.notifyNew) AppIcons.NotificationsActive else AppIcons.Notifications) { notifyChange(!show.notifyNew) },
                                MenuAction(if (autoOn) R.string.show_auto_download_off else R.string.show_auto_download_on,
                                    if (autoOn) AppIcons.DownloadDone else AppIcons.Download) { taps(UiHaptic.Select); vm.setAutoDownload(!autoOn) },
                            ),
                            listOf(
                                MenuAction(R.string.mark_show, AppIcons.CheckCircle) { mark = Long.MAX_VALUE },
                                MenuAction(R.string.refresh, AppIcons.Sync) { vm.refresh() },
                            ),
                            listOfNotNull(
                                MenuAction(R.string.more_about_show, AppIcons.Info) { aboutOpen = true },
                                MenuAction(R.string.share, AppIcons.Share) { context.startActivity(shareIntent(show)) },
                                show.link?.let { link -> MenuAction(R.string.open_website, AppIcons.OpenInNew) { uriHandler.openSafely(link) } },
                                MenuAction(R.string.unfollow, AppIcons.Remove) { playerActions.unfollow(showId) }.takeIf { show.followed },
                            ),
                        ),
                    )
                }
            }
        },
    ) {
        val top = LocalPageTop.current
        val current = state
        if (current == null || show == null) {
            Box(Modifier.fillMaxSize().padding(top = top), contentAlignment = if (current == null) Alignment.Center else Alignment.TopCenter) {
                if (current == null) AppLoadingPage(stringResource(R.string.loading_show), scene = EmptyScene.Shows, top = 0.dp, bottom = contentPadding.calculateBottomPadding())
                else EmptyState(stringResource(R.string.show_missing_title), stringResource(R.string.show_missing_message), scene = EmptyScene.Shows)
            }
            return@AppPageTop
        }
        if (aboutOpen) AboutShow(show, current) { aboutOpen = false }
        PullToRefresh(refreshing, vm::refresh, Modifier.fillMaxSize(), top) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = ShowSide, end = ShowSide, bottom = contentPadding.calculateBottomPadding() + 24.dp),
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                ) {
                    item(key = "header", contentType = "header") {
                        PlatformShowHead(showHead(show, current, titleInBar,
                            onFollow = { if (show.followed) { taps(UiHaptic.Select); playerActions.unfollow(showId) } else { taps(UiHaptic.Like); vm.follow() } },
                            onAbout = { aboutOpen = true }, onOrder = { taps(UiHaptic.Select); vm.setOldestFirst(!current.oldestFirst) }) { titleBottom = it })
                    }
                    if (refreshFailed) item(key = "failed") {
                        Text(
                            stringResource(R.string.show_load_failed),
                            style = Modemade.tokens.typography.supporting,
                            color = Modemade.tokens.colors.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    if (current.show.followed && current.show.autoDownloadPaused) item(key = "auto-download-paused") {
                        Text(
                            stringResource(R.string.show_auto_download_paused),
                            style = Modemade.tokens.typography.supporting,
                            color = Modemade.tokens.colors.secondaryText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    if (current.seasons.isNotEmpty() || season != null) {
                        item("season-chips") {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(season == null, { if (season != null) { haptics(UiHaptic.Select); vm.season.value = null } }, { Text(stringResource(R.string.all_seasons)) })
                                current.seasons.forEach { n ->
                                    FilterChip(season == n, { if (season != n) { haptics(UiHaptic.Select); vm.season.value = n } }, { Text(stringResource(R.string.season_label, n)) })
                                }
                            }
                        }
                    }
                    if (current.episodes.isEmpty()) {
                        item("no-matches") {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(stringResource(R.string.no_matches), style = Modemade.tokens.typography.body, color = Modemade.tokens.colors.secondaryText)
                                if (search.isNotEmpty() || season != null || current.hidePlayed) {
                                    TextButton({
                                        haptics(UiHaptic.Select)
                                        closeSearch()
                                        vm.season.value = null
                                        if (current.hidePlayed) vm.setHidePlayed(false)
                                    }) { Text(stringResource(R.string.reset_filters)) }
                                }
                            }
                        }
                    }
                    itemsIndexed(current.episodes, key = { _, e -> e.id }, contentType = { _, _ -> "episode" }) { i, episode ->
                        EpisodeRow(
                            EpisodeWithShow(episode, show.title, show.imageUrl),
                            index = i,
                            count = current.episodes.size,
                            stack = stack,
                            onClick = { onOpenEpisode(episode.id) },
                            showsShow = false,
                            number = current.numbers[episode.id],
                            onMarkOlder = { mark = episode.publishedAt },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun showHead(show: ShowEntity, state: ShowState, passed: Boolean, onFollow: () -> Unit, onAbout: () -> Unit, onOrder: () -> Unit, onTitleBottom: (Float) -> Unit): ShowHeadParts {
    val nowPlaying = LocalNowPlaying.current
    val actions = LocalPlayerActions.current
    val haptics = rememberTapHaptics()
    val author = authorIfNotTitle(show.author, show.title)
    val cadence = state.day?.let { stringArrayResource(R.array.new_on_days)[it.ordinal] } ?: state.cadence?.let { stringResource(it.phrase) }
    val playing = state.latest?.let { nowPlaying.isCurrent(it.id) && nowPlaying.playing } == true
    val locale = LocalResources.current.configuration.locales[0]
    return ShowHeadParts(
        title = show.title,
        author = author,
        byline = if (author != null && cadence != null) stringResource(R.string.author_and_cadence, author, cadence)
            else author ?: cadence?.replaceFirstChar { it.titlecase(locale) },
        kind = listOfNotNull(show.categoryList.firstOrNull(), cadence).let { facts ->
            if (facts.size == 2) stringResource(R.string.two_facts, facts[0], facts[1]) else facts.firstOrNull()?.replaceFirstChar { it.titlecase(locale) }
        },
        about = remember(show.description) { show.description?.let { AnnotatedString.fromHtml(it.trim()) }?.takeIf { it.isNotBlank() } },
        pictureUrl = show.imageUrl,
        play = state.latest?.let { episode ->
            LabeledAction(stringResource(if (show.serial) R.string.serial_play else R.string.latest), {
                haptics(UiHaptic.Press)
                if (nowPlaying.isCurrent(episode.id)) actions.togglePause() else actions.play(episode.id, null)
            })
        },
        playing = playing,
        following = show.followed,
        followLabel = stringResource(if (show.followed) R.string.following else R.string.follow),
        onFollow = onFollow,
        onAbout = onAbout,
        listed = state.episodes.size,
        oldestFirst = state.oldestFirst,
        onOrder = onOrder,
        passed = passed,
        titleModifier = Modifier.onGloballyPositioned { onTitleBottom(it.positionInWindow().y + it.size.height) }
            .then(if (passed) Modifier.clearAndSetSemantics {} else Modifier.semantics { heading() }),
    )
}

/** What the show says about itself, and what there is of it. */
@Composable
private fun AboutShow(show: ShowEntity, state: ShowState, onDismiss: () -> Unit) = AppPanel(onDismiss, stringResource(R.string.close)) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppText(show.title, Modifier.semantics { heading() }, role = TextRole.Headline)
        val facts = listOfNotNull(show.categoryList.firstOrNull(), state.cadence?.let { stringResource(it.label) },
            if (state.totalEpisodes > 0) count(R.plurals.episode_count, state.totalEpisodes) else null)
        if (facts.isNotEmpty()) AppText(facts.joinToString(PlatformWays.between), tone = TextTone.Secondary)
        show.description?.let { html ->
            val text = remember(html) { AnnotatedString.fromHtml(html.trim()) }
            Text(text, style = Modemade.tokens.typography.body, color = Modemade.tokens.colors.onPage)
        }
    }
}

private fun shareIntent(show: ShowEntity): Intent = Intent.createChooser(
    Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, show.title)
        putExtra(Intent.EXTRA_TEXT, "${show.title}\n${show.link ?: show.feedUrl}")
    },
    null,
)
