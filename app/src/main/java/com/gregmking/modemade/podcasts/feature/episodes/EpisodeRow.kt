package com.gregmking.modemade.podcasts.feature.episodes

import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.podcasts.core.ui.icon
import com.gregmking.modemade.podcasts.core.ui.label
import com.gregmking.modemade.podcasts.data.downloads.DownloadStatus
import androidx.compose.animation.animateColorAsState
import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS
import com.gregmking.modemade.design.api.Modemade
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.gregmking.modemade.podcasts.core.ui.IconButton
import androidx.compose.material3.IconButtonDefaults
import com.gregmking.modemade.podcasts.core.ui.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.listItem
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.LocalDownloads
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.MagneticStackState
import com.gregmking.modemade.podcasts.core.ui.MagneticSwipeRow
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.NowPlayingBars
import com.gregmking.modemade.podcasts.core.ui.SwipeAction
import com.gregmking.modemade.podcasts.core.ui.highlight
import com.gregmking.modemade.podcasts.core.ui.publishDate
import com.gregmking.modemade.podcasts.core.ui.rememberTaskOf
import com.gregmking.modemade.podcasts.core.ui.rememberStackRowShape
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions

/**
 * One episode in a segmented list: artwork (in lists that mix shows), a line naming the show or
 * the date, the title, and a play button showing how long it is or how much is left, with Mark
 * played and a menu beside it. Tapping the row opens [onClick], the episode's page; holding it
 * opens the menu; swiping it either way marks it played, or unplayed again.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    /** Whether to show each episode's artwork thumbnail (defaults to [showsShow]). */
    showsArtwork: Boolean = showsShow,
    onMarkOlder: (() -> Unit)? = null,
    /** False under a heading that already gives the day. */
    showsDate: Boolean = true,
    /** Words to pick out in the title, in search. */
    highlight: List<String> = emptyList(),
) {
    val episode = item.episode
    val nowPlaying = LocalNowPlaying.current
    val downloads = LocalDownloads.current
    val actions = LocalPlayerActions.current
    val task = downloads.rememberTaskOf(episode.id)
    val downloading = task != null && task.status != DownloadStatus.Failed
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val current = nowPlaying.isCurrent(episode.id)
    // Nothing keeps its red for the current episode, not for every mark and name.
    val mark = if (!MATERIAL_SCREENS) c.onSurface else c.primary
    val titleColor by animateColorAsState(if (episode.played) c.onSurfaceVariant else c.onSurface, Motion.fade(), label = "episode-title")
    val showColor by animateColorAsState(if (episode.played || !showsShow || !MATERIAL_SCREENS) c.onSurfaceVariant else c.primary, Motion.fade(), label = "episode-show")
    val date = if (showsDate) publishDate(episode.publishedAt) else ""
    val overline = when {
        showsShow && date.isNotEmpty() -> stringResource(R.string.show_and_date, item.showTitle, date)
        showsShow -> item.showTitle
        else -> date
    }
    var menuOpen by remember { mutableStateOf(false) }
    val playOrPause = {
        haptics.press()
        if (current) actions.togglePause() else actions.play(episode.id, null)
    }
    val markPlayed = SwipeAction(
        if (episode.played) AppIcons.CheckCircle else AppIcons.CheckCircleFilled,
        if (!MATERIAL_SCREENS) c.primaryContainer else c.primary,
        if (!MATERIAL_SCREENS) c.onPrimaryContainer else c.onPrimary,
        removes = false,
    ) { actions.setPlayed(episode.id, !episode.played) }
    // A left swipe queues the episode, or takes it back out if it's already up next. Not for the
    // one playing, which can't be queued behind itself.
    val queued = nowPlaying.isUpNext(episode.id)
    val queue = if (current) null else SwipeAction(
        if (queued) AppIcons.RemoveFromQueue else AppIcons.AddToQueue,
        c.secondaryContainer,
        c.onSecondaryContainer,
        removes = false,
    ) { if (queued) actions.removeFromUpNext(episode.id) else actions.addToUpNext(episode.id) }
    val queueLabel = stringResource(if (queued) R.string.remove_from_up_next else R.string.add_to_up_next)
    val shape = rememberStackRowShape(stack, index, count)
    MagneticSwipeRow(
        stack,
        index,
        shape,
        startAction = markPlayed,
        endAction = queue,
        modifier = modifier.semantics {
            if (queue != null) customActions = listOf(CustomAccessibilityAction(queueLabel) { queue.onSwipe(); true })
        },
    ) {
        Surface(shape = shape, color = c.listItem, modifier = Modifier.fillMaxWidth().padding(bottom = SegmentGap)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = onClick,
                        onLongClickLabel = stringResource(R.string.more_options),
                        onLongClick = { menuOpen = true },
                    )
                    .padding(start = 14.dp, end = 4.dp, top = 14.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (showsArtwork) Artwork(item.imageUrl, 56.dp)
                Column(Modifier.weight(1f)) {
                    if (overline.isNotEmpty()) Text(
                        overline,
                        style = MaterialTheme.typography.labelMedium,
                        color = showColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                    Text(
                        highlight(episode.title, highlight, c.primary),
                        style = MaterialTheme.typography.titleMedium,
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp, end = 10.dp),
                    )
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (episode.played && !current) {
                                EpisodeMeta(episode)
                            } else {
                                PlayChip(episode, current, playing = current && nowPlaying.playing, onClick = playOrPause, modifier = Modifier.weight(1f, fill = false))
                                // While it plays, the chip says so and Now Playing shows where.
                                // Large text needs the room for how much is left.
                                if (!(current && nowPlaying.playing) && LocalDensity.current.fontScale < 1.5f) EpisodeProgress(episode, Modifier.width(44.dp))
                            }
                            if (task != null && task.status != DownloadStatus.Running) {
                                Icon(painterResource(task.status.icon), stringResource(task.status.label),
                                    tint = if (task.status == DownloadStatus.Failed) c.error else mark, modifier = Modifier.size(16.dp))
                            } else if (task != null) {
                                val downloadProgress = task.progress
                                val downloadingLabel = stringResource(R.string.downloading)
                                val indicator = Modifier.size(16.dp).semantics { contentDescription = downloadingLabel }
                                if (downloadProgress > 0f) {
                                    CircularProgressIndicator(progress = { downloadProgress }, color = mark, strokeWidth = 2.dp, modifier = indicator)
                                } else {
                                    CircularProgressIndicator(color = mark, strokeWidth = 2.dp, modifier = indicator)
                                }
                            } else if (episode.isDownloaded) {
                                Icon(
                                    painterResource(AppIcons.DownloadDone),
                                    contentDescription = stringResource(R.string.downloaded),
                                    tint = mark,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            if (episode.isSaved) {
                                Icon(
                                    painterResource(AppIcons.BookmarkFilled),
                                    contentDescription = stringResource(R.string.saved),
                                    tint = mark,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        IconToggleButton(
                            checked = episode.played,
                            onCheckedChange = { haptics.toggle(it); actions.setPlayed(episode.id, it) },
                            shapes = IconButtonDefaults.toggleableShapes(),
                        ) {
                            Icon(
                                painterResource(if (episode.played) AppIcons.CheckCircleFilled else AppIcons.CheckCircle),
                                contentDescription = stringResource(if (episode.played) R.string.mark_unplayed else R.string.mark_played),
                                tint = if (episode.played) mark else c.onSurfaceVariant,
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, shapes = IconButtonDefaults.shapes()) {
                                Icon(painterResource(AppIcons.MoreVert), contentDescription = stringResource(R.string.more_options), tint = c.onSurfaceVariant)
                            }
                            GroupedMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                groups = listOf(
                                    listOfNotNull(
                                        if (current && nowPlaying.playing) MenuAction(R.string.pause, AppIcons.PauseFilled, onClick = playOrPause)
                                        else MenuAction(R.string.play, AppIcons.PlayArrowFilled, onClick = playOrPause),
                                        MenuAction(R.string.play_next, AppIcons.PlaylistPlay) { actions.playNext(episode.id) }.takeIf { !current },
                                        when {
                                            current -> null
                                            queued -> MenuAction(R.string.remove_from_up_next, AppIcons.RemoveFromQueue) { actions.removeFromUpNext(episode.id) }
                                            else -> MenuAction(R.string.add_to_up_next, AppIcons.AddToQueue) { actions.addToUpNext(episode.id) }
                                        },
                                        MenuAction(
                                            if (episode.played) R.string.mark_unplayed else R.string.mark_played,
                                            if (episode.played) AppIcons.CheckCircle else AppIcons.CheckCircleFilled,
                                        ) { haptics.toggle(!episode.played); actions.setPlayed(episode.id, !episode.played) },
                                    ),
                                    listOfNotNull(
                                        MenuAction(
                                            if (episode.isSaved) R.string.remove_saved else R.string.save_episode,
                                            if (episode.isSaved) AppIcons.BookmarkFilled else AppIcons.Bookmark,
                                        ) { haptics.toggle(!episode.isSaved); actions.setSaved(episode.id, !episode.isSaved) },
                                        when {
                                            task?.status == DownloadStatus.Failed -> MenuAction(R.string.retry_download, AppIcons.Sync) { actions.download(episode.id) }
                                            downloading -> MenuAction(R.string.cancel_download, AppIcons.Close) { actions.cancelDownload(episode.id) }
                                            episode.isDownloaded -> MenuAction(R.string.remove_download, AppIcons.Delete) { actions.removeDownload(episode.id) }
                                            !episode.canDownload -> null
                                            else -> MenuAction(R.string.download, AppIcons.Download) { haptics.press(); actions.download(episode.id) }
                                        },
                                    ),
                                    listOfNotNull(
                                        onMarkOlder?.let { MenuAction(R.string.mark_older, AppIcons.CheckCircle, onClick = it) },
                                        MenuAction(R.string.go_to_show, AppIcons.Podcasts) { actions.openShow(episode.showId) }.takeIf { showsShow },
                                        MenuAction(R.string.share, AppIcons.Share) { context.startActivity(shareIntent(item)) },
                                    ),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The button under an episode's title: play (or pause, for the one playing) with how long it is or how much is left. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayChip(episode: EpisodeEntity, current: Boolean, playing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val container by animateColorAsState(if (!MATERIAL_SCREENS) c.secondaryContainer else if (current) c.primary else c.secondaryContainer, Motion.fade(), label = "chip")
    val content by animateColorAsState(if (!MATERIAL_SCREENS) { if (current) c.primary else c.onSecondaryContainer } else if (current) c.onPrimary else c.onSecondaryContainer, Motion.fade(), label = "chip-content")
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        contentColor = content,
        modifier = modifier,
    ) {
        Row(
            Modifier.heightIn(min = if (!MATERIAL_SCREENS) 48.dp else 36.dp).padding(start = 10.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (playing) {
                val pause = stringResource(R.string.pause)
                NowPlayingBars(playing = true, color = content, size = 16.dp, modifier = Modifier.semantics { contentDescription = pause })
            } else {
                // Read out with the length beside it: "Play, 47 min".
                Icon(painterResource(AppIcons.PlayArrowFilled), contentDescription = stringResource(R.string.play), modifier = Modifier.size(20.dp))
            }
            val text = if (playing) stringResource(R.string.playing) else timeLabel(episode)
            if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** "47 min", "12 min left", or "Played · 58 min"; trailers and bonuses say so until you start them. */
@Composable
private fun timeLabel(episode: EpisodeEntity): String {
    val length = episode.durationMs?.let { runningTime(it) }
    val time = when {
        episode.played -> length?.let { stringResource(R.string.played_length, it) } ?: stringResource(R.string.played)
        episode.positionMs > 0 && episode.durationMs != null ->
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
        trackColor = if (!MATERIAL_SCREENS) Modemade.tokens.colors.outline else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
        gapSize = 0.dp,
        drawStopIndicator = {},
        modifier = modifier.height(thickness),
    )
}

/** An episode's length or status as plain text, such as "Played · 49 min" with a check. */
@Composable
fun EpisodeMeta(episode: EpisodeEntity, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val text = timeLabel(episode)
    if (text.isEmpty()) return
    Row(modifier.heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (episode.played) Icon(painterResource(AppIcons.Check), contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A heading's key in a lazy list, kept apart from the rows' own: a list with the same key twice
 * crashes, and a heading is often named after what it heads ("notes" above the notes).
 */
internal fun headingKey(name: String) = "heading:$name"

/** A heading above a group of rows ("Today", "Episodes"). */
fun LazyListScope.sectionHeader(key: String, text: @Composable () -> String) = item(key = headingKey(key), contentType = "header") {
    Text(
        text(),
        style = MaterialTheme.typography.labelLarge,
        color = if (!MATERIAL_SCREENS) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
}
