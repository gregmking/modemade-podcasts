package com.gregmking.modemade.podcasts.feature.player

import org.junit.Assume.assumeTrue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.ComposeUiTestConfig
import android.app.Application
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import com.gregmking.modemade.design.api.rememberWavePhase
import com.gregmking.modemade.podcasts.core.design.EarnestTheme
import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class WaveInputTest {
    private val scale = mutableFloatStateOf(1f)
    @get:Rule val rule = createComposeRule(ComposeUiTestConfig(effectContext = object : MotionDurationScale {
        override val scaleFactor get() = scale.floatValue
    }))

    @Test fun focusedPodcastWaveCommitsOneStepPerKey() {
        assumeTrue(MATERIAL_SCREENS)
        val commits = mutableListOf<Float>()
        rule.setContent {
            EarnestTheme {
                WavySeekBar({ 0.5f }, false, { commits.add(it) }, "Halfway")
            }
        }
        val track = rule.onNodeWithContentDescription("Position")
        track.performSemanticsAction(SemanticsActions.RequestFocus)
        track.assertIsFocused()
        track.performKeyInput {
            keyDown(Key.DirectionRight); keyUp(Key.DirectionRight)
            keyDown(Key.DirectionLeft); keyUp(Key.DirectionLeft)
        }
        rule.runOnIdle { assertEquals(listOf(.55f, .45f), commits) }
    }

    private fun setScale(value: Float) {
        rule.runOnIdle {
            scale.floatValue = value
            // A paused test clock needs to deliver the snapshot even with no pending frame.
            Snapshot.sendApplyNotifications()
        }
        rule.waitForIdle()
    }

    @Test fun changingMotionScaleStopsAndRestartsWithoutChangingPlayback() {
        rule.mainClock.autoAdvance = false
        lateinit var phase: FloatState
        rule.setContent { phase = rememberWavePhase(true) }
        rule.mainClock.advanceTimeBy(160)
        assertNotEquals(0f, phase.floatValue)
        setScale(0f)
        rule.mainClock.advanceTimeBy(64)
        val stopped = phase.floatValue
        rule.mainClock.advanceTimeBy(160)
        assertEquals(stopped, phase.floatValue)
        setScale(1f)
        rule.mainClock.advanceTimeBy(160)
        assertNotEquals(stopped, phase.floatValue)
    }
}
