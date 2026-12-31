package com.gregmking.modemade.podcasts.playback.widget

import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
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
import kotlin.math.pow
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

    /** Whether it and everything it's in are shown. */
    private fun View.isSeen() = generateSequence(this) { it.parent as? View }.all { it.visibility == View.VISIBLE }

    private fun View.play() = listOf(R.id.widget_play_pause, R.id.widget_pill).firstNotNullOfOrNull { findViewById<View>(it) }

    @Test fun `visible controls are at least 48 dp even at minimum widget size`() {
        for (size in WidgetSize.entries) {
            val root = draw(size, state, look())
            for (id in listOf(R.id.widget_play_pause, R.id.widget_pill, R.id.widget_back, R.id.widget_forward)) {
                val button = root.findViewById<View>(id) ?: continue
                if (!button.isSeen()) continue
                assertTrue("${size.name} $id ${button.width} x ${button.height}", button.width >= 96 && button.height >= 96)
            }
        }
    }

    @Test fun `three cells wide it's the strip without the skip or the progress`() {
        fun shown(size: WidgetSize, state: WidgetState, id: Int) = draw(size, state, look()).findViewById<View>(id)?.isSeen() == true
        val empty = WidgetState(null, null, null, playing = false)
        for (size in listOf(WidgetSize.Row, WidgetSize.LowRow)) for (state in listOf(state, empty)) for (id in listOf(R.id.widget_forward, R.id.widget_progress))
            assertFalse("$size", shown(size, state, id))
        assertTrue(shown(WidgetSize.Strip, state, R.id.widget_forward))
    }

    private fun View.placeIn(widget: View) = Rect(0, 0, width, height).also { (widget as ViewGroup).offsetDescendantRectToMyCoords(this, it) }

    /** Cells on Nothing's home screen, and some on a Pixel's. */
    private val sizes = listOf(138f, 215f, 293f, 370f).flatMap { w -> listOf(61f, 139f, 216f, 294f, 371f).map { w to it } } +
        listOf(130f to 56f, 176f to 110f, 176f to 224f, 270f to 102f, 368f to 72f, 368f to 110f, 368f to 176f, 368f to 224f, 368f to 340f)

    /** The one Android takes: of those that fit, the closest. */
    private fun sizeAt(width: Float, height: Float) = WidgetSize.entries.filter { it.minWidth <= width + 1 && it.minHeight <= height + 1 }
        .minBy { (width - it.minWidth).pow(2) + (height - it.minHeight).pow(2) }

    private fun stretched(size: WidgetSize) = sizes.filter { (width, height) -> sizeAt(width, height) == size } + (size.minWidth to size.minHeight)

    @Test fun `every size on a home screen gets a layout made for it`() {
        for ((width, height) in sizes) {
            val size = sizeAt(width, height)
            if (height > 130f) assertTrue("$width x $height is one row: $size", size.minHeight >= 130f)
            if (width > 205f) assertTrue("$width x $height has no title: $size", size.minWidth >= 190f)
        }
        // Each is there for a reason.
        for (size in WidgetSize.entries) assertEquals(size, sizeAt(size.minWidth, size.minHeight))
    }

    @Test fun `what a small size changes doesn't stay in the next`() {
        for ((layout, same) in WidgetSize.entries.groupBy { it.drawn }) assertEquals("$layout", 1, same.distinctBy { it.low || it.tight }.size)
    }

    private fun assertButtonsFit() {
        for (size in WidgetSize.entries) for ((width, height) in stretched(size)) for (look in listOf(look(), null)) {
            val view = EarnestWidget.layout(context, size, state, look).draw(width, height)
            for (id in listOf(R.id.widget_play_pause, R.id.widget_pill, R.id.widget_back, R.id.widget_forward)) {
                val button = view.findViewById<View>(id)?.takeIf { it.isSeen() } ?: continue
                val seen = button.placeIn(view)
                val name = "${size.name} $width x $height ${context.resources.getResourceEntryName(id)} at $seen of ${view.width} x ${view.height}"
                val whole = seen.width()
                assertTrue("$name is cut", (button.parent as View).height >= button.height || button.parent.parent === view)
                assertTrue(name, seen.intersect(0, 0, view.width, view.height) && seen.width() == whole && seen.height() == button.height)
                assertTrue(name, seen.width() >= 96 && seen.height() >= 96)
            }
        }
    }

    @Test fun `buttons stay on the widget however it's stretched`() = assertButtonsFit()
    @Test @Config(fontScale = 2f) fun `and with the largest text`() = assertButtonsFit()
    @Test @Config(qualifiers = "+ar-ldrtl") fun `and from right to left`() = assertButtonsFit()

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
        assertTrue("$used of ${screen * 3 / 2}", used < screen)
    }

    private val coming = listOf(
        UpNextWidget.Item(7, "The lighthouse keepers", "Field Notes", null, 41 * 60_000L),
        UpNextWidget.Item(8, "Who names a storm?", "Weather Report", null, 28 * 60_000L),
        UpNextWidget.Item(9, "Letters from Dawes", "Field Notes", null, 0L),
    )

    private fun upNext(items: List<UpNextWidget.Item>, rooms: Int) =
        UpNextWidget.layout(context, items, rooms) { null }.draw(UpNextWidget.MIN_WIDTH, UpNextWidget.minHeight(context, rooms))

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

    private fun assertRowsFit() {
        for (rooms in 1..3) {
            val view = upNext(coming, rooms)
            for (id in listOf(R.id.up_next_title_1, R.id.up_next_title_2, R.id.up_next_title_3).take(rooms) + listOf(R.id.up_next_about_1, R.id.up_next_show_1)) {
                val words = view.findViewById<TextView>(id) ?: continue
                val row = view.findViewById<View>(R.id.up_next_row_1)
                assertTrue("$rooms: ${words.text} is cut", words.layout.height <= words.height && (words.parent as View).height <= row.height)
            }
        }
    }

    @Test fun `Up next has room for its words`() = assertRowsFit()
    @Test @Config(fontScale = 2f) fun `Up next has room for the largest words`() = assertRowsFit()

    @Test fun `an episode without artwork keeps its place`() {
        val cover = createBitmap(96, 96)
        val view = UpNextWidget.layout(context, coming, 3) { id -> cover.takeIf { id == 7L } }.draw(368f, 272f)
        assertEquals(View.VISIBLE to View.GONE, view.findViewById<View>(R.id.up_next_cover_1).visibility to view.findViewById<View>(R.id.up_next_placeholder_1).visibility)
        assertEquals(View.GONE to View.VISIBLE, view.findViewById<View>(R.id.up_next_cover_2).visibility to view.findViewById<View>(R.id.up_next_placeholder_2).visibility)
    }

    @Test fun `Up next says when there's nothing in it`() {
        val view = upNext(emptyList(), 3)
        assertTrue(context.getString(R.string.nothing_up_next) in view.texts())
        assertEquals(View.GONE, view.findViewById<View>(R.id.up_next_play).visibility)
    }
}
