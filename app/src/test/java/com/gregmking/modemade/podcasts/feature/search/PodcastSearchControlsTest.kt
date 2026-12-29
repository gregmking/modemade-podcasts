package com.gregmking.modemade.podcasts.feature.search

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS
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
    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
    private fun capture(mode:ThemeMode) {
        rule.mainClock.autoAdvance=false
        val show=SearchResult("https://example.invalid/tide.xml","Tidewater stories","Studio",null,"Science",15)
        val second=SearchResult("https://example.invalid/field.xml","Field notes","Cove Studio",null,"History",22)
        rule.setContent {
            EarnestTheme(mode) {
                val fixture: @Composable () -> Unit = {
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
                // Match the actual SkinSearchWindow AppSurface and the Material expanded
                // search's default container + explicit onSurface composition local.
                if (!MATERIAL_SCREENS) AppSurface(Modifier.fillMaxSize(), SurfaceTone.Page, fixture)
                else Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = SearchBarDefaults.colors().containerColor,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    content = fixture,
                )
            }
        }
        rule.mainClock.advanceTimeBy(350L)
        rule.waitForIdle()
        val bitmap=rule.onRoot().captureToImage().asAndroidBitmap()
        val background = Color(bitmap.getPixel(bitmap.width / 2, bitmap.height - 2)).luminance()
        assertTrue("Search $mode backdrop has wrong luminance: $background",
            if (mode == ThemeMode.Dark) background < 0.25f else background > 0.65f)
        val title = rule.onNodeWithText("Search podcasts").fetchSemanticsNode().boundsInRoot
        var readablePixels = 0
        for (y in title.top.toInt().coerceAtLeast(0) until title.bottom.toInt().coerceAtMost(bitmap.height)) {
            for (x in title.left.toInt().coerceAtLeast(0) until title.right.toInt().coerceAtMost(bitmap.width)) {
                val foreground = Color(bitmap.getPixel(x, y)).luminance()
                val contrast = (maxOf(background, foreground) + 0.05f) / (minOf(background, foreground) + 0.05f)
                if (contrast >= 4.5f) readablePixels++
            }
        }
        assertTrue("Search fixture title must be visible against its actual backdrop", readablePixels > 40)
        val file=File("build/podcast-renders","${BuildConfig.FLAVOR}-search-${mode.name.lowercase()}.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
}
