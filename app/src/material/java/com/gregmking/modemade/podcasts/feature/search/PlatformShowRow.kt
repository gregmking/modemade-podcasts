package com.gregmking.modemade.podcasts.feature.search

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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.podcasts.core.design.listItem
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Freshness
import com.gregmking.modemade.podcasts.core.ui.segmentShape
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Cover, name, who makes it, and on a line of its own what it's about and how fresh it is. */
@Composable
internal fun PlatformShowRow(show: ShowRowParts, index: Int, count: Int, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val newest = when (show.place) {
        ShowListPlace.Category -> show.newest?.let { newestAlone(it) }
        else -> listOfNotNull(show.category, show.newest?.let { newestWords(it) }).let { if (it.size == 2) stringResource(R.string.two_facts, it[0], it[1]) else show.newest?.let { n -> newestAlone(n) } ?: it.firstOrNull() }
    }
    Surface(shape = segmentShape(index, count), color = c.listItem, modifier = modifier.fillMaxWidth().padding(bottom = if (index == count - 1) 0.dp else SegmentGap)) {
        Row(
            Modifier.clickable(enabled = !show.busy, onClick = show.onClick).heightIn(min = 80.dp).padding(12.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            show.rank?.let {
                Text(it.toString(), Modifier.widthIn(min = 22.dp), c.primary, textAlign = TextAlign.Center,
                    style = type.titleMedium.copy(lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp))
            }
            show.cover(RoundedCornerShape(12.dp), Modifier.size(56.dp))
            Column(Modifier.weight(1f)) {
                Text(show.title, style = type.titleMedium.copy(lineHeight = 22.sp, letterSpacing = 0.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                show.maker?.let { Text(it, color = c.onSurfaceVariant, style = type.bodyMedium.copy(letterSpacing = 0.sp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                newest?.let { Text(it, color = c.onSurfaceVariant, style = type.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            FollowToggle(show)
        }
    }
}

/** Follows a show from a list, or stops following it. Followed, it's squarer and filled. */
@Composable
internal fun FollowToggle(show: ShowRowParts, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val corner by animateDpAsState(if (show.followed) 12.dp else 20.dp, Motion.component(), label = "corner")
    val fill by animateColorAsState(if (show.followed) c.primary else c.secondaryContainer, Motion.fade(), label = "fill")
    val label = stringResource(if (show.followed) R.string.following_show else R.string.follow_show, show.title)
    Box(
        modifier.toggleable(show.followed, enabled = !show.busy, role = Role.Checkbox, onValueChange = show.onFollow)
            .semantics { contentDescription = label }.size(48.dp), Alignment.Center,
    ) {
        Box(Modifier.size(48.dp, 40.dp).clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))).background(fill), Alignment.Center) {
            val ink = if (show.followed) c.onPrimary else c.onSecondaryContainer
            if (show.busy) AppBusyMark(size = 24.dp, color = ink)
            else Icon(painterResource(if (show.followed) AppIcons.Check else AppIcons.Add), contentDescription = null, modifier = Modifier.size(22.dp), tint = ink)
        }
    }
}

/** "new today", after something else. */
@Composable
internal fun newestWords(newest: Freshness): String = when (newest) {
    Freshness.Today -> stringResource(R.string.newest_today)
    Freshness.Yesterday -> stringResource(R.string.newest_yesterday)
    is Freshness.On, is Freshness.Since -> stringResource(R.string.newest_on, dayWords(newest))
    is Freshness.Last -> stringResource(R.string.newest_last, newest.year)
}

/** "New today", on its own. */
@Composable
private fun newestAlone(newest: Freshness): String = when (newest) {
    Freshness.Today -> stringResource(R.string.newest_today_alone)
    Freshness.Yesterday -> stringResource(R.string.newest_yesterday_alone)
    is Freshness.On, is Freshness.Since -> stringResource(R.string.newest_on_alone, dayWords(newest))
    is Freshness.Last -> stringResource(R.string.newest_last_alone, newest.year)
}

private fun dayWords(day: Freshness): String = when (day) {
    is Freshness.On -> day.day.getDisplayName(TextStyle.FULL, Locale.getDefault())
    is Freshness.Since -> DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMd")).format(day.date)
    else -> ""
}
