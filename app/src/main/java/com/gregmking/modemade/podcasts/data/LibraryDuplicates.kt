package com.gregmking.modemade.podcasts.data

import android.util.Log
import androidx.room.withTransaction
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowIds
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Joins shows that are in the library twice, under two addresses. What you did with either is kept: what
 * you've played and how far, what you saved and downloaded, transcripts, listening stats and settings.
 */
@Singleton
class LibraryDuplicates @Inject constructor(
    private val db: EarnestDatabase,
    private val podcasts: PodcastRepository,
    private val settings: SettingsRepository,
    private val downloads: DownloadRepository,
    private val audio: EpisodeAudio,
) {
    private val lock = Mutex()

    /** Joins what is there twice now, and again whenever what you follow changes. Never returns. */
    @OptIn(FlowPreview::class)
    suspend fun watch() {
        // An import follows many at once.
        podcasts.followed().debounce(SettleMs).collect { tryJoin() }
    }

    /** [join], where not managing to is no reason to stop. */
    suspend fun tryJoin() {
        try {
            join(downloads.tasks.value.keys)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("LibraryDuplicates", "Couldn't join shows", e)
        }
    }

    /** Returns how many shows went into another. Episodes that are [downloading], in the player or being transcribed keep their ids. */
    internal suspend fun join(downloading: Set<Long>): Int = lock.withLock {
        withContext(Dispatchers.IO) {
            val twice = db.shows().idsNow().filter { it.isPrivate == false }.groupBy { nameKey(it.title) }
                .filter { (name, all) -> name.isNotEmpty() && all.size > 1 && all.any { it.followed } }.values
            if (twice.isEmpty()) return@withContext 0
            val playback = settings.playbackSnapshot()
            val held = downloading + playback.queue + listOfNotNull(playback.last) + db.transcripts().unfinished()
            var joined = 0
            for (group in twice) {
                val kept = mutableListOf<ShowIds>()
                for (show in group) {
                    val into = kept.firstOrNull { (it.followed || show.followed) && isSame(it, show) }
                    val files = into?.let { db.withTransaction { joinShows(it.id, show.id, held) } }
                    if (files == null) {
                        kept += show
                    } else {
                        joined++
                        for (url in files) if (db.episodes().countOtherDownloadsWithUrl(url, excludeId = 0) == 0) audio.delete(url)
                    }
                }
            }
            joined
        }
    }

    /** Joining can't be undone, so sharing an id isn't enough here without an episode in common. */
    private suspend fun isSame(a: ShowIds, b: ShowIds): Boolean {
        val (one, two) = listOf(a, b).map { db.episodes().marks(it.id) }
        return (a.sharesId(b) && shareAnEpisode(one, two)) || haveSameEpisodes(one, two)
    }

    /**
     * Puts everything of the show [fromId] into [intoId]. Returns the addresses of audio copies there's no
     * more use for, or null if they have to stay apart for now.
     */
    private suspend fun joinShows(intoId: Long, fromId: Long, held: Set<Long>): List<String>? {
        val into = db.shows().showNow(intoId) ?: return null
        val from = db.shows().showNow(fromId) ?: return null
        val here = db.episodes().forShowNow(intoId)
        val byGuid = here.associateByTo(HashMap()) { it.guid }
        val byFile = here.filter { it.publishedAt > 0L }.associateByTo(HashMap()) { it.publishedAt to audioKey(it.audioUrl) }
        val incoming = db.episodes().forShowNow(fromId)
        val incomingIds = incoming.mapTo(HashSet()) { it.guid }

        val pairs = mutableListOf<Pair<EpisodeEntity, EpisodeEntity>>()
        val alone = mutableListOf<EpisodeEntity>()
        val taken = HashSet<Long>()
        for (episode in incoming) {
            val same = byGuid[episode.guid]
                // Under another id there. One that has its own match by id is left for that.
                ?: byFile[episode.publishedAt to audioKey(episode.audioUrl)]?.takeIf { it.guid !in incomingIds && it.id !in taken }
            if (same == null) alone += episode else { taken += same.id; pairs += same to episode }
        }
        // Some feeds number their episodes from 1 again somewhere else, so one id can be two episodes.
        if (pairs.any { (a, b) -> !isSameEpisode(a, b) }) return null
        // The player, a running download and a transcription know an episode by its id, so neither of these can go yet.
        if (pairs.any { (a, b) -> a.id in held && b.id in held }) return null

        val withTranscript = db.transcripts().episodesWithTranscript(listOf(intoId, fromId)).toSet()
        val updates = alone.mapTo(mutableListOf()) { it.copy(showId = intoId) }
        val gone = mutableListOf<Long>()
        val files = mutableListOf<String>()
        for ((a, b) in pairs) {
            val keepB = when {
                a.id in held || b.id in held -> b.id in held
                a.isDownloaded != b.isDownloaded -> b.isDownloaded
                else -> a.id !in withTranscript && b.id in withTranscript
            }
            val (keep, drop) = if (keepB) b to a else a to b
            if (keep.isDownloaded && drop.isDownloaded && keep.playbackUrl != drop.playbackUrl) files += drop.playbackUrl
            if (keep.id !in withTranscript && drop.id in withTranscript) db.transcripts().move(from = drop.id, to = keep.id)
            if (drop.lastPlayedAt != null) db.stats().moveEpisode(from = drop.id, to = keep.id)
            gone += drop.id
            updates += keep.copy(showId = intoId).withStateOf(drop)
        }
        gone.chunked(900).forEach { db.episodes().delete(it) }
        if (updates.isNotEmpty()) db.episodes().update(updates)

        val newer = if ((incoming.maxOfOrNull { it.publishedAt } ?: 0L) > (here.maxOfOrNull { it.publishedAt } ?: 0L)) from else into
        val following = listOf(into, from).filter { it.followed }
        db.stats().moveShow(from = fromId, to = intoId, feedUrl = newer.feedUrl)
        db.shows().delete(fromId)
        db.shows().update(
            // The one with newer episodes is where the show is now.
            newer.copy(
                id = intoId,
                followed = following.isNotEmpty(),
                followedAt = following.mapNotNull { it.followedAt }.minOrNull() ?: into.followedAt,
                notifyNew = following.any { it.notifyNew },
                autoDownload = following.firstNotNullOfOrNull { it.autoDownload },
                autoDownloadPaused = following.any { it.autoDownloadPaused },
                speedOverride = into.speedOverride ?: from.speedOverride,
                introSeconds = into.introSeconds.takeIf { it > 0 } ?: from.introSeconds,
                outroSeconds = into.outroSeconds.takeIf { it > 0 } ?: from.outroSeconds,
                formerUrls = listOf(into, from).flatMap { listOf(it.feedUrl) + it.formerUrls.orEmpty().lines() }
                    .filter { it.isNotEmpty() && it != newer.feedUrl }.distinct().joinToString("\n"),
                guid = newer.guid ?: into.guid ?: from.guid,
                appleId = into.appleId ?: from.appleId,
                // Read in full next time, which settles the episodes' details on that feed's own.
                etag = null,
                lastModified = null,
            ),
        )
        return files
    }

    private fun isSameEpisode(a: EpisodeEntity, b: EpisodeEntity) = a.title.equals(b.title, ignoreCase = true) ||
        audioKey(a.audioUrl) == audioKey(b.audioUrl) || abs(a.publishedAt - b.publishedAt) < TimeUnit.HOURS.toMillis(12)

    /** This episode with what you did in [other] as well, as restoring a backup does: played stays played, and the furthest place wins. */
    private fun EpisodeEntity.withStateOf(other: EpisodeEntity): EpisodeEntity {
        val played = played || other.played
        val downloaded = listOf(this, other).firstOrNull { it.isDownloaded }
        return copy(
            isNew = isNew || other.isNew,
            played = played,
            positionMs = if (played) 0L else maxOf(positionMs, other.positionMs),
            lastPlayedAt = listOfNotNull(lastPlayedAt, other.lastPlayedAt).maxOrNull(),
            savedAt = listOfNotNull(savedAt, other.savedAt).maxOrNull(),
            durationMs = durationMs ?: other.durationMs,
            downloadedAt = downloaded?.downloadedAt,
            downloadBytes = downloaded?.downloadBytes,
            downloadedUrl = downloaded?.playbackUrl,
            autoDownloaded = downloaded?.autoDownloaded == true,
        )
    }

    private companion object {
        const val SettleMs = 2_000L
    }
}
