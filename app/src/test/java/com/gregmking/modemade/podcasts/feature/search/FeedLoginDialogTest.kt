package com.gregmking.modemade.podcasts.feature.search

import android.app.Application
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import com.gregmking.modemade.podcasts.data.network.FeedLogin
import com.gregmking.modemade.podcasts.data.network.LoginRequired
import com.gregmking.modemade.podcasts.data.network.ProtectionSpace
import okhttp3.Credentials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Signing in to a private feed, in the shared fields. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-xhdpi")
class FeedLoginDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun sendsWhatWasTypedAndKeepsThePasswordHidden() {
        val sent = mutableListOf<FeedLogin>()
        val space = ProtectionSpace("https://example.invalid/", "Members", true)
        rule.setContent { PodcastsTheme(ThemeMode.Light) { FeedLoginDialog(LoginRequired(space, false), {}) { sent += it } } }
        val fields = rule.onAllNodes(hasSetTextAction())
        rule.onNodeWithText("Sign in").assertIsNotEnabled()
        // A colon can't be part of a user name in this kind of sign-in.
        fields[0].performTextInput("a:b")
        rule.onNodeWithText("Sign in").assertIsNotEnabled()
        fields[0].performTextClearance()
        fields[0].performTextInput("reader")
        fields[1].performTextInput("sample words")
        assertTrue(fields[1].fetchSemanticsNode().config.any { (key, value) -> key.name == "IsPasswordObfuscated" && value == true })
        rule.onNodeWithText("Sign in").assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(Credentials.basic("reader", "sample words", Charsets.UTF_8), sent.single().header) }
    }
}
