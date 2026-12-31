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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.material.MaterialSection
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.listItem
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.NowPlayingBars

/** The cover, the name, and a pill that fills up as you listen. */
@Composable
internal fun PlatformEpisodeRow(parts: EpisodeRowParts, shape: Shape, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val ink by animateColorAsState(if (parts.played) c.onSurfaceVariant else c.onSurface, Motion.fade(), label = "episode-title")
    val type = MaterialTheme.typography
    Surface(shape = shape, color = c.listItem) {
        Row(Modifier.fillMaxWidth().then(modifier).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            if (parts.show != null) Artwork(parts.pictureUrl, 64.dp, title = parts.coverTitle)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(parts.title, style = Modemade.tokens.typography.rowTitle, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Detail(parts, listOfNotNull(parts.show, parts.date).joinToString(" · "), type.bodyMedium)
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
                // As wide as the play icon: a wider pill could wrap the title beside it.
                parts.playing -> Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { NowPlayingBars(playing = true, color = ink, size = 20.dp) }
                else -> Icon(painterResource(AppIcons.PlayArrowFilled), null, Modifier.size(22.dp), ink)
            }
            if (!done && parts.length.isNotEmpty()) Text(parts.length, color = ink, maxLines = 1,
                style = MaterialTheme.typography.labelLarge)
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
internal fun PlatformSectionHeading(text: String) = MaterialSection(text)
