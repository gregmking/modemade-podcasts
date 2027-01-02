package com.gregmking.modemade.podcasts.feature.stats

import com.gregmking.modemade.podcasts.data.ListeningSummary
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.oneui.OneUiSky
import com.gregmking.modemade.design.oneui.OneUiStoryButton
import com.gregmking.modemade.design.oneui.OneUiStoryPage
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.runningTime
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/** The first number is the first page. */
internal const val RECAP_HAS_TITLE_PAGE = false

/** Nothing of its own: each page has its way out, and says which it is. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformRecapHead(year: Int, current: Int, count: Int, position: String, onClose: () -> Unit) = Unit

private val CoverShape = RoundedCornerShape(34.dp)

private val RecapCard.sky: OneUiSky
    get() = when (this) {
        RecapCard.Intro, RecapCard.Minutes, RecapCard.Clock -> OneUiSky.Dusk
        RecapCard.TopShow -> OneUiSky.Blue
        RecapCard.TopShows -> OneUiSky.Green
        RecapCard.TimeSaved -> OneUiSky.Ember
        RecapCard.Months -> OneUiSky.Rose
        RecapCard.Summary -> OneUiSky.Violet
    }

@Composable
internal fun PlatformRecapPage(card: RecapCard, index: Int, count: Int, year: Int, s: ListeningSummary, onOpenShow: (Long) -> Unit, onClose: () -> Unit) =
    OneUiStoryPage(card.sky, index, count, stringResource(R.string.recap_close), onClose, stringResource(R.string.recap_card_position, index + 1, count)) {
        if (card == RecapCard.Summary) return@OneUiStoryPage Share(year, s)
        // Scrolls where large text needs more than the page.
        Box(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 72.dp, bottom = 24.dp), Alignment.Center) {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                when (card) {
                    RecapCard.Intro, RecapCard.Summary -> Unit
                    RecapCard.Minutes -> {
                        Said(year.toString())
                        Much(s.totals.ms, 120.dp)
                        s.patterns.busiestDay?.let { day ->
                            val locale = LocalLocale.current.platformLocale
                            Said(stringResource(R.string.stats_busiest_day, dayAndMonth(day, locale), runningTime(s.patterns.busiestDayMs)), Modifier.padding(top = 32.dp))
                        }
                    }
                    RecapCard.TopShow -> {
                        val top = s.topShows.first()
                        Said(stringResource(R.string.recap_top_show))
                        FillArtwork(top.imageUrl, CoverShape, Modifier.padding(vertical = 30.dp).size(250.dp), title = top.title)
                        AppStyledText(top.title, bold(if (top.title.length > 24) 28.sp else 36.sp), Modifier.semantics { heading() }, Color.White, align = TextAlign.Center, maxLines = 3)
                        Much(top.ms, 64.dp, Modifier.padding(top = 30.dp))
                        top.showId?.let { id -> OneUiStoryButton(LabeledAction(stringResource(R.string.go_to_show), { onOpenShow(id) }), Modifier.padding(top = 28.dp)) }
                    }
                    RecapCard.TopShows -> {
                        AppStyledText(stringResource(R.string.stats_top), bold(34.sp), Modifier.padding(bottom = 24.dp).semantics { heading() }, Color.White, align = TextAlign.Center)
                        s.topShows.forEach { show ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                                FillArtwork(show.imageUrl, RoundedCornerShape(16.dp), Modifier.size(62.dp), title = show.title)
                                AppStyledText(show.title, Modemade.tokens.typography.title, Modifier.weight(1f), Color.White, maxLines = 2)
                                AppStyledText(runningTime(show.ms), Modemade.tokens.typography.body, color = Color.White, maxLines = 1)
                            }
                        }
                    }
                    RecapCard.TimeSaved -> {
                        Said(stringResource(R.string.stats_time_saved), Modifier.semantics { heading() })
                        Much(s.totals.savedMs, 120.dp)
                        listOf(R.string.trim_silence to s.totals.trimmedMs, R.string.stats_ads_skipped to s.totals.adsSkippedMs).filter { it.second > 0L }.forEachIndexed { i, (label, ms) ->
                            Said("${stringResource(label)}, ${runningTime(ms)}", Modifier.padding(top = if (i == 0) 32.dp else 4.dp))
                        }
                    }
                    RecapCard.Clock -> {
                        val peak = s.patterns.peakHour ?: return@Column
                        val hour = hourLabel(LocalContext.current, peak, LocalLocale.current.platformLocale)
                        Said(stringResource(when (peak) {
                            in 5..11 -> R.string.recap_clock_early
                            in 12..17 -> R.string.recap_clock_afternoon
                            in 18..22 -> R.string.recap_clock_evening
                            else -> R.string.recap_clock_night
                        }))
                        Figure(hour, 84.dp, Modifier.padding(top = 12.dp, bottom = 28.dp).semantics { heading() })
                        Bars(s.patterns.byHour, peak, stringResource(R.string.stats_peak_hour, hour))
                    }
                    RecapCard.Months -> {
                        val p = s.patterns
                        val peak = p.peakMonth ?: return@Column
                        val line = stringResource(R.string.recap_biggest_month, monthName(peak, LocalLocale.current.platformLocale))
                        AppStyledText(line, bold(34.sp), Modifier.padding(bottom = 32.dp).semantics { heading() }, Color.White, align = TextAlign.Center)
                        Bars(p.byMonth, peak - 1, line)
                        listOfNotNull(R.string.stats_days_listened to p.activeDays, R.string.stats_streak to p.longestStreak, (R.string.stats_new_shows to s.newShows).takeIf { s.newShows > 0 }).forEachIndexed { i, (label, value) ->
                            Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 28.dp else 8.dp), Arrangement.spacedBy(16.dp)) {
                                AppStyledText(stringResource(label), Modemade.tokens.typography.body, Modifier.weight(1f), Color.White)
                                AppStyledText(formatNumber(value), Modemade.tokens.typography.title, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun bold(size: TextUnit): TextStyle = Modemade.tokens.typography.hero.copy(fontSize = size, lineHeight = size * 1.15f, letterSpacing = size * -0.02f)

@Composable
private fun Said(text: String, modifier: Modifier = Modifier) =
    AppStyledText(text, Modemade.tokens.typography.body.copy(fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold), modifier, Color.White, align = TextAlign.Center)

/** As large as [most] allows, and smaller where the number is long. */
@Composable
private fun Figure(text: String, most: Dp, modifier: Modifier = Modifier) {
    val size = with(LocalDensity.current) { minOf(most, 334.dp / (text.length * 0.62f).coerceAtLeast(1f)).toSp() }
    AppStyledText(text, bold(size), modifier, Color.White, align = TextAlign.Center, maxLines = 1)
}

/** Minutes, in a large number with its name under it. */
@Composable
private fun Much(ms: Long, most: Dp, modifier: Modifier = Modifier) {
    val minutes = roundedMinutes(ms)
    Figure(formatNumber(minutes), most, modifier.padding(vertical = 6.dp))
    Said(pluralStringResource(R.plurals.recap_minutes, minutes))
}

/** A day by its hours, or a year by its months, as round bars. */
@Composable
private fun Bars(values: List<Long>, peak: Int, picture: String) {
    val most = values.max().coerceAtLeast(1L).toFloat()
    Row(Modifier.fillMaxWidth().height(150.dp).clearAndSetSemantics { contentDescription = picture }, Arrangement.spacedBy(if (values.size > 12) 4.dp else 9.dp), Alignment.Bottom) {
        values.forEachIndexed { i, much -> Box(Modifier.weight(1f).fillMaxHeight((much / most).coerceAtLeast(0.06f)).background(Color.White.copy(alpha = if (i == peak) 1f else 0.4f), CircleShape)) }
    }
}

private fun dayAndMonth(day: LocalDate, locale: Locale) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale).format(day)

/** What leaves the app: a sky, what the year came to, and the show it was mostly about. */
@Composable
private fun Share(year: Int, s: ListeningSummary) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val title = stringResource(R.string.recap_share_title, year)
    Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 72.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f), Alignment.Center) {
            Column(Modifier.aspectRatio(9f / 16f).clip(CoverShape).drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }.then(with(OneUiSky.Violet) { Modifier.sky(dark = false) }).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Said(title)
                Column(Modifier.weight(1f), Arrangement.Center, Alignment.CenterHorizontally) { Much(s.totals.ms, 84.dp) }
                s.topShows.firstOrNull()?.let { top ->
                    FillArtwork(top.imageUrl, RoundedCornerShape(26.dp), Modifier.size(132.dp), title = top.title)
                    AppStyledText(top.title, bold(20.sp), Modifier.padding(top = 12.dp), Color.White, align = TextAlign.Center, maxLines = 2)
                    Said(stringResource(R.string.recap_top_show))
                }
            }
        }
        OneUiStoryButton(LabeledAction(stringResource(R.string.share), { scope.launch { shareImage(context, layer, "recap-$year.png", title) } },
            icon = { AppSymbol(UiSymbol.Share, modifier = Modifier.size(20.dp)) }), Modifier.padding(top = 20.dp))
    }
}
