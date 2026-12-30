package com.gregmking.modemade.podcasts.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** How long ago something came out, as people say it. The words are the skin's. */
sealed interface Freshness {
    data object Today : Freshness
    data object Yesterday : Freshness
    /** Within the week. */
    data class On(val day: DayOfWeek) : Freshness
    /** Recently enough for the date to be clear without its year. */
    data class Since(val date: LocalDate) : Freshness
    /** Long ago: only the year still says something. */
    data class Last(val year: Int) : Freshness
}

/** How fresh something from [ms] is, or null when nobody knows when it came out. */
fun freshness(ms: Long?, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Freshness? {
    if (ms == null || ms <= 0) return null
    val date = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        // Some feeds are dated a little ahead.
        !date.isBefore(today) -> Freshness.Today
        date == today.minusDays(1) -> Freshness.Yesterday
        date.isAfter(today.minusDays(7)) -> Freshness.On(date.dayOfWeek)
        date.year == today.year || date.isAfter(today.minusMonths(6)) -> Freshness.Since(date)
        else -> Freshness.Last(date.year)
    }
}

/** "Friday", or the date with the parts of [skeleton] in the order the language puts them. Empty when it's told another way. */
@Composable
internal fun dayWords(day: Freshness, skeleton: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return when (day) {
        is Freshness.On -> day.day.getDisplayName(TextStyle.FULL, locale)
        is Freshness.Since -> DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(day.date)
        else -> ""
    }
}
