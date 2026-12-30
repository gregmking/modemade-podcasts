package com.gregmking.modemade.podcasts.playback.widget

import android.app.Application
import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.util.SizeF
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.ui.graphics.Color as Ink
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.design.api.WidgetCover
import com.gregmking.modemade.design.api.WidgetInk
import com.gregmking.modemade.design.api.WidgetLook
import com.gregmking.modemade.design.api.widgetLook
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.SelectedSkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every size of the widget, with and without an episode, as a launcher would draw it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h892dp-320dpi")
class EarnestWidgetTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val state = WidgetState("A natural history of the tide clock", "Field Notes", "https://example.com/a.jpg", playing = true, skipBack = 15, skipForward = 45,
        positionMs = 1_214_000, durationMs = 2_760_000, chapters = listOf(0f, 0.3f, 0.7f), at = SystemClock.elapsedRealtime())

    private fun look() = SelectedSkin.widgetLook(createBitmap(320, 320).apply { eraseColor(Color.rgb(30, 110, 130)) }, WidgetCover.Episode, 2f)

    private fun draw(size: WidgetSize, state: WidgetState, look: WidgetLook?): View =
        EarnestWidget.layout(context, size, state, look).draw(size.minWidth, size.minHeight)

    private fun RemoteViews.draw(width: Float, height: Float): View {
        val view = apply(ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault), FrameLayout(context))
        val w = (width * 2).toInt()
        val h = (height * 2).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        return view
    }

    /** Everything written on it that can be seen. */
    private fun View.texts(): List<String> = when {
        visibility != View.VISIBLE -> emptyList()
        this is TextView -> listOf(text.toString())
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).texts() }
        else -> emptyList()
    }

    private fun View.play() = listOf(R.id.widget_play_pause, R.id.widget_pill).firstNotNullOfOrNull { findViewById<View>(it) }

    @Test fun `visible controls are at least 48 dp even at minimum widget size`() {
        for (size in WidgetSize.entries) {
            val root = draw(size, state, look())
            for (id in listOf(R.id.widget_play_pause, R.id.widget_pill, R.id.widget_back, R.id.widget_forward)) {
                val button = root.findViewById<View>(id) ?: continue
                if (button.visibility != View.VISIBLE) continue
                assertTrue("${size.name} $id ${button.width} x ${button.height}", button.width >= 96 && button.height >= 96)
            }
        }
    }

    @Test fun `every size says whose episode it is and offers what it has room for`() {
        for (size in WidgetSize.entries) {
            val view = draw(size, state, look())
            val said = view.texts() + view.findViewById<View>(android.R.id.background).contentDescription?.toString().orEmpty()
            assertTrue("${size.name} $said", said.any { state.title!! in it })
            view.play()?.let { assertTrue(size.name, it.contentDescription.startsWith("Pause")) }
            assertTrue(size.name, view.play() != null)
            view.findViewById<View>(R.id.widget_forward)?.let { assertEquals("Skip forward 45 seconds", it.contentDescription) }
            view.findViewById<View>(R.id.widget_back)?.let { assertEquals("Skip back 15 seconds", it.contentDescription) }
        }
    }

    @Test fun `every size with words says what's left`() {
        for (size in listOf(WidgetSize.Roomy, WidgetSize.Row, WidgetSize.Strip, WidgetSize.Wide)) {
            val said = draw(size, state, look()).texts().joinToString(" ")
            assertTrue("${size.name} $said", "26 min" in said)
        }
    }

    @Test fun `with nothing to resume it offers New, and there's nothing to skip in`() {
        for (size in WidgetSize.entries) {
            val view = draw(size, WidgetState(null, null, null, playing = false), null)
            val said = view.texts() + view.findViewById<View>(android.R.id.background).contentDescription?.toString().orEmpty()
            assertTrue("${size.name} $said", said.any { "Play new episodes" in it })
            assertTrue("${size.name} $said", said.any { context.getString(R.string.launcher_name) in it })
            view.findViewById<View>(R.id.widget_forward)?.let { assertFalse(it.isEnabled) }
        }
    }

    @Test fun `the arrows show how far they skip`() {
        val texts = draw(WidgetSize.Wide, state, look()).texts()
        assertTrue("$texts", "15" in texts && "45" in texts)
    }

    @Test fun `all sizes together stay well below what Android allows`() {
        val look = look()
        val views = RemoteViews(WidgetSize.entries.associate { SizeF(it.minWidth, it.minHeight) to EarnestWidget.layout(context, it, state, look) })
        val screen = context.resources.displayMetrics.let { it.widthPixels.toLong() * it.heightPixels * 4 }
        // Pictures given as icons count from Android 17 on, and each has a light and a dark one.
        val icons = WidgetSize.entries.sumOf { size ->
            val ring = SelectedSkin.widgetRing((size.ring * 2).coerceAtLeast(1), 2f, 0f, WidgetInk(Ink.Black, Ink.Black, Ink.Black))
            2L * (size.progress * 2 * SelectedSkin.widgetProgressHeight * 2 * 4 + (ring?.byteCount ?: 0))
        }
        val used = (RemoteViews::class.java.getMethod("estimateMemoryUsage").invoke(views) as Number).toLong() + icons
        assertTrue("$used of ${screen * 3 / 2}", used < screen * 3 / 4)
    }

    private val coming = listOf(
        UpNextWidget.Item(7, "The lighthouse keepers", "Field Notes", null, 41 * 60_000L),
        UpNextWidget.Item(8, "Who names a storm?", "Weather Report", null, 28 * 60_000L),
        UpNextWidget.Item(9, "Letters from Dawes", "Field Notes", null, 0L),
    )

    private fun upNext(items: List<UpNextWidget.Item>, rooms: Int) =
        UpNextWidget.layout(context, items, rooms) { null }.draw(UpNextWidget.MIN_WIDTH, UpNextWidget.HEADING + rooms * UpNextWidget.MIN_ROW)

    @Test fun `Up next names each episode, and each can be pressed in the smallest size`() {
        for (rooms in 1..3) {
            val view = upNext(coming, rooms)
            val said = view.texts()
            assertEquals("$said", coming.take(rooms).map { it.title }, said.filter { text -> coming.any { it.title == text } })
            val play = listOf(R.id.up_next_play_1, R.id.up_next_play_2, R.id.up_next_play_3).take(rooms).map { view.findViewById<View>(it) } + view.findViewById<View>(R.id.up_next_play)
            for (button in play) {
                assertTrue("$rooms: ${button.width} x ${button.height}", button.width >= 96 && button.height >= 96)
                assertTrue("${button.contentDescription}", button.contentDescription.startsWith("Play "))
            }
            assertTrue(view.findViewById<View>(R.id.up_next_play_1).contentDescription.endsWith("Field Notes, 41 min"))
        }
    }

    @Test fun `Up next says when there's nothing in it`() {
        val view = upNext(emptyList(), 3)
        assertTrue(context.getString(R.string.nothing_up_next) in view.texts())
        assertEquals(View.GONE, view.findViewById<View>(R.id.up_next_play).visibility)
    }
}
