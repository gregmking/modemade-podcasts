package com.gregmking.modemade.podcasts.feature.player

import org.junit.Assume.assumeFalse
import android.app.Application
import android.media.AudioManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.core.design.EarnestTheme
import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-420dpi")
class VolumeSliderTest {
    @get:Rule val rule = createComposeRule()

    /** Nothing's slider maps the touch to an absolute place, inset 12dp from each end. */
    @Test fun draggingOutAndBackEndsWhereItStarted() {
        assumeFalse(MATERIAL_SCREENS)
        val audio = ApplicationProvider.getApplicationContext<Application>().getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        val start = (min + max) / 2
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, start, 0)
        rule.setContent { EarnestTheme(ThemeMode.Light) { VolumeSlider() } }
        val slider = rule.onNodeWithContentDescription("Volume")
        slider.performTouchInput {
            val inset = 12.dp.toPx()
            fun x(step: Int) = inset + (width - 2 * inset) * (step - min) / (max - min)
            down(Offset(x(start), center.y))
            for (step in start..start + 4) moveTo(Offset(x(step), center.y))
        }
        rule.runOnIdle { assertTrue(audio.getStreamVolume(AudioManager.STREAM_MUSIC) > start) }
        slider.performTouchInput {
            val inset = 12.dp.toPx()
            fun x(step: Int) = inset + (width - 2 * inset) * (step - min) / (max - min)
            for (step in start + 4 downTo start) moveTo(Offset(x(step), center.y))
            up()
        }
        rule.runOnIdle { assertEquals(start, audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    }
}
