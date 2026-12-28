package com.gregmking.modemade.podcasts.playback

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import kotlinx.coroutines.guava.await

/** The episodes that play after the current one, in order. */
fun Player.upNext(): List<MediaItem> =
    if (mediaItemCount == 0) emptyList() else (currentMediaItemIndex + 1 until mediaItemCount).map(::getMediaItemAt)

/** Where an episode is among the ones still to come, as a player index; null if it isn't. */
private fun Player.upcomingIndexOf(episodeId: Long): Int? =
    (currentMediaItemIndex + 1 until mediaItemCount).firstOrNull { getMediaItemAt(it).episodeId == episodeId }

/** Puts an episode right after the current one, moving it there if it was already coming up. False if it's the one loaded. */
fun Player.playNext(episodeId: Long): Boolean {
    if (currentMediaItem?.episodeId == episodeId) return false
    if (this is MediaController) return submitUpNext(UpNextRequest(UpNextEdit.Next, currentMediaItem?.episodeId, listOf(episodeId))) != null
    val next = currentMediaItemIndex + 1
    val from = upcomingIndexOf(episodeId)
    if (from != null && getMediaItemAt(from).mediaMetadata.isPicked) {
        moveMediaItem(from, next)
    } else {
        // One that was only following on is added anew, so it counts as picked from now on.
        if (from != null) removeMediaItem(from)
        addMediaItem(next, bareItem(episodeId))
    }
    return true
}

/** Puts an episode at the end of Up next. False if it's the one loaded or already coming up. */
fun Player.addToUpNext(episodeId: Long): Boolean {
    if (currentMediaItem?.episodeId == episodeId || upcomingIndexOf(episodeId) != null) return false
    if (this is MediaController) return submitUpNext(UpNextRequest(UpNextEdit.Insert, currentMediaItem?.episodeId, listOf(episodeId), picked = listOf(true))) != null
    addMediaItem(mediaItemCount, bareItem(episodeId))
    return true
}

/** The ids of the episodes still to come. */
fun Player.upNextIds(): Set<Long> =
    if (mediaItemCount == 0) emptySet() else (currentMediaItemIndex + 1 until mediaItemCount).mapNotNullTo(HashSet()) { getMediaItemAt(it).episodeId }

/** Moves an episode to [to] places after the next one. */
fun Player.moveUpNext(episodeId: Long, to: Int) {
    val from = upcomingIndexOf(episodeId) ?: return
    val target = currentMediaItemIndex + 1 + to
    if (from == target || target !in (currentMediaItemIndex + 1) until mediaItemCount) return
    if (this is MediaController) {
        val visibleBefore = upNextIdentities().filterNot { it == episodeId }.drop(to.coerceAtLeast(0))
        submitUpNext(UpNextRequest(UpNextEdit.Move, currentMediaItem?.episodeId, listOf(episodeId), visibleBefore))
    } else moveMediaItem(from, target)
}

/** The reorder sheet can be mid-drag while its controller receives a queue update.
 * Use anchors from the displayed order, not from the newly received controller order. */
fun Player.moveUpNextBefore(episodeId: Long, before: List<Long>) {
    if (upcomingIndexOf(episodeId) == null) return
    if (this is MediaController) {
        submitUpNext(UpNextRequest(UpNextEdit.Move, currentMediaItem?.episodeId, listOf(episodeId), before))
    } else {
        val remaining = upNextIdentities().filterNot { it == episodeId }
        val target = before.firstNotNullOfOrNull { remaining.indexOf(it).takeIf { index -> index >= 0 } } ?: remaining.size
        moveUpNext(episodeId, target)
    }
}

/** Takes an episode out. Returns how far along it was, for [insertUpNext] (Undo); null if it wasn't there. */
fun Player.removeUpNext(episodeId: Long): Int? {
    val index = upcomingIndexOf(episodeId) ?: return null
    val relative = index - currentMediaItemIndex - 1
    if (this is MediaController) {
        if (submitUpNext(UpNextRequest(UpNextEdit.Remove, currentMediaItem?.episodeId, listOf(episodeId))) == null) return null
    } else removeMediaItem(index)
    return relative
}

/** Puts an episode back [at] places after the next one, or last if fewer are left. */
fun Player.insertUpNext(episodeId: Long, at: Int) {
    if (mediaItemCount == 0 || currentMediaItem?.episodeId == episodeId || upcomingIndexOf(episodeId) != null) return
    if (this is MediaController) {
        submitUpNext(UpNextRequest(UpNextEdit.Insert, currentMediaItem?.episodeId, listOf(episodeId),
            upNextIdentities().drop(at.coerceAtLeast(0)), listOf(true)))
    } else addMediaItem((currentMediaItemIndex + 1 + at).coerceAtMost(mediaItemCount), bareItem(episodeId))
}

/** An episode by id alone: the service fills in the address and details. */
private fun bareItem(episodeId: Long, picked: Boolean = true) = MediaItem.Builder()
    .setMediaId(episodeId.toString())
    .setMediaMetadata(MediaMetadata.Builder().setExtras(Bundle().apply { putBoolean(Args.PICKED, picked) }).build())
    .build()

/** Bulk marks should have the same effect as individual marks. Keep the loaded item and
 * remove contiguous runs in reverse so indices stay valid and long serials use few commands. */
internal fun Player.removePlayedFromQueue(ids: Set<Long>) {
    if (ids.isEmpty() || mediaItemCount == 0) return
    if (this is MediaController) {
        val visible = upNextIdentities().filter { it in ids }
        visible.chunked(10_000).forEach { batch ->
            submitUpNext(UpNextRequest(UpNextEdit.Remove, currentMediaItem?.episodeId, batch))
        }
        return
    }
    val first = currentMediaItemIndex + 1
    var end = mediaItemCount
    while (end > first) {
        var start = end
        while (start > first && getMediaItemAt(start - 1).episodeId in ids) start--
        if (start < end) removeMediaItems(start, end)
        end = start - 1
    }
}

/** Empties Up next. Returns what was in it, for [restoreUpNext] (Undo). */
fun Player.clearUpNext(): List<MediaItem> {
    val cleared = upNext()
    if (cleared.isNotEmpty()) removeMediaItems(currentMediaItemIndex + 1, mediaItemCount)
    return cleared
}

/** Clear by intent rather than a possibly stale controller index range. Return exactly what
 * the service removed, including any late restored items, so Undo is complete. */
suspend fun Player.clearUpNextResolved(): List<MediaItem> {
    if (this !is MediaController) return clearUpNext()
    val current = currentMediaItem?.episodeId ?: return emptyList()
    val result = sendCustomCommand(SessionCommand(Commands.CLEAR_UP_NEXT, Bundle.EMPTY), Bundle().apply { putLong("current", current) }).await()
    if (result.resultCode != SessionResult.RESULT_SUCCESS) return emptyList()
    return clearedItems(result.extras)
}

internal fun clearedItems(extras: Bundle): List<MediaItem> {
    val ids = extras.getLongArray(Args.CLEARED_IDS) ?: return emptyList()
    val picked = extras.getBooleanArray(Args.CLEARED_PICKED) ?: return emptyList()
    if (ids.size != picked.size) return emptyList()
    return ids.indices.map { bareItem(ids[it], picked[it]) }
}

/** Puts back what [clearUpNext] took out, in the same order. */
fun Player.restoreUpNext(cleared: List<MediaItem>) {
    if (mediaItemCount == 0) return
    val here = upNextIds() + setOfNotNull(currentMediaItem?.episodeId)
    val back = cleared.mapNotNull { item -> item.episodeId?.takeIf { it !in here }?.let { bareItem(it, item.mediaMetadata.isPicked) } }
    if (back.isEmpty()) return
    if (this is MediaController) {
        val restored = back.mapNotNull { item -> item.episodeId?.let { it to item.mediaMetadata.isPicked } }
        submitUpNext(UpNextRequest(UpNextEdit.Insert, currentMediaItem?.episodeId, restored.map { it.first }, picked = restored.map { it.second }))
    } else addMediaItems(mediaItemCount, back)
}

/** Skips to an episode that's coming up, and plays it. */
fun Player.playUpNext(episodeId: Long) {
    val index = upcomingIndexOf(episodeId) ?: return
    if (this is MediaController) {
        submitUpNext(UpNextRequest(UpNextEdit.Play, currentMediaItem?.episodeId, listOf(episodeId)))
        return
    }
    seekTo(index, 0)
    if (playbackState == Player.STATE_IDLE) prepare()
    play()
}

/** User-facing actions wait for the service's decision before showing success/Undo. */
suspend fun Player.playNextResolved(episodeId: Long): Boolean {
    if (this !is MediaController) return playNext(episodeId)
    if (currentMediaItem?.episodeId == episodeId) return false
    return resolveUpNext(UpNextRequest(UpNextEdit.Next, currentMediaItem?.episodeId, listOf(episodeId))) != null
}

suspend fun Player.addToUpNextResolved(episodeId: Long): Boolean {
    if (this !is MediaController) return addToUpNext(episodeId)
    if (currentMediaItem?.episodeId == episodeId || upcomingIndexOf(episodeId) != null) return false
    return resolveUpNext(UpNextRequest(UpNextEdit.Insert, currentMediaItem?.episodeId, listOf(episodeId), picked = listOf(true))) != null
}

suspend fun Player.removeUpNextResolved(episodeId: Long): RemovedUpNext? {
    val index = upcomingIndexOf(episodeId) ?: return null
    if (this is MediaController) {
        val response = resolveUpNext(UpNextRequest(UpNextEdit.Remove, currentMediaItem?.episodeId, listOf(episodeId))) ?: return null
        return RemovedUpNext.read(response.extras)
    }
    val position = RemovedUpNext(index - currentMediaItemIndex - 1,
        (index + 1 until mediaItemCount).mapNotNull { getMediaItemAt(it).episodeId }, getMediaItemAt(index).mediaMetadata.isPicked)
    removeMediaItem(index)
    return position
}

fun Player.insertUpNext(episodeId: Long, removed: RemovedUpNext) {
    if (mediaItemCount == 0 || currentMediaItem?.episodeId == episodeId || upcomingIndexOf(episodeId) != null) return
    if (this is MediaController) {
        submitUpNext(UpNextRequest(UpNextEdit.Insert, currentMediaItem?.episodeId, listOf(episodeId), removed.before, listOf(removed.picked)))
    } else {
        val target = removed.before.firstNotNullOfOrNull(::upcomingIndexOf) ?: mediaItemCount
        addMediaItem(target, bareItem(episodeId, removed.picked))
    }
}
