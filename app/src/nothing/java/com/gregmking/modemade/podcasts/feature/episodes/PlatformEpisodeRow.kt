package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.nothing.NothingSection
import com.gregmking.modemade.design.nothing.drawNowMark
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.Artwork

/**
 * A row of a card: the cover, the name, then how long it is and whose. On its show's own page a
 * number stands in for the cover and the date for the show. A line under the words says how far
 * you've heard, and a red mark at the edge says it's the one on now.
 */
@Composable
internal fun PlatformEpisodeRow(parts: EpisodeRowParts, shape: Shape, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val length = if (parts.played) stringResource(R.string.played) else parts.length
    val details = parts.status ?: listOf(length, parts.show ?: parts.date).filter { it.isNotEmpty() }.joinToString(" · ")
    Row(Modifier.fillMaxWidth().clip(shape).background(c.row).then(modifier).drawBehind { if (parts.current) drawNowMark(c.now, rtl) }
        .heightIn(min = 72.dp).padding(start = 12.dp, end = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        if (parts.show != null) Artwork(parts.pictureUrl, 56.dp, Modifier.alpha(if (parts.played) 0.45f else 1f), title = parts.coverTitle)
        else AppStyledText(parts.number?.toString().orEmpty(), type.supporting.copy(fontFeatureSettings = "tnum"), Modifier.widthIn(min = 36.dp).padding(start = 4.dp), c.secondaryText, maxLines = 1)
        Column(Modifier.weight(1f).padding(vertical = 10.dp), Arrangement.spacedBy(2.dp)) {
            BasicText(parts.title, style = type.body.copy(color = if (parts.played) c.secondaryText else c.onSurface), maxLines = 2, overflow = TextOverflow.Ellipsis)
            AppStyledText(details, type.supporting, color = if (parts.failed) c.error else c.secondaryText, maxLines = 1)
            if (parts.heard > 0f) Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(2.dp).drawBehind {
                drawRect(c.outline.copy(alpha = 0.5f))
                val heard = size.width * parts.heard
                drawRect(c.onSurface, Offset(if (rtl) size.width - heard else 0f, 0f), Size(heard, size.height))
            })
        }
        AppIconButton(if (parts.playing) UiSymbol.Pause else UiSymbol.Play, parts.playLabel, parts.onPlay, parts.progress())
    }
}

@Composable
internal fun PlatformSectionHeading(text: String) = NothingSection(text)
