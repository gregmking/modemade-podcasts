package com.gregmking.modemade.podcasts.feature.search

import android.app.Application
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-xhdpi")
class AddressDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test fun keepsWhatWasTypedAndOpensItOnce() {
        val opened = mutableListOf<String>()
        var closed = 0
        val restoration = StateRestorationTester(rule)
        restoration.setContent { PodcastsTheme(ThemeMode.Light) { AddressDialog({ opened += it }, { closed++ }) } }
        rule.onNodeWithText("Add a show").assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextInput(" example.invalid/feed ")
        restoration.emulateSavedInstanceStateRestore()
        rule.onNode(hasSetTextAction()).assertTextContains("example.invalid/feed", substring = true)
        rule.onNodeWithText("Add a show").performClick()
        rule.runOnIdle { assertEquals(listOf("example.invalid/feed"), opened); assertEquals(1, closed) }
    }
}
