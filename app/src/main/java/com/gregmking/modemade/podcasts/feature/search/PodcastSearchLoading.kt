package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.gregmking.modemade.podcasts.core.ui.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS

/** A simple circular activity indicator for Nothing; Pixel retains its original M3E morph. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PodcastSearchLoading(modifier:Modifier=Modifier) {
    if(MATERIAL_SCREENS) {
        LoadingIndicator(modifier)
        return
    }
    val colors=Modemade.tokens.colors
    val transition=rememberInfiniteTransition(label="search loading")
    val angle by transition.animateFloat(initialValue=0f,targetValue=360f,
        animationSpec=infiniteRepeatable(tween(1100,easing=LinearEasing)),label="activity ring")
    Canvas(modifier.size(48.dp).progressSemantics()) {
        val stroke=3.dp.toPx()
        val diameter=(size.minDimension-stroke).coerceAtLeast(0f)
        val topLeft=Offset((size.width-diameter)/2f,(size.height-diameter)/2f)
        val bounds=Size(diameter,diameter)
        val style=Stroke(stroke,cap=StrokeCap.Round)
        drawArc(colors.outline,0f,360f,false,topLeft,bounds,style=style)
        drawArc(colors.accent,angle-90f,105f,false,topLeft,bounds,style=style)
    }
}
