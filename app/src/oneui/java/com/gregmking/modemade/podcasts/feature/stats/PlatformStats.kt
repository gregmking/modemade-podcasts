package com.gregmking.modemade.podcasts.feature.stats

import com.gregmking.modemade.podcasts.data.db.TopShow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.LazyListScope
import com.gregmking.modemade.common.StatsPeriod
import com.gregmking.modemade.podcasts.data.ListeningSummary
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppChoice
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppLoading
import com.gregmking.modemade.design.api.AppStatsChart
import com.gregmking.modemade.design.api.AppStatus
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.ChartLabel
import com.gregmking.modemade.design.api.Choice
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.StatusKind
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.groupRow
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.podcastsGreen
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.runningTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as DayStyle
import java.time.temporal.WeekFields

private val Side = Modifier.padding(horizontal = PageSide)
private val CardInset = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)

/** Your listening: the time range, then a card for each thing there is to say about it. */
internal fun LazyListScope.platformStats(period: StatsPeriod, summary: ListeningSummary?, years: List<Int>,
    onSelect: (StatsPeriod) -> Unit, onOpenShow: (Long) -> Unit, onRecap: (Int) -> Unit) {
    item(key = "period", contentType = "period") {
        AppChoice(listOf(R.string.stats_week, R.string.stats_month, R.string.stats_year, R.string.stats_all_time).map { Choice(stringResource(it)) },
            period.ordinal, { onSelect(StatsPeriod.entries[it]) }, Side.padding(bottom = 12.dp))
    }
    when {
        summary == null -> item(key = "loading") {
            Box(Side.fillMaxWidth(), contentAlignment = Alignment.Center) {
                // At least this high, and higher where the words need it.
                Spacer(Modifier.fillParentMaxHeight(0.6f))
                AppLoading(stringResource(R.string.loading_listening), Modifier.padding(vertical = 24.dp), scene = EmptyScene.Shows)
            }
        }
        summary.isEmpty -> item(key = "empty") { AppStatus(StatusKind.Empty, stringResource(R.string.stats_empty), Side.padding(vertical = 32.dp)) }
        else -> figures(summary, newShows = period != StatsPeriod.AllTime, onOpenShow)
    }
    items(years, key = { "recap-$it" }, contentType = { "recap" }) { year ->
        AppListRow(stringResource(R.string.recap_title, year), Side.padding(bottom = 12.dp), stringResource(R.string.recap_card_summary), trailing = { AppSymbol(UiSymbol.ChevronRight) },
            groupPosition = GroupPosition(0, 1), onClick = { onRecap(year) })
    }
}

private fun LazyListScope.figures(s: ListeningSummary, newShows: Boolean, onOpenShow: (Long) -> Unit) {
    val p = s.patterns
    item(key = "totals", contentType = "chart") {
        StatCard {
            val locale = LocalLocale.current.platformLocale
            val beside = LocalDensity.current.fontScale < 1.3f
            val week = remember(locale) { WeekFields.of(locale).firstDayOfWeek.let { first -> List(7) { first.plus(it.toLong()) } } }
            val days = week.map { p.byWeekday[it.ordinal] }
            val peak = days.indices.maxByOrNull { days[it] }?.takeIf { days[it] > 0L }
            val line = peak?.let { stringResource(R.string.stats_peak_day, week[it].getDisplayName(DayStyle.FULL_STANDALONE, locale)) }
            val figure: @Composable (Modifier) -> Unit = { place ->
                Column(place) {
                    val minutes = roundedMinutes(s.totals.ms)
                    AppStyledText(formatNumber(minutes), Modemade.tokens.typography.readout.copy(fontSize = if (minutes < 10_000) 46.sp else 36.sp, lineHeight = 52.sp), color = Modemade.tokens.colors.onSurface, maxLines = 1)
                    AppText(pluralStringResource(R.plurals.minutes_listened, minutes), role = TextRole.Supporting, tone = TextTone.Secondary)
                    line?.let { AppStyledText(it, Modemade.tokens.typography.supporting.copy(fontWeight = FontWeight.SemiBold), Modifier.padding(top = 12.dp), podcastsGreen()) }
                }
            }
            val chart: @Composable (Modifier) -> Unit = { place ->
                val style = if (beside) DayStyle.NARROW_STANDALONE else DayStyle.SHORT_STANDALONE
                AppStatsChart(days, peak, week.mapIndexed { i, day -> ChartLabel(i, day.getDisplayName(style, locale)) }, line ?: stringResource(R.string.stats_by_weekday), place, color = podcastsGreen())
            }
            if (beside) Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) { figure(Modifier.weight(1f)); chart(Modifier.weight(1.2f)) }
            else Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { figure(Modifier); chart(Modifier) }
        }
    }
    item(key = "pair", contentType = "pair") {
        val saved = s.totals.savedMs >= 1_000L
        Row(Side.padding(bottom = 12.dp).fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
            if (saved) Small(stringResource(R.string.stats_time_saved), runningTime(s.totals.savedMs), Modifier.weight(1f).fillMaxHeight())
            Small(stringResource(R.string.stats_streak), pluralStringResource(R.plurals.days, p.longestStreak, p.longestStreak), Modifier.weight(1f).fillMaxHeight())
            if (!saved) Small(stringResource(R.string.stats_days_listened), formatNumber(p.activeDays), Modifier.weight(1f).fillMaxHeight())
        }
    }
    if (s.topShows.isNotEmpty()) item(key = "shows", contentType = "shows") {
        Column(Side.padding(bottom = 12.dp).groupRow(GroupPosition(0, 1)).padding(vertical = 12.dp)) {
            AppStyledText(stringResource(R.string.stats_top), Modemade.tokens.typography.section, Modifier.padding(horizontal = 20.dp, vertical = 6.dp).semantics { heading() }, Modemade.tokens.colors.secondaryText)
            s.topShows.forEach { show -> TopShowRow(show, show.showId?.let { id -> { onOpenShow(id) } }) }
        }
    }
    item(key = "counts", contentType = "rows") {
        // Over all time, every show was new.
        val rows = listOfNotNull(R.string.stats_episodes to formatNumber(s.totals.episodes), R.string.stats_shows to formatNumber(s.totals.shows), (R.string.stats_new_shows to formatNumber(s.newShows)).takeIf { newShows },
            (R.string.stats_days_listened to formatNumber(p.activeDays)).takeIf { s.totals.savedMs >= 1_000L },
            (R.string.trim_silence to runningTime(s.totals.trimmedMs)).takeIf { s.totals.trimmedMs > 0L }, (R.string.stats_ads_skipped to runningTime(s.totals.adsSkippedMs)).takeIf { s.totals.adsSkippedMs > 0L })
        Column(Side.padding(bottom = 12.dp)) {
            rows.forEachIndexed { i, (label, value) -> AppListRow(stringResource(label), trailingText = value, groupPosition = GroupPosition(i, rows.size)) }
        }
    }
    item(key = "hours", contentType = "chart") {
        val context = LocalContext.current
        val locale = LocalLocale.current.platformLocale
        ChartCard(stringResource(R.string.stats_by_hour), p.byHour, remember(context, locale) { listOf(0, 6, 12, 18).map { ChartLabel(it, hourLabel(context, it, locale)) } },
            p.peakHour, p.peakHour?.let { stringResource(R.string.stats_peak_hour, hourLabel(context, it, locale)) })
    }
    p.peakMonth?.let { peak ->
        item(key = "months", contentType = "chart") {
            val locale = LocalLocale.current.platformLocale
            val months = remember(locale) { listOf(Month.JANUARY, Month.APRIL, Month.JULY, Month.OCTOBER).map { ChartLabel(it.ordinal, it.getDisplayName(DayStyle.SHORT_STANDALONE, locale)) } }
            ChartCard(stringResource(R.string.stats_by_month), p.byMonth, months, peak - 1, stringResource(R.string.stats_peak_month, monthName(peak, locale)))
        }
    }
    p.busiestDay?.let { day ->
        item(key = "busiest", contentType = "rows") {
            val locale = LocalLocale.current.platformLocale
            val date = remember(day, locale) { day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)) }
            AppText(stringResource(R.string.stats_busiest_day, date, runningTime(p.busiestDayMs)), Side.padding(start = 12.dp, end = 12.dp, bottom = 16.dp), TextRole.Supporting, TextTone.Secondary)
        }
    }
}

@Composable
private fun StatCard(content: @Composable ColumnScope.() -> Unit) = Column(Side.padding(bottom = 12.dp).groupRow(GroupPosition(0, 1)).then(CardInset), content = content)

@Composable
private fun TopShowRow(show: TopShow, onClick: (() -> Unit)?) = Row(
    Modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)).padding(horizontal = 20.dp, vertical = 7.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    FillArtwork(show.imageUrl, RoundedCornerShape(12.dp), Modifier.size(46.dp), title = show.title)
    Column(Modifier.weight(1f)) {
        AppStyledText(show.title, Modemade.tokens.typography.rowTitle, color = Modemade.tokens.colors.onSurface, maxLines = 2)
        if (show.episodes > 0) AppText(count(R.plurals.episode_count, show.episodes), role = TextRole.Supporting, tone = TextTone.Secondary)
    }
    AppText(runningTime(show.ms), role = TextRole.Supporting, tone = TextTone.Secondary)
}

@Composable
private fun Small(label: String, value: String, modifier: Modifier) = Column(modifier.groupRow(GroupPosition(0, 1)).then(CardInset), Arrangement.spacedBy(4.dp)) {
    AppText(label, role = TextRole.Supporting, tone = TextTone.Secondary)
    AppStyledText(value, Modemade.tokens.typography.headline, color = Modemade.tokens.colors.onSurface)
}

/** A chart, its name and, in words, its highest column. */
@Composable
private fun ChartCard(title: String, values: List<Long>, labels: List<ChartLabel>, peak: Int?, line: String?) = StatCard {
    AppStyledText(title, Modemade.tokens.typography.title, Modifier.padding(bottom = 16.dp).semantics { heading() }, Modemade.tokens.colors.onSurface)
    AppStatsChart(values, peak, labels, line ?: title, color = podcastsGreen())
    line?.let { AppText(it, Modifier.padding(top = 12.dp), TextRole.Supporting, TextTone.Secondary) }
}
