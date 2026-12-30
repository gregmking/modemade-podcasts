package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.podcasts.core.design.listItem
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.IconButton
import com.gregmking.modemade.podcasts.core.ui.bleed
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.highlight
import com.gregmking.modemade.podcasts.core.ui.segmentShape
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow

/** The search window leaves 8 dp under its field, so what comes first needs that much less. */
internal val UnderField = (-8).dp

/** The small colored label over a group of rows. */
@Composable
internal fun PlatformGroupLabel(text: String, modifier: Modifier = Modifier, top: Dp = 20.dp) = Text(
    text, modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = top, bottom = 8.dp).semantics { heading() }, MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
)

@Composable
internal fun PlatformRecentLabel(modifier: Modifier) = PlatformGroupLabel(stringResource(R.string.search_recent), modifier, UnderField + 20.dp)

/** Either kind of result alone. With neither chosen, both are there. */
@Composable
internal fun PlatformSearchFilters(chosen: SearchScope?, onChoose: (SearchScope?) -> Unit) = Row(
    Modifier.bleed(PageSide).horizontalScroll(rememberScrollState()).padding(PaddingValues(start = PageSide, end = PageSide, top = UnderField + 12.dp, bottom = 16.dp)),
    Arrangement.spacedBy(8.dp),
) {
    for ((scope, label) in listOf(SearchScope.Shows to R.string.search_filter_shows, SearchScope.YourEpisodes to R.string.search_scope_episodes)) {
        val on = chosen == scope
        Chip(stringResource(label), on, Modifier.toggleable(on, role = Role.Checkbox) { onChoose(if (on) null else scope) })
    }
}

/** One of several, and all of them to begin with. */
@Composable
internal fun PlatformChoiceChips(all: String, others: List<String>, chosen: Int?, onChoose: (Int?) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.bleed(PageSide).horizontalScroll(rememberScrollState()).padding(horizontal = PageSide).selectableGroup(), Arrangement.spacedBy(8.dp),
) {
    Chip(all, chosen == null, Modifier.selectable(chosen == null, role = Role.RadioButton) { onChoose(null) })
    others.forEachIndexed { i, label -> Chip(label, chosen == i, Modifier.selectable(chosen == i, role = Role.RadioButton) { onChoose(i) }) }
}

@Composable
private fun Chip(label: String, on: Boolean, action: Modifier) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (on) 20.dp else 12.dp)
    Surface(shape = shape, color = if (on) c.primary else Color.Transparent, contentColor = if (on) c.onPrimary else c.onSurfaceVariant,
        border = if (on) null else BorderStroke(1.dp, c.outlineVariant)) {
        Row(Modifier.clip(shape).then(action).heightIn(min = 40.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (on) Icon(painterResource(AppIcons.Check), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp), maxLines = 1)
        }
    }
}

@Composable
internal fun PlatformRecentRow(term: String, index: Int, count: Int, onSearch: () -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(shape = segmentShape(index, count), color = c.listItem, modifier = modifier.fillMaxWidth().padding(bottom = if (index == count - 1) 0.dp else SegmentGap)) {
        Row(Modifier.clickable(onClick = onSearch).heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(AppIcons.History), contentDescription = null, modifier = Modifier.size(22.dp), tint = c.onSurfaceVariant)
            Text(term, Modifier.weight(1f).padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onRemove) {
                Icon(painterResource(AppIcons.Close), stringResource(R.string.search_remove_recent, term), Modifier.size(20.dp), tint = c.onSurfaceVariant)
            }
        }
    }
}

/** The way in for a show by its feed's own address: to type one, or with the one that was typed as [address]. */
@Composable
internal fun PlatformAddressRow(label: String, address: String?, busy: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(shape = segmentShape(0, 1), color = c.listItem, modifier = modifier.fillMaxWidth().padding(top = 16.dp)) {
        Row(Modifier.clickable(enabled = !busy, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            if (busy) AppBusyMark(size = 22.dp) else AppSymbol(UiSymbol.Link, modifier = Modifier.size(22.dp), tint = c.primary)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp))
                address?.let { Text(it, color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

/** The show it's surely about, on a card in the app's own color. */
@Composable
internal fun PlatformBestMatch(show: ShowRowParts, playing: Boolean, onPlay: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Surface(shape = RoundedCornerShape(28.dp), color = c.primaryContainer, contentColor = c.onPrimaryContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.clickable(enabled = !show.busy, onClick = show.onClick).padding(16.dp), Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                show.cover(RoundedCornerShape(20.dp), Modifier.size(104.dp))
                Column(Modifier.weight(1f)) {
                    Text(show.title, style = type.headlineSmall.copy(lineHeight = 30.sp, letterSpacing = 0.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val small = type.bodyMedium.copy(letterSpacing = 0.sp)
                    show.maker?.let { Text(it, Modifier.padding(top = 4.dp), style = small, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    val facts = listOfNotNull(show.episodes?.let { count(R.plurals.episode_count, it) }, show.newest?.let { newestWords(it) })
                    if (facts.isNotEmpty()) Text(if (facts.size == 2) stringResource(R.string.two_facts, facts[0], facts[1]) else facts[0], style = small)
                }
            }
            // Side by side while the words fit.
            val stacked = LocalDensity.current.fontScale >= 1.5f
            val latest = stringResource(if (playing) R.string.pause else R.string.latest)
            val follow = stringResource(if (show.followed) R.string.following else R.string.follow)
            val left = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp)
            val right = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (stacked) 1 else 2) {
                CardButton(latest, if (playing) AppIcons.PauseFilled else AppIcons.PlayArrowFilled, 24, c.primary, c.onPrimary, if (stacked) RoundedCornerShape(24.dp) else left,
                    show.busy, onPlay, Modifier.weight(1f))
                CardButton(follow, if (show.followed) AppIcons.Check else AppIcons.Add, 20, c.listItem, c.onSurface, if (stacked) RoundedCornerShape(24.dp) else right,
                    show.busy, { show.onFollow(!show.followed) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CardButton(label: String, icon: Int, iconSize: Int, fill: Color, ink: Color, shape: RoundedCornerShape, busy: Boolean, onClick: () -> Unit, modifier: Modifier) =
    Button({ if (!busy) onClick() }, modifier.heightIn(min = 48.dp), shape = shape, colors = ButtonDefaults.buttonColors(fill, ink), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(iconSize.dp))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp))
    }

/** One of your own episodes, with the words that were searched for in bold. */
@Composable
internal fun PlatformEpisodeResult(item: EpisodeWithShow, detail: String, words: List<String>, index: Int, count: Int, onClick: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(shape = segmentShape(index, count), color = c.listItem, modifier = modifier.fillMaxWidth().padding(bottom = if (index == count - 1) 0.dp else SegmentGap)) {
        Row(Modifier.clickable(onClick = onClick).heightIn(min = 72.dp).padding(12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Artwork(item.imageUrl, 48.dp, shape = RoundedCornerShape(12.dp), title = item.showTitle)
            Column(Modifier.weight(1f)) {
                Text(highlight(item.episode.title, words, Color.Unspecified), style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp, letterSpacing = 0.sp),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(detail, color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
