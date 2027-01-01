package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** A panel over Now Playing. */
internal enum class PlayerPanel { Speed, Chapters, UpNext }

/** What is open in Now Playing. Held outside it, this lasts when the player moves to another place in the window. */
@Stable
internal class PlayerPages(view: PlayerView = PlayerView.Cover, panel: PlayerPanel? = null, fullscreen: Boolean = false, searching: Boolean = false) {
    /** What is where the cover goes. */
    var view by mutableStateOf(view)
    var panel by mutableStateOf(panel)
    /** The video has the whole window. */
    var fullscreen by mutableStateOf(fullscreen)
    /** The search in the transcript is open. */
    var searching by mutableStateOf(searching)

    val inUse get() = fullscreen || panel != null || view != PlayerView.Cover

    /** Nothing of the player is over the rest of the app. */
    fun uncover() { fullscreen = false; panel = null }

    fun reset() { uncover(); view = PlayerView.Cover; searching = false }

    companion object {
        val Saver = listSaver<PlayerPages, Any?>({ listOf(it.view, it.panel, it.fullscreen, it.searching) },
            { PlayerPages(it[0] as PlayerView, it[1] as PlayerPanel?, it[2] as Boolean, it[3] as Boolean) })
    }
}

@Composable
internal fun rememberPlayerPages() = rememberSaveable(saver = PlayerPages.Saver) { PlayerPages() }
