package com.gregmking.modemade.podcasts.data

import com.gregmking.modemade.common.ListenPatterns
import com.gregmking.modemade.common.StatsRange
import com.gregmking.modemade.common.playedMinutes
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.ListenSessionEntity
import com.gregmking.modemade.podcasts.data.db.ListenTotals
import com.gregmking.modemade.podcasts.data.db.TopShow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Everything Your listening and the yearly recap show for a range. */
data class ListeningSummary(
    val totals: ListenTotals,
    val topShows: List<TopShow>,
    val patterns: ListenPatterns,
    /** Shows listened to for the first time in the range. */
    val newShows: Int,
    val range: StatsRange,
) {
    val isEmpty: Boolean get() = totals.ms <= 0L
}

/** How long [mediaMs] of an episode takes to hear at [speed]. */
internal fun listeningTime(mediaMs: Long, speed: Float): Long = if (speed > 0f) (mediaMs / speed).toLong() else mediaMs

/** Records and summarizes podcast listening sessions for Your listening and yearly recaps. */
@Singleton
class ListeningStats @Inject constructor(private val db: EarnestDatabase) {
    private val dao = db.stats()

    val changes: Flow<Long> = dao.observeRecorded().distinctUntilChanged()
    val firstPlay: Flow<Long?> = dao.observeFirstPlay().distinctUntilChanged()

    private val lock = Mutex()

    /** The stretch that listening adds to now: one episode, within one hour of the clock. */
    private data class Stretch(val rowId: Long, val episodeId: Long, val hour: Long)
    private var current: Stretch? = null

    /** Adds [elapsedMs] of listening, and the [trimmedMs] of listening time that trimming silence saved. */
    suspend fun recordListening(
        episodeId: Long?,
        showTitle: String,
        elapsedMs: Long,
        trimmedMs: Long = 0L,
        playedAt: Long = System.currentTimeMillis(),
    ) = record(episodeId, showTitle, elapsedMs.coerceAtLeast(0L), trimmedMs.coerceAtLeast(0L), playedAt)

    /**
     * The player reports every few seconds. Those go into one row for as long as it's the same
     * episode in the same hour, which is as finely as stats look at when you listen.
     */
    private suspend fun record(episodeId: Long?, showTitle: String, playedMs: Long, trimmedMs: Long, playedAt: Long) {
        if (playedMs <= 0L && trimmedMs <= 0L) return
        val hour = Instant.ofEpochMilli(playedAt).atZone(ZoneId.systemDefault()).truncatedTo(ChronoUnit.HOURS).toInstant().toEpochMilli()
        lock.withLock {
            val going = current?.takeIf { it.episodeId == episodeId && it.hour == hour }
            if (going != null && dao.extend(going.rowId, playedMs, trimmedMs) > 0) return
            val ep = episodeId?.let { db.episodes().episodeNow(it) }
            val show = ep?.let { db.shows().showNow(it.showId) }
            val row = dao.insert(
                ListenSessionEntity(
                    playedAt = playedAt,
                    showId = show?.id,
                    feedUrl = show?.feedUrl,
                    showTitle = show?.title ?: showTitle,
                    episodeId = ep?.id ?: episodeId,
                    episodeGuid = ep?.guid,
                    episodeTitle = ep?.title,
                    msPlayed = playedMs,
                    trimmedMs = trimmedMs,
                ),
            )
            current = episodeId?.let { Stretch(row, it, hour) }
        }
    }

    /**
     * Runs [copy], which reads the rows for a backup, with every row in it final: listening after
     * it starts a new one. Restoring tells rows apart by what's in them, so one that had grown
     * since would be counted twice.
     */
    suspend fun <T> withFinishedRows(copy: suspend () -> T): T = lock.withLock {
        current = null
        copy()
    }

    suspend fun summary(range: StatsRange, zone: ZoneId, top: Int = TOP): ListeningSummary = ListeningSummary(
        totals = dao.totals(range.from, range.to),
        topShows = dao.topShowAggregates(range.from, range.to, top).map { agg ->
            val match = dao.matchShow(agg.feedUrl, agg.showId, agg.title)
            TopShow(
                title = agg.title,
                ms = agg.ms,
                episodes = agg.episodes,
                showId = match?.id,
                imageUrl = match?.imageUrl,
            )
        },
        patterns = ListenPatterns.of(dao.times(range.from, range.to), zone),
        newShows = dao.newShows(range.from, range.to),
        range = range,
    )

    suspend fun minutes(range: StatsRange): Long = playedMinutes(dao.totals(range.from, range.to).ms)

    private companion object {
        const val TOP = 5
    }
}
