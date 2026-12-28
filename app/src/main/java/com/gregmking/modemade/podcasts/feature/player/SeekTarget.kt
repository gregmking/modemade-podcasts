package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.runtime.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline

/**
 * A scrub belongs to the actual player item occurrence, not just its episode ID. Only that
 * occurrence decides equality: the length often changes from the feed's to the file's as audio
 * loads, and that must not drop a finger already on the bar.
 */
internal data class SeekTarget(val item: MediaItem?, val index: Int, val epoch: Long) {
    var duration: Long = 0L
        private set
    var enabled: Boolean = false
        private set

    /** Nothing is loaded yet, so the player can only be told which item and place to start from. */
    var loading: Boolean = false
        private set

    constructor(item: MediaItem?, index: Int, epoch: Long, duration: Long, allowed: Boolean, loading: Boolean) : this(item, index, epoch) {
        this.duration = duration
        this.enabled = item != null && duration > 0 && allowed
        this.loading = loading
    }

    fun sameAs(other: SeekTarget) = this == other && duration == other.duration && enabled == other.enabled && loading == other.loading
}
internal class SeekSession(private val player: Player) : Player.Listener {
    private var epoch = 0L
    var target by mutableStateOf(read(), object : SnapshotMutationPolicy<SeekTarget> {
        override fun equivalent(a: SeekTarget, b: SeekTarget) = a.sameAs(b)
    })
        private set

    private fun read(): SeekTarget {
        val index = player.currentMediaItemIndex
        // Until audio loads Media3 has a placeholder with no length, and refuses a seek within the
        // item. It does accept one naming the item, and starts there once the audio arrives.
        val timeline = player.currentTimeline
        val loading = index in 0 until timeline.windowCount && timeline.getWindow(index, Timeline.Window()).isPlaceholder
        val duration = player.duration.takeIf { it > 0 } ?: player.mediaMetadata.durationMs?.takeIf { loading } ?: 0L
        val allowed = player.isCommandAvailable(
            if (loading) Player.COMMAND_SEEK_TO_MEDIA_ITEM else Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
        )
        return SeekTarget(player.currentMediaItem, index, epoch, duration, allowed, loading)
    }
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { epoch++; target = read() }
    override fun onEvents(player: Player, events: Player.Events) { target = read() }
    fun commit(expected: SeekTarget, fraction: Float): Boolean {
        val now = read()
        if (!expected.enabled || !now.enabled || expected != now || !fraction.isFinite()) return false
        val position = (fraction.coerceIn(0f, 1f) * now.duration).toLong()
        if (now.loading) player.seekTo(now.index, position) else player.seekTo(position)
        return true
    }
}
@Composable
internal fun rememberSeekSession(player: Player): SeekSession {
    val session = remember(player) { SeekSession(player) }
    DisposableEffect(player, session) {
        player.addListener(session)
        onDispose { player.removeListener(session) }
    }
    return session
}
