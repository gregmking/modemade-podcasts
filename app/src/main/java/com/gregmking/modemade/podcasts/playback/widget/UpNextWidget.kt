package com.gregmking.modemade.podcasts.playback.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import com.gregmking.modemade.design.api.WidgetCover
import com.gregmking.modemade.design.api.widgetCoverFile
import com.gregmking.modemade.podcasts.EarnestApplication
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.SelectedSkin
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.art.CoverFiles
import com.gregmking.modemade.podcasts.playback.resumeQueue
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

/** The next three episodes in the queue, each a tap from playing. Its layout belongs to the skin. */
class UpNextWidget : AppWidgetProvider() {

    /** An episode as the widget shows it. */
    internal data class Item(val id: Long, val title: String, val show: String, val artUrl: String?, val leftMs: Long)

    override fun onEnabled(context: Context) { placed.value = true }

    override fun onDisabled(context: Context) { placed.value = false }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? EarnestApplication ?: return
        // Artwork that isn't here yet can take longer than Android waits for this, so [keep] sees to it.
        val pending = goAsync()
        EarnestWidget.scope.launch { try { show(app, app.settings, app.repository, app.covers) } finally { pending.finish() } }
    }

    companion object {
        private const val TAG = "UpNextWidget"
        private const val EPISODES = 3
        private const val COVER_DP = 48
        private const val PREFS = "up_next_widget"
        private const val PREVIEW_AT = "preview_at"

        /** Android allows a new widget preview only a few times an hour. */
        private const val PREVIEW_EVERY_MS = 6 * 60 * 60 * 1000L

        /** The queue and the episode in the player are saved one after the other. */
        private const val SETTLE_MS = 250L

        /** Whether one of these is on the home screen. */
        private val placed = MutableStateFlow(false)
        private val drawing = Mutex()

        /** What comes after the episode in the player, from the saved queue, which the player keeps up to date. */
        @OptIn(ExperimentalCoroutinesApi::class)
        internal fun items(settings: SettingsRepository, repository: PodcastRepository): Flow<List<Item>> =
            settings.playbackRestoreState.map { it.playback }.distinctUntilChanged().flatMapLatest { (queue, _, last) ->
                if (last == null) flowOf(emptyList())
                else repository.episodes((queue + last).distinct()).map { found ->
                    resumeQueue(queue, last, found).filter { it.episode.id != last }.take(EPISODES).map {
                        Item(it.episode.id, it.episode.title, it.showTitle, it.imageUrl, ((it.episode.durationMs ?: 0L) - it.episode.positionMs).coerceAtLeast(0L))
                    }
                }
            }.distinctUntilChanged()

        /** Keeps the widgets up to date while there are any, for as long as the app runs. */
        @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
        internal suspend fun keep(context: Context, settings: SettingsRepository, repository: PodcastRepository, covers: CoverFiles) {
            placed.value = ids(context).isNotEmpty()
            preview(context, settings, repository, covers)
            placed.flatMapLatest { if (it) items(settings, repository).debounce(SETTLE_MS) else emptyFlow() }.collectLatest { items ->
                show(context, settings, repository, covers)
                val missing = items.mapNotNull { it.artUrl }.distinct().filter { covers.saved(it) == null }
                if (missing.count { covers.file(it) != null } > 0) show(context, settings, repository, covers)
            }
        }

        private fun ids(context: Context) = AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, UpNextWidget::class.java)) ?: intArrayOf()

        /** Draws what's coming up now, with the covers there are, one at a time so that the latest stays. */
        private suspend fun show(context: Context, settings: SettingsRepository, repository: PodcastRepository, covers: CoverFiles) = drawing.withLock {
            try {
                val ids = ids(context)
                if (ids.isNotEmpty()) AppWidgetManager.getInstance(context).updateAppWidget(ids, views(context, items(settings, repository).first(), covers))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Widget update failed", e)
            }
        }

        /** From Android 15 the widget picker shows the widget itself, here with what's coming up. */
        private suspend fun preview(context: Context, settings: SettingsRepository, repository: PodcastRepository, covers: CoverFiles) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (now - prefs.getLong(PREVIEW_AT, 0L) in 0 until PREVIEW_EVERY_MS) return
            try {
                val items = items(settings, repository).first().ifEmpty { return }
                val set = AppWidgetManager.getInstance(context).setWidgetPreview(
                    ComponentName(context, UpNextWidget::class.java), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, layout(context, items, EPISODES, pictures(context, items, covers)))
                if (set) prefs.edit { putLong(PREVIEW_AT, now) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Widget preview failed", e)
            }
        }

        /** As many episodes as fit, from one to three. Larger text needs higher rows. */
        private fun views(context: Context, items: List<Item>, files: CoverFiles): RemoteViews {
            val covers = pictures(context, items, files)
            return RemoteViews((1..EPISODES).associate { rows -> SizeF(MIN_WIDTH, minHeight(context, rows)) to layout(context, items, rows, covers) })
        }

        private fun pictures(context: Context, items: List<Item>, files: CoverFiles): (Long) -> Bitmap? {
            val density = context.resources.displayMetrics.density
            val size = (COVER_DP * density).roundToInt()
            return items.associate { item ->
                item.id to files.saved(item.artUrl)?.let { widgetCoverFile(it, size) }?.let { SelectedSkin.widgetCover(it, size, WidgetCover.Listed, density) }
            }::get
        }

        internal fun minHeight(context: Context, rows: Int) = HEADING + rows * MIN_ROW * context.resources.configuration.fontScale.coerceAtLeast(1f)

        internal const val MIN_WIDTH = 230f
        private const val HEADING = 72f
        private const val MIN_ROW = 54f

        /** The heading and the first of [items] in [room] rows. */
        internal fun layout(context: Context, items: List<Item>, room: Int, cover: (Long) -> Bitmap?) = RemoteViews(context.packageName, R.layout.up_next_widget).apply {
            val shown = items.take(room)
            setOnClickPendingIntent(android.R.id.background, EarnestWidget.openApp(context, nowPlaying = true))
            setViewVisibility(R.id.up_next_empty, if (shown.isEmpty()) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.up_next_play, if (shown.isEmpty()) View.GONE else View.VISIBLE)
            shown.firstOrNull()?.let {
                setContentDescription(R.id.up_next_play, context.getString(R.string.up_next_play, it.title))
                setOnClickPendingIntent(R.id.up_next_play, EarnestWidget.button(context, EarnestWidget.PLAY_UP_NEXT, 20, it.id))
            }
            for ((index, row) in Row.entries.withIndex()) {
                val item = shown.getOrNull(index)
                // Rows keep their height while there are fewer episodes than there's room for.
                val visibility = if (index >= room) View.GONE else if (item == null) View.INVISIBLE else View.VISIBLE
                setViewVisibility(row.row, visibility)
                setViewVisibility(row.line, visibility)
                if (item == null) continue
                SelectedSkin.widgetRowShape(index, shown.size)?.let { setInt(row.row, "setBackgroundResource", it) }
                val time = if (item.leftMs > 0L) context.runningTime(item.leftMs) else null
                val about = listOfNotNull(item.show, time).joinToString()
                val picture = cover(item.id)
                setViewVisibility(row.cover, if (picture == null) View.GONE else View.VISIBLE)
                setViewVisibility(row.placeholder, if (picture == null) View.VISIBLE else View.GONE)
                if (picture != null) setImageViewBitmap(row.cover, picture)
                setTextViewText(row.title, item.title)
                // A skin has one of these: the show and the time together, or the minutes on their own.
                setTextViewText(row.about, about)
                setTextViewText(row.show, item.show)
                setTextViewText(row.minutes, if (time == null) "" else EarnestWidget.minutes(context, item.leftMs))
                // A button in the row, or all of it.
                setContentDescription(row.play, "${context.getString(R.string.up_next_play, item.title)}, $about")
                setOnClickPendingIntent(row.play, EarnestWidget.button(context, EarnestWidget.PLAY_UP_NEXT, 21 + index, item.id))
            }
        }

        private enum class Row(val row: Int, val line: Int, val placeholder: Int, val cover: Int, val title: Int, val about: Int, val show: Int, val minutes: Int, val play: Int) {
            First(R.id.up_next_row_1, R.id.up_next_line_1, R.id.up_next_placeholder_1, R.id.up_next_cover_1, R.id.up_next_title_1, R.id.up_next_about_1, R.id.up_next_show_1, R.id.up_next_minutes_1, R.id.up_next_play_1),
            Second(R.id.up_next_row_2, R.id.up_next_line_2, R.id.up_next_placeholder_2, R.id.up_next_cover_2, R.id.up_next_title_2, R.id.up_next_about_2, R.id.up_next_show_2, R.id.up_next_minutes_2, R.id.up_next_play_2),
            Third(R.id.up_next_row_3, R.id.up_next_line_3, R.id.up_next_placeholder_3, R.id.up_next_cover_3, R.id.up_next_title_3, R.id.up_next_about_3, R.id.up_next_show_3, R.id.up_next_minutes_3, R.id.up_next_play_3),
        }
    }
}
