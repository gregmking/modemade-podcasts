package com.gregmking.modemade.podcasts.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppEmptyPage
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.rememberWavePhase
import com.gregmking.modemade.design.material.LobedShape
import androidx.compose.ui.res.colorResource
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.rememberCoverShades
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.bleed
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import kotlin.math.PI
import kotlin.math.sin

/** What matters most first, on a card of its own; then the tab's name with its buttons beside it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlatformTabHead(head: TabHead, lead: (@Composable () -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val action = head.action
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = if (action != null) 16.dp else 14.dp), Arrangement.spacedBy(18.dp)) {
        lead?.invoke()
        val size = if (action != null) 38 else 34
        val title: @Composable (Modifier) -> Unit = { modifier ->
            Text(head.headline, modifier.semantics { heading() }, color = c.onSurface, style = Modemade.tokens.typography.hero.copy(
                fontSize = size.sp, lineHeight = (size + 6).sp, fontWeight = FontWeight(740), letterSpacing = (-size * 0.021f).sp))
        }
        val beside: @Composable () -> Unit = {
            if (action != null) Button({ haptics.press(); action.onClick() }, modifier = Modifier.heightIn(min = 56.dp), enabled = action.enabled,
                shapes = ButtonDefaults.shapes(RoundedCornerShape(28.dp), RoundedCornerShape(18.dp)),
                colors = if (action.tonal) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                contentPadding = PaddingValues(start = 16.dp, end = 22.dp)) {
                Icon(painterResource(action.icon), null, Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
                Text(action.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight(700)))
            }
            head.menu?.let { if (action != null) SortButton(it) else CountMenu(head.count.orEmpty(), it) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 8.dp, end = if (action != null) 0.dp else 8.dp)) {
            if (maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.3f) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                title(Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { beside() }
            } else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                title(Modifier.weight(1f))
                beside()
            }
        }
    }
}

@Composable
private fun SortButton(menu: TabMenu) = Box {
    var open by remember { mutableStateOf(false) }
    FilledTonalIconButton({ open = true }, Modifier.size(48.dp, 56.dp), shape = RoundedCornerShape(20.dp)) {
        Icon(painterResource(AppIcons.Sort), menu.label, Modifier.size(24.dp))
    }
    GroupedMenu(open, { open = false }, menu.groups)
}

/** How many there are. It opens the ways to have fewer. */
@Composable
private fun CountMenu(count: String, menu: TabMenu) = Box {
    var open by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Row(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = menu.label, role = Role.Button) { open = true }.heightIn(min = 48.dp).padding(start = 8.dp),
        Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        Text(count, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight(550)), color = c.onSurfaceVariant)
        Icon(painterResource(AppIcons.KeyboardArrowDown), null, Modifier.size(20.dp), c.onSurfaceVariant)
    }
    GroupedMenu(open, { open = false }, menu.groups)
}

/** The picture you left off at, cut to a soft shape and spilling off a card of its own color. */
@Composable
internal fun PlatformResume(parts: ResumeParts) {
    val shades = rememberCoverShades(parts.pictureUrl)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(40.dp)).background(shades.field).clickable(onClick = parts.onOpen)) {
        Artwork(parts.pictureUrl, 190.dp, Modifier.align(Alignment.TopEnd).offset(34.dp, (-26).dp), LobedShape(12, 0.05f), parts.showPictureUrl, parts.show)
        Column(Modifier.heightIn(min = 232.dp).padding(14.dp), Arrangement.SpaceBetween) {
            Column(Modifier.fillMaxWidth(0.62f).padding(start = 8.dp, top = 8.dp, bottom = 16.dp), Arrangement.spacedBy(6.dp)) {
                Text(parts.title, color = shades.onField, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight(740), letterSpacing = (-0.3).sp, lineBreak = LineBreak.Heading))
                Text(parts.place, color = shades.onFieldQuiet, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp))
            }
            val label = stringResource(if (parts.playing) R.string.pause else R.string.resume)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(shades.strong).clickable(role = Role.Button, onClick = parts.onPlay)
                .semantics { contentDescription = listOfNotNull(label, parts.left).joinToString() }.heightIn(min = 72.dp).padding(start = 18.dp, end = 22.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Icon(painterResource(if (parts.playing) AppIcons.PauseFilled else AppIcons.PlayArrowFilled), null, Modifier.size(36.dp), shades.onStrong)
                Text(label, color = shades.onStrong, maxLines = 1, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight(720)))
                Box(Modifier.weight(1f)) { Ripple(parts.playing, shades.field, Modifier.widthIn(max = 60.dp).fillMaxWidth().height(28.dp)) }
                parts.left?.let { Text(it, color = shades.onStrong, maxLines = 1, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight(650))) }
            }
        }
    }
}

/** A few turns of the wave, moving while there's sound. */
@Composable
private fun Ripple(moving: Boolean, color: Color, modifier: Modifier) {
    val phase = rememberWavePhase(moving)
    val path = remember { Path() }
    Canvas(modifier) {
        path.reset()
        val from = 4.dp.toPx()
        val to = size.width - from
        val turn = 22.dp.toPx()
        var x = from
        while (x <= to) {
            val y = size.height / 2 - 7.dp.toPx() * sin((x - from) / turn * 2 * PI.toFloat() + phase.floatValue)
            if (x == from) path.moveTo(x, y) else path.lineTo(x, y)
            x += 2f
        }
        drawPath(path, color, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** The show with something new, on its cover's color. */
@Composable
internal fun PlatformFeaturedShow(show: ShowEntity, status: String, onClick: () -> Unit) {
    val shades = rememberCoverShades(show.imageUrl)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(40.dp)).background(shades.field).clickable(role = Role.Button, onClick = onClick)) {
        Artwork(show.imageUrl, 184.dp, shape = RoundedCornerShape(40.dp), title = show.title)
        val body = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp)
        Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 184.dp).padding(horizontal = 18.dp, vertical = 24.dp), Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(show.title, color = shades.onField, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight(740), letterSpacing = (-0.4).sp))
                show.author?.takeIf { it != show.title }?.let { Text(it, color = shades.onField, style = body, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            Text(status, Modifier.padding(top = 8.dp), color = shades.onField, style = body.copy(fontWeight = FontWeight(700)))
        }
    }
}

/** The page says it all, so the tab's name isn't repeated over it. */
@Composable
internal fun PlatformTabEmpty(tab: String, title: String, message: String, action: LabeledAction?) {
    val scene = if (tab.equals(stringResource(R.string.tab_history), ignoreCase = true)) EmptyScene.Queue else EmptyScene.Shows
    AppEmptyPage(title, message, action, Modifier.bleed(PageSide).padding(top = 56.dp), colorResource(R.color.app_mark), scene)
}
