package com.gregmking.modemade.podcasts.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppEmptyPage
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppPlayButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.SkinGlyph
import com.gregmking.modemade.podcasts.core.ui.bleed
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.data.db.ShowEntity

/** The tab's name and how much is in it, both large. Everything to do with it is a line of text underneath. */
@Composable
internal fun PlatformTabHead(head: TabHead, lead: (@Composable () -> Unit)?) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    val haptics = rememberHaptics()
    val size = if (head.title.length <= 9 && LocalDensity.current.fontScale < 1.3f) 64 else 46
    val quiet = type.body.copy(fontSize = 15.sp, lineHeight = 21.sp)
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(12.dp)) {
            AppStyledText(head.title, type.hero.copy(fontSize = size.sp, lineHeight = (size + 6).sp, letterSpacing = (-size * 0.025f).sp), Modifier.weight(1f).alignByBaseline())
            if (head.number != null) AppStyledText(head.number.toString(), type.readout.copy(fontSize = (size - 8).sp, lineHeight = (size + 6).sp, letterSpacing = (-(size - 8) * 0.071f).sp),
                Modifier.alignByBaseline().semantics { head.count?.let { contentDescription = it } }, maxLines = 1)
        }
        val menu = head.menu
        if (menu != null) {
            var open by remember { mutableStateOf(false) }
            Row(Modifier.clickable(onClickLabel = menu.label, role = Role.Button) { open = true }.heightIn(min = 48.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                AppStyledText(head.total ?: menu.line, quiet, color = c.secondaryText)
                AppSymbol(UiSymbol.Down, modifier = Modifier.size(18.dp), tint = c.secondaryText)
            }
            GroupedMenu(open, { open = false }, menu.groups)
        } else head.total?.let { AppStyledText(it, quiet, color = c.secondaryText) }
        head.action?.let { action ->
            Row(Modifier.padding(top = if (head.menu == null) 14.dp else 0.dp).fillMaxWidth().line(c.onPage).clickable(action.enabled, role = Role.Button) { haptics.press(); action.onClick() }.heightIn(min = 52.dp),
                Arrangement.SpaceBetween, Alignment.CenterVertically) {
                AppStyledText(action.line, type.body.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold))
                SkinGlyph(action.icon, modifier = Modifier.size(22.dp))
            }
        }
        lead?.invoke()
    }
}

private fun Modifier.line(color: Color) = drawBehind { drawRect(color, size = Size(size.width, 1.dp.toPx())) }

/** What you left off in, under a strong line: its name, where you were on a thin ruler, and a button. */
@Composable
internal fun PlatformResume(parts: ResumeParts) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(Modifier.fillMaxWidth().line(c.onPage).clickable(onClick = parts.onOpen).padding(top = 12.dp, bottom = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f)) {
                AppStyledText(parts.title, type.body.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold), maxLines = 2)
                AppStyledText(parts.show, type.supporting.copy(fontSize = 14.sp, lineHeight = 19.sp), color = c.secondaryText, maxLines = 1)
            }
            Artwork(parts.showPictureUrl ?: parts.pictureUrl, 60.dp, title = parts.show)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            AppStyledText(clockTime(parts.positionMs), type.readout.copy(fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-3).sp), maxLines = 1)
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Canvas(Modifier.weight(1f).height(16.dp)) {
                val at = size.width * (if (rtl) 1f - parts.heard else parts.heard)
                val y = size.height / 2
                drawLine(c.secondaryText.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
                drawLine(c.onPage, Offset(if (rtl) size.width else 0f, y), Offset(at, y), 1.5.dp.toPx())
                drawLine(c.now, Offset(at, 1.dp.toPx()), Offset(at, 15.dp.toPx()), 2.dp.toPx())
            }
            Box(Modifier.size(52.dp)) {
                AppPlayButton(parts.playing, stringResource(if (parts.playing) R.string.pause else R.string.resume), parts.onPlay, Modifier.size(52.dp), icon = 20.dp)
            }
        }
    }
}

/** Never asked for: this look leads with nothing on Shows. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformFeaturedShow(show: ShowEntity, status: String, onClick: () -> Unit) = Unit

@Composable
internal fun PlatformTabEmpty(tab: String, title: String, message: String, action: LabeledAction?) = Column {
    val scene = if (tab.equals(stringResource(R.string.tab_history), ignoreCase = true)) EmptyScene.Queue else EmptyScene.Shows
    PlatformTabHead(TabHead(tab, number = 0), null)
    AppEmptyPage(title, message, action, Modifier.bleed(PageSide), scene = scene)
}
