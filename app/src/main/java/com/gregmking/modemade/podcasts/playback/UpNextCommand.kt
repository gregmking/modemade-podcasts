package com.gregmking.modemade.podcasts.playback

import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.guava.await

internal enum class UpNextEdit { Insert, Next, Remove, Move, Play, Clear }

/** Captures the actual episode occurrence and ordered visible destination, not a stale index. */
internal data class UpNextRequest(
    val edit: UpNextEdit,
    val current: Long?,
    val ids: List<Long>,
    val before: List<Long> = emptyList(),
    val picked: List<Boolean> = emptyList(),
) {
    fun bundle() = Bundle().apply {
        putString("edit", edit.name)
        putLong("current", current ?: -1L)
        putLongArray("ids", ids.toLongArray())
        putLongArray("before", before.toLongArray())
        putBooleanArray("picked", picked.toBooleanArray())
    }

    companion object {
        fun read(args: Bundle): UpNextRequest? {
            val edit = UpNextEdit.entries.firstOrNull { it.name == args.getString("edit") } ?: return null
            if (edit == UpNextEdit.Clear) return null // use the explicit CLEAR command
            val ids = args.getLongArray("ids") ?: return null
            val before = args.getLongArray("before") ?: return null
            val picked = args.getBooleanArray("picked") ?: return null
            if (ids.isEmpty() || ids.size > 20_000 || before.size > 20_000 ||
                ids.any { it <= 0 } || before.any { it <= 0 } ||
                ids.distinct().size != ids.size || before.distinct().size != before.size) return null
            if (edit in setOf(UpNextEdit.Next, UpNextEdit.Move, UpNextEdit.Play) && ids.size != 1) return null
            if ((edit == UpNextEdit.Insert && picked.size != ids.size) ||
                (edit != UpNextEdit.Insert && picked.isNotEmpty())) return null
            return UpNextRequest(edit, args.getLong("current", -1L).takeIf { it > 0L }, ids.toList(), before.toList(), picked.toList())
        }
    }
}

/** The authoritative removed entry, with its original manual marker and surviving successors for Undo. */
data class RemovedUpNext(val index: Int, val before: List<Long>, val picked: Boolean) {
    internal fun bundle() = Bundle().apply {
        putInt("removed_index", index)
        putLongArray("removed_before", before.toLongArray())
        putBoolean("removed_picked", picked)
    }

    companion object {
        internal fun read(extras: Bundle): RemovedUpNext? {
            val index = extras.getInt("removed_index", -1)
            val before = extras.getLongArray("removed_before") ?: return null
            if (index < 0 || before.any { it <= 0L }) return null
            return RemovedUpNext(index, before.toList(), extras.getBoolean("removed_picked"))
        }
    }
}

internal fun MediaController.submitUpNext(request: UpNextRequest): ListenableFuture<SessionResult>? {
    val command = SessionCommand(Commands.EDIT_UP_NEXT, Bundle.EMPTY)
    if (!isSessionCommandAvailable(command)) return null
    return sendCustomCommand(command, request.bundle())
}

internal suspend fun MediaController.resolveUpNext(request: UpNextRequest): SessionResult? = try {
    submitUpNext(request)?.await()?.takeIf { it.resultCode == SessionResult.RESULT_SUCCESS }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

internal fun Player.upNextIdentities() = upNext().mapNotNull { it.episodeId }
