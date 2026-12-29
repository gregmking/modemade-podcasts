package com.gregmking.modemade.podcasts.feature.stats

import android.content.Context
import android.text.format.DateFormat
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** An hour of the day as the phone shows times: "10 PM", or "22:00" in 24-hour time. */
internal fun hourLabel(context: Context, hour: Int, locale: Locale): String {
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else DateFormat.getBestDateTimePattern(locale, "h a")
    return LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern(pattern, locale))
}

/** Labels under the 24 hour bars: midnight, 6 AM, noon and 6 PM, each over its six hours. */
internal fun hourAxis(context: Context, locale: Locale): List<String> = List(4) { hourLabel(context, it * 6, locale) }

/** Weekday initials, Monday first, matching [com.gregmking.modemade.podcasts.data.ListenPatterns.byWeekday]. */
internal fun weekdayAxis(locale: Locale): List<String> =
    DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW, locale) }

/** Month initials, January first. */
internal fun monthAxis(locale: Locale): List<String> =
    Month.entries.map { it.getDisplayName(TextStyle.NARROW, locale) }

/** A month's full name, as it stands alone ("March"). */
internal fun monthName(month: Int, locale: Locale): String =
    Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE, locale)
