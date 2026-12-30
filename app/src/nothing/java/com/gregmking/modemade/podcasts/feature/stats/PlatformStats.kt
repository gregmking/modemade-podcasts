package com.gregmking.modemade.podcasts.feature.stats

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppLoading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppChoice
import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppStatsChart
import com.gregmking.modemade.design.api.AppStatus
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.ChartLabel
import com.gregmking.modemade.design.api.Choice
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.StatusKind
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.nothing.NothingSection
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.data.ListenPatterns
import com.gregmking.modemade.podcasts.data.ListeningSummary
import com.gregmking.modemade.podcasts.data.StatsPeriod
import java.time.DayOfWeek
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private val Side = Modifier.padding(horizontal = PageSide)

/** Your listening: the time range, the figures for it in cards, then dots for when you listen. */
internal fun LazyListScope.platformStats(period: StatsPeriod, summary: ListeningSummary?, years: List<Int>,
    onSelect: (StatsPeriod) -> Unit, onOpenShow: (Long) -> Unit, onRecap: (Int) -> Unit) {
    item(key = "period", contentType = "period") {
        AppChoice(listOf(R.string.stats_week, R.string.stats_month, R.string.stats_year, R.string.stats_all_time).map { Choice(stringResource(it)) },
            period.ordinal, { onSelect(StatsPeriod.entries[it]) }, Side)
    }
    if (years.isNotEmpty()) item(key = "recap", contentType = "recap") {
        Column(Side) {
            NothingSection(stringResource(R.string.recap))
            AppListGroup {
                years.forEachIndexed { i, year ->
                    AppListRow(stringResource(R.string.recap_title, year), leading = { AppSymbol(UiSymbol.History) }, trailing = { AppSymbol(UiSymbol.ChevronRight) },
                        groupPosition = GroupPosition(i, years.size), onClick = { onRecap(year) })
                }
            }
        }
    }
    when {
        summary == null -> item(key = "loading") {
            Box(Side.fillMaxWidth(), contentAlignment = Alignment.Center) {
                // At least this high, and higher where the words need it.
                Spacer(Modifier.fillParentMaxHeight(0.6f))
                AppLoading(stringResource(R.string.loading_listening), Modifier.padding(vertical = 24.dp), scene = EmptyScene.Shows)
            }
        }
        summary.isEmpty -> item(key = "empty") { AppStatus(StatusKind.Empty, stringResource(R.string.stats_empty), Side.padding(top = 32.dp)) }
        else -> figures(summary, newShows = period != StatsPeriod.AllTime, onOpenShow)
    }
}

private fun LazyListScope.figures(s: ListeningSummary, newShows: Boolean, onOpenShow: (Long) -> Unit) {
    item(key = "totals", contentType = "totals") {
        Column(Side) {
            NothingSection(stringResource(R.string.stats_totals))
            AppSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                    val minutes = roundedMinutes(s.totals.ms)
                    AppText(formatNumber(minutes), role = TextRole.Display)
                    AppText(pluralStringResource(R.plurals.minutes_listened, minutes).replaceFirstChar { it.titlecase() }, role = TextRole.Title, tone = TextTone.Secondary)
                    // Over all time, every show was new.
                    Metrics(listOfNotNull(R.string.stats_episodes to s.totals.episodes, R.string.stats_shows to s.totals.shows,
                        (R.string.stats_new_shows to s.newShows).takeIf { newShows }))
                }
            }
        }
    }
    val saved = listOf(R.string.trim_silence to s.totals.trimmedMs, R.string.stats_ads_skipped to s.totals.adsSkippedMs).filter { it.second > 0L }
    if (s.totals.savedMs >= 1_000L) item(key = "saved", contentType = "saved") {
        Column(Side) {
            NothingSection(stringResource(R.string.stats_time_saved))
            SavedRows(saved)
        }
    }
    if (s.topShows.isNotEmpty()) {
        item(key = "shows-title", contentType = "title") { NothingSection(stringResource(R.string.stats_top), Side) }
        itemsIndexed(s.topShows, key = { _, show -> "show-${show.title}" }, contentType = { _, _ -> "row" }) { i, show ->
            AppListRow("${formatNumber(i + 1)}. ${show.title}", Side, show.episodes.takeIf { it > 0 }?.let { count(R.plurals.episode_count, it) },
                artwork = { FillArtwork(show.imageUrl, RoundedCornerShape(0.dp), Modifier.fillMaxSize(), title = show.title) },
                trailingText = runningTime(show.ms), groupPosition = GroupPosition(i, s.topShows.size),
                onClick = show.showId?.let { id -> { onOpenShow(id) } })
            if (i < s.topShows.lastIndex) Spacer(Modifier.height(Modemade.tokens.spacing.groupGap))
        }
    }
    item(key = "when", contentType = "patterns") { Patterns(s.patterns) }
}

/** What trimming silence and skipping ads came to. */
@Composable
internal fun SavedRows(rows: List<Pair<Int, Long>>) = AppListGroup {
    rows.forEachIndexed { i, (label, ms) -> AppListRow(stringResource(label), trailingText = runningTime(ms), groupPosition = GroupPosition(i, rows.size)) }
}

@Composable
private fun Metrics(figures: List<Pair<Int, Int>>) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    figures.forEach { (label, value) ->
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            AppText(formatNumber(value), role = TextRole.Headline)
            AppText(stringResource(label), role = TextRole.Caption, tone = TextTone.Secondary)
        }
    }
}

@Composable
private fun Patterns(p: ListenPatterns) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    Column(Side) {
        NothingSection(stringResource(R.string.when_you_listen))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                    Metrics(listOf(R.string.stats_days_listened to p.activeDays, R.string.stats_streak to p.longestStreak))
                    p.busiestDay?.let { day ->
                        val date = remember(day, locale) { day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)) }
                        AppText(stringResource(R.string.stats_busiest_day, date, runningTime(p.busiestDayMs)), role = TextRole.Supporting, tone = TextTone.Secondary)
                    }
                }
            }
            Chart(stringResource(R.string.stats_by_hour), p.byHour, remember(context, locale) { listOf(0, 6, 12, 18, 23).map { ChartLabel(it, hourLabel(context, it, locale)) } },
                p.peakHour, p.peakHour?.let { stringResource(R.string.stats_peak_hour, hourLabel(context, it, locale)) })
            val week = remember(locale) { WeekFields.of(locale).firstDayOfWeek.let { first -> List(7) { first.plus(it.toLong()) } } }
            val days = week.map { p.byWeekday[it.ordinal] }
            val peakDay = days.indices.maxByOrNull { days[it] }?.takeIf { days[it] > 0L }
            Chart(stringResource(R.string.stats_by_weekday), days, week.mapIndexed { i, day -> ChartLabel(i, day.short(locale)) },
                peakDay, peakDay?.let { stringResource(R.string.stats_peak_day, week[it].getDisplayName(TextStyle.FULL_STANDALONE, locale)) })
            p.peakMonth?.let { peak -> MonthsChart(p, peak) }
        }
    }
}

private fun DayOfWeek.short(locale: Locale) = getDisplayName(TextStyle.SHORT_STANDALONE, locale)

/** The year by month, with the one listened in most pointed out. */
@Composable
private fun MonthsChart(p: ListenPatterns, peak: Int) {
    val locale = LocalLocale.current.platformLocale
    Chart(stringResource(R.string.stats_by_month), p.byMonth, monthLabels(locale), peak - 1, stringResource(R.string.stats_peak_month, monthName(peak, locale)))
}

internal fun monthLabels(locale: Locale): List<ChartLabel> = listOf(Month.JANUARY, Month.APRIL, Month.JULY, Month.OCTOBER, Month.DECEMBER)
    .map { ChartLabel(it.ordinal, it.getDisplayName(TextStyle.SHORT_STANDALONE, locale)) }

/** A chart, its name and, in words, its highest column. */
@Composable
private fun Chart(title: String, values: List<Long>, labels: List<ChartLabel>, peak: Int?, line: String?) = AppSurface(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        AppText(title, role = TextRole.Title)
        AppStatsChart(values, peak, labels, line ?: title)
        line?.let { AppText(it, role = TextRole.Supporting, tone = TextTone.Secondary) }
    }
}
