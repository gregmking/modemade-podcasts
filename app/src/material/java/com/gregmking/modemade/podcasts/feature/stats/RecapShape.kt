package com.gregmking.modemade.podcasts.feature.stats

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

/** What a page's big number stands on: a soft shape that turns very slowly, another one for each page. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BoxScope.RecapShape(page: Int, size: Dp) {
    val turn = rememberInfiniteTransition(label = "recap-turn").animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "recap-angle")
    val shape = when (page) { 0 -> MaterialShapes.Cookie12Sided; 1 -> MaterialShapes.Flower; else -> MaterialShapes.Sunny }.toShape()
    Box(Modifier.align(Alignment.Center).size(size).graphicsLayer { rotationZ = turn.value }.background(MaterialTheme.colorScheme.primaryContainer, shape))
}
