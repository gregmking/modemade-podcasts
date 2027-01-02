package com.gregmking.modemade.podcasts.navigation

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.design.SidePlayerCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w1280dp-h800dp-land-mdpi")
class SidePlayerCardTest {
    @get:Rule val rule = createComposeRule()
    private val card = PlatformWays.sidePlayer!!

    @Test fun `a video takes the whole window, and the player stays as it was`() {
        var whole by mutableStateOf(false)
        var made = 0
        rule.setContent {
            PodcastsTheme(ThemeMode.Light) { SidePlayerCard(card, whole, typing = false) { remember { made++ }; Box(Modifier.fillMaxSize().testTag("player")) } }
        }
        val player = rule.onNodeWithTag("player")
        player.assertWidthIsEqualTo(384.dp).assertHeightIsEqualTo(768.dp)
        rule.runOnIdle { whole = true }
        player.assertWidthIsEqualTo(1280.dp).assertHeightIsEqualTo(800.dp)
        rule.runOnIdle { whole = false }
        player.assertWidthIsEqualTo(384.dp)
        assertEquals(1, made)
    }

    @Test fun `it needs a window of a tablet on its side`() {
        assertTrue(card.fits(DpSize(1280.dp, 800.dp)))
        assertFalse(card.fits(DpSize(800.dp, 1280.dp)))
        assertFalse(card.fits(DpSize(1100.dp, 420.dp)))
    }
}
