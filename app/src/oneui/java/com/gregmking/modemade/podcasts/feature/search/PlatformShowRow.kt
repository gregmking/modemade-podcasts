package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.groupRow
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.Freshness
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.dayWords
import com.gregmking.modemade.podcasts.core.ui.formatNumber

/** A row of a card: its place in the chart, the cover, the name, then who makes it and how fresh it is. */
@Composable
internal fun PlatformShowRow(show: ShowRowParts, index: Int, count: Int, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    val newest = show.newest?.takeIf { show.place != ShowListPlace.Discover }?.let { if (show.maker == null) newestAlone(it) else newestWords(it) }
    val details = listOfNotNull(show.maker, newest).joinToString(", ")
    Row(modifier.groupRow(GroupPosition(index, count)).clickable(enabled = !show.busy, onClick = show.onClick).heightIn(min = 70.dp).padding(start = 20.dp, top = 9.dp, end = 10.dp, bottom = 9.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        show.rank?.let { AppStyledText(formatNumber(it), type.numeric.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), Modifier.widthIn(min = 16.dp), c.secondaryText, maxLines = 1) }
        show.cover(RoundedCornerShape(13.dp), Modifier.size(50.dp))
        Column(Modifier.weight(1f)) {
            AppStyledText(show.title, type.rowTitle, color = c.onSurface, maxLines = 2)
            if (details.isNotEmpty()) AppStyledText(details, type.supporting, color = c.secondaryText, maxLines = 2)
        }
        FollowToggle(show)
    }
}

/** Follows a show from a list, or stops following it. */
@Composable
private fun FollowToggle(show: ShowRowParts) {
    val c = Modemade.tokens.colors
    val label = stringResource(if (show.followed) R.string.following_show else R.string.follow_show, show.title)
    val ink = if (show.followed) c.onAccent else c.onRaised
    Box(Modifier.size(48.dp).clip(CircleShape).toggleable(show.followed, enabled = !show.busy, role = Role.Checkbox, onValueChange = show.onFollow)
        .semantics { contentDescription = label }, Alignment.Center) {
        Box(Modifier.size(42.dp).background(if (show.followed) c.accent else c.raised, CircleShape), Alignment.Center) {
            if (show.busy) AppBusyMark(size = 20.dp, color = ink)
            else AppSymbol(if (show.followed) UiSymbol.Check else UiSymbol.Add, modifier = Modifier.size(22.dp), tint = ink)
        }
    }
}

/** "today", "Friday", "Dec 22" or "last in 2024", after something else. */
@Composable
internal fun newestWords(newest: Freshness): String = when (newest) {
    Freshness.Today -> stringResource(R.string.short_today)
    Freshness.Yesterday -> stringResource(R.string.short_yesterday)
    is Freshness.On, is Freshness.Since -> dayWords(newest, "MMMd")
    is Freshness.Last -> stringResource(R.string.short_last, newest.year)
}

/** The same with nothing before it: "Today" or "Last in 2024". */
@Composable
internal fun newestAlone(newest: Freshness): String = when (newest) {
    Freshness.Today -> stringResource(R.string.today)
    Freshness.Yesterday -> stringResource(R.string.yesterday)
    is Freshness.On, is Freshness.Since -> dayWords(newest, "MMMd")
    is Freshness.Last -> stringResource(R.string.short_last_alone, newest.year)
}
