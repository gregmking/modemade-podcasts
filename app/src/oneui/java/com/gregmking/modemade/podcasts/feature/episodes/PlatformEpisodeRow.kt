package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppProgressLine
import com.gregmking.modemade.design.api.AppSection
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.groupLine
import com.gregmking.modemade.design.oneui.oneUiAccentInk
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.Freshness
import com.gregmking.modemade.podcasts.core.ui.dayWords
import com.gregmking.modemade.podcasts.core.ui.freshness

/**
 * Straight on the page: the cover, the name, whose it is, then how long. How far you've heard is a short line before
 * the time left. In a list about room, the rows share a card and say how much each takes.
 */
@Composable
internal fun PlatformEpisodeRow(parts: EpisodeRowParts, shape: Shape, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    val card = parts.size != null
    val ink = if (card) c.onSurface else c.onPage
    val first = if (card) null else parts.show ?: parts.date
    val second = parts.status ?: if (card) listOf(parts.length, parts.size).filter { !it.isNullOrEmpty() }.joinToString(", ") else if (parts.played) playedWords(parts.heardAt) else parts.length
    Row(Modifier.fillMaxWidth().then(if (card) Modifier.clip(shape).background(c.surface) else Modifier.clip(RoundedCornerShape(20.dp))).then(modifier)
        .then(if (card) Modifier.groupLine(GroupPosition(if (parts.first) 0 else 1, 2), c.line, 20.dp) else Modifier)
        .padding(start = if (card) 20.dp else 12.dp, top = 11.dp, bottom = 11.dp), Arrangement.spacedBy(if (card) 14.dp else 16.dp), if (card) Alignment.CenterVertically else Alignment.Top) {
        if (parts.show != null) Artwork(parts.pictureUrl, if (card) 50.dp else 56.dp, title = parts.coverTitle)
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            AppStyledText(parts.title, type.rowTitle, color = if (parts.current) oneUiAccentInk else ink, maxLines = if (card) 1 else 2)
            if (!first.isNullOrEmpty()) AppStyledText(first, type.supporting, color = c.secondaryText, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (parts.heard > 0f && !card) AppProgressLine({ parts.heard }, Modifier.width(54.dp).clearAndSetSemantics {})
                if (second.isNotEmpty()) AppStyledText(second, type.supporting, Modifier.weight(1f, fill = false), if (parts.failed) c.error else c.secondaryText, maxLines = 1)
                if (parts.downloaded && !card) AppSymbol(UiSymbol.Download, modifier = Modifier.size(16.dp), tint = c.accent)
            }
        }
        // The circle is smaller than what can be pressed.
        Box(Modifier.padding(end = if (card) 8.dp else 0.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = parts.onPlay)
            .then(parts.progress()).semantics { contentDescription = parts.playLabel }, Alignment.Center) {
            Box(Modifier.size(42.dp).background(if (card) Color.Transparent else c.selected, CircleShape), Alignment.Center) {
                AppSymbol(if (parts.playing) UiSymbol.Pause else UiSymbol.Play, modifier = Modifier.size(21.dp), tint = if (card) ink else c.onSelected)
            }
        }
    }
}

/** "Played yesterday", "Played December 28". */
@Composable
private fun playedWords(at: Long?): String = when (val day = freshness(at)) {
    null -> stringResource(R.string.played)
    Freshness.Today -> stringResource(R.string.played_today)
    Freshness.Yesterday -> stringResource(R.string.played_yesterday)
    is Freshness.On -> stringResource(R.string.played_on, dayWords(day, "MMMMd"))
    is Freshness.Since -> stringResource(R.string.played_on, dayWords(day, "MMMMd"))
    is Freshness.Last -> stringResource(R.string.played_in, day.year.toString())
}

@Composable
internal fun PlatformSectionHeading(text: String) = AppSection(text, Modifier.padding(top = 12.dp, bottom = 6.dp))
