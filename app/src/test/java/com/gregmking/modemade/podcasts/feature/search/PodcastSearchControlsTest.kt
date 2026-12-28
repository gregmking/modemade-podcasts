package com.gregmking.modemade.podcasts.feature.search

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.core.design.EarnestTheme
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import com.gregmking.modemade.podcasts.data.search.SearchResult
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Actual search result, direct-feed and discovery controls. Test-only directory values; no credentials/network. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[36],application=Application::class,qualifiers="w411dp-h914dp-xhdpi")
class PodcastSearchControlsTest {
    @get:Rule val rule=createComposeRule()
    @Test fun controlsKeepFollowRowAndBusyActionsIndependent() {
        val followed=mutableStateOf(false)
        val busy=mutableStateOf(false)
        val category=mutableStateOf(false)
        var opens=0;var follows=0;var urls=0;var recent=0
        val show=SearchResult("https://example.invalid/tide.xml","Tidewater stories","Studio",null,"Science",15)
        rule.setContent {
            EarnestTheme(ThemeMode.Light) {
                Column(Modifier.fillMaxWidth()) {
                    DiscoveryRecentQuery("ocean",{recent++})
                    DiscoveryCategory("Science",category.value,{category.value=!category.value})
                    ResultRow(show,0,1,listOf("tide"),followed.value,busy.value,{opens++},{ followed.value=it;follows++ })
                    AddByUrlRow("https://example.invalid/feed.xml",busy.value,{urls++})
                }
            }
        }
        rule.onNodeWithText("ocean").performClick()
        rule.onNodeWithText("Science",substring=false).performClick()
        rule.onNodeWithContentDescription("Follow").assertIsOff().performClick()
        rule.onNodeWithContentDescription("Following").assertIsOn()
        rule.runOnIdle { assertEquals(1,follows);assertEquals(0,opens);assertEquals(1,recent);assertTrue(category.value) }
        rule.onNodeWithText("Tidewater stories").performClick()
        rule.onNodeWithText("https://example.invalid/feed.xml").performClick()
        rule.runOnIdle { assertEquals(1,opens);assertEquals(1,urls);busy.value=true }
        rule.onNodeWithContentDescription("Following").assertDoesNotExist()
        rule.onNodeWithText("Tidewater stories").assertIsNotEnabled()
        rule.onNodeWithText("https://example.invalid/feed.xml").assertIsNotEnabled()
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(2)
    }

    @Test fun captureSearchLight()=capture(ThemeMode.Light)
    @Test fun captureSearchDark()=capture(ThemeMode.Dark)
    private fun capture(mode:ThemeMode) {
        rule.mainClock.autoAdvance=false
        val show=SearchResult("https://example.invalid/tide.xml","Tidewater stories","Studio",null,"Science",15)
        val second=SearchResult("https://example.invalid/field.xml","Field notes","Cove Studio",null,"History",22)
        rule.setContent {
            EarnestTheme(mode) {
                Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    com.gregmking.modemade.design.api.AppText("Search podcasts",role=com.gregmking.modemade.design.api.TextRole.Display)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        DiscoveryRecentQuery("ocean",{})
                        DiscoveryRecentQuery("history",{})
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        DiscoveryCategory("Science",true,{})
                        DiscoveryCategory("History",false,{})
                    }
                    ResultRow(show,0,2,listOf("tide"),false,false,{}, {})
                    ResultRow(second,1,2,listOf("field"),true,false,{}, {})
                    AddByUrlRow("https://example.invalid/feed.xml",true,{})
                }
            }
        }
        rule.mainClock.advanceTimeBy(350L)
        rule.waitForIdle()
        val bitmap=rule.onRoot().captureToImage().asAndroidBitmap()
        val file=File("build/podcast-renders","${BuildConfig.FLAVOR}-search-${mode.name.lowercase()}.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
}
