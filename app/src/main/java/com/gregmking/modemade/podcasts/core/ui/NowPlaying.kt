package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

/** The episode loaded in the player, whether it's playing (rather than paused), and the episodes up next. */
@Immutable
data class NowPlaying(val episodeId: Long?, val playing: Boolean, val upNext: Set<Long> = emptySet()) {
    fun isCurrent(episodeId: Long) = this.episodeId == episodeId
    fun isUpNext(episodeId: Long) = episodeId in upNext
}

/** Provided by the app shell, so any episode row can mark the current episode. */
val LocalNowPlaying = compositionLocalOf { NowPlaying(null, false) }
