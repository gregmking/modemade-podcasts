package com.gregmking.modemade.podcasts.core.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pulling a list down, in whichever way the skin does it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-420dpi")
class PullToRefreshTest {
    @get:Rule val rule = createComposeRule()
    private var refreshes = 0
    private var refreshing by mutableStateOf(false)
    private val list = LazyListState()

    private fun show() = rule.setContent {
        PodcastsTheme {
            PullToRefresh(refreshing, { refreshes++; refreshing = true }, Modifier.size(300.dp, 600.dp).testTag("list")) {
                LazyColumn(Modifier.fillMaxSize(), list) { items(40) { Text("Row $it", Modifier.height(60.dp)) } }
            }
        }
    }

    private fun pull(vararg steps: Int) = rule.onNodeWithTag("list").performTouchInput {
        down(Offset(centerX, 100f))
        steps.forEach { dp -> repeat(10) { moveBy(Offset(0f, dp.dp.toPx() / 10)) } }
        // Held still, so that letting go doesn't fling the list.
        advanceEventTime(200)
        moveBy(Offset.Zero)
        up()
    }

    @Test fun `pulled far enough, it refreshes once and says so until it's done`() {
        show()
        pull(260)
        rule.waitForIdle()
        assertEquals(1, refreshes)
        rule.onNodeWithText("Row 0").assertIsDisplayed()
        if (com.gregmking.modemade.podcasts.BuildConfig.FLAVOR == "nothing") rule.onNodeWithContentDescription("Checking for new episodes…").assertIsDisplayed()
        pull(260)
        assertEquals("already refreshing", 1, refreshes)
        rule.runOnIdle { refreshing = false }
        rule.onNodeWithContentDescription("Checking for new episodes…").assertDoesNotExist()
        pull(260)
        rule.runOnIdle { assertEquals(2, refreshes) }
    }

    @Test fun `a short pull does nothing`() {
        show()
        pull(100)
        rule.runOnIdle { assertEquals(0, refreshes) }
    }

    @Test fun `a pull taken back does nothing, and the list then scrolls`() {
        show()
        pull(260, -250)
        rule.runOnIdle { assertEquals(0, refreshes); assertEquals(0, list.firstVisibleItemIndex) }
        pull(-300)
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(0, refreshes); assertEquals(true, list.firstVisibleItemIndex > 0) }
    }
}
