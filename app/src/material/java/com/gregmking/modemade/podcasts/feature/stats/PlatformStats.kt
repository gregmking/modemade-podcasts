@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.gregmking.modemade.podcasts.feature.stats

import androidx.compose.foundation.layout.Spacer
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppLoading
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.appPortraitShape
import com.gregmking.modemade.design.material.MaterialSection
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.CardCorner
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.podcasts.core.design.listItem
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.OptionButtons
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.core.ui.segmentShape
import com.gregmking.modemade.podcasts.core.ui.segmentedColors
import com.gregmking.modemade.podcasts.data.ListenPatterns
import com.gregmking.modemade.podcasts.data.ListeningSummary
import com.gregmking.modemade.podcasts.data.StatsPeriod
import com.gregmking.modemade.podcasts.data.db.ListenTotals
import com.gregmking.modemade.podcasts.data.db.TopShow
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields

/** Your listening, card by card: the total on a colored one, then bars for when you listen. */
internal fun LazyListScope.platformStats(period: StatsPeriod, summary: ListeningSummary?, years: List<Int>,
    onSelect: (StatsPeriod) -> Unit, onOpenShow: (Long) -> Unit, onRecap: (Int) -> Unit) {
    item(key = "period", contentType = "period") {
        val options = listOf(
            StatsPeriod.Week to R.string.stats_week,
            StatsPeriod.Month to R.string.stats_month,
            StatsPeriod.Year to R.string.stats_year,
            StatsPeriod.AllTime to R.string.stats_all_time,
        )
        OptionButtons(options.map { stringResource(it.second) }, options.indexOfFirst { it.first == period }, { onSelect(options[it].first) },
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
    years.forEach { year ->
        item(key = "recap-$year", contentType = "recap") { RecapCard(year) { onRecap(year) } }
    }
    val s = summary
    if (s == null) {
        item(key = "loading") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                // At least this high, and higher where the words need it.
                Spacer(Modifier.fillParentMaxHeight(0.6f))
                AppLoading(stringResource(R.string.loading_listening), Modifier.padding(vertical = 24.dp), scene = EmptyScene.Shows)
            }
        }
        return
    }
    item(key = "hero", contentType = "hero") {
        val fade = Motion.fade<Float>()
        AnimatedContent(
            s,
            transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
            // Another period fades in; minutes going up as you listen just change.
            contentKey = { it.range to it.isEmpty },
            label = "stats-hero",
        ) { shown ->
            Hero(shown, showNewShows = period != StatsPeriod.AllTime)
        }
    }
    if (s.isEmpty) return

    if (s.totals.savedMs >= 1_000L) {
        item(key = "saved-title", contentType = "title") { StatsSectionTitle(stringResource(R.string.stats_time_saved)) }
        item(key = "saved", contentType = "saved") { TimeSavedCard(s.totals) }
    }
    if (s.topShows.isNotEmpty()) {
        item(key = "shows-title", contentType = "title") { StatsSectionTitle(stringResource(R.string.stats_top)) }
        itemsIndexed(s.topShows, key = { _, show -> "show-${show.title}" }, contentType = { _, _ -> "row" }) { i, show ->
            TopShowRow(show, i, s.topShows.size, onOpenShow)
        }
    }
    item(key = "when-title", contentType = "title") { StatsSectionTitle(stringResource(R.string.when_you_listen)) }
    item(key = "when", contentType = "patterns") { Patterns(s.patterns) }
}

@Composable
private fun Hero(s: ListeningSummary, showNewShows: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(CardCorner),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(24.dp)) {
            if (s.isEmpty) {
                Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyLarge)
                return@Column
            }
            val minutes = roundedMinutes(s.totals.ms)
            Text(
                formatNumber(minutes),
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
            )
            Text(
                pluralStringResource(R.plurals.minutes_listened, minutes),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (s.totals.episodes > 0) Fact(count(R.plurals.episode_count, s.totals.episodes))
                if (s.totals.shows > 0) Fact(count(R.plurals.show_count, s.totals.shows))
                if (showNewShows && s.newShows > 0) Fact(count(R.plurals.new_show_count, s.newShows))
                if (s.totals.savedMs >= 60_000L) Fact(stringResource(R.string.stats_saved_pill, runningTime(s.totals.savedMs)))
            }
        }
    }
}

@Composable
private fun Fact(text: String) {
    val ink = LocalContentColor.current
    Surface(
        color = ink.copy(alpha = 0.12f),
        contentColor = ink,
        shape = RoundedCornerShape(50),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

@Composable
private fun RecapCard(year: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(CardCorner),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(appPortraitShape(year))
                    .background(MaterialTheme.colorScheme.tertiary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(AppIcons.Recap), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiary)
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(stringResource(R.string.recap_title, year), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.recap_card_summary), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(painterResource(AppIcons.ChevronRight), contentDescription = null)
        }
    }
}

@Composable
private fun TimeSavedCard(totals: ListenTotals) {
    val rows = buildList {
        if (totals.trimmedMs > 0L) add(Triple(AppIcons.TrimSilence, R.string.trim_silence, runningTime(totals.trimmedMs)))
        if (totals.adsSkippedMs > 0L) add(Triple(AppIcons.AdOff, R.string.stats_ads_skipped, runningTime(totals.adsSkippedMs)))
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        rows.forEachIndexed { i, (icon, label, value) ->
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(i, rows.size),
                colors = segmentedColors(),
                leadingContent = { Icon(painterResource(icon), contentDescription = null) },
                trailingContent = { Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.fillMaxWidth().padding(bottom = SegmentGap),
            ) {
                Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun TopShowRow(show: TopShow, index: Int, total: Int, onOpenShow: (Long) -> Unit) {
    Surface(
        shape = segmentShape(index, total),
        color = MaterialTheme.colorScheme.listItem,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = SegmentGap),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (show.showId != null) Modifier.clickable { onOpenShow(show.showId) } else Modifier)
                .heightIn(min = 68.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                formatNumber(index + 1),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(20.dp),
            )
            Artwork(show.imageUrl, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(show.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (show.episodes > 0) {
                    Text(
                        count(R.plurals.episode_count, show.episodes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Text(
                runningTime(show.ms),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Patterns(p: ListenPatterns) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(CardCorner),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val peak = p.peakHour
            val locale = LocalLocale.current.platformLocale
            val peakText = peak?.let { stringResource(R.string.stats_peak_hour, hourLabel(context, it, locale)) }
            if (peakText != null) Text(peakText, style = MaterialTheme.typography.titleMedium)
            ListenBars(
                values = p.byHour,
                highlight = peak,
                labels = remember(context, locale) { hourAxis(context, locale) },
                description = peakText.orEmpty(),
            )
            Text(
                stringResource(R.string.stats_by_weekday),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 12.dp),
            )
            val firstDay = WeekFields.of(locale).firstDayOfWeek
            val days = remember(firstDay) { List(7) { firstDay.plus(it.toLong()) } }
            val values = days.map { p.byWeekday[it.value - 1] }
            val axis = remember(locale) { weekdayAxis(locale) }
            ListenBars(
                values = values,
                highlight = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0 },
                labels = days.map { axis[it.value - 1] },
                description = stringResource(R.string.stats_by_weekday),
                height = 72.dp,
            )
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (p.longestStreak > 0) {
                    Text(
                        pluralStringResource(R.plurals.stats_longest_streak, p.longestStreak, formatNumber(p.longestStreak)),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                val busiest = p.busiestDay
                if (busiest != null) {
                    val day = remember(busiest) {
                        busiest.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
                    }
                    Text(
                        stringResource(R.string.stats_busiest_day, day, runningTime(p.busiestDayMs)),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsSectionTitle(text: String) = MaterialSection(text, Modifier.padding(horizontal = 16.dp))

/**
 * A row of rounded bars, one per value, the [highlight] one in the accent color, with [labels]
 * under them: one per bar, or fewer that each start an equal run of bars. Read as a whole by
 * TalkBack, as [description].
 */
@Composable
internal fun ListenBars(
    values: List<Long>,
    highlight: Int?,
    labels: List<String>,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    accent: Color = MaterialTheme.colorScheme.primary,
    rest: Color = MaterialTheme.colorScheme.secondaryContainer,
    ink: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val gap = 4.dp.toPx()
            val barWidth = ((size.width - gap * (values.size - 1)) / values.size).coerceAtLeast(1f)
            val minBar = barWidth.coerceAtMost(6.dp.toPx())
            values.forEachIndexed { i, v ->
                val h = (size.height * v / max).coerceAtLeast(minBar)
                drawRoundRect(
                    color = if (i == highlight) accent else rest,
                    topLeft = Offset(i * (barWidth + gap), size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2, barWidth / 2),
                )
            }
        }
        val perBar = labels.size == values.size
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEach { label ->
                Box(Modifier.weight(1f), contentAlignment = if (perBar) Alignment.Center else Alignment.CenterStart) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
