package com.gregmking.modemade.podcasts.data

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
import android.util.Log
import androidx.room.withTransaction
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowIds
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import com.gregmking.modemade.podcasts.transcription.Transcriptions
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
    private val settings: SettingsRepository,
    private val downloads: DownloadRepository,
    private val audio: EpisodeAudio,
    private val transcriptions: Transcriptions,
) {
    private val lock = Mutex()

    /**
     * Joins what is there twice, once it's clear that nobody is using it: not while the app is on screen, where a page
     * may show the copy that goes, nor while something is transcribed. Then a later check for new episodes does it.
     * Returns the episodes that went into another, with that one. Not managing to is no reason to stop.
     */
    suspend fun tryJoin(): Map<Long, Long> = try {
        if (isOnScreen() || transcriptions.anyUnderway()) emptyMap() else join(downloads::underway)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("LibraryDuplicates", "Couldn't join shows", e)
        emptyMap()
    }

    private fun isOnScreen() = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance == IMPORTANCE_FOREGROUND

    /** Episodes that are [downloading] or in the player keep their ids. */
    internal suspend fun join(downloading: suspend () -> Set<Long>): Map<Long, Long> = lock.withLock {
        withContext(Dispatchers.IO) {
            val twice = db.shows().idsNow().filter { it.isPrivate == false }.groupBy { nameKey(it.title) }
                .filter { (name, all) -> name.isNotEmpty() && all.size > 1 && all.any { it.followed } }.values
            val moved = HashMap<Long, Long>()
            for (group in twice) {
                val kept = mutableListOf<ShowIds>()
                for (show in group) {
                    val into = kept.firstOrNull { (it.followed || show.followed) && isSame(it, show) }
                    val underway = if (into == null) emptySet() else downloading()
                    val joined = into?.let { db.withTransaction { joinShows(it.id, show.id, underway) } }
                    if (joined == null) {
                        kept += show
                    } else {
                        for ((from, to) in moved) joined.episodes[to]?.let { moved[from] = it }
                        moved += joined.episodes
                        for (url in joined.files) if (db.episodes().countOtherDownloadsWithUrl(url, excludeId = 0) == 0) audio.delete(url)
                    }
                }
            }
            moved
        }
    }

    /**
     * Joining can't be undone, so only the episodes count here. An id isn't proof: a paid feed that doesn't say so can
     * have the public one's, and what tells them apart is that it plays other files.
     */
    private suspend fun isSame(a: ShowIds, b: ShowIds) = haveAllTheSameEpisodes(db.episodes().marks(a.id), db.episodes().marks(b.id))

    /** The [episodes] that went into another, and the audio [files] there's no more use for. */
    private class Joined(val episodes: Map<Long, Long>, val files: List<String>)

    /**
     * Puts everything of the show [fromId] into [intoId], or returns null if they have to stay apart for now.
     */
    private suspend fun joinShows(intoId: Long, fromId: Long, downloading: Set<Long>): Joined? {
        val playback = settings.playbackSnapshot()
        val held = downloading + playback.queue + listOfNotNull(playback.last)
        val into = db.shows().showNow(intoId) ?: return null
        val from = db.shows().showNow(fromId) ?: return null
        // Where the show is from now on: at the address that has all there is, as long as that still works. Episodes
        // that are only at the other one would go, and it would never be read again.
        val (intoMarks, fromMarks) = db.episodes().marks(intoId) to db.episodes().marks(fromId)
        val feed = listOfNotNull(into.takeIf { hasEveryEpisodeOf(intoMarks, fromMarks) }, from.takeIf { hasEveryEpisodeOf(fromMarks, intoMarks) })
            .firstOrNull { System.currentTimeMillis() - it.refreshedAt < TimeUnit.DAYS.toMillis(1) } ?: return null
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
        // The player and a running download know an episode by its id, so neither of these can go yet.
        if (pairs.any { (a, b) -> a.id in held && b.id in held }) return null
        // One is here already while the other is on its way, which would leave a file behind.
        if (pairs.any { (a, b) -> (a.id in downloading && b.isDownloaded) || (b.id in downloading && a.isDownloaded) }) return null

        val withTranscript = db.transcripts().episodesWithTranscript(listOf(intoId, fromId)).toSet()
        val updates = alone.mapTo(mutableListOf()) { it.copy(showId = intoId) }
        val gone = HashMap<Long, Long>()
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
            gone[drop.id] = keep.id
            // What's in the player goes on from where it is there, whatever the other copy says.
            // Up Next leaves out what's played, so what waits there stays unplayed if it is.
            val both = keep.withStateOf(drop)
            val state = when (keep.id) {
                playback.last -> both.copy(played = keep.played, positionMs = keep.positionMs)
                in playback.queue -> both.copy(played = keep.played, positionMs = if (keep.played) 0L else maxOf(keep.positionMs, drop.positionMs))
                else -> both
            }
            // By the id that the feed it's read from now has for it, which a backup goes by too.
            updates += state.copy(showId = intoId, guid = if (feed === into) a.guid else b.guid)
        }
        gone.keys.chunked(900).forEach { db.episodes().delete(it) }
        if (updates.isNotEmpty()) db.episodes().update(updates)

        val following = listOf(into, from).filter { it.followed }
        db.stats().moveShow(from = fromId, to = intoId, feedUrl = feed.feedUrl)
        db.shows().delete(fromId)
        db.shows().update(
            feed.copy(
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
                    .filter { it.isNotEmpty() && it != feed.feedUrl }.distinct().joinToString("\n"),
                guid = feed.guid ?: into.guid ?: from.guid,
                appleId = into.appleId ?: from.appleId,
                // Read in full next time, which settles the episodes' details on that feed's own.
                etag = null,
                lastModified = null,
            ),
        )
        return Joined(gone, files)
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
}
