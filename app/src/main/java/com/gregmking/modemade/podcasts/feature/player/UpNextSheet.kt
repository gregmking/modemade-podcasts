package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.ui.graphics.Color
import androidx.media3.common.util.UnstableApi
import androidx.annotation.OptIn
import com.gregmking.modemade.design.api.decisions
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.AppSymbol
import androidx.compose.ui.graphics.RectangleShape
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.design.SheetRowColor
import com.gregmking.modemade.podcasts.core.design.SkinText
import com.gregmking.modemade.podcasts.core.ui.Icon
import com.gregmking.modemade.podcasts.core.ui.Surface
import com.gregmking.modemade.podcasts.core.ui.Text
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import kotlinx.coroutines.delay
import com.gregmking.modemade.podcasts.core.ui.PlatformSheet
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.gregmking.modemade.podcasts.core.ui.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.MagneticSwipeRow
import com.gregmking.modemade.podcasts.core.ui.SwipeAction
import com.gregmking.modemade.podcasts.core.ui.SwipeKind
import com.gregmking.modemade.podcasts.core.ui.rememberMagneticStackState
import com.gregmking.modemade.podcasts.core.ui.rememberStackRowShape
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.playback.clearUpNextResolved
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.gregmking.modemade.podcasts.playback.episodeId
import com.gregmking.modemade.podcasts.playback.moveUpNextBefore
import com.gregmking.modemade.podcasts.playback.playUpNext
import com.gregmking.modemade.podcasts.playback.removeUpNext
import com.gregmking.modemade.podcasts.playback.restoreUpNext
import com.gregmking.modemade.podcasts.playback.upNext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private const val DROP_ANSWER_MS = 2_000L

@Composable
private fun rememberUpNext(player: Player): List<MediaItem> {
    var items by remember(player) { mutableStateOf(player.upNext()) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION)) items = player.upNext()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return items
}

/**
 * What plays after this episode, in order. Tap one to play it now, drag its handle to move it,
 * swipe it away to take it out.
 */
@Composable
fun UpNextSheet(player: Player, onDismiss: () -> Unit) = PlatformSheet(onDismiss) { UpNextList(player) }

@Composable
internal fun ColumnScope.UpNextList(player: Player) {
    val queue = rememberUpNext(player)
    val haptics = rememberUiHaptics()
    // The list as shown: follows the player, except mid-drag, when it follows the finger.
    var shown by remember { mutableStateOf(queue) }
    var dragging by remember { mutableStateOf(false) }
    // The queue as it was at a drop. The service makes the move, so what was dropped stays put
    // until it answers; if it refuses, the row goes back.
    var dropped by remember { mutableStateOf<List<MediaItem>?>(null) }
    LaunchedEffect(queue, dragging, dropped) {
        if (dragging) return@LaunchedEffect
        if (dropped === queue) delay(DROP_ANSWER_MS)
        dropped = null
        shown = queue
    }
    // What Clear took out, to put back with Undo while the sheet is open.
    var cleared by remember { mutableStateOf(emptyList<MediaItem>()) }
    var clearing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val stack = rememberMagneticStackState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = shown.indexOfFirst { it.mediaId == from.key }
        val b = shown.indexOfFirst { it.mediaId == to.key }
        if (a >= 0 && b >= 0 && a != b) {
            haptics(UiHaptic.ScrubTick)
            shown = shown.toMutableList().apply { add(b, removeAt(a)) }
            stack.reorderingIndex = b
        }
    }
    fun moveShown(episodeId: Long, to: Int) {
        val visibleBefore = shown.filterNot { it.episodeId == episodeId }.drop(to.coerceAtLeast(0))
            .mapNotNull { it.episodeId }
        player.moveUpNextBefore(episodeId, visibleBefore)
    }
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(if (shown.isEmpty()) R.string.nothing_up_next else R.string.up_next),
            style = ListTitle,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (shown.isNotEmpty()) {
            TextButton(enabled = !clearing, onClick = {
                haptics(UiHaptic.Press)
                clearing = true
                scope.launch {
                    try { cleared = player.clearUpNextResolved() }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { /* Session disconnected; no Undo for an unconfirmed edit. */ }
                    finally { clearing = false }
                }
            }) { Text(stringResource(R.string.clear_queue)) }
        } else if (cleared.isNotEmpty() && !clearing) {
            TextButton(onClick = { haptics(UiHaptic.Press); player.restoreUpNext(cleared); cleared = emptyList() }) { Text(stringResource(R.string.undo)) }
        }
    }
    val withNow = Modemade.decisions.listsInPlayer
    LazyColumn(state = listState, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
        // In the player itself, the list starts with what's on.
        if (withNow) item(key = "now", contentType = "now") { NowRow(player) }
        itemsIndexed(shown, key = { _, item -> item.mediaId }) { i, item ->
            val id = item.episodeId ?: return@itemsIndexed
            ReorderableItem(reorder, key = item.mediaId) { lifted ->
                val lift by animateDpAsState(if (lifted) 8.dp else 0.dp, Motion.fade(), label = "lift")
                val scale by animateFloatAsState(if (lifted) 1.02f else 1f, Motion.component(), label = "drag-scale")
                val shape = rememberStackRowShape(stack, i, shown.size)
                val moveUp = stringResource(R.string.move_up)
                val moveDown = stringResource(R.string.move_down)
                val removeLabel = stringResource(R.string.remove_from_queue)
                val remove = SwipeAction(AppIcons.RemoveFromQueue, stringResource(R.string.swipe_remove), SwipeKind.Remove) { player.removeUpNext(id) }
                MagneticSwipeRow(
                    stack = stack,
                    index = i,
                    shape = shape,
                    startAction = remove,
                    endAction = remove,
                    enabled = !lifted,
                    modifier = Modifier.semantics {
                        customActions = listOfNotNull(
                            CustomAccessibilityAction(moveUp) { moveShown(id, i - 1); true }.takeIf { i > 0 },
                            CustomAccessibilityAction(moveDown) { moveShown(id, i + 1); true }.takeIf { i < shown.lastIndex },
                            CustomAccessibilityAction(removeLabel) { player.removeUpNext(id); true },
                        )
                    },
                ) {
                    UpNextRow(
                        item = item,
                        shape = shape,
                        onClick = { haptics(UiHaptic.Press); player.playUpNext(id) },
                        modifier = Modifier.padding(bottom = SegmentGap).graphicsLayer { scaleX = scale; scaleY = scale }.shadow(lift.coerceAtLeast(0.dp), shape),
                        // Over the other rows, so they mustn't show through.
                        color = if (lifted) SheetRowColor else ListRowColor,
                    ) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .draggableHandle(
                                    onDragStarted = {
                                        dragging = true
                                        stack.reorderingIndex = i
                                        haptics(UiHaptic.Threshold)
                                    },
                                    onDragStopped = {
                                        stack.reorderingIndex = -1
                                        moveShown(id, shown.indexOfFirst { it.mediaId == item.mediaId })
                                        dropped = queue
                                        dragging = false
                                        haptics(UiHaptic.Confirm)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            // TalkBack moves rows with their Move up and Move down actions instead.
                            Icon(painterResource(AppIcons.DragHandle), contentDescription = null, tint = Modemade.tokens.colors.secondaryText)
                        }
                    }
                }
            }
        }
    }
}

/** The episode that's on, with a sign for what a tap does to it. */
@OptIn(UnstableApi::class)
@Composable
private fun NowRow(player: Player) {
    val item = rememberNowPlaying(player).episodeId?.let { player.currentMediaItem } ?: return
    val haptics = rememberUiHaptics()
    val playPause = rememberPlayPauseButtonState(player)
    val pause = !playPause.showPlay
    val progress = rememberProgressStateWithTickInterval(player, tickIntervalMs = 1_000)
    val left = item.mediaMetadata.durationMs?.let { stringResource(R.string.time_left, runningTime((it - progress.currentPositionMs).coerceAtLeast(0))) }
    UpNextRow(item, RectangleShape, { haptics(UiHaptic.Press); playPause.onClick() }, note = left) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { AppSymbol(if (pause) UiSymbol.Pause else UiSymbol.Play, stringResource(if (pause) R.string.pause else R.string.play), Modifier.size(20.dp)) }
    }
}

@Composable
private fun UpNextRow(item: MediaItem, shape: Shape, onClick: () -> Unit, modifier: Modifier = Modifier, note: String? = null, color: Color = ListRowColor, handle: @Composable () -> Unit) {
    val metadata = item.mediaMetadata
    val c = Modemade.tokens.colors
    Surface(shape = shape, color = color, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable(onClick = onClick).heightIn(min = 72.dp).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Artwork(metadata.artworkUri?.toString(), 48.dp)
            Column(Modifier.weight(1f)) {
                Text(metadata.title?.toString().orEmpty(), style = SkinText.rowName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(metadata.artist?.toString(), note ?: metadata.durationMs?.let { runningTime(it) }).joinToString(PlatformWays.between),
                    style = Modemade.tokens.typography.supporting,
                    color = c.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            handle()
        }
    }
}
