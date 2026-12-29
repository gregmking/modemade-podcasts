package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.podcasts.core.ui.label
import com.gregmking.modemade.podcasts.data.downloads.DownloadStatus
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.data.downloads.DownloadTask
import com.gregmking.modemade.podcasts.core.haptics.Haptics
import com.gregmking.modemade.podcasts.feature.player.PlayerActions
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.LocalDownloads
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.MagneticStackState
import com.gregmking.modemade.podcasts.core.ui.MagneticSwipeRow
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.SwipeAction
import com.gregmking.modemade.podcasts.core.ui.highlight
import com.gregmking.modemade.podcasts.core.ui.publishDate
import com.gregmking.modemade.podcasts.core.ui.rememberTaskOf
import com.gregmking.modemade.podcasts.core.ui.rememberStackRowShape
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions

/** What a row says about an episode, worked out once. The skin decides how much of it to show, and where. */
@Immutable
internal class EpisodeRowParts(
    val title: AnnotatedString,
    /** Whose it is. Null on that show's own page. */
    val show: String?,
    /** When it came out. */
    val date: String,
    /** Its place in the show, on that show's own page. Trailers have none. */
    val number: Int?,
    val pictureUrl: String?,
    /** The show, to make up a cover from. */
    val coverTitle: String,
    val played: Boolean,
    val current: Boolean,
    val playing: Boolean,
    /** How much of it you've heard; 0 when it's new or finished. */
    val heard: Float,
    /** "47 min", or "12 min left". */
    val length: String,
    /** The same on the clock: "47:10". */
    val clock: String,
    /** Something to know about its download, while there is. */
    val status: String?,
    val failed: Boolean,
    val playLabel: String,
    val onPlay: () -> Unit,
    /** Puts an episode that's played back among the ones that aren't. */
    val onUnplayed: () -> Unit,
    val first: Boolean,
    val last: Boolean,
) {
    /** How far along it is, for a screen reader. */
    fun progress(): Modifier = if (heard > 0f) Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(heard, 0f..1f) } else Modifier
}

/**
 * One episode in a list. Tapping the row opens [onClick], the episode's page; holding it opens what
 * else can be done with it. Swiped one way it joins Up next, the other way it's marked played.
 */
@Composable
fun EpisodeRow(
    item: EpisodeWithShow,
    index: Int,
    count: Int,
    stack: MagneticStackState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The list has episodes of several shows, so each row says whose it is. */
    showsShow: Boolean = true,
    number: Int? = null,
    onMarkOlder: (() -> Unit)? = null,
    /** Words to pick out in the title, in search. */
    highlight: List<String> = emptyList(),
) {
    val episode = item.episode
    val nowPlaying = LocalNowPlaying.current
    val actions = LocalPlayerActions.current
    val task = LocalDownloads.current.rememberTaskOf(episode.id)
    val haptics = rememberHaptics()
    val c = MaterialTheme.colorScheme
    val current = nowPlaying.isCurrent(episode.id)
    val playing = current && nowPlaying.playing
    var menuOpen by remember { mutableStateOf(false) }
    val playOrPause = {
        haptics.press()
        if (current) actions.togglePause() else actions.play(episode.id, null)
    }
    val markPlayed = SwipeAction(
        if (episode.played) AppIcons.CheckCircle else AppIcons.CheckCircleFilled,
        stringResource(if (episode.played) R.string.swipe_unplayed else R.string.played),
        c.secondaryContainer,
        c.onSecondaryContainer,
        removes = false,
    ) { actions.setPlayed(episode.id, !episode.played) }
    // Queues the episode, or takes it back out if it's already up next. Not for the one playing,
    // which can't be queued behind itself.
    val queued = nowPlaying.isUpNext(episode.id)
    val queue = if (current) null else SwipeAction(
        if (queued) AppIcons.RemoveFromQueue else AppIcons.AddToQueue,
        stringResource(if (queued) R.string.swipe_unqueue else R.string.swipe_queue),
        c.primary,
        c.onPrimary,
        removes = false,
    ) { if (queued) actions.removeFromUpNext(episode.id) else actions.addToUpNext(episode.id) }
    val queueLabel = stringResource(if (queued) R.string.remove_from_queue else R.string.add_to_queue)
    val playedLabel = stringResource(if (episode.played) R.string.mark_unplayed else R.string.mark_played)
    val status = task?.let { stringResource(it.status.label) }
    val marks = listOfNotNull(
        stringResource(R.string.played).takeIf { episode.played },
        stringResource(R.string.downloaded).takeIf { task == null && episode.isDownloaded },
        stringResource(R.string.saved).takeIf { episode.isSaved },
    ).joinToString()
    val shape = rememberStackRowShape(stack, index, count)
    val length = timeLabel(episode)
    val duration = episode.durationMs?.takeIf { it > 0 }
    val parts = EpisodeRowParts(
        title = highlight(episode.title, highlight, c.primary),
        show = item.showTitle.takeIf { showsShow },
        date = publishDate(episode.publishedAt),
        number = number,
        pictureUrl = item.imageUrl,
        coverTitle = item.showTitle,
        played = episode.played,
        current = current,
        playing = playing,
        heard = if (episode.played || duration == null) 0f else (episode.positionMs.toFloat() / duration).coerceIn(0f, 1f),
        length = length,
        clock = duration?.let { clockTime(if (episode.played) it else (it - episode.positionMs).coerceAtLeast(0)) }.orEmpty(),
        status = status,
        failed = task?.status == DownloadStatus.Failed,
        playLabel = listOf(stringResource(if (playing) R.string.pause else R.string.play), length).filter { it.isNotEmpty() }.joinToString(),
        onPlay = playOrPause,
        onUnplayed = { haptics.toggle(false); actions.setPlayed(episode.id, false) },
        first = index == 0,
        last = index == count - 1,
    )
    MagneticSwipeRow(
        stack,
        index,
        shape,
        startAction = queue,
        endAction = markPlayed,
        modifier = modifier.semantics {
            customActions = listOfNotNull(
                queue?.let { CustomAccessibilityAction(queueLabel) { it.onSwipe(); true } },
                CustomAccessibilityAction(playedLabel) { markPlayed.onSwipe(); true },
            )
        },
    ) {
        Box(Modifier.fillMaxWidth().padding(bottom = SegmentGap)) {
            PlatformEpisodeRow(parts, shape, Modifier
                .combinedClickable(
                    onClick = onClick,
                    onLongClickLabel = stringResource(R.string.more_options),
                    onLongClick = { menuOpen = true },
                )
                .semantics { if (marks.isNotEmpty()) stateDescription = marks })
            Box(Modifier.align(Alignment.CenterEnd)) {
                EpisodeMenu(item, menuOpen, { menuOpen = false }, showsShow, onMarkOlder, playOrPause)
            }
        }
    }
}

/** Everything that can be done with an episode, from holding its row. */
@Composable
private fun EpisodeMenu(item: EpisodeWithShow, open: Boolean, onDismiss: () -> Unit, showsShow: Boolean, onMarkOlder: (() -> Unit)?, playOrPause: () -> Unit) {
    val episode = item.episode
    val nowPlaying = LocalNowPlaying.current
    val actions = LocalPlayerActions.current
    val task = LocalDownloads.current.rememberTaskOf(episode.id)
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val current = nowPlaying.isCurrent(episode.id)
    GroupedMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        groups = listOf(
            listOfNotNull(
                if (current && nowPlaying.playing) MenuAction(R.string.pause, AppIcons.PauseFilled, onClick = playOrPause)
                else MenuAction(R.string.play, AppIcons.PlayArrowFilled, onClick = playOrPause),
                MenuAction(R.string.play_next, AppIcons.PlaylistPlay) { actions.playNext(episode.id) }.takeIf { !current },
                when {
                    current -> null
                    nowPlaying.isUpNext(episode.id) -> MenuAction(R.string.remove_from_queue, AppIcons.RemoveFromQueue) { actions.removeFromUpNext(episode.id) }
                    else -> MenuAction(R.string.add_to_queue, AppIcons.AddToQueue) { actions.addToUpNext(episode.id) }
                },
                playedAction(episode, actions, haptics),
            ),
            listOfNotNull(
                savedAction(episode, actions, haptics),
                downloadAction(episode, task, actions, haptics),
            ),
            listOfNotNull(
                onMarkOlder?.let { MenuAction(R.string.mark_older, AppIcons.CheckCircle, onClick = it) },
                MenuAction(R.string.go_to_show, AppIcons.Podcasts) { actions.openShow(episode.showId) }.takeIf { showsShow },
                MenuAction(R.string.share, AppIcons.Share) { context.startActivity(shareIntent(item)) },
            ),
        ),
    )
}

/** "47 min", or "12 min left"; trailers and bonuses say so until you start them. */
@Composable
private fun timeLabel(episode: EpisodeEntity): String {
    val length = episode.durationMs?.let { runningTime(it) }
    val time = when {
        !episode.played && episode.positionMs > 0 && episode.durationMs != null ->
            stringResource(R.string.time_left, runningTime((episode.durationMs - episode.positionMs).coerceAtLeast(0)))
        else -> length
    }
    val kind = if (!episode.played && episode.positionMs > 0) null else when (episode.type) {
        "trailer" -> stringResource(R.string.trailer)
        "bonus" -> stringResource(R.string.bonus)
        else -> null
    }
    return listOfNotNull(kind, time).joinToString(" · ")
}

/** How far into an episode you are; nothing for one not started, played, or of unknown length. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EpisodeProgress(episode: EpisodeEntity, modifier: Modifier = Modifier, thickness: Dp = 4.dp) {
    if (episode.played || episode.positionMs <= 0 || episode.durationMs == null || episode.durationMs <= 0) return
    // Flat: this only shows for an episode that isn't playing, and a wave means playing.
    LinearProgressIndicator(
        progress = { (episode.positionMs.toFloat() / episode.durationMs).coerceIn(0f, 1f) },
        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
        gapSize = 0.dp,
        drawStopIndicator = {},
        modifier = modifier.height(thickness),
    )
}

/**
 * A heading's key in a lazy list, kept apart from the rows' own: a list with the same key twice
 * crashes, and a heading is often named after what it heads ("notes" above the notes).
 */
internal fun headingKey(name: String) = "heading:$name"

/** A heading above a group of rows ("Today", "Episodes"). */
fun LazyListScope.sectionHeader(key: String, text: @Composable () -> String) = item(key = headingKey(key), contentType = "header") {
    PlatformSectionHeading(text())
}

/** Marks an episode played or unplayed, wherever its menu opens. */
internal fun playedAction(episode: EpisodeEntity, actions: PlayerActions, haptics: Haptics) = MenuAction(
    if (episode.played) R.string.mark_unplayed else R.string.mark_played,
    if (episode.played) AppIcons.CheckCircleFilled else AppIcons.CheckCircle,
) { haptics.toggle(!episode.played); actions.setPlayed(episode.id, !episode.played) }

/** Saves an episode for later, or stops saving it. */
internal fun savedAction(episode: EpisodeEntity, actions: PlayerActions, haptics: Haptics) = MenuAction(
    if (episode.isSaved) R.string.remove_saved else R.string.save_episode,
    if (episode.isSaved) AppIcons.BookmarkFilled else AppIcons.Bookmark,
) { haptics.toggle(!episode.isSaved); actions.setSaved(episode.id, !episode.isSaved) }

/** What there is to do about an episode's download, or null when it can't be downloaded. */
internal fun downloadAction(episode: EpisodeEntity, task: DownloadTask?, actions: PlayerActions, haptics: Haptics): MenuAction? = when {
    task?.status == DownloadStatus.Failed -> MenuAction(R.string.retry_download, AppIcons.Sync) { actions.download(episode.id) }
    task != null -> MenuAction(R.string.cancel_download, AppIcons.Close) { actions.cancelDownload(episode.id) }
    episode.isDownloaded -> MenuAction(R.string.remove_download, AppIcons.Delete) { actions.removeDownload(episode.id) }
    !episode.canDownload -> null
    else -> MenuAction(R.string.download, AppIcons.Download) { haptics.press(); actions.download(episode.id) }
}
