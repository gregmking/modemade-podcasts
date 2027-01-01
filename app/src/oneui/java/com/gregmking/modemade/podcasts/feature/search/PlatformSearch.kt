package com.gregmking.modemade.podcasts.feature.search

import com.gregmking.modemade.podcasts.core.ui.highlight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppActionPair
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppSection
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.design.api.groupRow
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow

@Composable
internal fun PlatformGroupLabel(text: String, modifier: Modifier = Modifier) = AppSection(text, modifier.padding(top = 12.dp))

@Composable
internal fun PlatformRecentLabel(modifier: Modifier) = PlatformGroupLabel(stringResource(R.string.search_recent_short), modifier)

/** Everything, or either kind of result alone. */
@Composable
internal fun PlatformSearchFilters(chosen: SearchScope?, onChoose: (SearchScope?) -> Unit) = PlatformChoiceChips(
    stringResource(R.string.search_filter_all), listOf(stringResource(R.string.search_filter_shows), stringResource(R.string.search_scope_episodes)),
    chosen?.ordinal, { i -> onChoose(i?.let(SearchScope.entries::get)) }, Modifier.padding(vertical = 8.dp),
)

/** One of several, and all of them to begin with. The chosen one is filled with the color of the words. */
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
    // Taller to the finger than to the eye.
    Box(Modifier.clip(CircleShape).selectable(on, role = Role.RadioButton, onClick = onClick).heightIn(min = 48.dp).padding(vertical = 4.dp).background(if (on) c.onPage else c.surface, CircleShape)
        .padding(horizontal = 18.dp, vertical = 8.dp), Alignment.Center) {
        AppStyledText(label, Modemade.tokens.typography.label, color = if (on) c.page else c.onSurface, maxLines = 1)
    }
}

/** Only the words: everything here was searched for. */
@Composable
internal fun PlatformRecentRow(term: String, index: Int, count: Int, onSearch: () -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    val c = Modemade.tokens.colors
    Row(modifier.groupRow(GroupPosition(index, count)).clickable(onClick = onSearch).heightIn(min = 56.dp).padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AppStyledText(term, Modemade.tokens.typography.rowTitle, Modifier.weight(1f), c.onSurface, maxLines = 1)
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove), Alignment.Center) {
            AppSymbol(UiSymbol.Close, stringResource(R.string.search_remove_recent, term), Modifier.size(20.dp), c.secondaryText)
        }
    }
}

/** The way in for a show by its feed's own address: to type one, or with the one that was typed as [address]. */
@Composable
internal fun PlatformAddressRow(label: String, address: String?, busy: Boolean, onClick: () -> Unit, modifier: Modifier) = AppListRow(label, modifier.padding(top = 16.dp), address,
    trailing = if (busy) ({ AppBusyMark(size = 22.dp) }) else null, groupPosition = GroupPosition(0, 1), onClick = if (busy) null else onClick)

/** The show it's surely about, on a card of its own. */
@Composable
internal fun PlatformBestMatch(show: ShowRowParts, playing: Boolean, onPlay: () -> Unit, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(modifier.groupRow(GroupPosition(0, 1)).clickable(enabled = !show.busy, onClick = show.onClick).padding(20.dp), Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            show.cover(RoundedCornerShape(18.dp), Modifier.size(96.dp))
            Column(Modifier.weight(1f)) {
                AppStyledText(show.title, type.headline, color = c.onSurface, maxLines = 3)
                show.maker?.let { AppStyledText(it, type.supporting, Modifier.padding(top = 2.dp), c.secondaryText, maxLines = 2) }
                val facts = listOfNotNull(show.episodes?.let { count(R.plurals.episode_count, it) }, show.newest?.let { if (show.episodes == null) newestAlone(it) else newestWords(it) })
                if (facts.isNotEmpty()) AppStyledText(facts.joinToString(", "), type.supporting, color = c.secondaryText)
            }
        }
        AppActionPair(
            LabeledAction(stringResource(if (playing) R.string.pause else R.string.latest), onPlay, !show.busy, icon = { AppSymbol(if (playing) UiSymbol.Pause else UiSymbol.Play) }),
            LabeledAction(stringResource(if (show.followed) R.string.following else R.string.follow), { show.onFollow(!show.followed) }, !show.busy,
                icon = { AppSymbol(if (show.followed) UiSymbol.Check else UiSymbol.Add) }))
    }
}

/** One of your own episodes, with the words that were looked for picked out. */
@Composable
internal fun PlatformEpisodeResult(item: EpisodeWithShow, detail: String, words: List<String>, index: Int, count: Int, onClick: () -> Unit, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Row(modifier.groupRow(GroupPosition(index, count)).clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 20.dp, vertical = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Artwork(item.imageUrl, 46.dp, title = item.showTitle)
        Column(Modifier.weight(1f)) {
            BasicText(highlight(item.episode.title, words, c.accent), style = type.rowTitle.copy(color = c.onSurface), maxLines = 2, overflow = TextOverflow.Ellipsis)
            AppStyledText(detail, type.supporting, color = c.secondaryText, maxLines = 2)
        }
    }
}
