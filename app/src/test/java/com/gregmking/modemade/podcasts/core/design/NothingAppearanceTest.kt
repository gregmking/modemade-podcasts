package com.gregmking.modemade.podcasts.core.design

import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.podcasts.BuildConfig
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import android.app.Application
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.graphics.ColorUtils
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.nothingGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.gregmking.modemade.design.api.UiMessages
import com.gregmking.modemade.design.api.UiMessage
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalUiMessages
import com.gregmking.modemade.design.api.AppMessageBar
import androidx.compose.runtime.CompositionLocalProvider

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-xhdpi")
class NothingAppearanceTest {
    @get:Rule val rule = createComposeRule()

    @Test fun nothingArtworkDoesNotRecolorTheExistingPlayer() {
        assumeTrue(BuildConfig.FLAVOR == "nothing")
        var base = Color.Transparent
        var artwork = Color.Transparent
        rule.setContent {
            PodcastsTheme(ThemeMode.Light) {
                base = Modemade.tokens.colors.accent
                CoverTheme(seed = 0xff00aa00.toInt()) { artwork = Modemade.tokens.colors.accent }
            }
        }
        rule.runOnIdle {
            // Ink. Red is only for the place in time.
            assertEquals(Color(0xFF171717), base)
            assertEquals(base, artwork)
        }
    }

    @Test fun slowerKeepsItsMinusInsteadOfAClose() {
        assertEquals(UiSymbol.Remove, nothingGlyph(AppIcons.Remove))
        assertEquals(UiSymbol.Close, nothingGlyph(AppIcons.Close))
    }

    @Test fun textWithNoColorOfItsOwnIsReadableInBothThemes() {
        assumeTrue(BuildConfig.FLAVOR == "nothing")
        var mode by mutableStateOf(ThemeMode.Light)
        var ratio = 0.0
        rule.setContent {
            PodcastsTheme(mode) {
                ratio = ColorUtils.calculateContrast(LocalContentColor.current.toArgb(), MaterialTheme.colorScheme.page.toArgb())
            }
        }
        for (next in listOf(ThemeMode.Light, ThemeMode.Dark)) {
            rule.runOnIdle { mode = next }
            rule.runOnIdle { assertTrue("$next: $ratio", ratio >= 7.0) }
        }
    }

    @Test fun aMessageKeepsItsUndo() {
        var undone = false
        val messages = UiMessages().apply { show(UiMessage("Removed", LabeledAction("Undo", { undone = true }))) }
        rule.setContent { PodcastsTheme(ThemeMode.Dark) { CompositionLocalProvider(LocalUiMessages provides messages) { AppMessageBar("Close") } } }
        rule.onNodeWithText("Undo").performClick()
        rule.runOnIdle { assertTrue(undone) }
        rule.onNodeWithText("Removed").assertDoesNotExist()
    }

    @Test fun aMessageCanBeClosed() {
        val messages = UiMessages().apply { show("Removed") }
        rule.setContent { PodcastsTheme(ThemeMode.Dark) { CompositionLocalProvider(LocalUiMessages provides messages) { AppMessageBar("Close") } } }
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithText("Removed").assertDoesNotExist()
    }

    @Test fun statsPillsAreReadableInBothThemes() {
        assumeTrue(BuildConfig.FLAVOR == "nothing")
        var mode by mutableStateOf(ThemeMode.Light)
        var ratio = 0.0
        rule.setContent {
            PodcastsTheme(mode) {
                val c = MaterialTheme.colorScheme
                ratio = ColorUtils.calculateContrast(c.onSecondaryContainer.toArgb(), c.secondaryContainer.toArgb())
            }
        }
        for (next in listOf(ThemeMode.Light, ThemeMode.Dark)) {
            rule.runOnIdle { mode = next }
            rule.runOnIdle { assertTrue("$next: $ratio", ratio >= 4.5) }
        }
    }
}
