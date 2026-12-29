package com.gregmking.modemade.podcasts.core.design

import org.junit.Assume.assumeFalse
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gregmking.modemade.podcasts.core.ui.EarnestSnackbarHost
import androidx.compose.material3.SnackbarDefaults
import android.app.Application
import android.content.Context
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.nothingGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-xhdpi")
class NothingAppearanceTest {
    @get:Rule val rule = createComposeRule()

    @Test fun nothingArtworkDoesNotRecolorTheExistingPlayer() {
        assumeFalse(MATERIAL_SCREENS)
        var base = Color.Transparent
        var artwork = Color.Transparent
        rule.setContent {
            EarnestTheme(ThemeMode.Light) {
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
        assumeFalse(MATERIAL_SCREENS)
        var mode by mutableStateOf(ThemeMode.Light)
        var ratio = 0.0
        rule.setContent {
            EarnestTheme(mode) {
                ratio = ColorUtils.calculateContrast(LocalContentColor.current.toArgb(), MaterialTheme.colorScheme.page.toArgb())
            }
        }
        for (next in listOf(ThemeMode.Light, ThemeMode.Dark)) {
            rule.runOnIdle { mode = next }
            rule.runOnIdle { assertTrue("$next: $ratio", ratio >= 7.0) }
        }
    }

    @Test fun inverseSnackbarKeepsUndoAction() {
        val state = SnackbarHostState()
        var result: SnackbarResult? = null
        rule.setContent {
            EarnestTheme(ThemeMode.Dark) {
                EarnestSnackbarHost(state)
                LaunchedEffect(state) { result = state.showSnackbar("Removed", actionLabel = "Undo") }
            }
        }
        rule.onNodeWithText("Undo").performClick()
        rule.runOnIdle { assertEquals(SnackbarResult.ActionPerformed, result) }
    }

    @Test fun sharedMessageCanBeClosed() {
        assumeFalse(MATERIAL_SCREENS)
        val state = SnackbarHostState()
        var result: SnackbarResult? = null
        rule.setContent {
            EarnestTheme(ThemeMode.Dark) {
                EarnestSnackbarHost(state)
                LaunchedEffect(state) { result = state.showSnackbar("Removed", actionLabel = "Undo") }
            }
        }
        rule.onNodeWithContentDescription("Close").performClick()
        rule.runOnIdle { assertEquals(SnackbarResult.Dismissed, result) }
        rule.onNodeWithText("Removed").assertDoesNotExist()
    }

    @Test fun snackbarActionContrastsOnInverseSurfaceWithEitherAccent() {
        assumeFalse(MATERIAL_SCREENS)
        var mode by mutableStateOf(ThemeMode.Light)
        var wallpaper by mutableStateOf(false)
        var ratio = 0.0
        rule.setContent {
            EarnestTheme(mode, nothingWallpaperColors = wallpaper) {
                ratio = ColorUtils.calculateContrast(
                    SnackbarDefaults.actionContentColor.toArgb(), SnackbarDefaults.color.toArgb(),
                )
            }
        }
        for (theme in listOf(ThemeMode.Light, ThemeMode.Dark)) for (useWallpaper in listOf(false, true)) {
            rule.runOnIdle { mode = theme; wallpaper = useWallpaper }
            rule.runOnIdle { assertTrue("$theme wallpaper=$useWallpaper contrast=$ratio", ratio >= 4.5) }
        }
    }

    @Test fun statsPillsAreReadableInBothThemes() {
        assumeFalse(MATERIAL_SCREENS)
        var mode by mutableStateOf(ThemeMode.Light)
        var ratio = 0.0
        rule.setContent {
            EarnestTheme(mode) {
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
