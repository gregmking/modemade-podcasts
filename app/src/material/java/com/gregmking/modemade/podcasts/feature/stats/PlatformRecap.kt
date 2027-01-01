@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.gregmking.modemade.podcasts.feature.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.material.Poster
import com.gregmking.modemade.design.material.PosterBlob
import com.gregmking.modemade.design.material.PosterClock
import com.gregmking.modemade.design.material.PosterFigure
import com.gregmking.modemade.design.material.PosterFoot
import com.gregmking.modemade.design.material.PosterHead
import com.gregmking.modemade.design.material.PosterLead
import com.gregmking.modemade.design.material.PosterMiddle
import com.gregmking.modemade.design.material.PosterPage
import com.gregmking.modemade.design.material.PosterRising
import com.gregmking.modemade.design.material.fitted
import com.gregmking.modemade.design.material.fittedWords
import com.gregmking.modemade.design.material.posterFigure
import com.gregmking.modemade.design.material.posterFoot
import com.gregmking.modemade.design.material.posterText
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.data.ListeningSummary
import com.gregmking.modemade.podcasts.data.db.TopShow
import kotlinx.coroutines.launch

internal const val RECAP_HAS_TITLE_PAGE = true

/** Each page draws its own, in its own colors. */
@Composable
internal fun PlatformRecapHead(@Suppress("UNUSED_PARAMETER") year: Int, current: Int, count: Int, position: String, onClose: () -> Unit) = Box(Modifier.fillMaxWidth()) {
    PosterHead(LocalRecapCard.current.poster, current, count, stringResource(R.string.recap_close), onClose, Modifier.semantics { stateDescription = position })
}

private val RecapCard.poster get() = when (this) {
    RecapCard.Intro -> Poster.Green
    RecapCard.Minutes -> Poster.DeepGreen
    RecapCard.TopShow -> Poster.Purple
    RecapCard.TopShows -> Poster.Pink
    RecapCard.TimeSaved -> Poster.Orange
    RecapCard.Clock -> Poster.Yellow
    RecapCard.Months -> Poster.Purple
    RecapCard.Summary -> Poster.Brown
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformRecapPage(card: RecapCard, index: Int, count: Int, year: Int, s: ListeningSummary, onOpenShow: (Long) -> Unit, onClose: () -> Unit) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(700, easing = LinearEasing)) }
    val rise = { shown.value }
    val poster = card.poster
    PosterPage(poster) {
        when (card) {
            RecapCard.Intro -> {
                PosterBlob(520.dp, (-40).dp, 12, 0.06f, poster.shape, rise, turns = true)
                PosterFigure(year.toString(), 150.dp, (-40).dp, OnGreen, rise)
                PosterMiddle(56.dp) { Text(stringResource(R.string.recap_intro), color = OnGreen, textAlign = TextAlign.Center, style = posterText(26.sp, 31.sp, 700)) }
            }
            RecapCard.Minutes -> {
                val mins = roundedMinutes(s.totals.ms)
                PosterBlob(580.dp, (-22).dp, 9, 0.09f, poster.shape, rise, turns = true)
                PosterFigure(formatNumber(mins), 212.dp, (-60).dp, OnMinutes, rise)
                PosterMiddle(58.dp) { Text(pluralStringResource(R.plurals.minutes_listened, mins), color = OnMinutes, textAlign = TextAlign.Center, style = posterText(26.sp, 31.sp, 700)) }
                val days = mins / (24 * 60)
                val hours = mins / 60
                when {
                    days >= 1 -> PosterFoot(pluralStringResource(R.plurals.recap_days_equivalent, days, formatNumber(days)))
                    hours >= 1 -> PosterFoot(pluralStringResource(R.plurals.recap_hours_equivalent, hours, formatNumber(hours)))
                }
            }
            RecapCard.TopShow -> TopShowPage(s, poster, rise, onOpenShow)
            RecapCard.TopShows -> {
                PosterLead(stringResource(R.string.stats_top))
                Column(Modifier.align(Alignment.Center).widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(24.dp)) {
                    s.topShows.forEachIndexed { i, show ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatNumber(i + 1), Modifier.widthIn(min = 56.dp), color = poster.ink, style = posterText(40.sp, 44.sp, 800))
                            Column(Modifier.weight(1f)) {
                                Text(show.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = posterText(22.sp, 28.sp, 720))
                                Text(told(show), maxLines = 1, overflow = TextOverflow.Ellipsis, style = posterText(16.sp, 22.sp, 550))
                            }
                        }
                    }
                }
            }
            RecapCard.TimeSaved -> {
                val saved = roundedMinutes(s.totals.savedMs)
                PosterLead(stringResource(R.string.stats_time_saved))
                PosterBlob(490.dp, (-10).dp, 8, 0.055f, poster.shape, rise, turns = true)
                PosterFigure(formatNumber(saved), 200.dp, (-40).dp, poster.ink, rise)
                PosterMiddle(74.dp) { Text(pluralStringResource(R.plurals.recap_minutes, saved), style = posterText(26.sp, 31.sp, 700)) }
                val details = buildList {
                    if (s.totals.trimmedMs >= 60_000L) add(stringResource(R.string.recap_saved_trim, runningTime(s.totals.trimmedMs)))
                    if (s.totals.adsSkippedMs >= 60_000L) add(stringResource(R.string.recap_saved_ads, runningTime(s.totals.adsSkippedMs)))
                }
                if (details.isNotEmpty()) PosterFoot(details.joinToString("\n"))
            }
            RecapCard.Clock -> ClockPage(s, poster, rise)
            RecapCard.Months -> MonthsPage(s, poster)
            RecapCard.Summary -> SummaryPage(year, s)
        }
    }
}

private val OnGreen = Color(0xFFE4FBE6)
private val OnMinutes = Color(0xFF07331B)

/** "310 min, 12 episodes". */
@Composable
private fun told(show: TopShow) = listOfNotNull(
    pluralStringResource(R.plurals.recap_minutes_short, roundedMinutes(show.ms), formatNumber(roundedMinutes(show.ms))),
    show.episodes.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.episode_count, it, formatNumber(it)) },
).joinToString(" · ")

@Composable
private fun BoxScope.TopShowPage(s: ListeningSummary, poster: Poster, shown: () -> Float, onOpenShow: (Long) -> Unit) {
    val top = s.topShows.first()
    PosterLead(stringResource(R.string.recap_top_show))
    PosterBlob(490.dp, (-40).dp, 6, 0.09f, poster.shape, shown)
    PosterRising(shown, (-40).dp) {
        FillArtwork(url = top.imageUrl, shape = RoundedCornerShape(48.dp), modifier = Modifier.size(250.dp)
            .then(if (top.showId != null) Modifier.clickable { onOpenShow(top.showId) } else Modifier))
    }
    Column(Modifier.align(Alignment.BottomStart).posterFoot(), Arrangement.spacedBy(12.dp)) {
        Text(top.title, Modifier.semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = posterFigure(fittedWords(top.title, 52.dp), 0.98f, -0.04f))
        Text(told(top), style = posterText(19.sp, 26.sp, 600))
    }
}

@Composable
private fun BoxScope.ClockPage(s: ListeningSummary, poster: Poster, shown: () -> Float) {
    val peak = s.patterns.peakHour ?: return
    val name = hourLabel(LocalContext.current, peak, LocalLocale.current.platformLocale)
    val picture = stringResource(R.string.stats_peak_hour, name)
    val most = s.patterns.byHour.max().coerceAtLeast(1L)
    PosterLead(stringResource(when (peak) {
        in 5..11 -> R.string.recap_clock_early
        in 12..17 -> R.string.recap_clock_afternoon
        in 18..22 -> R.string.recap_clock_evening
        else -> R.string.recap_clock_night
    }))
    PosterClock(s.patterns.byHour.map { it.toFloat() / most }, peak, picture, poster, shown)
    PosterMiddle((-12).dp) { Text(name, maxLines = 1, style = posterFigure(fitted(name, 64.dp, 176.dp), 1f, -0.04f)) }
    PosterFoot(picture)
}

@Composable
private fun BoxScope.MonthsPage(s: ListeningSummary, poster: Poster) {
    val p = s.patterns
    val peak = p.peakMonth ?: return
    val locale = LocalLocale.current.platformLocale
    val heading = stringResource(R.string.recap_biggest_month, monthName(peak, locale))
    PosterLead(heading)
    ListenBars(p.byMonth, peak - 1, remember(locale) { monthAxis(locale) }, heading, Modifier.align(Alignment.Center).widthIn(max = 480.dp).padding(horizontal = 24.dp),
        240.dp, poster.ink, poster.shape, poster.ink)
    val lines = listOfNotNull(
        p.longestStreak.takeIf { it > 1 }?.let { pluralStringResource(R.plurals.stats_longest_streak, it, formatNumber(it)) },
        s.newShows.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.new_show_count, it, formatNumber(it)) })
    if (lines.isNotEmpty()) PosterFoot(lines.joinToString("\n"))
}

@Composable
private fun SummaryPage(year: Int, s: ListeningSummary) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val title = stringResource(R.string.recap_share_title, year)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 72.dp, bottom = 20.dp, start = 24.dp, end = 24.dp),
        Arrangement.spacedBy(20.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        val card = Poster.DeepGreen
        Box(Modifier.weight(1f, fill = false).widthIn(max = 400.dp).aspectRatio(4f / 5f).clip(RoundedCornerShape(32.dp)).drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }.background(card.page)) {
            CompositionLocalProvider(LocalContentColor provides card.ink) {
                // The picture is shared at one size, whatever the text size is here.
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
                    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(16.dp)) {
                        Text(title, style = posterText(20.sp, 26.sp, 700))
                        val mins = roundedMinutes(s.totals.ms)
                        Column {
                            Text(formatNumber(mins), color = card.shape, maxLines = 1, style = posterFigure(fitted(formatNumber(mins), 88.dp, 280.dp)))
                            Text(pluralStringResource(R.plurals.minutes_listened, mins), style = posterText(18.sp, 24.sp, 650))
                        }
                        if (s.topShows.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.stats_top), color = card.shape, style = posterText(14.sp, 20.sp, 650))
                            s.topShows.forEachIndexed { i, show -> Text("${formatNumber(i + 1)}  ${show.title}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = posterText(17.sp, 23.sp, 600)) }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(stringResource(R.string.app_name), style = posterText(14.sp, 20.sp, 650))
                    }
                }
            }
        }
        Button({ scope.launch { shareImage(context, layer, "recap-$year.png", title) } }, ButtonDefaults.shapes(), Modifier.heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(card.shape, card.page)) {
            Icon(painterResource(AppIcons.Share), null, Modifier.size(24.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.share), style = MaterialTheme.typography.titleMedium)
        }
    }
}
