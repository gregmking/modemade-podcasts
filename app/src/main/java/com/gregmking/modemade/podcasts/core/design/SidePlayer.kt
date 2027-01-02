package com.gregmking.modemade.podcasts.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.Modemade

/** The card that Now Playing has beside the app. */
internal class SidePlayer(val width: Dp, val margin: Dp, val shape: Shape) {
    /** The app keeps the width of a small tablet, and the card room for its controls. */
    fun fits(window: DpSize) = window.width >= width + margin * 2 + 600.dp && window.height >= 480.dp
}

private val bars @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** The app's own part of the window, before the card. */
@Composable
internal fun Modifier.before(card: SidePlayer): Modifier = background(Modemade.tokens.colors.page)
    .windowInsetsPadding(bars.only(WindowInsetsSides.End)).padding(end = card.width + card.margin * 2)

/** Now Playing in its card, or in the [whole] window for as long as a video has that. The keyboard is for the app, unless you are [typing] in the card. */
@Composable
internal fun SidePlayerCard(card: SidePlayer, whole: Boolean, typing: Boolean, content: @Composable () -> Unit) = Box(Modifier.fillMaxSize(), Alignment.CenterEnd) {
    Box(
        if (whole) Modifier.fillMaxSize()
        else Modifier.windowInsetsPadding(bars.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)).padding(card.margin)
            .width(card.width).fillMaxHeight().clip(card.shape)
            // The far edge is the app's.
            .consumeWindowInsets(bars.only(WindowInsetsSides.Start).let { if (typing) it else it.union(WindowInsets.ime) }),
    ) { content() }
}
