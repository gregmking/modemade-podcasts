package com.gregmking.modemade.podcasts.data.backup

import android.content.Context
import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import androidx.room.withTransaction
import com.gregmking.modemade.podcasts.data.ListeningStats
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.db.ListenSessionEntity
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.settings.PlaybackSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.InputStreamReader
import java.io.File
import java.nio.charset.CodingErrorAction
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

data class BackupShow(
    val feedUrl: String,
    val title: String,
    val followedAt: Long?,
    val notifyNew: Boolean,
    val autoDownload: Boolean?,
    /** False for a show that's here only for what you've played or saved from it. */
    val followed: Boolean = true,
)

data class BackupEpisodeState(
    val feedUrl: String,
    val guid: String,
    val played: Boolean,
    val positionMs: Long,
    val lastPlayedAt: Long?,
    val savedAt: Long?,
)

/** [picked] is present on queue entries in new exports; old v1 files lack it. */
data class BackupQueueRef(val feedUrl: String, val guid: String, val picked: Boolean? = null)

data class BackupListen(
    val playedAt: Long,
    val feedUrl: String?,
    val showTitle: String,
    val episodeGuid: String?,
    val episodeTitle: String?,
    val msPlayed: Long,
    val trimmedMs: Long,
    val adsSkippedMs: Long,
)

data class BackupContents(
    val createdAt: Long,
    val settings: Map<String, Any>,
    val shows: List<BackupShow>,
    val episodes: List<BackupEpisodeState>,
    val queue: List<BackupQueueRef>,
    val lastEpisode: BackupQueueRef?,
    val listens: List<BackupListen>,
)

/**
 * Single-file JSON backup of Podcasts: followed shows, others you've played or saved from, per-show
 * flags, episode playback progress, played/saved states, Up Next queue, listening history for stats/recaps, and settings.
 * Private feed Basic auth credentials are never exported.
 */
object BackupFile {
    const val FORMAT = "modemade-podcasts-backup"
    const val VERSION = 1
    const val MIME = "application/json"

    fun write(out: OutputStream, b: BackupContents) {
        val limits = BackupLimits()
        require(b.shows.size <= limits.shows && b.episodes.size <= limits.episodes &&
            b.queue.size <= limits.queue && b.listens.size <= limits.listens && b.settings.size <= limits.fields) {
            "Library exceeds portable backup record limits"
        }
        JsonWriter(BackupLimitedOutput(out, limits).bufferedWriter()).use { w ->
            w.setIndent("  ")
            w.beginObject()
            w.name("format").value(FORMAT)
            w.name("version").value(VERSION.toLong())
            w.name("createdAt").value(b.createdAt)
            w.name("settings").beginObject()
            for ((name, value) in b.settings.toSortedMap()) {
                when (value) {
                    is Boolean -> w.name(name).value(value)
                    is Number -> w.name(name).value(value)
                    is String -> w.name(name).value(value)
                }
            }
            w.endObject()
            // Listed apart, so a version of Podcasts from before they were kept doesn't follow them.
            for ((name, shows) in listOf("shows" to b.shows.filter { it.followed }, "otherShows" to b.shows.filterNot { it.followed })) {
                w.name(name).beginArray()
                for (s in shows) {
                    w.beginObject()
                    w.name("feedUrl").value(s.feedUrl)
                    w.name("title").value(s.title)
                    s.followedAt?.let { w.name("followedAt").value(it) }
                    w.name("notifyNew").value(s.notifyNew)
                    s.autoDownload?.let { w.name("autoDownload").value(it) }
                    w.endObject()
                }
                w.endArray()
            }
            w.name("episodes").beginArray()
            for (e in b.episodes) {
                w.beginObject()
                w.name("feedUrl").value(e.feedUrl)
                w.name("guid").value(e.guid)
                w.name("played").value(e.played)
                w.name("positionMs").value(e.positionMs)
                e.lastPlayedAt?.let { w.name("lastPlayedAt").value(it) }
                e.savedAt?.let { w.name("savedAt").value(it) }
                w.endObject()
            }
            w.endArray()
            w.name("queue").beginArray()
            for (q in b.queue) {
                w.beginObject().name("feedUrl").value(q.feedUrl).name("guid").value(q.guid)
                q.picked?.let { w.name("picked").value(it) }
                w.endObject()
            }
            w.endArray()
            b.lastEpisode?.let { last ->
                w.name("lastEpisode").beginObject()
                    .name("feedUrl").value(last.feedUrl)
                    .name("guid").value(last.guid)
                    .endObject()
            }
            w.name("listens").beginArray()
            for (l in b.listens) {
                w.beginObject()
                w.name("playedAt").value(l.playedAt)
                l.feedUrl?.let { w.name("feedUrl").value(it) }
                w.name("showTitle").value(l.showTitle)
                l.episodeGuid?.let { w.name("episodeGuid").value(it) }
                l.episodeTitle?.let { w.name("episodeTitle").value(it) }
                w.name("msPlayed").value(l.msPlayed)
                if (l.trimmedMs > 0L) w.name("trimmedMs").value(l.trimmedMs)
                if (l.adsSkippedMs > 0L) w.name("adsSkippedMs").value(l.adsSkippedMs)
                w.endObject()
            }
            w.endArray()
            w.endObject()
        }
    }

    fun read(input: InputStream): BackupContents = read(input, BackupLimits())

    internal fun read(input: InputStream, limits: BackupLimits): BackupContents =
        JsonReader(InputStreamReader(
            BackupLimitedInput(input, limits),
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT),
        ).buffered()).use { r ->
            var format: String? = null
            var version = 0
            var createdAt = 0L
            var settings: Map<String, Any> = emptyMap()
            val shows = mutableListOf<BackupShow>()
            val episodes = mutableListOf<BackupEpisodeState>()
            val queue = mutableListOf<BackupQueueRef>()
            var lastEpisode: BackupQueueRef? = null
            val listens = mutableListOf<BackupListen>()
            r.beginObject()
            var fields = 0
            while (r.hasNext()) {
                require(++fields <= limits.fields) { "Too many backup fields" }
                when (r.nextName()) {
                    "format" -> format = r.nextString()
                    "version" -> version = r.nextInt()
                    "createdAt" -> createdAt = r.nextLong()
                    "settings" -> settings = readSettings(r, limits)
                    "shows" -> r.array(limits.shows) {
                        require(shows.size < limits.shows) { "Too many backup shows" }
                        shows.add(requireNotNull(readShow(r)) { "Missing show identity" })
                    }
                    "otherShows" -> r.array(limits.shows) {
                        require(shows.size < limits.shows) { "Too many backup shows" }
                        shows.add(requireNotNull(readShow(r)) { "Missing show identity" }.copy(followed = false))
                    }
                    "episodes" -> r.array(limits.episodes) {
                        require(episodes.size < limits.episodes) { "Too many backup episode states" }
                        episodes.add(requireNotNull(readEpisode(r)) { "Missing episode identity" })
                    }
                    "queue" -> r.array(limits.queue) {
                        require(queue.size < limits.queue) { "Too many backup queue entries" }
                        queue.add(requireNotNull(readQueueRef(r)) { "Missing queue identity" })
                    }
                    "lastEpisode" -> lastEpisode = if (r.peek() == JsonToken.NULL) { r.nextNull(); null }
                        else requireNotNull(readQueueRef(r)) { "Missing last episode identity" }
                    "listens" -> r.array(limits.listens) {
                        require(listens.size < limits.listens) { "Too many backup listens" }
                        listens.add(requireNotNull(readListen(r)) { "Missing listen timestamp" })
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
            // Do not accept a valid prefix with unread garbage or oversized trailing whitespace.
            require(r.peek() == JsonToken.END_DOCUMENT) { "Trailing data in backup" }
            require((format == FORMAT || format == "earnest-backup") && version in 1..VERSION) { "Not a Modemade Podcasts or Earnest backup" }
            BackupContents(createdAt, settings, shows, episodes, queue, lastEpisode, listens)
        }

    private inline fun JsonReader.array(limit: Int, each: () -> Unit) {
        beginArray()
        var count = 0
        while (hasNext()) {
            require(++count <= limit) { "Too many backup records" }
            each()
        }
        endArray()
    }

    private inline fun JsonReader.obj(field: (String) -> Unit) {
        beginObject()
        var count = 0
        while (hasNext()) {
            require(++count <= 256) { "Too many backup record fields" }
            val name = nextName()
            if (peek() == JsonToken.NULL) nextNull() else field(name)
        }
        endObject()
    }

    private fun readSettings(r: JsonReader, limits: BackupLimits): Map<String, Any> = buildMap {
        r.beginObject()
        var count = 0
        while (r.hasNext()) {
            require(++count <= limits.fields) { "Too many backup settings" }
            val name = r.nextName()
            when (r.peek()) {
                JsonToken.BOOLEAN -> put(name, r.nextBoolean())
                JsonToken.NUMBER -> {
                    val raw = r.nextString()
                    raw.toLongOrNull()?.let { put(name, it) } ?: raw.toDoubleOrNull()?.let { put(name, it) }
                }
                JsonToken.STRING -> put(name, r.nextString())
                else -> r.skipValue()
            }
        }
        r.endObject()
    }

    private fun readShow(r: JsonReader): BackupShow? {
        var feedUrl: String? = null
        var title = ""
        var followedAt: Long? = null
        var notifyNew = false
        var autoDownload: Boolean? = null
        r.obj { name ->
            when (name) {
                "feedUrl" -> feedUrl = r.nextString()
                "title" -> title = r.nextString()
                "followedAt" -> followedAt = r.nextLong()
                "notifyNew" -> notifyNew = r.nextBoolean()
                "autoDownload" -> autoDownload = r.nextBoolean()
                else -> r.skipValue()
            }
        }
        return BackupShow(feedUrl ?: return null, title, followedAt, notifyNew, autoDownload)
    }

    private fun readEpisode(r: JsonReader): BackupEpisodeState? {
        var feedUrl: String? = null
        var guid: String? = null
        var played = false
        var positionMs = 0L
        var lastPlayedAt: Long? = null
        var savedAt: Long? = null
        r.obj { name ->
            when (name) {
                "feedUrl" -> feedUrl = r.nextString()
                "guid" -> guid = r.nextString()
                "played" -> played = r.nextBoolean()
                "positionMs" -> positionMs = r.nextLong()
                "lastPlayedAt" -> lastPlayedAt = r.nextLong()
                "savedAt" -> savedAt = r.nextLong()
                else -> r.skipValue()
            }
        }
        return BackupEpisodeState(feedUrl ?: return null, guid ?: return null, played, positionMs, lastPlayedAt, savedAt)
    }

    private fun readQueueRef(r: JsonReader): BackupQueueRef? {
        var feedUrl: String? = null
        var guid: String? = null
        var picked: Boolean? = null
        r.obj { name ->
            when (name) {
                "feedUrl" -> feedUrl = r.nextString()
                "guid" -> guid = r.nextString()
                "picked" -> picked = r.nextBoolean()
                else -> r.skipValue()
            }
        }
        return BackupQueueRef(feedUrl ?: return null, guid ?: return null, picked)
    }

    private fun readListen(r: JsonReader): BackupListen? {
        var playedAt: Long? = null
        var feedUrl: String? = null
        var showTitle = ""
        var episodeGuid: String? = null
        var episodeTitle: String? = null
        var msPlayed = 0L
        var trimmedMs = 0L
        var adsSkippedMs = 0L
        r.obj { name ->
            when (name) {
                "playedAt" -> playedAt = r.nextLong()
                "feedUrl" -> feedUrl = r.nextString()
                "showTitle" -> showTitle = r.nextString()
                "episodeGuid" -> episodeGuid = r.nextString()
                "episodeTitle" -> episodeTitle = r.nextString()
                "msPlayed" -> msPlayed = r.nextLong()
                "trimmedMs" -> trimmedMs = r.nextLong()
                "adsSkippedMs" -> adsSkippedMs = r.nextLong()
                else -> r.skipValue()
            }
        }
        return BackupListen(playedAt ?: return null, feedUrl, showTitle, episodeGuid, episodeTitle, msPlayed, trimmedMs, adsSkippedMs)
    }
}

data class RestoreResult(
    val shows: Int,
    /** Addresses of the shows whose feeds couldn't be read. */
    val failedFeeds: Set<String>,
    val episodes: Int,
    val listens: Int,
    val settings: Boolean,
    /** Episodes in the backup that no feed read had any more. */
    val missingEpisodes: Int = 0,
) {
    val failedShows: Int get() = failedFeeds.size
}

@Singleton
class Backup @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: EarnestDatabase,
    private val podcasts: PodcastRepository,
    private val settings: SettingsRepository,
    private val stats: ListeningStats,
) {
    private val restoring = AtomicInteger()

    /** Whether a backup is being put back just now. */
    internal val isRestoring: Boolean get() = restoring.get() > 0

    suspend fun export(uri: Uri): BackupContents? = withContext(Dispatchers.IO) {
        val contents = collect()
        // Validate the complete portable file before opening/truncating the chosen destination.
        // The bounded temporary file is private cache data and is always removed.
        val temp = try { File.createTempFile("library-export-", ".json", context.cacheDir) }
            catch (_: Exception) { return@withContext null }
        try {
            temp.outputStream().use { BackupFile.write(it, contents) }
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                temp.inputStream().use { it.copyTo(out) }
            } ?: return@withContext null
            contents
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            temp.delete()
        }
    }

    internal suspend fun collect(): BackupContents = stats.withFinishedRows { read() }

    private suspend fun read(): BackupContents {
        val historyClearedAt = settings.historyClearedAt.first()
        val playback = settings.playbackSnapshot()
        val queueIds = playback.queue
        val lastId = playback.last
        val allIds = (queueIds + listOfNotNull(lastId)).distinct()
        val (shows, episodes, refMap, listens) = db.withTransaction {
            // Times that were cleared from History stay out of the file.
            val episodes = db.episodes().episodesWithStateNow().map { e ->
                BackupEpisodeState(e.feedUrl, e.guid, e.played, e.positionMs, e.lastPlayedAt?.takeIf { it > historyClearedAt }, e.savedAt)
            }.filter { it.played || it.positionMs > 0L || it.lastPlayedAt != null || it.savedAt != null }
            val refs = if (allIds.isEmpty()) emptyMap() else allIds.chunked(900)
                .flatMap { db.episodes().queueRefs(it) }
                .associate { it.id to BackupQueueRef(it.feedUrl, it.guid) }
            val followed = db.shows().followedNow()
            val others = (episodes.map { it.feedUrl } + refs.values.map { it.feedUrl }).toSet() - followed.mapTo(HashSet()) { it.feedUrl }
            val shows = (followed + others.mapNotNull { db.shows().byFeedUrl(it) }).sortedBy { it.title.lowercase() }.map {
                BackupShow(it.feedUrl, it.title, it.followedAt, it.notifyNew, it.autoDownload, it.followed)
            }
            val listens = db.stats().allNow().map {
                BackupListen(it.playedAt, it.feedUrl, it.showTitle, it.episodeGuid, it.episodeTitle, it.msPlayed, it.trimmedMs, it.adsSkippedMs)
            }
            Parts(shows, episodes, refs, listens)
        }
        return BackupContents(
            createdAt = System.currentTimeMillis(),
            settings = settings.choices(),
            shows = shows,
            episodes = episodes,
            queue = queueIds.mapNotNull { id -> refMap[id]?.copy(picked = id in playback.picked) },
            lastEpisode = lastId?.let(refMap::get),
            listens = listens,
        )
    }

    private data class Parts(
        val shows: List<BackupShow>,
        val episodes: List<BackupEpisodeState>,
        val refs: Map<Long, BackupQueueRef>,
        val listens: List<BackupListen>,
    )

    suspend fun import(uri: Uri): RestoreResult? = withContext(Dispatchers.IO) {
        val contents = try {
            context.contentResolver.openInputStream(uri)?.use(BackupFile::read)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) { null } ?: return@withContext null
        // A backup from before History was cleared brings back what it held then, and only that.
        val clearedAt = settings.historyClearedAt.first()
        if (contents.createdAt < clearedAt && contents.episodes.any { it.lastPlayedAt != null }) {
            db.episodes().forgetPlayedUntil(clearedAt)
            settings.setHistoryClearedAt(0L)
        }
        restore(contents)
    }

    internal suspend fun restore(b: BackupContents, cloudToken: String? = null): RestoreResult {
        restoring.incrementAndGet()
        try {
            return putBack(b, cloudToken)
        } finally {
            restoring.decrementAndGet()
        }
    }

    private suspend fun putBack(b: BackupContents, cloudToken: String?): RestoreResult {
        // Input parsing bounds the records before any mutation. A fixed worker pool also bounds
        // task allocation, rather than constructing one suspended coroutine per feed.
        val limits = BackupLimits()
        require(b.shows.size <= limits.shows && b.episodes.size <= limits.episodes &&
            b.queue.size <= limits.queue && b.listens.size <= limits.listens) { "Backup exceeds record limits" }
        val showResults = coroutineScope {
            val next = AtomicInteger()
            val out = arrayOfNulls<Result<Long>>(b.shows.size)
            List(minOf(4, b.shows.size)) {
                async {
                    while (true) {
                        val index = next.getAndIncrement()
                        if (index >= b.shows.size) break
                        val show = b.shows[index]
                        out[index] = try {
                            val id = podcasts.openShow(show.feedUrl, asIs = true)
                            val existing = db.shows().showNow(id)
                            if (show.followed) {
                                if (existing?.followed != true) {
                                    podcasts.follow(id)
                                    show.followedAt?.let { db.shows().setFollowedAt(id, it) }
                                }
                                podcasts.setNotifyNew(id, show.notifyNew)
                                podcasts.setShowAutoDownload(id, show.autoDownload)
                            }
                            Result.success(id)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                }
            }.awaitAll()
            out.map { requireNotNull(it) }
        }
        val byResult = b.shows.zip(showResults)
        val failedFeeds = byResult.filter { it.second.isFailure }.mapTo(HashSet()) { it.first.feedUrl }

        val (restoredEpisodes, missing, restoredListens, restoredPlayback) = db.withTransaction {
            val showByFeed = HashMap<String, Long>()
            for (s in db.shows().followedNow()) showByFeed[s.feedUrl] = s.id

            val (epUpdates, epMissing) = mergeEpisodes(b.episodes, showByFeed, failedFeeds)

            val existingKeys = db.stats().allNow().mapTo(HashSet()) {
                ListenKey(it.playedAt, it.showTitle, it.msPlayed, it.trimmedMs, it.adsSkippedMs)
            }
            val newListens = b.listens.mapNotNull { l ->
                val key = ListenKey(l.playedAt, l.showTitle, l.msPlayed, l.trimmedMs, l.adsSkippedMs)
                if (!existingKeys.add(key)) return@mapNotNull null
                val showId = l.feedUrl?.let { showByFeed[it] ?: db.shows().byAnyFeedUrl(it)?.id }
                val epId = if (showId != null && l.episodeGuid != null) db.episodes().byShowAndGuid(showId, l.episodeGuid)?.id else null
                ListenSessionEntity(
                    playedAt = l.playedAt,
                    showId = showId,
                    feedUrl = l.feedUrl,
                    showTitle = l.showTitle,
                    episodeId = epId,
                    episodeGuid = l.episodeGuid,
                    episodeTitle = l.episodeTitle,
                    msPlayed = l.msPlayed,
                    trimmedMs = l.trimmedMs,
                    adsSkippedMs = l.adsSkippedMs,
                )
            }
            if (newListens.isNotEmpty()) db.stats().insertAll(newListens)

            suspend fun resolveRef(ref: BackupQueueRef): Long? {
                val showId = showByFeed[ref.feedUrl] ?: db.shows().byAnyFeedUrl(ref.feedUrl)?.id ?: return null
                return db.episodes().byShowAndGuid(showId, ref.guid)?.id
            }
            val resolved = b.queue.mapNotNull { ref ->
                val id = resolveRef(ref) ?: return@mapNotNull null
                // Legacy v1 files never distinguished automatic versus manually pinned entries.
                // Preserve all but the current episode on replacement, like the prior settings
                // migration, rather than silently dropping potentially hand-picked episodes.
                val current = b.lastEpisode?.let { it.feedUrl == ref.feedUrl && it.guid == ref.guid } ?: false
                id to (ref.picked ?: !current)
            }
            val lastId = b.lastEpisode?.let { resolveRef(it) }
            RestoreParts(epUpdates, epMissing, newListens.size,
                PlaybackSnapshot(resolved.map { it.first }, resolved.filter { it.second }.mapTo(HashSet()) { it.first }, lastId))
        }

        if (b.settings.isNotEmpty()) settings.restoreChoices(b.settings)
        settings.restorePlayback(restoredPlayback, cloudToken)

        return RestoreResult(
            shows = byResult.count { it.first.followed && it.second.isSuccess },
            failedFeeds = failedFeeds,
            episodes = restoredEpisodes,
            listens = restoredListens,
            settings = b.settings.isNotEmpty(),
            missingEpisodes = missing,
        )
    }

    /** Your place in [states], merged with what's here. Returns how many changed, and how many are gone. */
    private suspend fun mergeEpisodes(
        states: List<BackupEpisodeState>, showByFeed: Map<String, Long>, failedFeeds: Set<String>,
    ): Pair<Int, Int> {
        var updates = 0
        var missing = 0
        for (e in states) {
            val showId = showByFeed[e.feedUrl] ?: db.shows().byAnyFeedUrl(e.feedUrl)?.id
            val existing = showId?.let { db.episodes().byShowAndGuid(it, e.guid) }
            if (existing == null) {
                // A show that couldn't be read is counted as that, not episode by episode.
                if (e.feedUrl !in failedFeeds) missing++
                continue
            }
            val mergedPlayed = existing.played || e.played
            val mergedPosition = if (mergedPlayed) 0L else maxOf(existing.positionMs, e.positionMs)
            val mergedLastPlayed = listOfNotNull(existing.lastPlayedAt, e.lastPlayedAt).maxOrNull()
            val mergedSaved = listOfNotNull(existing.savedAt, e.savedAt).maxOrNull()
            if (mergedPlayed != existing.played || mergedPosition != existing.positionMs ||
                mergedLastPlayed != existing.lastPlayedAt || mergedSaved != existing.savedAt
            ) {
                db.episodes().setState(existing.id, mergedPlayed, mergedPosition, mergedLastPlayed)
                if (mergedSaved != existing.savedAt) db.episodes().setSaved(existing.id, mergedSaved)
                updates++
            }
        }
        return updates to missing
    }

    /** Your place in episodes of shows that could only be read after the rest came back. */
    internal suspend fun restoreEpisodes(states: List<BackupEpisodeState>) {
        db.withTransaction { mergeEpisodes(states, emptyMap(), emptySet()) }
    }

    /**
     * Lists the followed [shows] that couldn't be read, by name and without episodes. Each check
     * for new episodes tries them again, and opening one asks for its sign-in if it needs one.
     */
    internal suspend fun keepUnread(shows: List<BackupShow>) = db.withTransaction {
        for (show in shows) {
            if (!show.followed || db.shows().byAnyFeedUrl(show.feedUrl) != null) continue
            db.shows().insert(
                ShowEntity(
                    feedUrl = show.feedUrl, title = show.title, author = null, description = null, imageUrl = null,
                    link = null, categories = "", followed = true, followedAt = show.followedAt, etag = null,
                    lastModified = null, refreshedAt = 0L, notifyNew = show.notifyNew, autoDownload = show.autoDownload,
                ),
            )
        }
    }

    private data class ListenKey(
        val playedAt: Long,
        val showTitle: String,
        val msPlayed: Long,
        val trimmedMs: Long,
        val adsSkippedMs: Long,
    )

    private data class RestoreParts(
        val episodes: Int,
        val missing: Int,
        val listens: Int,
        val playback: PlaybackSnapshot,
    )
}
