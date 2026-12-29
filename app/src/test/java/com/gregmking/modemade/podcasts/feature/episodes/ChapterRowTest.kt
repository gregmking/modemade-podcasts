package com.gregmking.modemade.podcasts.feature.episodes

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h915dp-420dpi")
class ChapterRowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `a link no app can open does nothing`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).checkActivities(true) // as a phone does: starting what isn't there throws
        rule.setContent {
            PodcastsTheme { ChapterRow(ChapterEntity(1, 0, "Intro", "example.com/no scheme", null), 0, 1, current = false, playing = false, container = Color.White, onClick = {}) }
        }
        rule.onNodeWithContentDescription(app.getString(R.string.chapter_link)).performClick()
        rule.onNodeWithText("Intro").assertIsDisplayed()
    }
}
