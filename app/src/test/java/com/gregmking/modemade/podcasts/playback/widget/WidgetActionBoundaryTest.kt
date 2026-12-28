package com.gregmking.modemade.podcasts.playback.widget

import android.app.Application
import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class WidgetActionBoundaryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun widgetAndPipUseOnlyPrivateImmutableActionReceiver() {
        val manager = context.packageManager
        val provider = ComponentName(context, EarnestWidget::class.java)
        val receiver = ComponentName(context, EarnestWidgetActionReceiver::class.java)
        assertFalse(manager.getReceiverInfo(provider, 0).exported)
        assertFalse(manager.getReceiverInfo(receiver, 0).exported)
        WidgetAction.entries.forEachIndexed { index, action ->
            val pending = EarnestWidget.button(context, action.broadcast, 100 + index)
            assertTrue(pending.isImmutable)
            val intent = shadowOf(pending).savedIntent
            assertEquals(receiver, intent.component)
            assertEquals(action.broadcast, intent.action)
        }
        assertNull(WidgetAction.from(null))
        assertNull(WidgetAction.from("unrecognized"))
    }

    private class FakeTransport(
        override var hasMedia: Boolean = false,
        override val hasSavedEpisode: Boolean = false,
        override val showPlay: Boolean = true,
        private val restored: Boolean = false,
    ) : WidgetTransport {
        val events = mutableListOf<String>()
        override suspend fun restore() { events += "restore"; hasMedia = restored }
        override suspend fun playNew() { events += "playNew" }
        override fun back() { events += "back" }
        override fun forward() { events += "forward" }
        override suspend fun play() { events += "play" }
        override fun pause() { events += "pause" }
    }

    @Test fun privateActionDispatchPreservesRestoreAndLiveTransportBehavior() = runBlocking {
        val empty = FakeTransport()
        executeWidgetAction(WidgetAction.PlayPause, empty)
        assertEquals(listOf("restore", "playNew"), empty.events)

        val restored = FakeTransport(restored = true)
        executeWidgetAction(WidgetAction.PlayPause, restored)
        assertEquals(listOf("restore", "play"), restored.events)

        val playing = FakeTransport(hasMedia = true, showPlay = false)
        executeWidgetAction(WidgetAction.PlayPause, playing)
        assertEquals(listOf("pause"), playing.events)

        val skip = FakeTransport(restored = true)
        executeWidgetAction(WidgetAction.Back, skip)
        executeWidgetAction(WidgetAction.Forward, skip)
        assertEquals(listOf("restore", "back", "forward"), skip.events)
    }
}
