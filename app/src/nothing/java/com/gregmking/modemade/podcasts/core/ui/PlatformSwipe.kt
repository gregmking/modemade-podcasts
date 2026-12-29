package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.design.PageSide
import kotlin.math.roundToInt

/** One row moves with the finger and locks. Everything else stays where it is. */
internal val PlatformSwipeFeel = SwipeFeel(resists = false, givesWay = false, stop = 96.dp)

/** A square block of ink from the edge of the screen, with one word on it. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun BoxScope.PlatformSwipeReveal(action: SwipeAction, room: () -> Float, armed: Boolean, left: Boolean) {
    val colors = Modemade.tokens.colors
    Box(Modifier.align(if (left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight).fillMaxHeight()
        .layout { measurable, constraints ->
            // The room is measured from the row, which starts inside the page's margin.
            val margin = PageSide.roundToPx()
            val width = room().roundToInt() + margin
            val block = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
            layout(room().roundToInt(), constraints.maxHeight) { block.place(if (left) -margin else 0, 0) }
        }.background(colors.onPage).clipToBounds(), contentAlignment = if (left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight) {
        AppStyledText(action.label, Modemade.tokens.typography.body.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
            if (left) Modifier.absolutePadding(left = PageSide) else Modifier.absolutePadding(right = PageSide), colors.page, maxLines = 1)
    }
}
