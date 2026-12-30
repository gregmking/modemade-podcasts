package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.nothing.NothingSection
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.bleed
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.segmentShape
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow

@Composable
internal fun PlatformGroupLabel(text: String, modifier: Modifier = Modifier) = NothingSection(text, modifier)

@Composable
internal fun PlatformRecentLabel(modifier: Modifier) = PlatformGroupLabel(stringResource(R.string.search_recent_short), modifier)

/** Everything, or either kind of result alone. */
@Composable
internal fun PlatformSearchFilters(chosen: SearchScope?, onChoose: (SearchScope?) -> Unit) = PlatformChoiceChips(
    stringResource(R.string.search_filter_all), listOf(stringResource(R.string.search_filter_shows), stringResource(R.string.search_scope_episodes)),
    chosen?.ordinal, { i -> onChoose(i?.let(SearchScope.entries::get)) }, Modifier.padding(top = 10.dp, bottom = 10.dp),
)

/** One of several, and all of them to begin with. The chosen one is dark. */
@Composable
internal fun PlatformChoiceChips(all: String, others: List<String>, chosen: Int?, onChoose: (Int?) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.bleed(PageSide).horizontalScroll(rememberScrollState()).padding(horizontal = PageSide).selectableGroup(), Arrangement.spacedBy(8.dp),
) {
    Chip(all, chosen == null) { onChoose(null) }
    others.forEachIndexed { i, label -> Chip(label, chosen == i) { onChoose(i) } }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = Modemade.tokens.colors
    // Four taller than it looks, so that it's easy to hit.
    Box(Modifier.selectable(on, role = Role.RadioButton, onClick = onClick).padding(vertical = 2.dp)
        .heightIn(min = 44.dp).background(if (on) c.selected else c.raised, CircleShape).padding(horizontal = 18.dp), Alignment.Center) {
        AppStyledText(label, Modemade.tokens.typography.label, color = if (on) c.onSelected else c.onRaised, maxLines = 1)
    }
}

/** Only the words: everything here was searched for. */
@Composable
internal fun PlatformRecentRow(term: String, index: Int, count: Int, onSearch: () -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    val c = Modemade.tokens.colors
    Row(modifier.padding(bottom = if (index == count - 1) 0.dp else SegmentGap).fillMaxWidth().clip(segmentShape(index, count)).background(c.row)
        .clickable(onClick = onSearch).heightIn(min = 52.dp).padding(start = 16.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        AppStyledText(term, Modemade.tokens.typography.rowTitle, Modifier.weight(1f), c.onSurface, maxLines = 1)
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove), Alignment.Center) {
            AppSymbol(UiSymbol.Close, stringResource(R.string.search_remove_recent, term), Modifier.size(20.dp), c.secondaryText)
        }
    }
}

/** The way in for a show by its feed's own address: to type one, or with the one that was typed as [address]. */
@Composable
internal fun PlatformAddressRow(label: String, address: String?, busy: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Row(modifier.padding(top = 12.dp).fillMaxWidth().clip(segmentShape(0, 1)).background(c.row).clickable(enabled = !busy, role = Role.Button, onClick = onClick)
        .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        if (busy) AppBusyMark(size = 22.dp) else AppSymbol(UiSymbol.Link, modifier = Modifier.size(22.dp), tint = c.onSurface)
        Column(Modifier.weight(1f)) {
            AppStyledText(label, type.rowTitle, color = c.onSurface)
            address?.let { AppStyledText(it, type.supporting, color = c.secondaryText, maxLines = 1) }
        }
    }
}

/** The show it's surely about, on a card with its name in the display face. */
@Composable
internal fun PlatformBestMatch(show: ShowRowParts, playing: Boolean, onPlay: () -> Unit, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.row).clickable(enabled = !show.busy, onClick = show.onClick).padding(16.dp), Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            show.cover(RoundedCornerShape(16.dp), Modifier.size(104.dp))
            Column(Modifier.weight(1f)) {
                AppStyledText(show.title, type.hero.copy(fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = 0.sp), color = c.onSurface, maxLines = 3)
                show.maker?.let { AppStyledText(it, type.supporting, Modifier.padding(top = 4.dp), c.secondaryText, maxLines = 2) }
                val facts = listOfNotNull(show.episodes?.let { count(R.plurals.episode_count, it) }, show.newest?.let { if (show.episodes == null) newestAlone(it) else newestWords(it) })
                if (facts.isNotEmpty()) AppStyledText(if (facts.size == 2) stringResource(R.string.two_facts, facts[0], facts[1]) else facts[0], type.supporting, color = c.secondaryText)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (LocalDensity.current.fontScale >= 1.5f) 1 else 2) {
            CardButton(stringResource(if (playing) R.string.pause else R.string.latest), true, show.busy, onPlay, Modifier.weight(1f))
            CardButton(stringResource(if (show.followed) R.string.following else R.string.follow), false, show.busy, { show.onFollow(!show.followed) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CardButton(label: String, main: Boolean, busy: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = Modemade.tokens.colors
    Box(modifier.clip(CircleShape).background(if (main) c.selected else c.raised).clickable(enabled = !busy, role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp), Alignment.Center) {
        AppStyledText(label, Modemade.tokens.typography.label, color = if (main) c.onSelected else c.onRaised, align = TextAlign.Center)
    }
}

/** One of your own episodes. The name of this page already says which words were searched for. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformEpisodeResult(item: EpisodeWithShow, detail: String, words: List<String>, index: Int, count: Int, onClick: () -> Unit, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Row(modifier.padding(bottom = if (index == count - 1) 0.dp else SegmentGap).fillMaxWidth().clip(segmentShape(index, count)).background(c.row)
        .clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Artwork(item.imageUrl, 48.dp, shape = RoundedCornerShape(8.dp), title = item.showTitle)
        Column(Modifier.weight(1f)) {
            AppStyledText(item.episode.title, type.rowTitle, color = c.onSurface, maxLines = 2)
            AppStyledText(detail, type.supporting, color = c.secondaryText, maxLines = 2)
        }
    }
}
