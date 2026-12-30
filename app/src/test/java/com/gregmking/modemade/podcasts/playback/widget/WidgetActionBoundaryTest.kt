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
        override val current: Long? = 3L,
        private val restored: Boolean = false,
    ) : WidgetTransport {
        val events = mutableListOf<String>()
        override suspend fun restore() { events += "restore"; hasMedia = restored }
        override suspend fun playNew() { events += "playNew" }
        override fun back() { events += "back" }
        override fun forward() { events += "forward" }
        override suspend fun play() { events += "play" }
        override fun pause() { events += "pause" }
        override suspend fun playUpNext(episodeId: Long) { events += "playUpNext $episodeId" }
    }

    @Test fun privateActionDispatchPreservesRestoreAndLiveTransportBehavior() = runBlocking {
        val empty = FakeTransport()
        executeWidgetAction(WidgetAction.PlayPause, 0L, empty)
        assertEquals(listOf("restore", "playNew"), empty.events)

        val restored = FakeTransport(restored = true)
        executeWidgetAction(WidgetAction.PlayPause, 0L, restored)
        assertEquals(listOf("restore", "play"), restored.events)

        val playing = FakeTransport(hasMedia = true, showPlay = false)
        executeWidgetAction(WidgetAction.PlayPause, 0L, playing)
        assertEquals(listOf("pause"), playing.events)

        val skip = FakeTransport(restored = true)
        executeWidgetAction(WidgetAction.Back, 0L, skip)
        executeWidgetAction(WidgetAction.Forward, 0L, skip)
        assertEquals(listOf("restore", "back", "forward"), skip.events)
    }

    @Test fun `an episode in Up next plays from the queue, which is put back first`() = runBlocking {
        val restored = FakeTransport(restored = true)
        executeWidgetAction(WidgetAction.PlayUpNext, 7L, restored)
        assertEquals(listOf("restore", "playUpNext 7"), restored.events)
        val live = FakeTransport(hasMedia = true)
        executeWidgetAction(WidgetAction.PlayUpNext, 7L, live)
        assertEquals(listOf("playUpNext 7"), live.events)
        // The last one played was finished, so putting the queue back already started at the one pressed.
        val first = FakeTransport(restored = true, current = 7L)
        executeWidgetAction(WidgetAction.PlayUpNext, 7L, first)
        assertEquals(listOf("restore", "play"), first.events)
        // A press that doesn't say which.
        val nothing = FakeTransport(hasMedia = true)
        executeWidgetAction(WidgetAction.PlayUpNext, 0L, nothing)
        assertEquals(emptyList<String>(), nothing.events)
    }

    @Test fun `each episode's button keeps its own episode`() {
        val first = EarnestWidget.button(context, EarnestWidget.PLAY_UP_NEXT, 21, 7L)
        val second = EarnestWidget.button(context, EarnestWidget.PLAY_UP_NEXT, 22, 8L)
        assertEquals(7L, shadowOf(first).savedIntent.getLongExtra(EarnestWidget.EPISODE, 0L))
        assertEquals(8L, shadowOf(second).savedIntent.getLongExtra(EarnestWidget.EPISODE, 0L))
    }
}
