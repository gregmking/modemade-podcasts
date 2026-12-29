package com.gregmking.modemade.podcasts.playback.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.gregmking.modemade.design.api.WidgetCover
import com.gregmking.modemade.design.api.WidgetInk
import com.gregmking.modemade.design.api.WidgetPalette
import com.gregmking.modemade.podcasts.MainActivity
import com.gregmking.modemade.podcasts.core.design.SelectedSkin
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.playback.Commands
import com.gregmking.modemade.podcasts.playback.PlaybackService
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
    /** The chapter you're in, where the episode has them. */
    val chapter: String? = null,
    /** Where the episode was at [at], on the clock that counts from when the phone started. */
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val at: Long = 0L,
) {
    /** Everything but the time, which moves on by itself. */
    fun still() = copy(positionMs = 0L, at = 0L)
}

/** The widget's layouts, from the size (dp) each needs. A skin may lay out any of them its own way. */
internal enum class WidgetSize(val layout: Int, val minWidth: Float, val minHeight: Float) {
    /** The cover, or the time left, on its own. */
    Square(R.layout.widget_square, 110f, 110f),

    /** One low row with only Play beside the title. */
    Narrow(R.layout.widget_compact, 110f, 56f),

    /** One low row, like the mini player. */
    Compact(R.layout.widget_compact, 230f, 56f),

    /** One row with what's left in it: the size it starts at. */
    Strip(R.layout.widget_strip, 290f, 84f),

    /** Keep both skip controls at the original breakpoint by reducing just the art. */
    Medium(R.layout.widget_standard, 250f, 132f),

    /** Cover beside the controls. */
    Standard(R.layout.widget_standard, 288f, 132f),

    /** Cover above the controls. */
    Tall(R.layout.widget_tall, 210f, 210f),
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
        private const val CHAPTER = "chapter"
        private const val POSITION = "position"
        private const val DURATION = "duration"
        private const val PREVIEW_AT = "preview_at"

        /** Android allows a new widget preview only a few times an hour; a recent episode is enough. */
        private const val PREVIEW_EVERY_MS = 6 * 60 * 60 * 1000L

        internal const val PLAY_PAUSE = "com.gregmking.modemade.podcasts.widget.PLAY_PAUSE"
        internal const val BACK = "com.gregmking.modemade.podcasts.widget.BACK"
        internal const val FORWARD = "com.gregmking.modemade.podcasts.widget.FORWARD"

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
                putString(CHAPTER, state.chapter)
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
                layout(context, WidgetSize.Strip, state.copy(playing = false), art?.let { Look.of(context, it) }),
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
                chapter = prefs.getString(CHAPTER, null),
                positionMs = prefs.getLong(POSITION, 0L),
                durationMs = prefs.getLong(DURATION, 0L),
            )
            return state to prefs.getString(ART, null)?.let(::File)?.takeIf { it.isFile }
        }

        private fun views(context: Context, state: WidgetState, art: File?): RemoteViews {
            val look = art?.let { Look.of(context, it) }
            return RemoteViews(WidgetSize.entries.associate { SizeF(it.minWidth, it.minHeight) to layout(context, it, state, look) })
        }

        /**
         * Fills in whichever layout the skin has for [size]. Android skips what a layout doesn't have,
         * so one that leaves something out needs nothing said here.
         */
        internal fun layout(context: Context, size: WidgetSize, state: WidgetState, look: Look?) = RemoteViews(context.packageName, size.layout).apply {
            if (size.layout == R.layout.widget_standard) {
                // RemoteViews can be reapplied to the same host view after a resize.
                val artSize = if (size == WidgetSize.Medium) 52f else 88f
                setViewLayoutWidth(R.id.widget_art_frame, artSize, TypedValue.COMPLEX_UNIT_DIP)
                setViewLayoutHeight(R.id.widget_art_frame, artSize, TypedValue.COMPLEX_UNIT_DIP)
            }
            val empty = context.getString(R.string.widget_empty).takeIf { state.title == null }
            val timed = state.title != null && state.durationMs > 0L
            val now = SystemClock.elapsedRealtime()
            val position = (state.positionMs + if (state.playing) now - state.at else 0L).coerceIn(0L, state.durationMs.coerceAtLeast(0L))
            val left = if (timed) state.durationMs - position else 0L

            val title = state.title ?: context.getString(R.string.launcher_name)
            text(R.id.widget_title, title)
            text(R.id.widget_subtitle, empty ?: state.show)
            text(R.id.widget_now, state.chapter?.takeIf { state.title != null } ?: title)
            text(R.id.widget_show, state.show?.takeIf { state.title != null && it.isNotBlank() } ?: title)
            text(R.id.widget_left, empty ?: context.runningTime(left).takeIf { timed }?.let { context.getString(R.string.time_left, it) })
            // Where the time would be, without an episode.
            text(R.id.widget_hint, empty)
            text(R.id.widget_pill_text, if (timed) context.runningTime(left) else context.getString(if (state.playing) R.string.pause else R.string.play))

            setViewVisibility(R.id.widget_minutes_row, if (timed) View.VISIBLE else View.GONE)
            setTextViewText(R.id.widget_minutes, String.format(context.resources.configuration.locales[0], "%d", minutes(left)))
            // Three figures and what they count still fit on one line.
            setTextViewTextSize(R.id.widget_minutes, TypedValue.COMPLEX_UNIT_DIP, if (minutes(left) > 99) 38f else 56f)
            setViewVisibility(R.id.widget_time, if (timed) View.VISIBLE else View.GONE)
            setChronometerCountDown(R.id.widget_time, true)
            setChronometer(R.id.widget_time, now + left, null, timed && state.playing)
            setViewVisibility(R.id.widget_progress, if (timed) View.VISIBLE else View.GONE)
            if (timed && (size == WidgetSize.Square || size == WidgetSize.Strip)) {
                val density = context.resources.displayMetrics.density
                val width = ((if (size == WidgetSize.Square) SQUARE_PROGRESS_DP else STRIP_PROGRESS_DP) * density).roundToInt()
                fun picture(palette: WidgetPalette?) = Icon.createWithBitmap(SelectedSkin.widgetProgress(width, (16 * density).roundToInt(), density,
                    position.toFloat() / state.durationMs, palette?.ink ?: ownInk(context)))
                setIcon(R.id.widget_progress, "setImageIcon", picture(look?.light), picture(look?.dark))
            }

            setViewVisibility(R.id.widget_art, if (look != null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_art_placeholder, if (look != null) View.GONE else View.VISIBLE)
            if (look != null) setImageViewBitmap(R.id.widget_art, when (size) {
                WidgetSize.Square -> look.whole
                WidgetSize.Tall -> look.large
                else -> look.row
            })
            // The square one may have no title of its own to read out.
            if (size == WidgetSize.Square) setContentDescription(android.R.id.background, listOfNotNull(title, empty ?: state.show).joinToString())
            colors(look)

            // Rounder while paused than while playing, where the skin has two shapes for it.
            val shape = if (state.playing) R.drawable.widget_play_playing_bg else R.drawable.widget_play_bg
            val icon = if (state.playing) R.drawable.ic_pause_fill else R.drawable.ic_play_arrow_fill
            val press = context.getString(if (state.playing) R.string.pause else R.string.play)
            setInt(R.id.widget_play_pause, "setBackgroundResource", shape)
            setImageViewResource(R.id.widget_play_pause, icon)
            setContentDescription(R.id.widget_play_pause, press)
            setImageViewResource(R.id.widget_pill_icon, icon)
            setContentDescription(R.id.widget_pill, listOfNotNull(press, context.runningTime(left).takeIf { timed }?.let { context.getString(R.string.time_left, it) }).joinToString())

            // Anywhere but the buttons opens Now Playing, or the app when there's nothing to show.
            setOnClickPendingIntent(android.R.id.background, openApp(context, nowPlaying = state.title != null))
            setOnClickPendingIntent(R.id.widget_play_pause, button(context, PLAY_PAUSE, 1))
            setOnClickPendingIntent(R.id.widget_pill, button(context, PLAY_PAUSE, 1))
            skip(context, R.id.widget_forward, FORWARD, 2, R.plurals.skip_forward, state.skipForward, state)
            skip(context, R.id.widget_back, BACK, 3, R.plurals.skip_back, state.skipBack, state)
            if (size.layout == R.layout.widget_compact) {
                val visibility = if (size == WidgetSize.Narrow) View.GONE else View.VISIBLE
                setViewVisibility(R.id.widget_forward, visibility)
                setViewVisibility(R.id.widget_art_frame, visibility)
            }
        }

        private const val SQUARE_PROGRESS_DP = 131
        private const val STRIP_PROGRESS_DP = 62

        private fun minutes(ms: Long) = ((ms + 30_000) / 60_000).coerceAtLeast(1).toInt()

        private fun RemoteViews.text(id: Int, text: String?) {
            setTextViewText(id, text.orEmpty())
            setViewVisibility(id, if (text.isNullOrEmpty()) View.GONE else View.VISIBLE)
        }

        private fun RemoteViews.skip(context: Context, id: Int, action: String, code: Int, label: Int, seconds: Int, state: WidgetState) {
            setContentDescription(id, context.resources.getQuantityString(label, seconds, seconds))
            setOnClickPendingIntent(id, button(context, action, code))
            // Nothing to skip in.
            setBoolean(id, "setEnabled", state.title != null)
        }

        private fun ownInk(context: Context) = WidgetInk(
            played = ComposeColor(context.getColor(R.color.widget_play_bg)),
            rest = ComposeColor(context.getColor(R.color.widget_rest)),
            now = ComposeColor(context.getColor(R.color.widget_place)),
        )

        /** The cover's colors where the skin takes any, else its own: a launcher may reuse the views it drew last. */
        private fun RemoteViews.colors(look: Look?) {
            val light = look?.light
            val dark = look?.dark
            fun tint(id: Int, method: String, own: Int, role: WidgetPalette.() -> ComposeColor) {
                if (light != null && dark != null) setColorStateList(id, method, light.role().list(), dark.role().list())
                else setColorStateList(id, method, own)
            }
            fun text(id: Int, own: Int, role: WidgetPalette.() -> ComposeColor) {
                if (light != null && dark != null) setColorInt(id, "setTextColor", light.role().toArgb(), dark.role().toArgb())
                else setColor(id, "setTextColor", own)
            }
            if (light != null && dark != null) setColorStateList(android.R.id.background, "setBackgroundTintList", light.container.list(), dark.container.list())
            else setColorStateList(android.R.id.background, "setBackgroundTintList", null)
            for (id in intArrayOf(R.id.widget_title, R.id.widget_now, R.id.widget_show, R.id.widget_minutes, R.id.widget_time)) text(id, R.color.widget_title) { title }
            for (id in intArrayOf(R.id.widget_subtitle, R.id.widget_left, R.id.widget_hint)) text(id, R.color.widget_subtitle) { this.text }
            text(R.id.widget_pill_text, R.color.widget_play_fg) { onAccent }
            tint(R.id.widget_pill, "setBackgroundTintList", R.color.widget_play_bg) { accent }
            tint(R.id.widget_pill_icon, "setImageTintList", R.color.widget_play_fg) { onAccent }
            tint(R.id.widget_play_pause, "setBackgroundTintList", R.color.widget_play_bg) { accent }
            tint(R.id.widget_play_pause, "setImageTintList", R.color.widget_play_fg) { onAccent }
            for (id in intArrayOf(R.id.widget_back, R.id.widget_forward)) {
                tint(id, "setBackgroundTintList", R.color.widget_skip_bg) { quiet }
                tint(id, "setImageTintList", R.color.widget_icon) { onQuiet }
            }
        }

        private fun ComposeColor.list() = ColorStateList.valueOf(toArgb())

        private fun openApp(context: Context, nowPlaying: Boolean): PendingIntent = PendingIntent.getActivity(
            context, if (nowPlaying) 10 else 11,
            Intent(context, MainActivity::class.java)
                .setAction(if (nowPlaying) MainActivity.ACTION_OPEN_NOW_PLAYING else Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        internal fun button(context: Context, action: String, code: Int): PendingIntent {
            require(WidgetAction.from(action) != null)
            return PendingIntent.getBroadcast(
                context, code, Intent(context, EarnestWidgetActionReceiver::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}

/** Only app-created widget/PiP PendingIntents reach this non-exported receiver. */
class EarnestWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = WidgetAction.from(intent.action) ?: return
        val pending = goAsync()
        val app = context.applicationContext
        EarnestWidget.scope.launch {
            try {
                press(app, action)
            } catch (e: Exception) {
                Log.w("EarnestWidget", "Widget action failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun press(context: Context, action: WidgetAction) = withContext(Dispatchers.Main) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().await()
        try {
            executeWidgetAction(action, object : WidgetTransport {
                override val hasMedia get() = controller.mediaItemCount > 0
                override val hasSavedEpisode get() = EarnestWidget.hasSavedEpisode(context)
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
            })
        } finally {
            controller.release()
        }
    }
}

internal enum class WidgetAction(val broadcast: String) {
    PlayPause(EarnestWidget.PLAY_PAUSE), Back(EarnestWidget.BACK), Forward(EarnestWidget.FORWARD);

    companion object {
        fun from(action: String?) = entries.firstOrNull { it.broadcast == action }
    }
}

/** Tiny session-command seam; the receiver above is the only Android entry point. */
internal interface WidgetTransport {
    val hasMedia: Boolean
    val hasSavedEpisode: Boolean
    val showPlay: Boolean
    suspend fun restore()
    suspend fun playNew()
    fun back()
    fun forward()
    /** Returns once playback has been told to start: the service may stop as soon as we let go. */
    suspend fun play()
    fun pause()
}

internal suspend fun executeWidgetAction(action: WidgetAction, transport: WidgetTransport) {
    // Re-read live session state after the awaited restore, as the restored item may now exist.
    if (!transport.hasMedia) transport.restore()
    when (action) {
        WidgetAction.Back -> transport.back()
        WidgetAction.Forward -> transport.forward()
        WidgetAction.PlayPause -> when {
            !transport.hasSavedEpisode && !transport.hasMedia -> transport.playNew()
            transport.showPlay -> transport.play()
            else -> transport.pause()
        }
    }
}

/** A cover as the widgets show it, with the colors the skin takes from it, if it takes any. */
internal class Look(val whole: Bitmap, val row: Bitmap, val large: Bitmap, val light: WidgetPalette?, val dark: WidgetPalette?) {
    companion object {
        private const val WHOLE_DP = 200
        private const val ROW_DP = 88
        private val recent = LruCache<String, Look>(2)

        fun of(context: Context, file: File): Look? {
            val density = context.resources.displayMetrics.density
            val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
            val key = "${file.path}|$density|$rtl"
            recent.get(key)?.let { return it }
            return BitmapFactory.decodeFile(file.path)?.let { of(it, density, rtl) }?.also { recent.put(key, it) }
        }

        fun of(cover: Bitmap, density: Float, rtl: Boolean) = Look(
            whole = SelectedSkin.widgetCover(cover, (WHOLE_DP * density).roundToInt(), WidgetCover.Episode, density, rtl),
            row = SelectedSkin.widgetCover(cover, (ROW_DP * density).roundToInt(), WidgetCover.Row, density, rtl),
            large = cover,
            light = SelectedSkin.widgetPalette(cover, dark = false),
            dark = SelectedSkin.widgetPalette(cover, dark = true),
        )
    }
}
