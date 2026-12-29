package com.gregmking.modemade.podcasts.feature.show

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.LocalPageTop
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.core.ui.Artwork

/** The show's name in large type beside its cover, what it says it is, and two buttons. */
@Composable
internal fun PlatformShowHead(parts: ShowHeadParts) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(Modifier.fillMaxWidth().padding(top = LocalPageTop.current + 16.dp, bottom = 20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                val size = when { parts.title.split(' ').maxOf { it.length } > 9 -> 36; parts.title.length <= 16 -> 56; else -> 40 }
                AppStyledText(parts.title, type.hero.copy(fontSize = size.sp, lineHeight = size.sp, letterSpacing = (-size * 0.025f).sp), parts.titleModifier)
                parts.author?.let { AppStyledText(it, type.body.copy(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold), Modifier.padding(top = 8.dp), maxLines = 2) }
            }
            Artwork(parts.pictureUrl, 120.dp, title = parts.title)
        }
        parts.about?.let {
            BasicText(it, Modifier.clickable(onClick = parts.onAbout).fillMaxWidth().padding(top = 14.dp), maxLines = 3, overflow = TextOverflow.Ellipsis,
                style = type.body.copy(fontSize = 16.sp, lineHeight = 23.sp, color = c.secondaryText))
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(8.dp)) {
            parts.play?.let { Words(it.label, c.selected, c.onSelected, onClick = it.onClick) }
            Words(parts.followLabel, if (parts.following || parts.play != null) c.raised else c.selected, if (parts.following || parts.play != null) c.onRaised else c.onSelected,
                Modifier.semantics { toggleableState = ToggleableState(parts.following) }, parts.onFollow)
        }
    }
}

@Composable
private fun RowScope.Words(label: String, fill: Color, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.weight(1f).clip(RoundedCornerShape(26.dp)).background(fill).clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 14.dp), Alignment.Center) {
        AppStyledText(label, Modemade.tokens.typography.body.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1)
    }

/** A round piece of glass over the top of the page. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformShowAction(symbol: UiSymbol, label: String, pictureUrl: String?, onClick: () -> Unit) = AppIconButton(symbol, label, onClick, filled = true)
