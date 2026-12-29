package com.gregmking.modemade.podcasts.playback.widget

import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS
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
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.LruCache
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.gregmking.modemade.podcasts.MainActivity
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.CoverColors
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

/** What [EarnestWidget] shows; kept, so it's still there after a restart. */
data class WidgetState(
    val title: String?,
    val show: String?,
    val artUrl: String?,
    val playing: Boolean,
    val skipBack: Int = SettingsRepository.DEFAULT_SKIP_BACK,
    val skipForward: Int = SettingsRepository.DEFAULT_SKIP_FORWARD,
)

/** The widget's layouts, from the size (dp) each needs. */
internal enum class WidgetSize(val layout: Int, val minWidth: Float, val minHeight: Float) {
    /** A square filled by the cover. */
    Square(R.layout.widget_square, 110f, 110f),

    /** One row with only Play beside the title. */
    Narrow(R.layout.widget_compact, 110f, 56f),

    /** One row, like the mini player. */
    Compact(R.layout.widget_compact, 230f, 56f),

    /** Keep both skip controls at the original breakpoint by reducing just the art. */
    Medium(R.layout.widget_standard, 250f, 132f),

    /** Cover beside the controls: the size it starts at. */
    Standard(R.layout.widget_standard, 288f, 132f),

    /** Cover above the controls. */
    Tall(R.layout.widget_tall, 210f, 210f),
}

/**
 * The home screen widget: the episode in the player, with Play and the skip buttons, in colors
 * from its cover (or the wallpaper's, with nothing playing). Its buttons go through a short-lived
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
        private const val SQUARE_SUBTITLE = 0xFFC5C5C5.toInt()
        private const val SQUARE_PLAY = 0xFF171717.toInt()
        private const val PREFS = "widget"
        private const val TITLE = "title"
        private const val SHOW = "show"
        private const val ART = "art"
        private const val ART_URL = "art_url"
        private const val SKIP_BACK = "skip_back"
        private const val SKIP_FORWARD = "skip_forward"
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
            }
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, EarnestWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context, state, art))
            updatePreview(context, state, art)
        }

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
                layout(context, WidgetSize.Standard, state.copy(playing = false), art?.let(Look::of)),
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
            )
            return state to prefs.getString(ART, null)?.let(::File)?.takeIf { it.isFile }
        }

        private fun views(context: Context, state: WidgetState, art: File?): RemoteViews {
            val look = art?.let(Look::of)
            return RemoteViews(WidgetSize.entries.associate { SizeF(it.minWidth, it.minHeight) to layout(context, it, state, look) })
        }

        internal fun layout(context: Context, size: WidgetSize, state: WidgetState, look: Look?) = RemoteViews(context.packageName, size.layout).apply {
            val square = size == WidgetSize.Square
            if (size.layout == R.layout.widget_standard) {
                // RemoteViews can be reapplied to the same host view after a resize.
                val artSize = if (size == WidgetSize.Medium) 52f else 88f
                setViewLayoutWidth(R.id.widget_art_frame, artSize, android.util.TypedValue.COMPLEX_UNIT_DIP)
                setViewLayoutHeight(R.id.widget_art_frame, artSize, android.util.TypedValue.COMPLEX_UNIT_DIP)
            }
            setTextViewText(R.id.widget_title, state.title ?: context.getString(R.string.app_name))
            setTextViewText(R.id.widget_subtitle, if (state.title == null) context.getString(R.string.widget_empty) else state.show.orEmpty())
            setImageViewResource(R.id.widget_play_pause, if (state.playing) R.drawable.ic_pause_fill else R.drawable.ic_play_arrow_fill)
            // A pill while paused and a rounded square while playing, as in the app.
            setInt(R.id.widget_play_pause, "setBackgroundResource", if (state.playing && MATERIAL_SCREENS) R.drawable.widget_play_playing_bg else R.drawable.widget_play_bg)
            setContentDescription(R.id.widget_play_pause, context.getString(if (state.playing) R.string.pause else R.string.play))

            setViewVisibility(R.id.widget_art, if (look != null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_art_placeholder, if (look != null) View.GONE else View.VISIBLE)
            if (square) setViewVisibility(R.id.widget_scrim, if (look != null) View.VISIBLE else View.GONE)
            if (look != null) setImageViewBitmap(R.id.widget_art, look.art)
            // Nothing keeps its own black and white around a cover, rather than taking its colors.
            if (look != null && (square || MATERIAL_SCREENS)) {
                if (square) {
                    // Over the darkened cover, whatever the phone's theme.
                    val c = look.dark
                    setInt(R.id.widget_title, "setTextColor", Color.WHITE)
                    setInt(R.id.widget_subtitle, "setTextColor", if (!MATERIAL_SCREENS) SQUARE_SUBTITLE else c.primary.toArgb())
                    if (!MATERIAL_SCREENS) {
                        setColorStateList(R.id.widget_play_pause, "setBackgroundTintList", Color.WHITE.list())
                        setColorStateList(R.id.widget_play_pause, "setImageTintList", SQUARE_PLAY.list())
                    } else tint(R.id.widget_play_pause, c, c) { primary to onPrimary }
                } else {
                    val (light, dark) = look.light to look.dark
                    setColorInt(R.id.widget_title, "setTextColor", light.onSurface.toArgb(), dark.onSurface.toArgb())
                    setColorInt(R.id.widget_subtitle, "setTextColor", light.onSurfaceVariant.toArgb(), dark.onSurfaceVariant.toArgb())
                    setColorStateList(android.R.id.background, "setBackgroundTintList", light.surfaceContainer.toArgb().list(), dark.surfaceContainer.toArgb().list())
                    tint(R.id.widget_play_pause, light, dark) { primary to onPrimary }
                }
            } else {
                // Back to the wallpaper's colors: a launcher may reuse the views it drew last.
                setColor(R.id.widget_title, "setTextColor", R.color.widget_title)
                setColor(R.id.widget_subtitle, "setTextColor", R.color.widget_subtitle)
                if (!square) setColorStateList(android.R.id.background, "setBackgroundTintList", R.color.widget_bg)
                tint(R.id.widget_play_pause, R.color.widget_play_bg, R.color.widget_play_fg)
            }

            // Anywhere but the buttons opens Now Playing, or the app when there's nothing to show.
            setOnClickPendingIntent(android.R.id.background, openApp(context, nowPlaying = state.title != null))
            setOnClickPendingIntent(R.id.widget_play_pause, button(context, PLAY_PAUSE, 1))
            if (!square) skip(context, R.id.widget_forward, FORWARD, 2, R.plurals.skip_forward, state.skipForward, state, look)
            if (size.layout == R.layout.widget_compact) {
                val visibility = if (size == WidgetSize.Narrow) View.GONE else View.VISIBLE
                setViewVisibility(R.id.widget_forward, visibility)
                setViewVisibility(R.id.widget_art_frame, visibility)
            }
            if (size.layout == R.layout.widget_standard || size == WidgetSize.Tall) skip(context, R.id.widget_back, BACK, 3, R.plurals.skip_back, state.skipBack, state, look)
        }

        private fun RemoteViews.skip(context: Context, id: Int, action: String, code: Int, label: Int, seconds: Int, state: WidgetState, look: Look?) {
            setContentDescription(id, context.resources.getQuantityString(label, seconds, seconds))
            setOnClickPendingIntent(id, button(context, action, code))
            // Nothing to skip in.
            setBoolean(id, "setEnabled", state.title != null)
            if (look != null && MATERIAL_SCREENS) tint(id, look.light, look.dark) { secondaryContainer to onSecondaryContainer }
            else tint(id, R.color.widget_skip_bg, R.color.widget_icon)
        }

        private fun RemoteViews.tint(id: Int, @ColorRes back: Int, @ColorRes icon: Int) {
            setColorStateList(id, "setBackgroundTintList", back)
            setColorStateList(id, "setImageTintList", icon)
        }

        /** A button's container and icon colors, for light and dark. */
        private fun RemoteViews.tint(id: Int, light: ColorScheme, dark: ColorScheme, roles: ColorScheme.() -> Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>) {
            val (lightBack, lightIcon) = light.roles()
            val (darkBack, darkIcon) = dark.roles()
            setColorStateList(id, "setBackgroundTintList", lightBack.toArgb().list(), darkBack.toArgb().list())
            setColorStateList(id, "setImageTintList", lightIcon.toArgb().list(), darkIcon.toArgb().list())
        }

        private fun Int.list() = ColorStateList.valueOf(this)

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

/** A cover as the widget draws it, with its colors for light and dark. */
internal class Look(val art: Bitmap, val light: ColorScheme, val dark: ColorScheme) {
    companion object {
        private val recent = LruCache<String, Look>(2)

        fun of(file: File): Look? = recent.get(file.path) ?: run {
            val art = BitmapFactory.decodeFile(file.path) ?: return null
            val seed = CoverColors.seed(art) ?: GREY
            Look(art, CoverColors.scheme(seed, dark = false), CoverColors.scheme(seed, dark = true)).also { recent.put(file.path, it) }
        }

        /** For a cover with no color of its own. */
        private const val GREY = 0xFF777777.toInt()
    }
}
