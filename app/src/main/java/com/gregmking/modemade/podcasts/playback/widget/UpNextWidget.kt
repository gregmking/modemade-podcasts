package com.gregmking.modemade.podcasts.playback.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The next three episodes in the queue, each a tap from playing. Its layout belongs to the skin. */
class UpNextWidget : AppWidgetProvider() {

    /** An episode as the widget shows it. */
    internal data class Item(val id: Long, val title: String, val show: String, val artUrl: String?, val leftMs: Long)

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? EarnestApplication ?: return
        val pending = goAsync()
        EarnestWidget.scope.launch {
            try { updateAll(app, items(app.settings, app.repository).first(), app.covers) } finally { pending.finish() }
        }
    }

    companion object {
        private const val EPISODES = 3
        private const val COVER_DP = 48

        /** What comes after the episode in the player, from the saved queue, which the player keeps up to date. */
        internal fun items(settings: SettingsRepository, repository: PodcastRepository): Flow<List<Item>> = settings.playbackRestoreState.map { it.playback }.distinctUntilChanged().map { playback ->
            val (queue, _, last) = playback
            if (last == null) return@map emptyList()
            resumeQueue(queue, last, repository.episodesNow((queue + last).distinct())).filter { it.episode.id != last }.take(EPISODES).map {
                Item(it.episode.id, it.episode.title, it.showTitle, it.imageUrl, ((it.episode.durationMs ?: 0L) - it.episode.positionMs).coerceAtLeast(0L))
            }
        }.distinctUntilChanged()

        /** Shows [items] on every one of these widgets. Not for the main thread. */
        internal suspend fun updateAll(context: Context, items: List<Item>, covers: CoverFiles) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, UpNextWidget::class.java))
            if (ids.isEmpty()) return
            try {
                manager.updateAppWidget(ids, views(context, items, covers))
                // New artwork can take a while, so it follows.
                val missing = items.mapNotNull { it.artUrl }.distinct().filter { covers.saved(it) == null }
                if (missing.count { covers.file(it) != null } > 0) manager.updateAppWidget(ids, views(context, items, covers))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("UpNextWidget", "Widget update failed", e)
            }
        }

        /** As many episodes as fit, from one to three. */
        private fun views(context: Context, items: List<Item>, files: CoverFiles): RemoteViews {
            val density = context.resources.displayMetrics.density
            val covers = items.associate { item ->
                item.id to files.saved(item.artUrl)?.let(::widgetCoverFile)?.let { SelectedSkin.widgetCover(it, (COVER_DP * density).roundToInt(), WidgetCover.Listed, density) }
            }
            return RemoteViews((1..EPISODES).associate { rows ->
                SizeF(MIN_WIDTH, HEADING + rows * MIN_ROW) to layout(context, items, rows) { covers[it] }
            })
        }

        internal const val MIN_WIDTH = 230f
        internal const val HEADING = 72f
        internal const val MIN_ROW = 54f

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
                setImageViewBitmap(row.cover, cover(item.id))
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

        private enum class Row(val row: Int, val line: Int, val cover: Int, val title: Int, val about: Int, val show: Int, val minutes: Int, val play: Int) {
            First(R.id.up_next_row_1, R.id.up_next_line_1, R.id.up_next_cover_1, R.id.up_next_title_1, R.id.up_next_about_1, R.id.up_next_show_1, R.id.up_next_minutes_1, R.id.up_next_play_1),
            Second(R.id.up_next_row_2, R.id.up_next_line_2, R.id.up_next_cover_2, R.id.up_next_title_2, R.id.up_next_about_2, R.id.up_next_show_2, R.id.up_next_minutes_2, R.id.up_next_play_2),
            Third(R.id.up_next_row_3, R.id.up_next_line_3, R.id.up_next_cover_3, R.id.up_next_title_3, R.id.up_next_about_3, R.id.up_next_show_3, R.id.up_next_minutes_3, R.id.up_next_play_3),
        }
    }
}
