package com.gregmking.modemade.podcasts.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppEmptyPage
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.design.material.CoverCorner
import com.gregmking.modemade.design.material.MaterialMenuButton
import com.gregmking.modemade.design.material.MaterialTabHead
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.CardCorner
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.rememberCoverShades
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.data.db.ShowEntity

/** What matters most first, on a card of its own; then the tab's name with its buttons beside it. */
@Composable
internal fun PlatformTabHead(head: TabHead, lead: (@Composable () -> Unit)?) {
    val haptics = rememberUiHaptics()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
        lead?.invoke()
        // With only that card to show, there's no list for a name to stand over.
        if (lead == null || head.menu != null || head.action != null) MaterialTabHead(head.title, Modifier.padding(start = 8.dp),
            head.action?.let { action -> LabeledAction(action.label, { haptics(UiHaptic.Press); action.onClick() }, action.enabled, { Icon(painterResource(action.icon), null) }) },
            head.menu?.let { menu -> { TabMenuButton(menu) } })
    }
}

@Composable
private fun TabMenuButton(menu: TabMenu) = Box {
    var open by remember { mutableStateOf(false) }
    MaterialMenuButton(UiSymbol.Sort, menu.label) { open = true }
    GroupedMenu(open, { open = false }, menu.groups)
}

/** The episode you left off in, on its picture's color. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlatformResume(parts: ResumeParts) {
    val shades = rememberCoverShades(parts.pictureUrl)
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(CardCorner)).background(shades.field).clickable(onClick = parts.onOpen).padding(16.dp), Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Artwork(parts.pictureUrl, 96.dp, shape = RoundedCornerShape(CoverCorner), fallbackUrl = parts.showPictureUrl, title = parts.show)
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(parts.title, color = shades.onField, maxLines = 3, overflow = TextOverflow.Ellipsis, style = type.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp))
                Text(parts.place, color = shades.onFieldQuiet, maxLines = 1, overflow = TextOverflow.Ellipsis, style = type.bodyMedium)
            }
        }
        val label = stringResource(if (parts.playing) R.string.pause else R.string.resume)
        Button(parts.onPlay, ButtonDefaults.shapes(), Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(shades.strong, shades.onStrong), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            Icon(painterResource(if (parts.playing) AppIcons.PauseFilled else AppIcons.PlayArrowFilled), null, Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text(listOfNotNull(label, parts.left).joinToString(), style = type.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The show with something new, on its cover's color. */
@Composable
internal fun PlatformFeaturedShow(show: ShowEntity, status: String, onClick: () -> Unit) {
    val shades = rememberCoverShades(show.imageUrl)
    val type = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(CardCorner)).background(shades.field).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Artwork(show.imageUrl, 120.dp, shape = RoundedCornerShape(CoverCorner), title = show.title)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(show.title, color = shades.onField, maxLines = 3, overflow = TextOverflow.Ellipsis, style = type.titleLarge)
            show.author?.takeIf { it != show.title }?.let { Text(it, color = shades.onFieldQuiet, style = type.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Text(status, color = shades.onField, style = type.labelLarge)
        }
    }
}

/** The page says it all, so the tab's name isn't repeated over it. */
@Composable
internal fun PlatformTabEmpty(@Suppress("UNUSED_PARAMETER") tab: String, title: String, message: String, action: LabeledAction?) =
    AppEmptyPage(title, message, action, EmptyScene.Shows, Modifier.bleed(PageSide).padding(top = 56.dp), colorResource(R.color.app_mark))

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformTabActions(head: TabHead, onSettings: () -> Unit) = SettingsButton(onSettings)

@Composable
internal fun PlatformYours(rows: List<Yours>) = YoursList(rows)
