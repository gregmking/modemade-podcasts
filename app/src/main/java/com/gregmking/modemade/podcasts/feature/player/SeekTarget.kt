package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.runtime.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player

/** A scrub belongs to the actual player item occurrence, not just its episode ID. */
internal data class SeekTarget(val item: MediaItem?, val index: Int, val epoch: Long, val duration: Long, val allowed: Boolean) {
    val enabled get() = item != null && duration > 0 && allowed
}
internal class SeekSession(private val player: Player) : Player.Listener {
    private var epoch = 0L
    var target by mutableStateOf(read())
        private set
    private fun read() = SeekTarget(player.currentMediaItem, player.currentMediaItemIndex, epoch, player.duration,
        player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM))
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { epoch++; target = read() }
    override fun onEvents(player: Player, events: Player.Events) { target = read() }
    fun commit(expected: SeekTarget, fraction: Float): Boolean {
        if (!expected.enabled || expected != read() || !fraction.isFinite()) return false
        player.seekTo((fraction.coerceIn(0f, 1f) * expected.duration).toLong())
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
