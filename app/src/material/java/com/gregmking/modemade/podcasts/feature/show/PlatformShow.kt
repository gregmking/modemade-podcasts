package com.gregmking.modemade.podcasts.feature.show

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.core.design.ShowSide
import com.gregmking.modemade.podcasts.core.design.SystemBarIcons
import com.gregmking.modemade.podcasts.core.design.rememberCoverShades
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.bleed

/** The cover melts into a sheet of its own color that comes down from the top of the screen. */
@Composable
internal fun PlatformShowHead(parts: ShowHeadParts) {
    val shades = rememberCoverShades(parts.pictureUrl)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    if (!parts.passed) SystemBarIcons(lightIcons = true, navigation = false)
    val deep by animateColorAsState(shades.deep, Motion.fade(), label = "header")
    Column {
        Box(Modifier.bleed(ShowSide).fillMaxWidth().clip(RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)).background(deep), contentAlignment = Alignment.BottomStart) {
            Artwork(parts.pictureUrl, 330.dp, Modifier.align(Alignment.TopEnd).offset(20.dp, 36.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val across = arrayOf(0f to Color.Transparent, 0.34f to Color.Black)
                    drawRect(if (rtl) Brush.horizontalGradient(*across, startX = size.width, endX = 0f) else Brush.horizontalGradient(*across), blendMode = BlendMode.DstIn)
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.22f to Color.Black, 0.36f to Color.Black, 0.68f to Color.Transparent), blendMode = BlendMode.DstIn)
                }, RectangleShape, title = parts.title)
            Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(120.dp).background(Brush.verticalGradient(listOf(deep, deep.copy(alpha = 0f)))))
            Column(Modifier.fillMaxWidth().heightIn(min = 424.dp).padding(top = 150.dp, bottom = 24.dp), Arrangement.Bottom) {
                val size = when { parts.title.length <= 14 -> 48; parts.title.length <= 30 -> 40; else -> 32 }
                Text(parts.title, parts.titleModifier.padding(horizontal = 24.dp), color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis,
                    style = Modemade.tokens.typography.hero.copy(fontSize = size.sp, lineHeight = (size + 2).sp, fontWeight = FontWeight(780), letterSpacing = (-size * 0.029f).sp))
                parts.byline?.let {
                    Text(it, Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp), color = shades.onDeepQuiet, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 23.sp))
                }
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 21.dp), Arrangement.spacedBy(8.dp)) {
                    parts.play?.let { play ->
                        Row(Modifier.weight(1f).clip(RoundedCornerShape(32.dp)).background(shades.accent).clickable(role = Role.Button, onClick = play.onClick)
                            .heightIn(min = 64.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                            Icon(painterResource(if (parts.playing) AppIcons.PauseFilled else AppIcons.PlayArrowFilled), null, Modifier.size(30.dp), shades.onAccent)
                            Text(play.label, color = shades.onAccent, maxLines = 1, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight(740)))
                        }
                    }
                    // Round while it's asking, square once it's done.
                    val corner by animateDpAsState(if (parts.following) 20.dp else 32.dp, Motion.component(), label = "follow-corner")
                    val fill by animateColorAsState(if (parts.following) shades.raised else Color.White, Motion.color(), label = "follow-fill")
                    val ink by animateColorAsState(if (parts.following) Color.White else shades.deep, Motion.color(), label = "follow-ink")
                    Box((if (parts.play == null) Modifier.weight(1f) else Modifier).clip(RoundedCornerShape(corner)).background(fill)
                        .clickable(role = Role.Button, onClick = parts.onFollow).semantics { toggleableState = ToggleableState(parts.following) }
                        .animateContentSize(Motion.component()).heightIn(min = 64.dp).widthIn(min = 116.dp).padding(horizontal = 22.dp), Alignment.Center) {
                        Text(parts.followLabel, color = ink, maxLines = 1, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight(720)))
                    }
                }
            }
        }
        // Before you follow it, a few words on what it is.
        if (!parts.following && parts.about != null) Text(parts.about, Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = parts.onAbout)
            .padding(horizontal = 12.dp, vertical = 14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.height(16.dp))
    }
}

/** A round button in the cover's other color, over the top of the page. */
@Composable
internal fun PlatformShowAction(symbol: UiSymbol, label: String, pictureUrl: String?, onClick: () -> Unit) {
    val shades = rememberCoverShades(pictureUrl)
    val fill by animateColorAsState(shades.accent, Motion.fade(), label = "action")
    Box(Modifier.size(48.dp).clip(CircleShape).background(fill).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        AppSymbol(symbol, label, tint = shades.onAccent)
    }
}
