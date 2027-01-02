package com.gregmking.modemade.podcasts.feature.home

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.design.nothing.NothingActionCard
import com.gregmking.modemade.design.nothing.NothingDotReadout
import com.gregmking.modemade.design.nothing.NothingListHead
import com.gregmking.modemade.design.nothing.NothingSection
import com.gregmking.modemade.design.nothing.NothingTitle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppEmptyPage
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppPlayButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.SkinGlyph
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.data.db.ShowEntity

/** The tab's name, what stands out in it, then how much is in it and how it's sorted. */
@Composable
internal fun PlatformTabHead(head: TabHead, lead: (@Composable () -> Unit)?) {
    val haptics = rememberUiHaptics()
    var open by remember { mutableStateOf(false) }
    val menu = head.menu
    // Without a menu there is nothing to count.
    val listed = menu != null || head.total != null
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = if (listed) 0.dp else 12.dp)) {
        NothingTitle(head.title)
        lead?.invoke()
        head.action?.let { action ->
            NothingActionCard(action.line, { haptics(UiHaptic.Press); action.onClick() }, Modifier.padding(top = 16.dp), action.enabled) {
                SkinGlyph(action.icon, modifier = Modifier.size(22.dp))
            }
        }
        if (listed) NothingListHead(head.count, head.total ?: menu?.line, menu?.label, onMenu = if (menu == null) null else ({ open = true }))
        if (menu != null) GroupedMenu(open, { open = false }, menu.groups)
    }
}

/** What you left off in: its picture and name, the time left in dots, and a button. */
@Composable
internal fun PlatformResume(parts: ResumeParts) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    NothingSection(stringResource(R.string.continue_listening))
    AppSurface(Modifier.fillMaxWidth().clip(Modemade.tokens.shapes.surface).clickable(onClick = parts.onOpen)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(parts.pictureUrl, 56.dp, title = parts.show)
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    AppStyledText(parts.title, type.body, maxLines = 2)
                    AppStyledText(parts.show, type.supporting, color = c.secondaryText, maxLines = 1)
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                val left = parts.left
                NothingDotReadout(clockTime(if (left == null) parts.positionMs else (parts.durationMs - parts.positionMs).coerceAtLeast(0L)),
                    if (left == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = left }, 4.dp)
                Canvas(Modifier.weight(1f).height(16.dp)) {
                    val at = size.width * (if (rtl) 1f - parts.heard else parts.heard)
                    val y = size.height / 2
                    drawLine(c.outline, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
                    drawLine(c.onSurface, Offset(if (rtl) size.width else 0f, y), Offset(at, y), 1.5.dp.toPx())
                    drawLine(c.now, Offset(at, 1.dp.toPx()), Offset(at, 15.dp.toPx()), 2.dp.toPx())
                }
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
    PlatformTabHead(TabHead(tab), null)
    AppEmptyPage(title, message, action, EmptyScene.Shows, Modifier.bleed(PageSide))
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformTabActions(head: TabHead, onSettings: () -> Unit) = SettingsButton(onSettings)

@Composable
internal fun PlatformYours(rows: List<Yours>) = YoursList(rows)
