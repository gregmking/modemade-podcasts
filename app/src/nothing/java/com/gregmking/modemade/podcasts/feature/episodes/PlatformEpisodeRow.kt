package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.ui.Artwork

/**
 * A line of print: the name, whose it is, and how long. The line over it thickens as far as you've
 * heard, a check in the margin says it's done, and a red mark there says it's the one on now.
 * Pressing the time plays it.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformEpisodeRow(parts: EpisodeRowParts, shape: Shape, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    val ink = if (parts.played) c.secondaryText else c.onPage
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val numbered = parts.show == null
    val mono = type.numeric.copy(fontSize = 14.sp, lineHeight = 19.sp)
    val small = type.supporting.copy(fontSize = 14.sp, lineHeight = 19.sp)
    Row(Modifier.fillMaxWidth().then(modifier).drawBehind {
        rule(if (numbered && parts.first) c.onPage else c.line, 1f, 1.dp.toPx(), rtl)
        if (parts.heard > 0f) rule(c.onPage, parts.heard, 2.dp.toPx(), rtl)
        if (parts.current) margin(rtl, 24.dp.toPx()) { drawRect(c.now, Offset(0f, size.height / 2 - 1.5.dp.toPx()), Size(16.dp.toPx(), 3.dp.toPx())) }
        else if (parts.played) margin(rtl, 19.dp.toPx()) { check(c.secondaryText, if (numbered) size.height / 2 - 7.dp.toPx() else 14.dp.toPx()) }
    }.heightIn(min = if (numbered) 66.dp else 76.dp), Arrangement.spacedBy(if (numbered) 0.dp else 12.dp), Alignment.CenterVertically) {
        if (numbered) AppStyledText(parts.number?.toString().orEmpty(), mono, Modifier.widthIn(min = 40.dp).padding(end = 6.dp), c.secondaryText, maxLines = 1)
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            BasicText(parts.title, style = type.body.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = ink),
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            (parts.status ?: parts.show)?.let { AppStyledText(it, small, color = if (parts.failed) c.error else c.secondaryText, maxLines = 1) }
        }
        if (parts.show != null) Artwork(parts.pictureUrl, 48.dp, Modifier.alpha(if (parts.played) 0.45f else 1f), title = parts.coverTitle)
        Column(Modifier.clickable(role = Role.Button, onClick = parts.onPlay).semantics { contentDescription = parts.playLabel }.then(parts.progress())
            .heightIn(min = if (numbered) 66.dp else 76.dp).widthIn(min = if (numbered) 58.dp else 52.dp), Arrangement.Center, Alignment.End) {
            Column(Modifier.clearAndSetSemantics {}, horizontalAlignment = Alignment.End) {
                AppStyledText(parts.clock, mono, color = ink, maxLines = 1, align = TextAlign.End)
                if (numbered) AppStyledText(parts.date, mono, color = c.secondaryText, maxLines = 1, align = TextAlign.End)
            }
        }
    }
}

/** A line along the top of the row, for [part] of its width. */
private fun DrawScope.rule(color: Color, part: Float, thick: Float, rtl: Boolean) {
    val width = size.width * part
    drawRect(color, Offset(if (rtl) size.width - width else 0f, 0f), Size(width, thick))
}

/** Draws in the margin the page leaves beside its rows, [out] from the row. */
private inline fun DrawScope.margin(rtl: Boolean, out: Float, draw: DrawScope.() -> Unit) {
    val left = if (rtl) size.width + out - 16.dp.toPx() else -out
    drawContext.transform.translate(left, 0f)
    draw()
    drawContext.transform.translate(-left, 0f)
}

private fun DrawScope.check(color: Color, top: Float) {
    val u = 1.dp.toPx()
    drawPath(Path().apply { moveTo(2 * u, top + 7.5f * u); lineTo(5.5f * u, top + 11 * u); lineTo(12 * u, top + 3 * u) }, color,
        style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
internal fun PlatformSectionHeading(text: String) = Box(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
    AppStyledText(text, Modemade.tokens.typography.label.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold), Modifier.semantics { heading() })
}
