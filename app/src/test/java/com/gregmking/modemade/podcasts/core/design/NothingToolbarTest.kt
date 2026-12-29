package com.gregmking.modemade.podcasts.core.design

import org.junit.Assume.assumeFalse
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.SkinToolbarAction
import com.gregmking.modemade.podcasts.core.ui.SkinChapterPill
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-xhdpi")
class NothingToolbarTest {
    @get:Rule val rule = createComposeRule()

    @Test fun toolbarRetainsToggleBadgeDisabledAndChapterActions() {
        assumeFalse(MATERIAL_SCREENS)
        val checked = mutableStateOf(false)
        var timerOpen = 0
        var chapterOpen = 0
        rule.setContent {
            EarnestTheme(ThemeMode.Light) {
                Column {
                    SkinToolbarAction(AppIcons.Transcript, "Transcript", {}, checked = checked.value, onCheckedChange = { checked.value = it })
                    SkinToolbarAction(AppIcons.Bedtime, "Sleep timer", { timerOpen++ }, checked = true)
                    SkinToolbarAction(AppIcons.MoreVert, "More options", {}, enabled = false)
                    SkinChapterPill("The harbor", { chapterOpen++ })
                }
            }
        }
        rule.onNodeWithContentDescription("Transcript").assertIsOff().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick().assertIsOn()
        rule.onNodeWithContentDescription("Sleep timer").assertIsSelected().performClick()
        rule.onNodeWithContentDescription("More options").assertIsNotEnabled()
        rule.onNodeWithText("The harbor").assertIsDisplayed().performClick()
        rule.runOnIdle {
            assertEquals(1, timerOpen)
            assertEquals(1, chapterOpen)
        }
    }
}
