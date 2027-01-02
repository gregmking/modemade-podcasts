package com.gregmking.modemade.podcasts.feature.home

import com.gregmking.modemade.podcasts.core.design.rememberTapHaptics
import com.gregmking.modemade.podcasts.core.ui.dayName
import com.gregmking.modemade.podcasts.core.ui.publishDay
import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.podcasts.core.ui.Text
import com.gregmking.modemade.design.api.AppMediaTile
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.SearchPlacement
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.design.api.decisions
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.SkinGlyph
import com.gregmking.modemade.podcasts.core.design.listeningIcon
import com.gregmking.modemade.podcasts.core.ui.rememberMagneticStackState
import com.gregmking.modemade.podcasts.core.ui.runningTime
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.RectangleShape
import kotlinx.coroutines.delay
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.design.api.Modemade
import androidx.compose.ui.platform.LocalDensity
import androidx.annotation.StringRes
import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.TextRole
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.AppDialog
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.DateGroup
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.MagneticStackState
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.dateGroup
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.label
import com.gregmking.modemade.podcasts.core.ui.rememberMagneticStacks
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.db.ShowSummary
import com.gregmking.modemade.podcasts.feature.episodes.EpisodeRow
import com.gregmking.modemade.podcasts.feature.episodes.sectionHeader
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import com.gregmking.modemade.podcasts.feature.stats.ListeningRowViewModel
import com.gregmking.modemade.podcasts.settings.ShowsSort
import com.gregmking.modemade.design.api.LocalUiMessages

/**
 * New: the episode you left off in, then new episodes from the shows you follow, newest first.
 * [onUnfinished] hears which episode the top of the page offers, while that is in view.
 */
@Composable
fun NewTab(
    padding: PaddingValues,
    onSettings: () -> Unit,
    onFindShow: () -> Unit,
    onOpenEpisode: (Long) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    onOpenPlayer: () -> Unit = {},
    onUnfinished: (Long?) -> Unit = {},
    vm: NewViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    RefreshProblems(vm)
    val s = state
    val actions = LocalPlayerActions.current
    val haptics = rememberTapHaptics()
    val stack = rememberMagneticStackState()
    val days = rememberMagneticStacks()
    val unfinished = s?.unfinished
    val nothing = s != null && s.total == 0 && unfinished == null
    val leadInView by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val offered = unfinished?.item?.episode?.id?.takeIf { leadInView }
    val report by rememberUpdatedState(onUnfinished)
    LaunchedEffect(offered) { report(offered) }
    DisposableEffect(Unit) { onDispose { report(null) } }
    val left = s?.episodes?.sumOf { (episode) -> if (episode.played) 0L else ((episode.durationMs ?: 0L) - episode.positionMs).coerceAtLeast(0L) } ?: 0L
    TabScaffold(
        head = TabHead(
            title = stringResource(R.string.tab_new),
            count = s?.let { count(R.plurals.episode_count, it.episodes.size) },
            total = totalTime(left),
            menu = s?.takeIf { it.total > 0 }?.let { current ->
                TabMenu(
                    stringResource(R.string.filter_episodes),
                    stringResource(NewFilterLabels.getValue(current.filter)),
                    listOf(
                        listOf(MenuAction(R.string.play_all, AppIcons.PlayArrowFilled) { haptics(UiHaptic.Press); actions.playNew(current.filter == NewFilter.Started) }),
                        NewFilterLabels.map { (filter, label) -> MenuAction(label, AppIcons.Check.takeIf { filter == current.filter }) { haptics(UiHaptic.Select); vm.setFilter(filter) } },
                    ),
                )
            },
        ),
        contentPadding = padding,
        onSettings = onSettings,
        listState = listState,
        loading = s == null,
        lead = unfinished?.let { { Resume(it, onOpenPlayer, onOpenEpisode) } },
        refreshing = refreshing,
        onRefresh = vm::refresh,
        empty = when {
            s == null -> Blank
            !nothing -> null
            s.following -> emptyTab(R.string.tab_new, R.string.new_empty_title, R.string.new_empty_message)
            else -> emptyTab(R.string.tab_new, R.string.no_shows_title, R.string.no_shows_message, onFindShow)
        },
    ) {
        if (s == null) return@TabScaffold
        if (s.episodes.isEmpty() && s.total > 0) item(key = "filtered") { FilterEmpty(s.filter) }
        if (PlatformWays.newByDay) s.episodes.groupBy { publishDay(it.episode.publishedAt) }.forEach { (day, items) ->
            sectionHeader("day:$day") { dayName(items.first().episode.publishedAt) }
            episodes(items, days.of(day), onOpenEpisode)
        } else episodes(s.episodes, stack, onOpenEpisode)
    }
}

private val NewFilterLabels = mapOf(NewFilter.All to R.string.filter_all, NewFilter.Unplayed to R.string.filter_unplayed, NewFilter.Started to R.string.filter_started)

/** "9 h 20 min", or null for nothing. */
@Composable
private fun totalTime(ms: Long): String? {
    val minutes = (ms / 60_000).toInt()
    return when {
        minutes <= 0 -> null
        minutes < 60 -> stringResource(R.string.running_time_minutes, minutes)
        else -> stringResource(R.string.total_hours_minutes, minutes / 60, minutes % 60)
    }
}

/** The episode you left off in, as the skin draws it. */
@Immutable
internal class ResumeParts(
    val title: String,
    val show: String,
    /** The chapter you're in, or the show when there are none. */
    val place: String,
    val pictureUrl: String?,
    val showPictureUrl: String?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val left: String?,
    val onPlay: () -> Unit,
    val onOpen: () -> Unit,
) {
    val heard: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

@Composable
private fun Resume(unfinished: Unfinished, onOpenPlayer: () -> Unit, onOpenEpisode: (Long) -> Unit) {
    val item = unfinished.item
    val episode = item.episode
    val actions = LocalPlayerActions.current
    val nowPlaying = LocalNowPlaying.current
    val haptics = rememberUiHaptics()
    val current = nowPlaying.isCurrent(episode.id)
    val playing = current && nowPlaying.playing
    val position by produceState(episode.positionMs, episode.id, episode.positionMs, current, playing) {
        do {
            value = actions.positionOf(episode.id)?.takeIf { it > 0 } ?: episode.positionMs
            if (playing) delay(1_000)
        } while (playing)
    }
    val chapter = unfinished.chapters.lastOrNull { it.startMs <= position }
    val duration = episode.durationMs ?: 0L
    PlatformResume(ResumeParts(
        title = episode.title,
        show = item.showTitle,
        place = chapter?.title ?: item.showTitle,
        pictureUrl = chapter?.imageUrl ?: item.imageUrl,
        showPictureUrl = item.showImageUrl,
        playing = playing,
        positionMs = position,
        durationMs = duration,
        left = if (duration > 0) stringResource(R.string.time_left, runningTime((duration - position).coerceAtLeast(0))) else null,
        onPlay = { haptics(UiHaptic.Press); if (current) actions.togglePause() else actions.play(episode.id, null) },
        onOpen = { if (current) onOpenPlayer() else onOpenEpisode(episode.id) },
    ))
}

/** Shows: the ones you follow, as a wall of covers or a list. */
@Composable
fun ShowsTab(
    padding: PaddingValues,
    onSettings: () -> Unit,
    onFindShow: () -> Unit,
    onOpenShow: (Long) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    vm: ShowsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    RefreshProblems(vm)
    val s = state
    val haptics = rememberTapHaptics()
    BoxWithConstraints {
        val covers = Modemade.decisions.coverGrid
        val columns = covers.columnsIn(maxWidth, LocalDensity.current.fontScale)
        // The show with the newest episode leads the page, in a skin that leads with something.
        val featured = s?.shows?.takeIf { it.size > 1 && Modemade.decisions.recentStrip }?.maxByOrNull { it.latestAt ?: 0L }
        TabScaffold(
            head = TabHead(
                title = stringResource(R.string.tab_shows),
                count = s?.let { count(R.plurals.show_count, it.shows.size) },
                action = HeaderAction(AppIcons.Add, stringResource(R.string.find_a_show), line = stringResource(R.string.add_show), onClick = onFindShow),
                menu = s?.let { current ->
                    TabMenu(
                        stringResource(R.string.sort_and_view),
                        stringResource(SortLines.getValue(current.sort)),
                        listOf(
                            SortLabels.map { (sort, label) -> MenuAction(label, AppIcons.Check.takeIf { sort == current.sort }) { haptics(UiHaptic.Select); vm.setSort(sort) } },
                            listOf(
                                MenuAction(R.string.view_grid, AppIcons.Check.takeIf { current.grid }) { haptics(UiHaptic.Select); vm.setGrid(true) },
                                MenuAction(R.string.view_list, AppIcons.Check.takeIf { !current.grid }) { haptics(UiHaptic.Select); vm.setGrid(false) },
                            ),
                        ),
                        sorts = true,
                    )
                },
            ),
            contentPadding = padding,
            onSettings = onSettings,
            listState = listState,
            loading = s == null,
            lead = featured?.let { { PlatformFeaturedShow(it.show, latestStatus(it)) { onOpenShow(it.show.id) } } },
            refreshing = refreshing,
            onRefresh = vm::refresh,
            empty = when {
                s == null -> Blank
                s.shows.isEmpty() -> emptyTab(R.string.tab_shows, R.string.no_shows_title, R.string.no_shows_message, onFindShow)
                else -> null
            },
        ) {
            if (s == null) return@TabScaffold
            val shows = if (featured == null) s.shows else s.shows - featured
            if (s.grid) {
                itemsIndexed(shows.chunked(columns), key = { _, row -> "row:" + row.first().show.id }, contentType = { _, _ -> "grid-row" }) { _, row ->
                    Row(Modifier.bleed(PageSide - covers.edge).fillMaxWidth().padding(bottom = covers.rowGap), horizontalArrangement = Arrangement.spacedBy(covers.gap)) {
                        row.forEach { show ->
                            AppMediaTile(show.show.title, { FillArtwork(show.show.imageUrl, RectangleShape, Modifier.fillMaxSize(), title = show.show.title) },
                                { onOpenShow(show.show.id) }, Modifier.weight(1f), showStatus(show), titles = covers.titles)
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                itemsIndexed(shows, key = { _, show -> show.show.id }, contentType = { _, _ -> "show-row" }) { i, show ->
                    AppListRow(show.show.title, Modifier.animateItem().padding(bottom = SegmentGap), showStatus(show), groupPosition = GroupPosition(i, shows.size),
                        artwork = { FillArtwork(show.show.imageUrl, RectangleShape, Modifier.fillMaxSize(), title = show.show.title) },
                        onClick = { onOpenShow(show.show.id) })
                }
            }
        }
    }
}

private val SortLabels = mapOf(ShowsSort.Recent to R.string.sort_recent, ShowsSort.Title to R.string.sort_title, ShowsSort.Followed to R.string.sort_followed)
private val SortLines = mapOf(ShowsSort.Recent to R.string.sorted_recent, ShowsSort.Title to R.string.sorted_title, ShowsSort.Followed to R.string.sort_followed)

/** History: how much you've listened, what you've kept, then episodes in progress and played. */
@Composable
fun HistoryTab(
    padding: PaddingValues,
    onSettings: () -> Unit,
    onOpenEpisode: (Long) -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenSaved: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    vm: HistoryViewModel = hiltViewModel(),
    statsVm: ListeningRowViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val statsLine by statsVm.line.collectAsStateWithLifecycle()
    val s = state
    val stacks = rememberMagneticStacks()
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val emptyHistory = s != null && s.inProgress.isEmpty() && s.played.isEmpty()
    // Settings sit beside the search. A skin that keeps search with its tabs has them here.
    val settingsHere = Modemade.decisions.search == SearchPlacement.Dock
    TabScaffold(
        head = TabHead(
            title = stringResource(R.string.tab_history),
            action = if (s == null || emptyHistory) null else HeaderAction(AppIcons.DeleteSweep, stringResource(R.string.clear_history),
                line = stringResource(R.string.clear_history)) { confirmClear = true },
        ),
        contentPadding = padding,
        onSettings = onSettings,
        listState = listState,
        loading = s == null,
        empty = if (s == null) Blank else null,
    ) {
        if (s == null) return@TabScaffold
        item(key = "yours", contentType = "yours") {
            val recap = statsLine as? ListeningRowViewModel.Line.RecapReady
            val rows = listOfNotNull(
                Yours(listeningIcon(recap != null), stringResource(R.string.listening_shortcut), when (val line = statsLine) {
                    is ListeningRowViewModel.Line.RecapReady -> stringResource(R.string.recap_ready, line.year)
                    is ListeningRowViewModel.Line.Minutes -> pluralStringResource(R.plurals.minutes_this_week, line.minutes.toInt(), formatNumber(line.minutes.toInt()))
                    else -> stringResource(R.string.stats_summary_empty)
                }, onOpenStats),
                Yours(AppIcons.Bookmark, stringResource(R.string.saved), if (s.saved > 0) count(R.plurals.episode_count, s.saved) else null, onOpenSaved),
                Yours(AppIcons.Download, stringResource(R.string.downloads), when {
                    s.failed > 0 -> stringResource(R.string.failed_count, formatNumber(s.failed))
                    s.downloading > 0 -> stringResource(R.string.downloading_count, formatNumber(s.downloading))
                    s.queued > 0 -> stringResource(R.string.queued_count, formatNumber(s.queued))
                    s.downloaded > 0 -> count(R.plurals.episode_count, s.downloaded)
                    else -> null
                }, onOpenDownloads),
                if (settingsHere) Yours(AppIcons.Settings, stringResource(R.string.settings), null, onSettings) else null,
            )
            PlatformYours(rows)
        }
        if (emptyHistory) item(key = "none") {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 32.dp), Arrangement.spacedBy(4.dp)) {
                AppText(stringResource(R.string.history_empty_title), role = TextRole.Title)
                AppText(stringResource(R.string.history_empty_message), tone = TextTone.Secondary)
            }
        }
        if (s.inProgress.isNotEmpty()) {
            sectionHeader("in-progress") { stringResource(R.string.continue_listening) }
            episodes(s.inProgress, stacks.of("in-progress"), onOpenEpisode)
        }
        if (s.played.isNotEmpty()) {
            sectionHeader("played") { stringResource(R.string.played) }
            episodes(s.played, stacks.of("played"), onOpenEpisode)
        }
    }
    if (confirmClear) AppDialog(
        title = stringResource(R.string.clear_history_title),
        message = stringResource(R.string.clear_history_message),
        confirmLabel = stringResource(R.string.clear_history),
        dismissLabel = stringResource(R.string.cancel),
        onConfirm = { confirmClear = false; vm.clear() },
        onDismiss = { confirmClear = false },
        destructive = true,
    )
}

/** What you keep, and what you've heard. */
internal class Yours(val icon: Int, val label: String, val detail: String?, val onClick: () -> Unit)

@Composable
internal fun YoursList(rows: List<Yours>) = AppListGroup {
    rows.forEachIndexed { i, row ->
        AppListRow(row.label, Modifier.padding(bottom = if (i < rows.lastIndex && !Modemade.decisions.titleInBar) SegmentGap else 0.dp), row.detail, leading = { SkinGlyph(row.icon) },
            trailing = { AppSymbol(UiSymbol.ChevronRight) }, groupPosition = GroupPosition(i, rows.size), onClick = row.onClick)
    }
}

private fun LazyListScope.episodes(items: List<EpisodeWithShow>, stack: MagneticStackState, onOpenEpisode: (Long) -> Unit) {
    itemsIndexed(items, key = { _, e -> e.episode.id }, contentType = { _, _ -> "episode" }) { i, e ->
        EpisodeRow(e, i, items.size, stack, onClick = { onOpenEpisode(e.episode.id) }, modifier = Modifier.animateItem())
    }
}

/** Nothing yet: blank while the list loads. */
private val Blank: @Composable () -> Unit = {}

/** A tab with nothing in it, with a way to fill it when there is one. */
private fun emptyTab(@StringRes tab: Int, @StringRes title: Int, @StringRes message: Int, onAction: (() -> Unit)? = null): @Composable () -> Unit = {
    val haptics = rememberTapHaptics()
    PlatformTabEmpty(stringResource(tab), stringResource(title), stringResource(message),
        onAction?.let { LabeledAction(stringResource(R.string.no_shows_action), { haptics(UiHaptic.Press); it() }) })
}

/** A filter that leaves nothing to show. With Unplayed, which New opens on, you've heard everything. */
@Composable
private fun FilterEmpty(filter: NewFilter) {
    Text(
        stringResource(if (filter == NewFilter.Unplayed) R.string.up_to_date else R.string.no_matches),
        style = Modemade.tokens.typography.body,
        color = Modemade.tokens.colors.secondaryText,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp),
        textAlign = TextAlign.Center,
    )
}

/** "3 new episodes", "1 in progress" or "All caught up". */
@Composable
private fun showStatus(summary: ShowSummary): String = when {
    summary.newCount > 0 -> count(R.plurals.new_episode_count, summary.newCount)
    summary.inProgressCount > 0 -> count(R.plurals.in_progress_count, summary.inProgressCount)
    else -> stringResource(R.string.up_to_date)
}

/** The same, saying when for an episode that has only just come out. */
@Composable
private fun latestStatus(summary: ShowSummary): String = when (summary.latestAt?.takeIf { summary.newCount > 0 }?.let { dateGroup(it) }) {
    DateGroup.Today -> stringResource(R.string.new_episode_today)
    DateGroup.Yesterday -> stringResource(R.string.new_episode_yesterday)
    else -> showStatus(summary)
}

/** Shows a pull to refresh's problem once, in the app's message bar. */
@Composable
internal fun RefreshProblems(vm: RefreshingViewModel) {
    val problem by vm.problem.collectAsStateWithLifecycle()
    val messages = LocalUiMessages.current
    val message = when (problem) {
        RefreshProblem.SomeFailed -> stringResource(R.string.refresh_failed)
        RefreshProblem.Offline -> stringResource(R.string.refresh_offline)
        null -> null
    }
    LaunchedEffect(problem) {
        val shown = problem ?: return@LaunchedEffect
        messages?.show(message.orEmpty())
        vm.problemShown(shown)
    }
}
