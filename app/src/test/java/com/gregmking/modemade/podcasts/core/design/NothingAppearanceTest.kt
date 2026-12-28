package com.gregmking.modemade.podcasts.core.design

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.design.api.Modemade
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

    @Test fun wallpaperAccentIsOptInAndPersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("appearance-test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val initial = NothingWallpaperPreference(prefs)
        assertFalse(initial.enabled)
        initial.set(true)
        assertTrue(NothingWallpaperPreference(prefs).enabled)
        initial.set(false)
        assertFalse(NothingWallpaperPreference(prefs).enabled)
    }

    @Test fun nothingArtworkDoesNotRecolorTheExistingPlayer() {
        assumeTrue(IS_NOTHING_SKIN)
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("nothing_appearance", Context.MODE_PRIVATE).edit().clear().commit()
        var base = Color.Transparent
        var artwork = Color.Transparent
        rule.setContent {
            EarnestTheme(ThemeMode.Light) {
                base = Modemade.tokens.colors.accent
                CoverTheme(seed = 0xff00aa00.toInt()) { artwork = Modemade.tokens.colors.accent }
            }
        }
        rule.runOnIdle {
            assertEquals(Color(0xFFBC1029), base)
            assertEquals(base, artwork)
        }
    }
}
