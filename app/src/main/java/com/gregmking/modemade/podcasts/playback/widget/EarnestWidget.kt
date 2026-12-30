package com.gregmking.modemade.podcasts.playback.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.gregmking.modemade.design.api.WidgetCover
import com.gregmking.modemade.design.api.WidgetLook
import com.gregmking.modemade.design.api.WidgetLooks
import com.gregmking.modemade.design.api.WidgetPaint
import com.gregmking.modemade.design.api.WidgetRole
import com.gregmking.modemade.design.api.fitButton
import com.gregmking.modemade.design.api.setPictures
import com.gregmking.modemade.design.api.widgetInk
import com.gregmking.modemade.podcasts.MainActivity
import com.gregmking.modemade.podcasts.core.design.SelectedSkin
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.playback.Commands
import com.gregmking.modemade.podcasts.playback.PlaybackService
import com.gregmking.modemade.podcasts.playback.UpNextEdit
import com.gregmking.modemade.podcasts.playback.UpNextRequest
import com.gregmking.modemade.podcasts.playback.episodeId
import com.gregmking.modemade.podcasts.playback.resolveUpNext
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** What [EarnestWidget] shows; kept, so it's still there after a restart. */
data class WidgetState(
    val title: String?,
    val show: String?,
    val artUrl: String?,
    val playing: Boolean,
    val skipBack: Int = SettingsRepository.DEFAULT_SKIP_BACK,
    val skipForward: Int = SettingsRepository.DEFAULT_SKIP_FORWARD,
    /** Where the episode's chapters start, from 0 to 1 of the way through, where it has them. */
    val chapters: List<Float> = emptyList(),
    /** Where the episode was at [at], on the clock that counts from when the phone started. */
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val at: Long = 0L,
) {
    /** Everything but the time, which moves on while it plays. */
    fun still() = copy(positionMs = 0L, at = 0L)
}

/**
 * The widget's layouts, from the size (dp) each needs. Every skin lays out all of them its own way. Android takes the
 * closest that fits, so one can stand for two sizes. A cell is about 61 x 61 on Nothing's home screen, where each more
 * adds 77.5, and larger on a Pixel. [ring] and [progress] are how wide (dp) the episode's progress is drawn: around the
 * cover, or on its own. In a [low] one the buttons are as tall as there's room for; in a [tight] one, two cells high,
 * everything is a little smaller.
 */
internal enum class WidgetSize(
    val layout: Int, val minWidth: Float, val minHeight: Float, val ring: Int = 0, val progress: Int = 0, val low: Boolean = false,
    val tight: Boolean = false,
) {
    /** Two cells wide: the cover and Play. */
    LowCompact(R.layout.widget_compact, 130f, 56f, ring = 80, low = true),
    Compact(R.layout.widget_compact, 130f, 72f, ring = 80),

    /** Three: the episode between them. */
    LowRow(R.layout.widget_row, 205f, 56f, ring = 80, low = true),
    Row(R.layout.widget_row, 205f, 72f, ring = 80),

    /** Four, with a skip and how far along it is. The size it starts at. */
    Strip(R.layout.widget_strip, 310f, 72f, ring = 80, progress = 132),

    /** The same, too low for the progress. */
    LowStrip(R.layout.widget_strip, 310f, 56f, ring = 80, low = true),

    /** Mostly the cover, or the time left. */
    Square(R.layout.widget_square, 130f, 134f, progress = 52, tight = true),

    /** The same, where a button that says the time left fits beside the skip. */
    Roomy(R.layout.widget_square, 174f, 150f, progress = 96),

    /** The same, larger. Without it Android takes [Low] for three cells by three. */
    LargeSquare(R.layout.widget_square, 190f, 190f, progress = 96),

    /** A small cover above the controls. */
    Standard(R.layout.widget_standard, 230f, 166f, ring = 80, progress = 246),

    /** The same, smaller, and too low for the progress. */
    Low(R.layout.widget_standard, 205f, 132f, ring = 80, tight = true),

    /** Cover beside the controls. */
    Wide(R.layout.widget_wide, 330f, 150f, progress = 176),

    /** The same, a cell lower. */
    LowWide(R.layout.widget_wide, 330f, 132f, progress = 176, tight = true),

    /** The same, with a second line for the title. */
    Broad(R.layout.widget_wide, 330f, 164f, progress = 176),

    /** Cover above the controls. */
    Tall(R.layout.widget_tall, 200f, 260f, progress = 256),

    /** The same, wide. Without it a launcher takes [Broad] for four cells by three. */
    Large(R.layout.widget_tall, 330f, 260f, progress = 328);

    /** What Android knows it by. Those whose parts are made smaller have a name of their own: see the resource. */
    val drawn: Int get() = if (!low && !tight) layout else when (layout) {
        R.layout.widget_compact -> R.layout.widget_compact_small
        R.layout.widget_row -> R.layout.widget_row_small
        R.layout.widget_strip -> R.layout.widget_strip_small
        R.layout.widget_square -> R.layout.widget_square_small
        R.layout.widget_standard -> R.layout.widget_standard_small
        R.layout.widget_wide -> R.layout.widget_wide_small
        else -> layout
    }
}

/**
 * The home screen widget: the episode in the player, with Play and the skip buttons. Its layouts,
 * cover shapes, colors and progress belong to the skin; what they show and what their buttons do is
 * the same for all of them. Its buttons go through a short-lived
 * media controller, so Play works after a restart too; with nothing to resume, it plays New.
 */
class EarnestWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        inBackground("update") {
            val (state, art) = saved(context)
            val views = views(context, state, art)
            for (id in appWidgetIds) manager.updateAppWidget(id, views)
        }
    }

    private fun inBackground(what: String, work: suspend () -> Unit) {
        val pending = goAsync()
        scope.launch {
            try { work() } catch (e: Exception) { Log.w(TAG, "Widget: $what failed", e) } finally { pending.finish() }
        }
    }

    companion object {
        private const val TAG = "EarnestWidget"
        private const val PREFS = "widget"
        private const val TITLE = "title"
        private const val SHOW = "show"
        private const val ART = "art"
        private const val ART_URL = "art_url"
        private const val SKIP_BACK = "skip_back"
        private const val SKIP_FORWARD = "skip_forward"
        private const val CHAPTERS = "chapters"
        private const val POSITION = "position"
        private const val DURATION = "duration"
        private const val PREVIEW_AT = "preview_at"

        /** Android allows a new widget preview only a few times an hour; a recent episode is enough. */
        private const val PREVIEW_EVERY_MS = 6 * 60 * 60 * 1000L

        internal const val PLAY_PAUSE = "com.gregmking.modemade.podcasts.widget.PLAY_PAUSE"
        internal const val BACK = "com.gregmking.modemade.podcasts.widget.BACK"
        internal const val FORWARD = "com.gregmking.modemade.podcasts.widget.FORWARD"

        /** Plays the episode [EPISODE] from the ones coming up. */
        internal const val PLAY_UP_NEXT = "com.gregmking.modemade.podcasts.widget.PLAY_UP_NEXT"
        internal const val EPISODE = "episode"

        private val looks = WidgetLooks(SelectedSkin, WidgetCover.Episode)

        internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Keeps [state] and shows it on every widget, and now and then in the widget picker. Not for the main thread. */
        fun updateAll(context: Context, state: WidgetState, art: File?) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                putString(TITLE, state.title)
                putString(SHOW, state.show)
                putString(ART, art?.path)
                putString(ART_URL, state.artUrl)
                putInt(SKIP_BACK, state.skipBack)
                putInt(SKIP_FORWARD, state.skipForward)
                putString(CHAPTERS, state.chapters.joinToString(","))
                putLong(POSITION, state.positionMs)
                putLong(DURATION, state.durationMs)
            }
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, EarnestWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context, state, art))
            updatePreview(context, state, art)
        }

        /** Whether there's a widget to keep the time on. */
        fun isPinned(context: Context): Boolean =
            AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, EarnestWidget::class.java))?.isNotEmpty() == true

        /** Sets the widget picker's preview, at app start. */
        fun refreshPreview(context: Context) {
            scope.launch {
                try {
                    val (state, art) = saved(context)
                    updatePreview(context, state, art)
                } catch (e: Exception) {
                    Log.w(TAG, "Widget preview failed", e)
                }
            }
        }

        /** From Android 15 the widget picker shows the widget itself, here with the episode last played. */
        private fun updatePreview(context: Context, state: WidgetState, art: File?) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (now - prefs.getLong(PREVIEW_AT, 0L) in 0 until PREVIEW_EVERY_MS) return
            val set = AppWidgetManager.getInstance(context).setWidgetPreview(
                ComponentName(context, EarnestWidget::class.java),
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                layout(context, WidgetSize.Strip, state.copy(playing = false), art?.let { looks.load(context, it) }),
            )
            if (set) prefs.edit { putLong(PREVIEW_AT, now) }
        }

        internal fun hasSavedEpisode(context: Context): Boolean = saved(context).first.title != null

        /** What was last shown. Nothing plays until the service says so. */
        private fun saved(context: Context): Pair<WidgetState, File?> {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val state = WidgetState(
                title = prefs.getString(TITLE, null),
                show = prefs.getString(SHOW, null),
                artUrl = prefs.getString(ART_URL, null),
                playing = false,
                skipBack = prefs.getInt(SKIP_BACK, SettingsRepository.DEFAULT_SKIP_BACK),
                skipForward = prefs.getInt(SKIP_FORWARD, SettingsRepository.DEFAULT_SKIP_FORWARD),
                chapters = prefs.getString(CHAPTERS, null).orEmpty().split(",").mapNotNull(String::toFloatOrNull),
                positionMs = prefs.getLong(POSITION, 0L),
                durationMs = prefs.getLong(DURATION, 0L),
            )
            return state to prefs.getString(ART, null)?.let(::File)?.takeIf { it.isFile }
        }

        private fun views(context: Context, state: WidgetState, art: File?): RemoteViews {
            val look = art?.let { looks.load(context, it) }
            return RemoteViews(WidgetSize.entries.associate { SizeF(it.minWidth, it.minHeight) to layout(context, it, state, look) })
        }

        /**
         * Fills in the skin's layout for [size]. Android skips what a layout doesn't have, so one that
         * leaves something out needs nothing said here.
         */
        internal fun layout(context: Context, size: WidgetSize, state: WidgetState, look: WidgetLook?) = RemoteViews(context.packageName, size.drawn).apply {
            val hasEpisode = state.title != null
            val timed = hasEpisode && state.durationMs > 0L
            val now = SystemClock.elapsedRealtime()
            val position = (state.positionMs + if (state.playing) now - state.at else 0L).coerceIn(0L, state.durationMs.coerceAtLeast(0L))
            val time = if (timed) context.runningTime(state.durationMs - position) else null
            val left = time?.let { context.getString(R.string.time_left, it) }

            val title = state.title ?: context.getString(R.string.widget_empty)
            val show = if (hasEpisode) state.show?.takeIf { it.isNotBlank() } else context.getString(R.string.launcher_name)
            text(R.id.widget_title, title)
            // In larger text the smallest have room for a single line.
            val single = (size.low || size.tight) && context.resources.configuration.fontScale > TWO_LINES_UP_TO
            if (size.layout == R.layout.widget_wide) setInt(R.id.widget_title, "setMaxLines", if (size == WidgetSize.Broad && context.resources.configuration.fontScale <= ROOM_UP_TO) 2 else 1)
            text(R.id.widget_left, (left ?: show).takeUnless { single })
            text(R.id.widget_about, listOfNotNull(show, left).joinToString().takeUnless { single })
            text(R.id.widget_show, (show ?: title).takeUnless { single && timed })
            // Where the minutes would be, without them.
            text(R.id.widget_hint, title.takeUnless { timed || show == null })
            setViewVisibility(R.id.widget_minutes_row, if (timed) View.VISIBLE else View.GONE)
            setTextViewText(R.id.widget_minutes, minutes(context, state.durationMs - position))
            // Not every size has room to write it.
            setContentDescription(android.R.id.background, listOfNotNull(title, show, left).joinToString())

            cover(size, look)
            progress(context, size, state, look, if (timed) position.toFloat() / state.durationMs else -1f)
            colors(look)

            // Rounder while paused than while playing, where the skin has two shapes for it.
            SelectedSkin.widgetPlayShape(state.playing)?.let { shape ->
                setInt(R.id.widget_play_pause, "setBackgroundResource", shape)
                setInt(R.id.widget_pill, "setBackgroundResource", shape)
                // It takes the room of the skip while there's nothing to skip in.
                if (size == WidgetSize.Strip) setViewLayoutWidth(R.id.widget_play_pause, if (hasEpisode) 64f else 72f, TypedValue.COMPLEX_UNIT_DIP)
            }
            val icon = if (state.playing) R.drawable.ic_pause_fill else R.drawable.ic_play_arrow_fill
            val press = context.getString(if (state.playing) R.string.pause else R.string.play)
            setImageViewResource(R.id.widget_play_pause, icon)
            setContentDescription(R.id.widget_play_pause, press)
            setImageViewResource(R.id.widget_pill_icon, icon)
            // In minutes, as hours and minutes together are too long.
            text(R.id.widget_pill_text, if (timed && (size == WidgetSize.Roomy || size == WidgetSize.LargeSquare)) context.getString(R.string.running_time_minutes, ((state.durationMs - position + 30_000) / 60_000).coerceAtLeast(1).toInt()) else null)
            setContentDescription(R.id.widget_pill, listOfNotNull(press, left).joinToString())

            // Anywhere but the buttons opens Now Playing, or the app when there's nothing to show.
            setOnClickPendingIntent(android.R.id.background, openApp(context, nowPlaying = hasEpisode))
            setOnClickPendingIntent(R.id.widget_play_pause, button(context, PLAY_PAUSE, 1))
            setOnClickPendingIntent(R.id.widget_pill, button(context, PLAY_PAUSE, 1))
            skip(context, R.id.widget_forward, R.id.widget_forward_seconds, FORWARD, 2, R.plurals.skip_forward, state.skipForward, hasEpisode)
            skip(context, R.id.widget_back, R.id.widget_back_seconds, BACK, 3, R.plurals.skip_back, state.skipBack, hasEpisode)
            if (size.layout == R.layout.widget_strip || size.layout == R.layout.widget_square) setViewVisibility(R.id.widget_forward_frame, if (hasEpisode) View.VISIBLE else View.GONE)
            val density = context.resources.displayMetrics.density
            when {
                size.low -> fitLow(density)
                size == WidgetSize.Square -> fitSquare()
                size.tight -> fitTwoCells(density)
            }
        }

        /** One cell high there's less room than the buttons would take, and what there is differs by phone. */
        private fun RemoteViews.fitLow(density: Float) {
            val edge = (LOW_EDGE_DP * density).roundToInt()
            setViewPadding(R.id.widget_line, edge, edge, edge, edge)
            setViewLayoutHeight(R.id.widget_line_buttons, ViewGroup.LayoutParams.MATCH_PARENT.toFloat(), TypedValue.COMPLEX_UNIT_PX)
            fitButton(R.id.widget_play_pause, density)
            val around = (12 * density).roundToInt()
            setViewPadding(R.id.widget_forward, 0, around, 0, around)
        }

        /** Two cells high there's room for the cover and the buttons, but only just. */
        private fun RemoteViews.fitTwoCells(density: Float) {
            for (set in listOf(::setViewLayoutWidth, ::setViewLayoutHeight)) set(R.id.widget_art_box, 52f, TypedValue.COMPLEX_UNIT_DIP)
            for (id in intArrayOf(R.id.widget_back_frame, R.id.widget_play_pause, R.id.widget_forward_frame)) setViewLayoutHeight(id, 48f, TypedValue.COMPLEX_UNIT_DIP)
            val around = (11 * density).roundToInt()
            for (id in intArrayOf(R.id.widget_back, R.id.widget_play_pause, R.id.widget_forward)) setViewPadding(id, 0, around, 0, around)
        }

        /** The minutes stay above Play, and the line of dots beside it. */
        private fun RemoteViews.fitSquare() {
            fun margin(id: Int, side: Int, value: Float) = setViewLayoutMargin(id, side, value, TypedValue.COMPLEX_UNIT_DIP)
            margin(R.id.widget_minutes_row, RemoteViews.MARGIN_TOP, 6f)
            setViewLayoutHeight(R.id.widget_minutes, 40f, TypedValue.COMPLEX_UNIT_DIP)
            margin(R.id.widget_minutes_unit, RemoteViews.MARGIN_TOP, 5f)
            setViewLayoutWidth(R.id.widget_progress, 52f, TypedValue.COMPLEX_UNIT_DIP)
            margin(R.id.widget_progress, RemoteViews.MARGIN_BOTTOM, 14f)
        }

        private fun RemoteViews.cover(size: WidgetSize, look: WidgetLook?) {
            setViewVisibility(R.id.widget_art, if (look != null) View.VISIBLE else View.GONE)
            for (id in intArrayOf(R.id.widget_art_placeholder, R.id.widget_art_shape)) setViewVisibility(id, if (look != null) View.GONE else View.VISIBLE)
            if (look != null) setImageViewBitmap(R.id.widget_art, when (size.layout) {
                R.layout.widget_square -> look.whole
                R.layout.widget_wide, R.layout.widget_tall -> look.large
                else -> look.row
            })
        }

        /** How far along it is, from 0 to 1, or a negative [fraction] when there's no telling. */
        private fun RemoteViews.progress(context: Context, size: WidgetSize, state: WidgetState, look: WidgetLook?, fraction: Float) {
            val density = context.resources.displayMetrics.density
            fun px(dp: Int) = (dp * density).roundToInt()
            fun ink(dark: Boolean) = SelectedSkin.widgetInk(context, look, dark)

            fun ring(dark: Boolean) = if (size.ring == 0) null else SelectedSkin.widgetRing(px(size.ring), density, fraction, ink(dark))
            val (ringLight, ringDark) = ring(dark = false) to ring(dark = true)
            setViewVisibility(R.id.widget_ring, if (ringLight != null) View.VISIBLE else View.GONE)
            if (ringLight != null && ringDark != null) setPictures(R.id.widget_ring, ringLight, ringDark)

            // A ring already says it, and large text takes the room.
            val drawn = fraction >= 0f && size.progress > 0 && !(size == WidgetSize.Strip && (ringLight != null || context.resources.configuration.fontScale > ROOM_UP_TO))
            setViewVisibility(R.id.widget_progress, if (drawn) View.VISIBLE else View.GONE)
            if (!drawn) return
            val height = when {
                size.layout == R.layout.widget_square -> LINE_DP
                // Under two lines, two cells high, there's room for a line and not for a graph.
                size.tight -> minOf(SelectedSkin.widgetProgressHeight, 16)
                else -> SelectedSkin.widgetProgressHeight
            }
            fun picture(dark: Boolean) = SelectedSkin.widgetProgress(px(size.progress), px(height), density, fraction, ink(dark), marks = state.chapters)
            setPictures(R.id.widget_progress, picture(dark = false), picture(dark = true))
        }

        /** Larger text than this leaves no room for the progress under two lines, or for a second line of the title. */
        private const val ROOM_UP_TO = 1.2f

        /** Larger text than this leaves the smallest sizes no room for a second line. */
        private const val TWO_LINES_UP_TO = 1.3f
        private const val LOW_EDGE_DP = 4

        /** The square one has only room for a line of dots under the minutes. */
        private const val LINE_DP = 8

        internal fun minutes(context: Context, ms: Long) = figure(context, ((ms + 30_000) / 60_000).coerceAtLeast(1))

        private fun figure(context: Context, value: Long): String = String.format(context.resources.configuration.locales[0], "%d", value)

        private fun RemoteViews.text(id: Int, text: String?) {
            setTextViewText(id, text.orEmpty())
            setViewVisibility(id, if (text.isNullOrEmpty()) View.GONE else View.VISIBLE)
        }

        private fun RemoteViews.skip(context: Context, id: Int, number: Int, action: String, code: Int, label: Int, seconds: Int, enabled: Boolean) {
            setTextViewText(number, figure(context, seconds.toLong()))
            setContentDescription(id, context.resources.getQuantityString(label, seconds, seconds))
            setOnClickPendingIntent(id, button(context, action, code))
            // Nothing to skip in.
            setBoolean(id, "setEnabled", enabled)
        }

        private fun RemoteViews.colors(look: WidgetLook?) = WidgetPaint(this, SelectedSkin, look).run {
            card(android.R.id.background)
            for (id in intArrayOf(R.id.widget_title, R.id.widget_show, R.id.widget_minutes)) text(id, WidgetRole.Title)
            for (id in intArrayOf(R.id.widget_left, R.id.widget_about, R.id.widget_hint, R.id.widget_minutes_unit)) text(id, WidgetRole.Text)
            button(R.id.widget_play_pause, WidgetRole.Accent, WidgetRole.OnAccent)
            ground(R.id.widget_pill, WidgetRole.Accent)
            icon(R.id.widget_pill_icon, WidgetRole.OnAccent)
            text(R.id.widget_pill_text, WidgetRole.OnAccent)
            for (id in intArrayOf(R.id.widget_back, R.id.widget_forward)) button(id, WidgetRole.Quiet, WidgetRole.OnQuiet)
            for (id in intArrayOf(R.id.widget_back_seconds, R.id.widget_forward_seconds)) text(id, WidgetRole.OnQuiet)
        }

        internal fun openApp(context: Context, nowPlaying: Boolean): PendingIntent = PendingIntent.getActivity(
            context, if (nowPlaying) 10 else 11,
            Intent(context, MainActivity::class.java)
                .setAction(if (nowPlaying) MainActivity.ACTION_OPEN_NOW_PLAYING else Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        internal fun button(context: Context, action: String, code: Int, episodeId: Long? = null): PendingIntent {
            require(WidgetAction.from(action) != null)
            return PendingIntent.getBroadcast(
                context, code, Intent(context, EarnestWidgetActionReceiver::class.java).setAction(action).apply { if (episodeId != null) putExtra(EPISODE, episodeId) },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}

/** Presses on [EarnestWidget] and [UpNextWidget]. Only app-created widget/PiP PendingIntents reach this non-exported receiver. */
class EarnestWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = WidgetAction.from(intent.action) ?: return
        val pending = goAsync()
        val app = context.applicationContext
        EarnestWidget.scope.launch {
            try {
                press(app, action, intent.getLongExtra(EarnestWidget.EPISODE, 0L))
            } catch (e: Exception) {
                Log.w("EarnestWidget", "Widget action failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun press(context: Context, action: WidgetAction, episodeId: Long) = withContext(Dispatchers.Main) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().await()
        try {
            executeWidgetAction(action, episodeId, object : WidgetTransport {
                override val hasMedia get() = controller.mediaItemCount > 0
                override val hasSavedEpisode get() = EarnestWidget.hasSavedEpisode(context)
                override val current get() = controller.currentMediaItem?.episodeId
                override val showPlay get() = Util.shouldShowPlayButton(controller)
                private suspend fun command(name: String) {
                    controller.sendCustomCommand(SessionCommand(name, Bundle.EMPTY), Bundle.EMPTY).await()
                }
                override suspend fun restore() = command(Commands.RESTORE)
                override suspend fun playNew() = command(Commands.PLAY_NEW)
                override fun back() = controller.seekBack()
                override fun forward() = controller.seekForward()
                override suspend fun play() = command(Commands.PLAY)
                override fun pause() = controller.pause()
                override suspend fun playUpNext(episodeId: Long) {
                    controller.resolveUpNext(UpNextRequest(UpNextEdit.Play, controller.currentMediaItem?.episodeId, listOf(episodeId)))
                }
            })
        } finally {
            controller.release()
        }
    }
}

internal enum class WidgetAction(val broadcast: String) {
    PlayPause(EarnestWidget.PLAY_PAUSE), Back(EarnestWidget.BACK), Forward(EarnestWidget.FORWARD), PlayUpNext(EarnestWidget.PLAY_UP_NEXT);

    companion object {
        fun from(action: String?) = entries.firstOrNull { it.broadcast == action }
    }
}

/** Tiny session-command seam; the receiver above is the only Android entry point. */
internal interface WidgetTransport {
    val hasMedia: Boolean
    val hasSavedEpisode: Boolean
    /** The episode in the player. */
    val current: Long?
    val showPlay: Boolean
    suspend fun restore()
    suspend fun playNew()
    fun back()
    fun forward()
    /** Returns once playback has been told to start: the service may stop as soon as we let go. */
    suspend fun play()
    fun pause()
    /** Does nothing when the episode is no longer coming up. */
    suspend fun playUpNext(episodeId: Long)
}

internal suspend fun executeWidgetAction(action: WidgetAction, episodeId: Long, transport: WidgetTransport) {
    // Re-read live session state after the awaited restore, as the restored item may now exist.
    if (!transport.hasMedia) transport.restore()
    when (action) {
        WidgetAction.Back -> transport.back()
        WidgetAction.Forward -> transport.forward()
        WidgetAction.PlayUpNext -> when {
            episodeId <= 0L -> Unit
            // Putting the queue back starts at the first episode not played yet, which can be this one.
            episodeId == transport.current -> transport.play()
            else -> transport.playUpNext(episodeId)
        }
        WidgetAction.PlayPause -> when {
            !transport.hasSavedEpisode && !transport.hasMedia -> transport.playNew()
            transport.showPlay -> transport.play()
            else -> transport.pause()
        }
    }
}
