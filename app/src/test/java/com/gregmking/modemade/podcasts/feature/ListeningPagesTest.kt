package com.gregmking.modemade.podcasts.feature

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.design.page
import com.gregmking.modemade.podcasts.data.ListenPatterns
import com.gregmking.modemade.podcasts.data.ListeningSummary
import com.gregmking.modemade.podcasts.data.StatsPeriod
import com.gregmking.modemade.podcasts.data.StatsRange
import com.gregmking.modemade.podcasts.data.db.ListenTime
import com.gregmking.modemade.podcasts.data.db.ListenTotals
import com.gregmking.modemade.podcasts.data.db.TopShow
import com.gregmking.modemade.podcasts.feature.stats.RecapPager
import com.gregmking.modemade.podcasts.feature.stats.StatsContent
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Your listening and every page of a Recap, on a year with something in all of them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ListeningPagesTest {
    @get:Rule val rule = createComposeRule()

    private val summary = run {
        val start = LocalDate.of(2025, 1, 1)
        val times = (0 until 365).filter { it % 7 != 3 }.map { day ->
            ListenTime(start.plusDays(day.toLong()).atTime(6 + day * 7 % 16, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), (10L + day * 13 % 70) * 60_000)
        }
        ListeningSummary(
            ListenTotals(sessions = times.size, ms = times.sumOf { it.ms }, episodes = 212, shows = 14, trimmedMs = 11_520_000, adsSkippedMs = 3_900_000),
            listOf("Paper Trail", "The Long Way Round to Somewhere Else Entirely", "Tide Tables").mapIndexed { i, title ->
                TopShow(title = title, showId = i.toLong(), imageUrl = null, ms = 90_000_000L / (i + 1), episodes = 60 / (i + 1))
            },
            ListenPatterns.of(times, ZoneOffset.UTC), newShows = 6, range = StatsRange(0, Long.MAX_VALUE),
        )
    }

    private fun save(name: String) {
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
        val output = File("build/podcast-renders/${BuildConfig.FLAVOR}", "$name.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun recap(mode: ThemeMode, name: String) {
        var at by mutableIntStateOf(0)
        rule.setContent { PodcastsTheme(mode) { Surface(color = MaterialTheme.colorScheme.page) { key(at) { RecapPager(2025, summary, {}, {}, at) } } } }
        rule.onNodeWithContentDescription("Close Recap").assertIsDisplayed()
        val pages = if (BuildConfig.FLAVOR == "nothing") 7 else 8
        repeat(pages) { i -> rule.runOnIdle { at = i }; save("recap-$name-$i") }
        assertTrue(rule.onAllNodesWithText("Share").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun recapDark() = recap(ThemeMode.Dark, "dark")
    @Test fun recapLight() = recap(ThemeMode.Light, "light")

    /** A short screen with large words: nothing is cut off, the page scrolls. */
    @Test @Config(qualifiers = "w360dp-h640dp-320dpi", fontScale = 1.5f) fun recapSmall() = recap(ThemeMode.Dark, "small")

    @Test @Config(qualifiers = "w411dp-h2600dp-240dpi") fun statsDark() = stats(ThemeMode.Dark, "dark")
    @Test @Config(qualifiers = "w411dp-h2600dp-240dpi") fun statsLight() = stats(ThemeMode.Light, "light")

    private fun stats(mode: ThemeMode, name: String) {
        rule.setContent { PodcastsTheme(mode) { Surface(color = MaterialTheme.colorScheme.page) { StatsContent(StatsPeriod.Year, summary, listOf(2025), PaddingValues(), {}, {}, {}, {}) } } }
        rule.onNodeWithText("Your listening").assertIsDisplayed()
        assertTrue(rule.onAllNodes(hasText("Paper Trail", substring = true)).fetchSemanticsNodes().isNotEmpty())
        save("stats-$name")
    }
}
