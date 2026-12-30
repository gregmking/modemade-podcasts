package com.gregmking.modemade.podcasts.core.ui

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FreshnessTest {
    private fun at(text: String) = LocalDateTime.parse(text).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun of(day: String, now: String = "2026-12-29T09:00") = freshness(at("${day}T22:00"), at(now), ZoneOffset.UTC)

    @Test fun `days, then dates, then years`() {
        assertEquals(Freshness.Today, of("2026-12-29"))
        assertEquals(Freshness.Today, of("2026-12-31"))
        assertEquals(Freshness.Yesterday, of("2026-12-28"))
        assertEquals(Freshness.On(DayOfWeek.WEDNESDAY), of("2026-12-23"))
        assertEquals(Freshness.Since(LocalDate.of(2026, 12, 22)), of("2026-12-22"))
        assertEquals(Freshness.Last(2024), of("2024-05-01"))
        assertEquals("last month is still recent in January", Freshness.Since(LocalDate.of(2026, 12, 20)), of("2026-12-20", "2027-01-05T09:00"))
        assertNull(freshness(null))
        assertNull(freshness(0))
    }
}
