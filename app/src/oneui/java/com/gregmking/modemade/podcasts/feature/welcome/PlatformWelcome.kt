package com.gregmking.modemade.podcasts.feature.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp

/** Three covers, as they'll lie in your library. */
@Composable
internal fun PlatformWelcomeArt(modifier: Modifier) = Box(modifier, Alignment.Center) {
    Box(Modifier.size(320.dp, 210.dp)) {
        Cover(OneUiArt.Pages, Modifier.offset(0.dp, 20.dp).size(130.dp))
        Cover(OneUiArt.Leaf, Modifier.offset(190.dp, 0.dp).size(130.dp))
        Cover(OneUiArt.Boat, Modifier.offset(77.dp, 40.dp).size(166.dp))
    }
}

private enum class OneUiArt(val ground: Color, val ink: Color) { Pages(Color(0xFFE8833A), Color(0xFFFFE9BF)), Leaf(Color(0xFF5E7F2F), Color(0xFFEFF6CF)), Boat(Color(0xFF1E3A66), Color(0xFFF4C24E)) }

@Composable
private fun Cover(art: OneUiArt, modifier: Modifier) = Box(modifier.shadow(10.dp, RoundedCornerShape(26.dp)).background(art.ground, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).drawBehind {
    val u = size.width / 100f
    when (art) {
        OneUiArt.Pages -> {
            drawCircle(art.ink, 27 * u, center)
            for (i in 0..2) drawRoundRect(art.ground, Offset(38 * u, (40 + i * 8) * u), Size((if (i == 2) 15 else 24) * u, 4 * u), CornerRadius(2 * u))
        }
        OneUiArt.Leaf -> {
            drawPath(Path().apply { moveTo(26 * u, 74 * u); cubicTo(22 * u, 42 * u, 44 * u, 26 * u, 76 * u, 24 * u); cubicTo(76 * u, 58 * u, 58 * u, 78 * u, 26 * u, 74 * u); close() }, art.ink)
            drawLine(art.ground, Offset(26 * u, 74 * u), Offset(58 * u, 42 * u), 4 * u)
        }
        OneUiArt.Boat -> {
            drawCircle(art.ink, 19 * u, Offset(64 * u, 36 * u))
            drawPath(Path().apply { moveTo(28 * u, 60 * u); lineTo(68 * u, 60 * u); lineTo(60 * u, 73 * u); lineTo(37 * u, 73 * u); close() }, Color(0xFFF7E3B0))
            drawPath(Path().apply { moveTo(0f, 72 * u); cubicTo(20 * u, 62 * u, 32 * u, 78 * u, 52 * u, 74 * u); cubicTo(72 * u, 70 * u, 84 * u, 66 * u, 100 * u, 72 * u); lineTo(100 * u, 100 * u); lineTo(0f, 100 * u); close() }, Color(0xFF0F2444))
        }
    }
}) {}
