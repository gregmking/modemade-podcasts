package com.gregmking.modemade.podcasts.feature.welcome

import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.design.api.UiSymbol
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** An original, quiet hardware-inspired mark, not the Pixel rotating cookie/flower. */
@Composable
internal fun PlatformWelcomeArt(modifier: Modifier) {
    val tokens = Modemade.tokens
    Box(modifier, contentAlignment = Alignment.Center) {
        AppSurface(Modifier.size(196.dp), SurfaceTone.Selected) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppSymbol(UiSymbol.Podcast, modifier = Modifier.size(92.dp))
            }
        }
        Box(Modifier.align(Alignment.Center).offset(x = 88.dp, y = -88.dp).size(16.dp).background(tokens.colors.accent, CircleShape))
    }
}
