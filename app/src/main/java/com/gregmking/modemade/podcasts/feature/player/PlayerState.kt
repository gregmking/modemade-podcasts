package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.gregmking.modemade.podcasts.core.ui.NowPlaying
import com.gregmking.modemade.podcasts.playback.episodeId
import com.gregmking.modemade.podcasts.playback.upNextIds

/** Which episode is loaded, whether it's playing and what's up next, for marking episodes in lists. */
@Composable
fun rememberNowPlaying(player: Player?): NowPlaying {
    fun read(p: Player?) = NowPlaying(
        episodeId = p?.currentMediaItem?.episodeId,
        // Not isPlaying: that blinks off while the stream buffers.
        playing = p != null && p.playWhenReady &&
            (p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_BUFFERING),
        upNext = p?.upNextIds().orEmpty(),
    )
    var now by remember(player) { mutableStateOf(read(player)) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) { now = read(player) }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }
    return now
}

/** Whether the stream failed; false again when playback recovers. */
@Composable
fun rememberPlayerError(player: Player): Boolean = rememberFrom(player) { it.playerError != null }.value

/**
 * Why the episode isn't playing though it was asked to, if the stream failed. The last episode comes back paused,
 * and one that can't load then may well play later.
 */
@Composable
internal fun rememberWhyStopped(player: Player): PlaybackException? =
    rememberFrom(player) { p -> p.playerError.takeIf { p.playWhenReady } }.value

/** Where the player is, as of its last change. It doesn't move along while it plays. */
@Composable
internal fun rememberPlace(player: Player): State<Long> = rememberFrom(player) { it.currentPosition }

@Composable
private fun <T> rememberFrom(player: Player, read: (Player) -> T): State<T> {
    val value = remember(player) { mutableStateOf(read(player)) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) { value.value = read(player) }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return value
}
