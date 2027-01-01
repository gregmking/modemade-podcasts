package com.gregmking.modemade.podcasts.feature.player

import androidx.media3.ui.compose.state.rememberSeekForwardButtonState
import androidx.media3.ui.compose.state.rememberSeekBackButtonState
import androidx.compose.ui.res.pluralStringResource
import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.design.api.AppMiniPlayer
import com.gregmking.modemade.design.api.LabeledAction
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.RectangleShape
import androidx.media3.ui.compose.state.rememberNextButtonState
import com.gregmking.modemade.design.api.RecordedLevels
import com.gregmking.modemade.design.api.rememberSoundLevels
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.playback.episodeId
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberCurrentMediaItemState
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.state.rememberProgressStateWithTickCount
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.CoverTheme
import com.gregmking.modemade.podcasts.core.design.rememberCoverSeed
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.playback.isConnectionTrouble
import kotlin.math.roundToInt

/**
 * The mini player above the navigation bar, in the episode's artwork colors. Tap or swipe up to
 * open Now Playing. Hidden while nothing is loaded; it rises in when an episode starts and sinks
 * away when playback ends.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(
    player: Player,
    expanded: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = rememberCurrentMediaItemState(player)
    // Keep showing the last episode while the card leaves, so it doesn't blank on the way out.
    val lastShown = remember { LastShown(item.mediaMetadata) }
    val metadata = if (item.mediaItem != null) item.mediaMetadata else lastShown.metadata
    SideEffect { if (item.mediaItem != null) lastShown.metadata = item.mediaMetadata }
    val artUrl = metadata.artworkUri?.toString()
    val playPause = rememberPlayPauseButtonState(player)
    val next = rememberNextButtonState(player)
    val back = rememberSeekBackButtonState(player)
    val forward = rememberSeekForwardButtonState(player)
    val episodeId = item.mediaItem?.episodeId
    val heard = LocalEpisodeLevels.current
    val recorded = remember(heard, episodeId) { episodeId?.let { heard?.invoke(it) } }
    AnimatedVisibility(
        visible = item.mediaItem != null,
        enter = expandVertically(Motion.surface(), expandFrom = Alignment.Top) + slideInVertically(Motion.surface()) { it } + fadeIn(Motion.fade()),
        exit = shrinkVertically(Motion.surface(), shrinkTowards = Alignment.Top) + slideOutVertically(Motion.surface()) { it } + fadeOut(Motion.fade()),
    ) {
        // Its place is kept while the full player covers it, so the page underneath doesn't move.
        Box(modifier.fillMaxWidth().heightIn(min = 76.dp)) {
            AnimatedVisibility(visible = !expanded, enter = fadeIn(), exit = fadeOut()) {
                // Ticks only while visible; Now Playing has its own seek bar.
                val progress = rememberProgressStateWithTickCount(player, totalTickCount = 300)
                fun duration() = player.duration.takeIf { it > 0 } ?: metadata.durationMs ?: 0L
                // Without a connection the player knows where it is, but not how long the episode is; the episode itself does.
                val place = rememberPlace(player)
                fun fraction(): Float = progress.currentPositionProgress.let { known ->
                    if (known > 0f || player.duration > 0) known else if (duration() > 0) place.value.toFloat() / duration() else 0f
                }.coerceIn(0f, 1f)
                // Counted in minutes, so it recomposes once a minute rather than on each tick.
                val minutesLeft by remember(progress, metadata) {
                    derivedStateOf { (duration() * (1f - fraction()) / 60_000f).roundToInt() }
                }
                val failure = rememberWhyStopped(player)
                val levels = rememberSoundLevels(recorded, { player.currentPosition }, duration(), !playPause.showPlay)
                CoverTheme(rememberCoverSeed(artUrl)) {
                    AppMiniPlayer(
                        title = metadata.title?.toString().orEmpty(),
                        subtitle = if (failure != null) stringResource(if (failure.isConnectionTrouble()) R.string.check_connection else R.string.cant_play)
                            else if (minutesLeft > 0) stringResource(R.string.time_left, runningTime(minutesLeft * 60_000L)) else metadata.artist?.toString().orEmpty(),
                        artwork = { FillArtwork(artUrl, RectangleShape, Modifier.fillMaxSize(), title = metadata.artist?.toString()) },
                        playing = !playPause.showPlay,
                        toggleLabel = stringResource(if (playPause.showPlay) R.string.play else R.string.pause),
                        openLabel = stringResource(R.string.now_playing),
                        onToggle = playPause::onClick, onOpen = onOpen,
                        progress = (::fraction).takeIf { failure == null },
                        previous = if (PlatformWays.skipsInMini) (back.seekBackAmountMs / 1_000).toInt().let { s -> LabeledAction(pluralStringResource(R.plurals.skip_back, s, s), back::onClick, back.isEnabled, { PlatformSkipSign(s, forward = false) }) } else null,
                        next = if (PlatformWays.skipsInMini) (forward.seekForwardAmountMs / 1_000).toInt().let { s -> LabeledAction(pluralStringResource(R.plurals.skip_forward, s, s), forward::onClick, forward.isEnabled, { PlatformSkipSign(s, forward = true) }) }
                            else if (next.isEnabled) LabeledAction(stringResource(R.string.next_episode), next::onClick) else null,
                        interactionKey = item.mediaItem?.mediaId, toggleEnabled = playPause.isEnabled, levels = levels,
                        time = { clockTime((duration() - player.currentPosition).coerceAtLeast(0L)) },
                    )
                }
            }
        }
    }
}

/** How loud an episode was at each moment heard so far, by its id. */
internal val LocalEpisodeLevels = compositionLocalOf<((Long) -> RecordedLevels)?> { null }

/** The episode the card last showed; written after composition, read while the card leaves. */
private class LastShown(var metadata: MediaMetadata)
