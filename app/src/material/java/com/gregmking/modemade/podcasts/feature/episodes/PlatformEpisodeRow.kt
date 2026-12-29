package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.listItem
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.NowPlayingBars

/** A big cover with the name beside it, and a pill that fills up as you listen. */
@Composable
internal fun PlatformEpisodeRow(parts: EpisodeRowParts, shape: Shape, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val ink by animateColorAsState(if (parts.played) c.onSurfaceVariant else c.onSurface, Motion.fade(), label = "episode-title")
    val name = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight(650))
    val small = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 19.sp)
    Surface(shape = shape, color = c.listItem) {
        if (parts.show != null) Row(Modifier.fillMaxWidth().then(modifier).padding(14.dp), Arrangement.spacedBy(14.dp)) {
            Artwork(parts.pictureUrl, 84.dp, title = parts.coverTitle)
            Column(Modifier.weight(1f).heightIn(min = 84.dp), Arrangement.SpaceBetween) {
                Text(parts.title, style = name, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Detail(parts, parts.show, small, Modifier.weight(1f))
                    PlayPill(parts)
                }
            }
        } else Row(Modifier.fillMaxWidth().then(modifier).heightIn(min = 86.dp).padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(parts.title, style = name, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Detail(parts, parts.date, small)
            }
            PlayPill(parts)
        }
    }
}

@Composable
private fun Detail(parts: EpisodeRowParts, text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Text(parts.status ?: text, modifier, style = style, color = if (parts.failed) c.error else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Play, and how long it takes. What you've heard is the darker part. A finished one is a check. */
@Composable
private fun PlayPill(parts: EpisodeRowParts) {
    val c = MaterialTheme.colorScheme
    val done = parts.played && !parts.current
    val fill by animateColorAsState(if (parts.current) c.primary else c.secondaryContainer, Motion.fade(), label = "pill")
    val ink = if (parts.current) c.onPrimary else c.onSecondaryContainer
    val heard = if (parts.current) c.onPrimary.copy(alpha = 0.24f) else c.primary.copy(alpha = 0.32f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val label = if (done) stringResource(R.string.mark_unplayed) else parts.playLabel
    Box(Modifier.reach().clickable(role = Role.Button, onClick = if (done) parts.onUnplayed else parts.onPlay).semantics { contentDescription = label }
        .then(parts.progress()), contentAlignment = Alignment.Center) {
        Row(Modifier.heightIn(min = 40.dp).widthIn(min = 52.dp).clip(RoundedCornerShape(if (done) 14.dp else 20.dp)).background(fill)
            .drawBehind { if (parts.heard > 0f) heardPart(heard, parts.heard, rtl) }
            .padding(start = if (done) 14.dp else 10.dp, end = if (done) 14.dp else 16.dp).clearAndSetSemantics {},
            Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            when {
                done -> Icon(painterResource(AppIcons.Check), null, Modifier.size(24.dp), ink)
                parts.playing -> NowPlayingBars(playing = true, color = ink, size = 20.dp)
                else -> Icon(painterResource(AppIcons.PlayArrowFilled), null, Modifier.size(22.dp), ink)
            }
            if (!done && parts.length.isNotEmpty()) Text(parts.length, color = ink, maxLines = 1,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight(700)))
        }
    }
}

private fun DrawScope.heardPart(color: Color, part: Float, rtl: Boolean) {
    val round = 12.dp.toPx()
    val width = size.width * part
    // Its far end is round; the near one is cut by the pill.
    drawRoundRect(color, Offset(if (rtl) size.width - width else -round, 0f), Size(width + round, size.height), CornerRadius(round))
}

/** Easier to hit than it looks: 4 dp more above and below, without taking up the room. */
private fun Modifier.reach() = layout { measurable, constraints ->
    val more = 4.dp.roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = 48.dp.roundToPx(), maxHeight = Constraints.Infinity))
    layout(placeable.width, placeable.height - 2 * more) { placeable.place(0, -more) }
}

@Composable
internal fun PlatformSectionHeading(text: String) {
    Text(text, Modifier.padding(start = 8.dp, top = 24.dp, bottom = 10.dp).semantics { heading() }, color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight(700)))
}
