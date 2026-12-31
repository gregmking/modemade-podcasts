package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.podcasts.core.motion.Motion
import kotlin.math.roundToInt

/** Rows hold on, snap free, and push the ones around them aside. */
internal val PlatformSwipeFeel = SwipeFeel(resists = true, givesWay = true, stop = null)

/** A bubble that fills the room the row leaves behind. */
@Composable
internal fun BoxScope.PlatformSwipeReveal(action: SwipeAction, room: () -> Float, armed: Boolean, left: Boolean) {
    val c = MaterialTheme.colorScheme
    val (fill, ink) = when (action.kind) {
        SwipeKind.Main -> c.primary to c.onPrimary
        SwipeKind.Other -> c.secondaryContainer to c.onSecondaryContainer
        SwipeKind.Remove -> c.errorContainer to c.onErrorContainer
    }
    val scale by animateFloatAsState(if (armed) 1f else 0.82f, Motion.component(), label = "bubble")
    Box(Modifier.align(if (left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight).fillMaxHeight()
        .layout { measurable, constraints ->
            val width = (room() - 6.dp.toPx()).roundToInt().coerceIn(0, constraints.maxWidth)
            val bubble = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
            layout(width, constraints.maxHeight) { bubble.place(0, 0) }
        }.clip(RoundedCornerShape(56.dp)).background(fill), contentAlignment = Alignment.Center) {
        Column(Modifier.requiredWidth(96.dp).graphicsLayer {
            alpha = ((room() - 48.dp.toPx()) / 40.dp.toPx()).coerceIn(0f, 1f); scaleX = scale; scaleY = scale
        }, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
            Icon(painterResource(action.icon), null, Modifier.size(30.dp), ink)
            Text(action.label, color = ink, maxLines = 1,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight(700)))
        }
    }
}
