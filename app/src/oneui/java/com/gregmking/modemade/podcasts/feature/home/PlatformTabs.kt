package com.gregmking.modemade.podcasts.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppEmptyPage
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.design.oneui.OneUiMenu
import com.gregmking.modemade.design.oneui.OneUiMenuItem
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.podcastsGreen
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Icon
import com.gregmking.modemade.podcasts.core.ui.menuItems
import com.gregmking.modemade.podcasts.data.db.ShowEntity

/** The tab has said its name already, so its page starts with its order. */
@Composable
internal fun PlatformTabHead(head: TabHead, lead: (@Composable () -> Unit)?) {
    lead?.invoke()
    val menu = head.menu?.takeIf { it.sorts } ?: return
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clip(CircleShape).clickable(onClickLabel = menu.label, role = Role.Button) { open = true }.heightIn(min = 48.dp).padding(horizontal = 12.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            AppSymbol(UiSymbol.Sort, modifier = Modifier.size(18.dp), tint = Modemade.tokens.colors.secondaryText)
            AppText(menu.line, role = TextRole.Supporting, tone = TextTone.Secondary)
        }
        if (open) OneUiMenu(menuItems(menu.groups) { open = false }, { open = false }, Alignment.TopStart)
    }
}

/** Everything a tab offers besides its list is behind the sign for more, as in Samsung's apps. */
@Composable
internal fun PlatformTabActions(head: TabHead, onSettings: () -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    AppIconButton(UiSymbol.More, stringResource(R.string.more_options), { open = true })
    if (open) {
        val close = { open = false }
        val own = listOfNotNull(head.action?.let { action -> OneUiMenuItem(action.line, { close(); action.onClick() }, removes = action.icon == AppIcons.DeleteSweep, enabled = action.enabled) })
        OneUiMenu(head.menu?.takeIf { !it.sorts }?.let { menuItems(it.groups, close) }.orEmpty() +
            listOf(own + OneUiMenuItem(stringResource(R.string.settings), { close(); onSettings() })), close)
    }
}

/** Never asked for: here an episode you left off in stands in its day. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformResume(parts: ResumeParts) = Unit

/** Never asked for: this look leads with nothing on Shows. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformFeaturedShow(show: ShowEntity, status: String, onClick: () -> Unit) = Unit

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformTabEmpty(tab: String, title: String, message: String, action: LabeledAction?) =
    AppEmptyPage(title, message, action, EmptyScene.Shows, Modifier.bleed(PageSide))

/** Narrow enough for three cards beside each other on a phone of 360 dp. */
private val CardSide = 12.dp
private val CardName: TextStyle @Composable @ReadOnlyComposable get() = Modemade.tokens.typography.label.copy(fontSize = 15.sp)

/** A card for each, side by side. Where a name doesn't fit they are under each other. */
@Composable
internal fun PlatformYours(rows: List<Yours>) {
    // What you keep comes first. What you've heard leads to its own page.
    val cards = rows.drop(1) + rows.take(1)
    val measurer = rememberTextMeasurer()
    val name = CardName
    val widest = with(LocalDensity.current) { cards.maxOf { measurer.measure(it.label, name, maxLines = 1).size.width }.toDp() }
    BoxWithConstraints(Modifier.padding(horizontal = 4.dp, vertical = 8.dp).fillMaxWidth()) {
        if ((maxWidth - 10.dp * (cards.size - 1)) / cards.size < widest + CardSide * 2) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { cards.forEach { Card(it, Modifier.fillMaxWidth()) } }
        else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) { cards.forEach { Card(it, Modifier.weight(1f).fillMaxHeight()) } }
    }
}

@Composable
private fun Card(card: Yours, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(c.surface).clickable(role = Role.Button, onClick = card.onClick).padding(horizontal = CardSide, vertical = 16.dp)) {
        Icon(painterResource(card.icon), contentDescription = null, modifier = Modifier.size(24.dp), tint = podcastsGreen())
        AppStyledText(card.label, CardName, Modifier.padding(top = 14.dp), c.onSurface, maxLines = 1)
        card.detail?.let { AppStyledText(it, type.supporting, color = c.secondaryText, maxLines = 2) }
    }
}
