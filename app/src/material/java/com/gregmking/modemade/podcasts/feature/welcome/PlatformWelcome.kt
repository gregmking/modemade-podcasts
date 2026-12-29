package com.gregmking.modemade.podcasts.feature.welcome

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.core.ui.AppIcons

/** Expressive shapes around a slowly turning cookie with the podcast mark. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlatformWelcomeArt(modifier: Modifier) {
    // Read while drawing (graphicsLayer), so the turning redraws the shapes without recomposing.
    val transition = rememberInfiniteTransition(label = "welcome-shapes")
    val spin = transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing), RepeatMode.Restart), label = "spin",
    )
    val counterSpin = transition.animateFloat(
        0f, -360f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "counter-spin",
    )
    val c = MaterialTheme.colorScheme
    Box(modifier) {
        Box(Modifier.align(Alignment.Center).offset(y = 20.dp).size(260.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin.value }.background(c.primaryContainer, MaterialShapes.Cookie12Sided.toShape()))
            Icon(painterResource(AppIcons.Podcasts), contentDescription = null, tint = c.onPrimaryContainer, modifier = Modifier.size(96.dp))
        }
        Box(Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = 40.dp).size(92.dp).graphicsLayer { rotationZ = counterSpin.value }.background(c.tertiaryContainer, MaterialShapes.Flower.toShape()))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-6).dp, y = (-8).dp).rotate(-24f).size(104.dp, 52.dp).background(c.secondaryContainer, CircleShape))
        Box(Modifier.align(Alignment.TopStart).offset(x = 12.dp, y = 64.dp).rotate(18f).size(40.dp).background(c.primary, RoundedCornerShape(12.dp)))
    }
}
