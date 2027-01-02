package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.design.PageSide
import kotlin.math.roundToInt

/** One row moves with the finger. Everything else stays where it is. */
internal val PlatformSwipeFeel = SwipeFeel(resists = false, givesWay = false, stop = null)

/** The color of what the swipe does, from the edge of the screen, with its name on it. */
@Composable
internal fun BoxScope.PlatformSwipeReveal(action: SwipeAction, room: () -> Float, @Suppress("UNUSED_PARAMETER") armed: Boolean, left: Boolean) {
    val colors = Modemade.tokens.colors
    Box(Modifier.align(if (left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight).fillMaxHeight()
        .layout { measurable, constraints ->
            // The room is measured from the row, which starts inside the page's margin.
            val margin = PageSide.roundToPx()
            val width = room().roundToInt() + margin
            val block = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
            layout(room().roundToInt(), constraints.maxHeight) { block.place(if (left) -margin else 0, 0) }
        }.background(if (action.kind == SwipeKind.Remove) colors.error else colors.accent).clipToBounds(),
        contentAlignment = if (left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight) {
        AppStyledText(action.label, Modemade.tokens.typography.label,
            if (left) Modifier.absolutePadding(left = PageSide + 12.dp) else Modifier.absolutePadding(right = PageSide + 12.dp), colors.onAccent, maxLines = 1)
    }
}
