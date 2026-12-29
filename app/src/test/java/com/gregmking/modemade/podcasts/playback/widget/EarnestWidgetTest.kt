package com.gregmking.modemade.podcasts.playback.widget

import android.app.Application
import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.R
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
        positionMs = 1_214_000, durationMs = 2_760_000, at = SystemClock.elapsedRealtime())

    private fun look() = Look.of(createBitmap(64, 64).apply { eraseColor(Color.rgb(30, 110, 130)) }, 2f, rtl = false)

    private fun draw(size: WidgetSize, state: WidgetState, look: Look?): View {
        val view = EarnestWidget.layout(context, size, state, look).apply(ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault), FrameLayout(context))
        val w = (maxOf(size.minWidth, 120f) * 2).toInt()
        val h = (size.minHeight * 2).toInt()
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
            assertTrue("${size.name} $said", said.any { state.title!! in it || "Field Notes" in it })
            view.play()?.let { assertTrue(size.name, it.contentDescription.startsWith("Pause")) }
            assertTrue(size.name, view.play() != null || size == WidgetSize.Square)
            view.findViewById<View>(R.id.widget_forward)?.let { assertEquals("Skip forward 45 seconds", it.contentDescription) }
            view.findViewById<View>(R.id.widget_back)?.let { assertEquals("Skip back 15 seconds", it.contentDescription) }
        }
    }

    @Test fun `the square and the row say what's left`() {
        for (size in listOf(WidgetSize.Square, WidgetSize.Strip)) {
            val said = draw(size, state, look()).texts().joinToString(" ")
            assertTrue("${size.name} $said", "26 min" in said || "26 min left" in said || "25:4" in said)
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
}
