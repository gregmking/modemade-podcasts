package com.gregmking.modemade.podcasts.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppStatsChart
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.nothing.NothingFigure
import com.gregmking.modemade.design.nothing.NothingHourDots
import com.gregmking.modemade.design.nothing.NothingYearDots
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.data.ListeningSummary
import java.time.LocalDate
import java.time.Year
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import android.text.format.DateFormat

/** The year itself is the first page. */
internal const val RECAP_HAS_TITLE_PAGE = false

@Composable
internal fun PlatformRecapHead(year: Int, @Suppress("UNUSED_PARAMETER") current: Int, @Suppress("UNUSED_PARAMETER") count: Int, position: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 4.dp).height(48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        AppStyledText(year.toString(), Modemade.tokens.typography.numeric, Modifier.semantics { stateDescription = position })
        AppIconButton(UiSymbol.Close, stringResource(R.string.recap_close), onClose, filled = true)
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformRecapPage(card: RecapCard, index: Int, count: Int, year: Int, s: ListeningSummary, onOpenShow: (Long) -> Unit, onClose: () -> Unit) {
    val type = Modemade.tokens.typography
    when (card) {
        RecapCard.Intro -> Unit
        RecapCard.Minutes -> BoxWithConstraints {
            val down = minOf(20.4.dp, (maxHeight - 300.dp) / 22).coerceAtLeast(8.dp)
            Page({ YearDots(s, year, down = down) }) {
                Figure(s.totals.ms)
                Foot(unit(s.totals.ms)) { BusiestDay(s) }
            }
        }
        RecapCard.TopShow -> {
            val top = s.topShows.first()
            Page({
                FillArtwork(top.imageUrl, Modemade.tokens.shapes.surface, Modifier.padding(top = 12.dp).size(200.dp)
                    .then(top.showId?.let { id -> Modifier.clickable { onOpenShow(id) } } ?: Modifier), title = top.title)
                Heading(top.title)
            }) {
                Figure(top.ms)
                Foot(unit(top.ms)) { if (top.episodes > 0) AppStyledText(count(R.plurals.episode_count, top.episodes), type.body) }
            }
        }
        RecapCard.TopShows -> Page({ Heading(stringResource(R.string.stats_top)) }) {
            AppListGroup {
                s.topShows.forEachIndexed { i, show ->
                    AppListRow(show.title, trailingText = runningTime(show.ms), groupPosition = GroupPosition(i, s.topShows.size),
                        leading = { AppStyledText(formatNumber(i + 1), type.body, color = Modemade.tokens.colors.secondaryText) })
                }
            }
        }
        RecapCard.TimeSaved -> Page({ Heading(stringResource(R.string.stats_time_saved)) }) {
            Figure(s.totals.savedMs)
            Foot(unit(s.totals.savedMs)) {}
            SavedRows(listOf(R.string.trim_silence to s.totals.trimmedMs, R.string.stats_ads_skipped to s.totals.adsSkippedMs).filter { it.second > 0L })
        }
        RecapCard.Clock -> {
            val peak = s.patterns.peakHour ?: return
            val hour = hourLabel(LocalContext.current, peak, LocalLocale.current.platformLocale)
            val most = s.patterns.byHour[peak].coerceAtLeast(1L).toFloat()
            Page({ NothingHourDots(s.patterns.byHour.map { it / most }, peak, stringResource(R.string.stats_peak_hour, hour), Modifier.padding(top = 12.dp).height(306.dp)) }) {
                NothingFigure(hour, 172.dp)
                Foot(stringResource(when (peak) {
                    in 5..11 -> R.string.recap_clock_early
                    in 12..17 -> R.string.recap_clock_afternoon
                    in 18..22 -> R.string.recap_clock_evening
                    else -> R.string.recap_clock_night
                })) {}
            }
        }
        RecapCard.Months -> {
            val p = s.patterns
            val peak = p.peakMonth ?: return
            val locale = LocalLocale.current.platformLocale
            val line = stringResource(R.string.recap_biggest_month, monthName(peak, locale))
            Page({
                Heading(line)
                AppStatsChart(p.byMonth, peak - 1, monthLabels(locale), line, Modifier.padding(top = 32.dp), 220.dp)
            }) {
                val facts = listOfNotNull(R.string.stats_days_listened to p.activeDays, R.string.stats_streak to p.longestStreak,
                    (R.string.stats_new_shows to s.newShows).takeIf { s.newShows > 0 })
                AppListGroup {
                    facts.forEachIndexed { i, (label, value) -> AppListRow(stringResource(label), trailingText = formatNumber(value), groupPosition = GroupPosition(i, facts.size)) }
                }
            }
        }
        RecapCard.Summary -> Share(year, s)
    }
}

/** What the page shows at its top, and the figure it comes to at its foot. It scrolls when there isn't room for both. */
@Composable
private fun Page(top: @Composable ColumnScope.() -> Unit, foot: @Composable ColumnScope.() -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 44.dp),
        Arrangement.SpaceBetween) {
        Column(content = top)
        Column(Modifier.padding(top = 24.dp), content = foot)
    }
}

/** Hours once there are enough of them, else minutes. */
private fun amount(ms: Long): Int = roundedMinutes(ms).let { if (it < 120) it else it / 60 }

@Composable
private fun unit(ms: Long): String = pluralStringResource(if (roundedMinutes(ms) < 120) R.plurals.recap_minutes else R.plurals.recap_hours, amount(ms))

@Composable
private fun Figure(ms: Long) = NothingFigure(formatNumber(amount(ms)), 172.dp)

@Composable
private fun Heading(text: String) =
    AppStyledText(text, Modemade.tokens.typography.hero, Modifier.padding(top = 18.dp).semantics { heading() }, maxLines = 3)

@Composable
private fun Foot(label: String, end: @Composable () -> Unit) {
    // The second part goes under the first when both don't fit.
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 20.dp), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        AppStyledText(label.replaceFirstChar { it.titlecase() }, Modemade.tokens.typography.body.copy(fontWeight = FontWeight.SemiBold), Modifier.padding(end = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { end() }
    }
}

@Composable
private fun YearDots(s: ListeningSummary, year: Int, columns: Int = 17, across: Dp = 20.dp, down: Dp = 20.4.dp, largest: Dp = minOf(20.dp, down)) {
    val p = s.patterns
    val days = remember(p, year) {
        val today = LocalDate.now()
        val most = p.busiestDayMs.coerceAtLeast(1L).toFloat()
        (1..Year.of(year).length()).map { LocalDate.ofYearDay(year, it) }.map { if (it > today) null else ((p.byDay[it] ?: 0L) / most).coerceIn(0f, 1f) }
    }
    NothingYearDots(days, p.busiestDay?.takeIf { it.year == year }?.let { it.dayOfYear - 1 }, stringResource(R.string.recap_days_picture),
        columns = columns, across = across, down = down, largest = largest)
}

@Composable
private fun BusiestDay(s: ListeningSummary) {
    val day = s.patterns.busiestDay ?: return
    val locale = LocalLocale.current.platformLocale
    Box(Modifier.size(10.dp).background(Modemade.tokens.colors.now, CircleShape))
    AppStyledText("${dayAndMonth(day, locale)}, ${runningTime(s.patterns.busiestDayMs)}", Modemade.tokens.typography.body)
}

private fun dayAndMonth(day: LocalDate, locale: Locale) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale).format(day)

/** The picture people share: the year, then its figures. */
@Composable
private fun Share(year: Int, s: ListeningSummary) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val title = stringResource(R.string.recap_share_title, year)
    val c = Modemade.tokens.colors
    val type = Modemade.tokens.typography
    val shape = Modemade.tokens.shapes.surface
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), Alignment.Center) {
            Box(Modifier.aspectRatio(9f / 16f).clip(shape).border(1.dp, c.line, shape)) {
                BoxWithConstraints(Modifier.fillMaxSize().drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }.background(c.page).padding(24.dp)) {
                    val step = minOf(maxWidth / 21, maxHeight * 0.55f / 18)
                    Column(Modifier.fillMaxSize()) {
                        AppStyledText(title, type.body)
                        Spacer(Modifier.height(18.dp))
                        YearDots(s, year, columns = 21, across = step, down = step, largest = step)
                        Spacer(Modifier.weight(1f))
                        NothingFigure(formatNumber(amount(s.totals.ms)), 56.dp)
                        AppStyledText(unit(s.totals.ms).replaceFirstChar { it.titlecase() }, type.supporting, Modifier.padding(top = 8.dp), c.secondaryText)
                        s.topShows.firstOrNull()?.let {
                            AppStyledText(it.title, type.body, Modifier.padding(top = 16.dp), maxLines = 1)
                            AppStyledText(stringResource(R.string.recap_top_show), type.supporting, color = c.secondaryText)
                        }
                    }
                }
            }
        }
        AppButton(stringResource(R.string.share), { scope.launch { shareImage(context, layer, "recap-$year.png", title) } }, Modifier.fillMaxWidth().padding(bottom = 20.dp))
    }
}
