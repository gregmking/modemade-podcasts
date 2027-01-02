package com.gregmking.modemade.podcasts.feature.settings

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-xhdpi")
class SkipRowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `picking a length changes it`() {
        var seconds by mutableIntStateOf(30)
        rule.setContent {
            PodcastsTheme { Column { SkipRow(seconds, forward = true, onChange = { seconds = it }, index = 0, count = 1) } }
        }
        rule.onNodeWithText("30 seconds").assertIsDisplayed()
        if (BuildConfig.FLAVOR == "oneui") {
            // The lengths are a menu that opens from the row.
            rule.onNodeWithText("30 seconds").performClick()
            rule.onNodeWithText("60 seconds").performClick()
            rule.runOnIdle { assertEquals(60, seconds) }
            rule.onNodeWithText("60 seconds").assertIsDisplayed()
            return
        }
        // One of several lengths: a radio choice in Nothing, a connected toggle on Pixel.
        val plain = BuildConfig.FLAVOR != "material"
        val option = rule.onNode((if (plain) isSelectable() else isToggleable()) and hasContentDescription("60 seconds"))
        option.performClick()
        rule.runOnIdle { assertEquals(60, seconds) }
        if (plain) option.assertIsSelected() else option.assertIsOn()
        rule.onNodeWithText("60 seconds").assertIsDisplayed()
    }
}
