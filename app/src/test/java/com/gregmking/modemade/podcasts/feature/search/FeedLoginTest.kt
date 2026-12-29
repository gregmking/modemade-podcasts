package com.gregmking.modemade.podcasts.feature.search

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.data.network.FeedLogin
import com.gregmking.modemade.podcasts.data.network.LoginRequired
import com.gregmking.modemade.podcasts.data.network.ProtectionSpace
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-mdpi")
class FeedLoginTest {
    @get:Rule val rule = createComposeRule()

    private val sent = mutableListOf<FeedLogin>()
    private val request = LoginRequired(ProtectionSpace("https://example.org", "Test", true), false)

    private fun type() {
        rule.setContent { PodcastsTheme { FeedLoginDialog(request, {}) { sent += it } } }
        val fields = rule.onAllNodes(hasSetTextAction())
        // In two parts: the name is already valid after the first.
        fields[0].performTextInput("read")
        rule.waitForIdle()
        fields[0].performTextInput("er")
        fields[1].performTextInput("synthetic")
        rule.waitForIdle()
    }

    private fun check() = rule.runOnIdle { assertEquals(listOf(FeedLogin(request.space, "reader", "synthetic").header), sent.map { it.header }) }

    @Test fun theButtonSendsWhatIsInTheFields() {
        type()
        rule.onNodeWithText("Sign in").performClick()
        check()
    }

    @Test fun theKeyboardSendsWhatIsInTheFields() {
        type()
        rule.onAllNodes(hasSetTextAction())[1].performImeAction()
        check()
    }
}
