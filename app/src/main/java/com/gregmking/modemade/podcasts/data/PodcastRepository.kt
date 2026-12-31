package com.gregmking.modemade.podcasts.data

import java.util.concurrent.atomic.AtomicInteger
import android.util.Xml
import androidx.room.withTransaction
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.EpisodeMark
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.network.FeedAuth
import com.gregmking.modemade.podcasts.data.network.FeedLogin
import com.gregmking.modemade.podcasts.data.network.LoginRequired
import com.gregmking.modemade.podcasts.data.network.protectionSpace
import com.gregmking.modemade.podcasts.data.db.ShowSummary
import com.gregmking.modemade.podcasts.data.feed.ChaptersJson
import com.gregmking.modemade.podcasts.data.feed.Feed
import com.gregmking.modemade.podcasts.data.feed.FeedChapter
import com.gregmking.modemade.podcasts.data.feed.FeedEpisode
import com.gregmking.modemade.podcasts.data.feed.FeedParser
import com.gregmking.modemade.podcasts.data.feed.NotesChapters
import com.gregmking.modemade.podcasts.data.network.await
import com.gregmking.modemade.podcasts.data.network.boundedString
import com.gregmking.modemade.podcasts.data.opml.Opml
import com.gregmking.modemade.podcasts.data.opml.OpmlFeed
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.feedKey
import java.io.IOException
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

// A chapter list normally needs only a few kilobytes, even with links and artwork URLs.
private const val MAX_CHAPTER_BYTES = 1024 * 1024

/** The address isn't a podcast feed the app can read. */
class NotAFeedException(cause: Throwable? = null) : IOException("Not a podcast feed", cause)

/** The feed's server answered with an error. */
private class FeedAnswer(val code: Int) : IOException("Feed answered $code")

/**
 * Shows and episodes: following, reading feeds, and what you've played. Feeds come straight from
 * each publisher; nothing goes anywhere else.
 */
@Singleton
class PodcastRepository @Inject constructor(
    private val db: EarnestDatabase,
    private val client: OkHttpClient,
) {
    private val shows = db.shows()
    private val episodes = db.episodes()
    private val chapters = db.chapters()
    private val chapterLocks = Array(16) { Mutex() }

    fun followedShows(): Flow<List<ShowSummary>> = shows.followed(newSince())

    suspend fun followedByLastPlayed(): List<ShowEntity> = shows.followedByLastPlayed()

    /** The shows you follow, to find one that a directory lists. */
    fun followed(): Flow<ShowLookup> = shows.followedIds().distinctUntilChanged().map(::ShowLookup).flowOn(Dispatchers.Default)

    suspend fun markBefore(id: Long, before: Long): Set<Long> = db.withTransaction {
        val changed = episodes.unplayedBefore(id, before).toSet()
        if (changed.isNotEmpty()) episodes.markBefore(id, before, System.currentTimeMillis())
        changed
    }

    fun show(id: Long): Flow<ShowEntity?> = shows.show(id)
    fun episodes(showId: Long): Flow<List<EpisodeEntity>> = episodes.forShow(showId)

    fun matchingNotes(showId: Long, term: String) = episodes.matchingNotes(showId, term)

    suspend fun archive(show: ShowEntity): List<EpisodeEntity> {
        val list = episodeList(show.id).first()
        return if (show.serial) list.sortedWith(serialOrder) else list
    }

    /** A show's episodes for its page: as [episodes], but without their show notes (description is null). */
    fun episodeList(showId: Long): Flow<List<EpisodeEntity>> = episodes.forShowList(showId)
    fun episode(id: Long): Flow<EpisodeEntity?> = episodes.episode(id)
    fun chapters(episodeId: Long) = chapters.forEpisode(episodeId)
    /** What you've played since History was cleared (see SettingsRepository.historyClearedAt). */
    fun history(clearedAt: Long): Flow<List<EpisodeWithShow>> = episodes.history(clearedAt)
    fun savedEpisodes(): Flow<List<EpisodeWithShow>> = episodes.savedEpisodes()
    fun savedCount(): Flow<Int> = episodes.savedCount()
    fun downloadedEpisodes(): Flow<List<EpisodeWithShow>> = episodes.downloadedEpisodes()
    fun downloadedCount(): Flow<Int> = episodes.downloadedCount()
    fun downloadedBytes(): Flow<Long> = episodes.downloadedBytes()
    fun episodeWithShow(id: Long): Flow<EpisodeWithShow?> = episodes.withShow(id)

    /**
     * What to play when you start [episodeId]: that episode, then (with [keepPlaying]) New's
     * other unplayed episodes after it, or all of them when it isn't in New.
     */
    suspend fun playQueue(episodeId: Long, keepPlaying: Boolean): List<EpisodeWithShow> {
        val ids = if (!keepPlaying) {
            listOf(episodeId)
        } else {
            val start = episodes.episodeNow(episodeId)
            val serial = start?.let { shows.showNow(it.showId) }?.takeIf { it.serial }
            val newIds = if (serial != null) {
                archive(serial)
                    .filter { it.id == episodeId || (!it.played && it.type != "trailer") }.map { it.id }
            } else episodes.unplayedNewIds(newSince())
            val at = newIds.indexOf(episodeId)
            listOf(episodeId) + if (at >= 0) newIds.drop(at + 1) else newIds.filter { it != episodeId }
        }
        return episodesNow(ids)
    }

    /** New's unplayed episodes, for Play all. */
    suspend fun newQueue(): List<EpisodeWithShow> = episodesNow(episodes.unplayedNewIds(newSince()))

    /** The episodes with [ids], as they change. In no particular order. */
    fun episodes(ids: List<Long>): Flow<List<EpisodeWithShow>> = episodes.withShows(ids)

    suspend fun episodesNow(ids: List<Long>): List<EpisodeWithShow> {
        val byId = episodes.withShowNow(ids).associateBy { it.episode.id }
        return ids.mapNotNull(byId::get)
    }

    /** Keeps your place without counting as listening, so a paused episode stays out of a cleared History. */
    suspend fun keepPosition(episodeId: Long, positionMs: Long) = episodes.keepPosition(episodeId, positionMs)

    suspend fun savePosition(episodeId: Long, positionMs: Long) {
        episodes.savePosition(episodeId, positionMs, System.currentTimeMillis())
        shows.resumeAutoDownloadForEpisode(episodeId)
    }

    suspend fun episodeNow(episodeId: Long): EpisodeEntity? = episodes.episodeNow(episodeId)

    /** Listening to a played episode again puts it back in progress, so your place is kept. */
    suspend fun startAgain(episodeId: Long, positionMs: Long) {
        episodes.startAgain(episodeId, positionMs, System.currentTimeMillis())
        shows.resumeAutoDownloadForEpisode(episodeId)
    }

    suspend fun finish(episodeId: Long) {
        episodes.finish(episodeId, System.currentTimeMillis())
        shows.resumeAutoDownloadForEpisode(episodeId)
    }

    suspend fun setDuration(episodeId: Long, durationMs: Long) = episodes.setDuration(episodeId, durationMs)

    /**
     * Fills in an episode's chapters the first time they're needed: its chapters file (Podcasting
     * 2.0 JSON chapters) when it has one, otherwise times listed in its show notes. Chapters from the
     * feed are kept. Failures are quiet: chapters are a nice extra, never a reason to show an error.
     */
    suspend fun loadChapters(episode: EpisodeEntity) {
        val id = episode.id
        val lock = chapterLocks[(id.hashCode() and 0x7fffffff) % chapterLocks.size]
        lock.withLock {
            if (chapters.source(id) == ChapterEntity.CHAPTERS_FEED) return
            val file = episode.chaptersUrl?.let { fetchChapters(it) }.orEmpty()
            if (file.isNotEmpty()) {
                chapters.replace(id, file.distinctBy { it.startMs }.map { ChapterEntity(id, it.startMs, it.title, it.url, it.imageUrl, toc = it.toc) })
                return
            }
            val notes = withContext(Dispatchers.Default) { NotesChapters.parse(episode.description, episode.durationMs) }
            if (notes.isNotEmpty()) {
                chapters.offer(id, notes.map { ChapterEntity(id, it.startMs, it.title, null, null, ChapterEntity.CHAPTERS_NOTES) })
            }
        }
    }

    /** True when the episode already has feed chapters, which audio-embedded chapters never replace. */
    suspend fun hasFeedChapters(episodeId: Long): Boolean = chapters.source(episodeId) == ChapterEntity.CHAPTERS_FEED

    /** True when the episode already has chapters from any source. */
    suspend fun hasChapters(episodeId: Long): Boolean = chapters.count(episodeId) > 0

    /** Chapters written into the audio file itself; kept unless the feed gives better ones. */
    suspend fun offerAudioChapters(episodeId: Long, list: List<FeedChapter>) {
        if (list.size < 2 && list.none { it.imageUrl != null }) return
        chapters.offer(episodeId, list.distinctBy { it.startMs }.map { ChapterEntity(episodeId, it.startMs, it.title, it.url, it.imageUrl, ChapterEntity.CHAPTERS_AUDIO, toc = it.toc) })
    }

    /** Auto-generated chapters from the episode's transcript; kept only when no better source exists. */
    suspend fun offerModelChapters(episodeId: Long, list: List<FeedChapter>): Boolean {
        if (list.size < 2) return false
        return chapters.offer(
            episodeId,
            list.distinctBy { it.startMs }.map { ChapterEntity(episodeId, it.startMs, it.title, null, null, ChapterEntity.CHAPTERS_MODEL) },
        )
    }

    private suspend fun fetchChapters(url: String): List<FeedChapter> = try {
        val body = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).build()).await().use { response ->
                if (response.isSuccessful) response.body.boundedString(MAX_CHAPTER_BYTES) else null
            }
        }
        body?.let { withContext(Dispatchers.Default) { ChaptersJson.parse(it) } } ?: emptyList()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    private fun newSince() = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(NEW_DAYS)

    /** New episodes from the last [NEW_DAYS] days; older ones age out of New on their own. */
    fun newEpisodes(): Flow<List<EpisodeWithShow>> = episodes.newEpisodes(newSince())

    /** [list] kept up to date as its episodes are played or marked, in the same order. */
    fun live(list: List<EpisodeWithShow>): Flow<List<EpisodeWithShow>> = episodes.withShows(list.map { it.episode.id }).map { now ->
        val byId = now.associateBy { it.episode.id }
        list.map { byId[it.episode.id] ?: it }
    }

    suspend fun searchEpisodes(query: String): List<EpisodeWithShow> {
        val escaped = query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return if (escaped.isEmpty()) emptyList() else episodes.search(escaped)
    }

    /**
     * The show at [feedUrl], read from its feed the first time and stored (unfollowed) so its page
     * can show it. Returns its id. A show already here comes back instead of a second copy, also by
     * an address it has since moved from or another one it has (see [ShowLookup]), which it then keeps.
     *
     * [listings] is what directories say about the show, if that's where the address comes from. With [asIs] only
     * its addresses count, for a backup: what you did is listed there by address, so a show can't go into another yet.
     * [onAdded] gets the new episodes of a show already here, if it was checked on the way.
     */
    suspend fun openShow(
        feedUrl: String,
        login: FeedLogin? = null,
        listings: List<SearchResult> = emptyList(),
        asIs: Boolean = false,
        onAdded: suspend (List<Long>) -> Unit = {},
    ): Long {
        val url = normalizeFeedUrl(feedUrl) ?: throw NotAFeedException()
        val known = shows.byAnyFeedUrl(url)?.id ?: if (asIs) null else withContext(Dispatchers.Default) {
            ShowLookup(shows.idsNow()).let { it.at(url) ?: if (login == null) it.find(listings) else null }
        }
        if (known != null) {
            // Its own address hasn't worked for long, so there may be a reason that you came by this one.
            val checked = if (!asIs && login == null && seemsBehind(known, url, null)) quietly { catchUp(known, url, null, null) } else null
            return settle(known, checked, url, listings, onAdded)
        }
        val fetched = fetch(url, null, null, login) as? FetchResult.Fetched ?: throw NotAFeedException()
        val placed = place(fetched, url, listings, asIs)
        val checked = if (placed.isSame && (isLater(fetched.newest, placed.id, 1L) || seemsBehind(placed.id, url, null))) {
            quietly { catchUp(placed.id, fetched.movedTo ?: url, fetched.newest, fetched) }
        } else null
        return settle(placed.id, checked, url, listings, onAdded)
    }

    /** The show that [url] opens: [known], or one next to it when that's what came of having it [checked]. That one has the address from then on. */
    private suspend fun settle(known: Long, checked: CaughtUp?, url: String, listings: List<SearchResult>, onAdded: suspend (List<Long>) -> Unit): Long {
        val id = checked?.other?.let { other ->
            db.withTransaction {
                place(other, url, listings, besides = known).id.also {
                    shows.showNow(known)?.let { show -> shows.setFormerUrls(known, show.formerUrls.orEmpty().lines().minus(setOf(url, other.movedTo)).joinToString("\n")) }
                }
            }
        } ?: known
        learn(id, url, listings)
        checked?.added?.takeIf { it.isNotEmpty() }?.let { onAdded(it) }
        return id
    }

    /** Where a feed belongs: the show [id], which [isSame] if it was here by another address. */
    private class Placed(val id: Long, val isSame: Boolean)

    /** Finds the show that the feed [read] from [url] is, or stores it as a new one. It's never the one it has to stay [besides]. */
    private suspend fun place(read: FetchResult.Fetched, url: String, listings: List<SearchResult>, asIs: Boolean = false, besides: Long? = null): Placed = db.withTransaction {
        val address = read.movedTo.takeUnless { asIs } ?: url
        // Opened twice at once: the first one stored it. Or it's here by the address it moved to.
        val here = listOf(url, address).firstNotNullOfOrNull { at -> shows.byAnyFeedUrl(at)?.takeIf { it.id != besides } }
            ?: moved(read.feed, address)?.let { shows.byFeedUrl(it) }?.takeUnless { asIs || it.id == besides || (read.isPrivate && it.isPrivate == false) }
        if (here != null) return@withTransaction Placed(here.id, isSame = false)
        val same = if (asIs) null else sameShow(read, address, listings, besides)
        if (same != null) return@withTransaction Placed(same, isSame = true)
        Placed(shows.insert(read.feed.toShow(address, read)).also { merge(it, read.feed.episodes, markNew = false) }, isSame = false)
    }

    /** The show here that the feed [read] from [url] is, by its episodes, or by an id if [listings] vouch that it's the public feed. */
    private suspend fun sameShow(read: FetchResult.Fetched, url: String, listings: List<SearchResult>, besides: Long?): Long? {
        if (read.isPrivate) return null
        val name = nameKey(read.feed.title).ifEmpty { return null }
        val marks = read.feed.marks()
        val named = shows.idsNow().filter { it.id != besides && it.isPrivate == false && nameKey(it.title) == name }
        val known = if (listings.isEmpty()) listings else listings + listings[0].copy(feedUrl = url, guid = read.feed.guid ?: feedGuid(url))
        return (named.firstOrNull { show -> known.any { show.sharesId(it) } } ?: named.firstOrNull { haveSameEpisodes(episodes.marks(it.id), marks) })?.id
    }

    private fun Feed.marks() = episodes.map { EpisodeMark(it.guid, it.publishedAt, it.audioUrl) }

    /** Keeps [url], which the show [showId] turned out to have too, and the number Apple gives it. */
    private suspend fun learn(showId: Long, url: String, listings: List<SearchResult>) = db.withTransaction {
        val show = shows.showNow(showId) ?: return@withTransaction
        if (url != show.feedUrl && url !in show.formerUrls.orEmpty().lines()) shows.setFormerUrls(showId, show.formerUrls.plusLine(url))
        if (show.isPrivate == false) listings.firstNotNullOfOrNull { it.appleId }?.let { shows.learnAppleId(showId, it) }
    }

    /**
     * Whether the show [showId], opened by its other address [feedUrl], seems to have stopped at its own: it hasn't
     * been read for long, though it's checked daily if you follow it, or a directory has a much later episode, from [newestAt].
     */
    suspend fun seemsBehind(showId: Long, feedUrl: String, newestAt: Long?): Boolean {
        val show = shows.showNow(showId) ?: return false
        if (feedKey(feedUrl) == feedKey(show.feedUrl) || show.isPrivate != false || isPrivateAddress(feedUrl)) return false
        return isLater(newestAt, showId, BehindAfterMs) || isLongUnread(show)
    }

    private fun isLongUnread(show: ShowEntity) = System.currentTimeMillis() - show.refreshedAt >= BehindAfterMs

    private suspend fun isLater(newest: Long?, showId: Long, by: Long) = newest != null && newest - by >= (episodes.newestAt(showId) ?: 0L)

    /** Looks for something better about a show that's here, which opens as it is without it, and before long. */
    private suspend fun <T : Any> quietly(look: suspend () -> T): T? = try {
        withTimeoutOrNull(QuietMs) { look() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /**
     * Checks the show [showId], and moves it to [feedUrl], another address of it, if its own can't be read or stays well
     * behind that. Never to one with less: that may be the one that stopped. [newestAt] is when the newest episode
     * there came out, as far as known. Returns the new episodes' ids.
     */
    suspend fun catchUp(showId: Long, feedUrl: String, newestAt: Long?): List<Long> = catchUp(showId, feedUrl, newestAt, null).added

    /**
     * The ids of the new episodes that were [added], and the [other] feed when the show can't be read and that one plays
     * other files. It may have moved there or be the public version of a paid one, so it's a show next to this one.
     */
    private class CaughtUp(val added: List<Long> = emptyList(), val other: FetchResult.Fetched? = null)

    /** [there] is what was just read from [feedUrl], if it was. */
    private suspend fun catchUp(showId: Long, feedUrl: String, newestAt: Long?, there: FetchResult.Fetched?): CaughtUp {
        val url = normalizeFeedUrl(feedUrl) ?: return CaughtUp()
        val before = shows.showNow(showId) ?: return CaughtUp()
        val isUnread = isLongUnread(before)
        // One you follow is checked every few hours, so then it has failed all that time.
        val hasFailed = isUnread && before.followed
        var isGone = false
        var isSlow = true
        val added = try {
            withTimeoutOrNull(QuietMs / 2) { refreshWithNewIds(showId) }.also { isSlow = it == null }
        } catch (_: LoginRequired) {
            // For members now. Its own page asks for that.
            return CaughtUp()
        } catch (e: IOException) {
            isSlow = false
            isGone = (e as? FeedAnswer)?.code.let { it == 404 || it == 410 }
            null
        }
        val asItIs = CaughtUp(added.orEmpty())
        val patience = if (added != null) BehindAfterMs else 1L
        if (added != null && !isLater(newestAt, showId, patience)) return asItIs
        // It may only be slow today.
        if (isSlow && !isUnread) return asItIs
        val show = shows.showNow(showId) ?: return asItIs
        val read = there ?: try {
            fetch(url, null, null, null) as? FetchResult.Fetched
        } catch (_: LoginRequired) {
            null
        } ?: return asItIs
        val (here, marks) = episodes.marks(showId) to read.feed.marks()
        val playsTheSame = haveSameEpisodes(here, marks)
        // With other files it may be the public version of a paid one, so only once its own is gone for good.
        val isSame = playsTheSame || (isGone && hasFailed && shareAnEpisode(here, marks))
        val hasAll = hasEveryEpisodeOf(marks, here)
        val isNewer = when {
            hasFailed && added == null && hasAll -> isLater(read.newest, showId, 0L)
            // Its own may be back in a minute, so nothing may be lost by moving.
            !hasFailed && added == null && !hasAll -> false
            else -> isLater(read.newest, showId, patience)
        }
        val isBetter = !read.isPrivate && nameKey(read.feed.title) == nameKey(show.title) && isNewer
        val isDown = added == null && (!isSlow || hasFailed)
        if (isSame && isBetter && (added != null || isDown)) return CaughtUp(asItIs.added + store(show, read, Move.To(url, read)))
        val isOther = isDown && isUnread && !playsTheSame && marks.isNotEmpty() && read.movedTo != show.feedUrl
        return if (isOther) CaughtUp(other = read) else asItIs
    }

    suspend fun follow(showId: Long) = db.withTransaction {
        // Following it again would only change its place in the order.
        if (shows.showNow(showId)?.followed == true) return@withTransaction
        shows.setFollowed(showId, true, System.currentTimeMillis())
        // The newest episode goes to New, so a show you just followed has something to play.
        val all = episodes.forShowNow(showId)
        if (all.none { it.isNew }) {
            all.filter { !it.played }.maxByOrNull { it.publishedAt }?.let { episodes.update(listOf(it.copy(isNew = true))) }
        }
    }

    /** Unfollows a show. Returns it as it was, for [restoreFollow] (Undo). */
    suspend fun unfollow(showId: Long): ShowEntity? = db.withTransaction {
        shows.showNow(showId).also { shows.setFollowed(showId, false, System.currentTimeMillis()) }
    }

    /** Follows a show again, with its notification and auto-download choices from [before]. */
    suspend fun restoreFollow(before: ShowEntity) =
        shows.restoreFollowed(before.id, before.followedAt, before.notifyNew, before.autoDownload, before.autoDownloadPaused)

    suspend fun setNotifyNew(showId: Long, notify: Boolean) = shows.setNotifyNew(showId, notify)

    suspend fun setShowAutoDownload(showId: Long, autoDownload: Boolean?) = shows.setAutoDownload(showId, autoDownload)

    /** Saves or unsaves an episode. Returns it as it was, for [restoreSaved] (Undo). */
    suspend fun setSaved(episodeId: Long, saved: Boolean): EpisodeEntity? = db.withTransaction {
        episodes.episodeNow(episodeId).also {
            episodes.setSaved(episodeId, if (saved) System.currentTimeMillis() else null)
        }
    }

    suspend fun restoreSaved(episodeId: Long, savedAt: Long?) = episodes.setSaved(episodeId, savedAt)

    /** Follows the show at [feedUrl], reading it first if it's new to Podcasts. */
    suspend fun follow(feedUrl: String): Long = openShow(feedUrl).also { follow(it) }

    /** Marks an episode played or unplayed. Returns it as it was, for [restoreState] (Undo). */
    suspend fun setPlayed(episodeId: Long, played: Boolean): EpisodeEntity? = db.withTransaction {
        episodes.episodeNow(episodeId).also { episodes.setPlayed(episodeId, played, System.currentTimeMillis()) }
    }

    /** Puts your state on an episode back to what it was in [before]. */
    suspend fun restoreState(before: EpisodeEntity) =
        episodes.setState(before.id, before.played, before.positionMs, before.lastPlayedAt)

    /** Follows every show in an OPML file, a few at a time. Shows already followed count as followed. [onDone] gets how many were tried so far. */
    suspend fun importOpml(feeds: List<OpmlFeed>, onDone: (Int) -> Unit = {}): ImportSummary {
        val results = importFeedsBounded(feeds, onDone) { follow(it.url) }
        return ImportSummary(followed = results.count { it }, failed = results.count { !it })
    }

    /** Your followed shows as an OPML file, for another app. */
    suspend fun exportOpml(): String {
        val followed = shows.followedNow().sortedBy { it.title.lowercase() }
        val created = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC))
        return Opml.write(followed.map { OpmlFeed(it.feedUrl, it.title) }, created)
    }

    /** Whether [showId] wasn't checked in the last hour, so it's worth checking when you ask for it. */
    suspend fun isOld(showId: Long): Boolean = shows.showNow(showId)?.let { System.currentTimeMillis() - it.refreshedAt > OldAfterMs } == true

    /** Checks one show's feed for changes. Returns how many new episodes arrived. */
    suspend fun refresh(showId: Long): Int = refreshWithNewIds(showId).size

    /** Checks one show's feed for changes. Returns the IDs of newly arrived episodes. */
    suspend fun refreshWithNewIds(showId: Long, login: FeedLogin? = null): List<Long> {
        val show = shows.showNow(showId) ?: return emptyList()
        return when (val result = fetch(show.feedUrl, show.etag.takeIf { login == null }, show.lastModified.takeIf { login == null }, login)) {
            FetchResult.NotModified -> {
                // Only the time: a whole-row write of the show as read before the request would
                // undo a follow or a setting changed while it was out.
                shows.setRefreshedAt(show.id, System.currentTimeMillis())
                emptyList()
            }
            is FetchResult.Fetched -> store(show, result, atNewAddress(show, result))
        }
    }

    /** Where [feed], read from [url], says it has moved to, if that's an address of its own. */
    private fun moved(feed: Feed, url: String): String? = feed.newFeedUrl?.let(::normalizeFeedUrl)?.takeIf { it != url }

    /** What came of following a feed to the address it says it moved to. */
    private sealed interface Move {
        data object None : Move
        /** Nothing readable there, for now at least. */
        data object Failed : Move
        class To(val url: String, val result: FetchResult.Fetched) : Move
    }

    /**
     * Where [show] has moved, going by what was [read] at its address: the feed says so, or the address only
     * sends on to another. The feed there is read before going by it, since a mistyped or dead address would
     * otherwise take the place of one that works. An address of another show here isn't taken, nor is one this
     * show came from if that sends it here, which would go back and forth.
     */
    private suspend fun atNewAddress(show: ShowEntity, read: FetchResult.Fetched): Move {
        val url = moved(read.feed, show.feedUrl) ?: return sentOn(show, read)
        shows.byAnyFeedUrl(url)?.takeIf { it.id != show.id }?.let { there ->
            // One only looked at is cleared away in time, and then the move can go ahead.
            return if (!there.followed) Move.Failed else Move.None
        }
        return try {
            val there = fetch(url, null, null, null) as? FetchResult.Fetched
            when {
                there == null || (there.feed.episodes.isEmpty() && read.feed.episodes.isNotEmpty()) -> Move.Failed
                url in show.formerUrls.orEmpty().lines() && moved(there.feed, url) == show.feedUrl -> Move.None
                else -> Move.To(url, there)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Move.Failed
        }
    }

    /** The address that [show]'s own sends on to for good, if it's the same show there and nobody else's. */
    private suspend fun sentOn(show: ShowEntity, read: FetchResult.Fetched): Move {
        // A feed can live behind an address of the publisher's own, which it then says is the one to go by.
        val url = read.movedTo?.takeIf { read.feed.newFeedUrl?.let(::normalizeFeedUrl) != show.feedUrl } ?: return Move.None
        if (shows.byAnyFeedUrl(url).let { it != null && it.id != show.id }) return Move.None
        val here = episodes.marks(show.id)
        return if (here.isEmpty() || shareAnEpisode(here, read.feed.marks())) Move.To(url, read) else Move.None
    }

    private suspend fun store(show: ShowEntity, read: FetchResult.Fetched, move: Move): List<Long> = db.withTransaction {
        // Read again: the user's choices may have changed while the feed downloaded.
        val current = shows.showNow(show.id) ?: return@withTransaction emptyList()
        // It moved meanwhile, so this is from where it was.
        if (current.feedUrl != show.feedUrl) return@withTransaction emptyList()
        // Someone may have opened the new address meanwhile.
        val to = (move as? Move.To)?.takeIf { shows.byFeedUrl(it.url) == null }
        val result = to?.result ?: read
        // Without validators the feed is read in full next time, so a move that didn't work is tried again.
        val unsettled = move == Move.Failed
        val updated = result.feed.toShow(to?.url ?: current.feedUrl, result)
        shows.update(
            updated.copy(
                id = current.id,
                etag = updated.etag.takeUnless { unsettled },
                lastModified = updated.lastModified.takeUnless { unsettled },
                followed = current.followed,
                followedAt = current.followedAt,
                notifyNew = current.notifyNew,
                speedOverride = current.speedOverride,
                introSeconds = current.introSeconds,
                outroSeconds = current.outroSeconds,
                autoDownload = current.autoDownload,
                autoDownloadPaused = current.autoDownloadPaused,
                formerUrls = if (to != null) current.formerUrls.plusLine(current.feedUrl).lines().minus(to.url).joinToString("\n") else current.formerUrls,
                guid = updated.guid ?: current.guid,
                appleId = current.appleId,
            ),
        )
        merge(current.id, result.feed.episodes, markNew = current.followed)
    }

    private fun String?.plusLine(line: String): String = (orEmpty().lines().filter { it.isNotEmpty() && it != line } + line).joinToString("\n")

    /**
     * Checks every followed show, a few at a time. One unreadable feed doesn't stop the rest.
     * Returns how many new episodes arrived, their IDs, and how many shows couldn't be read.
     */
    suspend fun refreshAll(): RefreshSummary = coroutineScope {
        val gate = Semaphore(4)
        val results = shows.followedNow().map { show ->
            async { gate.withPermit { runCatching { refreshWithNewIds(show.id) } } }
        }.awaitAll()
        // Looked at from search and left alone for a while.
        shows.deleteUnused(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7))
        val newIds = results.flatMap { it.getOrDefault(emptyList()) }
        RefreshSummary(
            checked = results.size,
            failed = results.count { it.isFailure },
            newEpisodeIds = newIds,
        )
    }

    /**
     * Brings a show's stored episodes in line with its feed. Your state on each episode is kept.
     * An episode whose id changed is still the same one, so it's matched by when it came out as well.
     * Episodes gone from the feed are removed unless you've listened to, saved, or downloaded them.
     */
    private suspend fun merge(showId: Long, feedEpisodes: List<FeedEpisode>, markNew: Boolean): List<Long> {
        val existing = episodes.forShowNow(showId).associateBy { it.guid }
        // Each guid once; a feed that repeats one keeps its first (newest) copy.
        val incoming = feedEpisodes.distinctBy { it.guid }
        val sameUnderNewId = matchChangedIds(existing, incoming)
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(NEW_DAYS)
        // A show's first read never fills New with its back catalogue.
        val firstRead = existing.isEmpty()
        val added = mutableListOf<EpisodeEntity>()
        val changed = mutableListOf<EpisodeEntity>()
        for (item in incoming) {
            val old = existing[item.guid] ?: sameUnderNewId[item.guid]
            val fresh = item.toEntity(showId)
            if (old == null) {
                added += fresh.copy(isNew = markNew && !firstRead && item.publishedAt >= cutoff)
            } else {
                val merged = fresh.copy(
                    id = old.id, isNew = old.isNew, played = old.played,
                    positionMs = old.positionMs, lastPlayedAt = old.lastPlayedAt,
                    savedAt = old.savedAt, downloadedAt = old.downloadedAt,
                    downloadBytes = old.downloadBytes, autoDownloaded = old.autoDownloaded,
                    downloadedUrl = old.playbackUrl.takeIf { old.isDownloaded },
                    // Once you've listened, the length is the player's own, which the feed's may not match.
                    durationMs = old.durationMs.takeIf { old.lastPlayedAt != null || old.positionMs > 0 } ?: fresh.durationMs,
                )
                if (merged != old) changed += merged
            }
        }
        val gone = (existing.keys - incoming.map { it.guid }.toSet() - sameUnderNewId.values.map { it.guid }.toSet())
            .mapNotNull { existing[it] }
            .filter { it.lastPlayedAt == null && !it.played && it.positionMs == 0L && it.savedAt == null && it.downloadedAt == null }
        gone.map { it.id }.chunked(900).forEach { episodes.delete(it) }
        if (changed.isNotEmpty()) episodes.update(changed)
        val ids = if (added.isNotEmpty()) episodes.insert(added) else emptyList()

        // Chapters written into the feed. A chapters file (chaptersUrl) is read when the episode is opened.
        // Only episodes whose chapters differ from what's stored are written, so a feed read
        // doesn't rewrite every chapter of the back catalogue (and redraw what shows them).
        val withChapters = incoming.filter { it.chapters.isNotEmpty() }
        if (withChapters.isNotEmpty()) {
            val idByGuid = (existing + sameUnderNewId).mapValues { it.value.id } + added.zip(ids).associate { (e, id) -> e.guid to id }
            val stored = if (firstRead) emptyMap() else chapters.forShowNow(showId).groupBy { it.episodeId }
            for (item in withChapters) {
                val id = idByGuid[item.guid]?.takeIf { it > 0 } ?: continue
                val wanted = item.chapters.distinctBy { it.startMs }.map { ChapterEntity(id, it.startMs, it.title, it.url, it.imageUrl, toc = it.toc) }
                if (stored[id]?.sortedBy { it.startMs } == wanted.sortedBy { it.startMs }) continue
                chapters.replace(id, wanted)
            }
        }
        return added.zip(ids).mapNotNull { (e, id) -> id.takeIf { e.isNew && it > 0 } }
    }

    /**
     * Stored episodes that came back under another id, by that id, as happens when a show changes
     * hosts. They have to have come out at the same moment, with the same title or audio address:
     * a title or address alone isn't enough, since a daily bulletin can use one for every episode.
     */
    private fun matchChangedIds(existing: Map<String, EpisodeEntity>, incoming: List<FeedEpisode>): Map<String, EpisodeEntity> {
        val ids = incoming.mapTo(HashSet()) { it.guid }
        val left = existing.values.filter { it.guid !in ids && it.publishedAt > 0L }.groupByTo(HashMap()) { it.publishedAt }
        if (left.isEmpty()) return emptyMap()
        return buildMap {
            for (item in incoming) {
                if (item.guid in existing) continue
                val then = left[item.publishedAt] ?: continue
                val same = then.firstOrNull { it.title.equals(item.title, ignoreCase = true) }
                    ?: then.firstOrNull { it.audioUrl.substringBefore('?') == item.audioUrl.substringBefore('?') }
                    ?: continue
                then -= same
                put(item.guid, same)
            }
        }
    }

    private sealed interface FetchResult {
        data object NotModified : FetchResult
        /** [movedTo] is where the address asked for sends everyone from now on, if it does. */
        class Fetched(val feed: Feed, val etag: String?, val lastModified: String?, val isPrivate: Boolean, val movedTo: String?) : FetchResult {
            val newest: Long? get() = feed.episodes.maxOfOrNull { it.publishedAt }
        }
    }

    private suspend fun fetch(url: String, etag: String?, lastModified: String?, login: FeedLogin?): FetchResult {
        val request = Request.Builder().url(url)
            .tag(FeedLogin::class.java, login)
            // The validators below already skip unchanged feeds; there's no need to keep a copy.
            .cacheControl(CacheControl.Builder().noStore().build())
            .apply {
                etag?.let { header("If-None-Match", it) }
                lastModified?.let { header("If-Modified-Since", it) }
            }
            .build()
        return client.newCall(request).await().use { response ->
            response.protectionSpace()?.let { throw LoginRequired(it, login != null) }
            if (response.code == 304) return@use FetchResult.NotModified
            if (!response.isSuccessful) throw FeedAnswer(response.code)
            val feed = withContext(Dispatchers.IO) {
                try {
                    // Content length is an early check only: gzip and chunked responses still
                    // need the streaming decoded-byte limit in FeedParser.
                    if (response.body.contentLength() > FeedParser.MAX_FEED_BYTES) throw NotAFeedException()
                    response.body.byteStream().use { stream ->
                        // The XML prolog names the encoding when the server doesn't.
                        val context = coroutineContext
                        FeedParser.parse(stream, Xml.newPullParser(), response.body.contentType()?.charset()?.name()) {
                            context.ensureActive()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: NotAFeedException) {
                    throw e
                } catch (e: Exception) {
                    throw NotAFeedException(e)
                }
            }
            if (login != null && response.request.header("Authorization") == login.header) {
                withContext(Dispatchers.IO) { (client.authenticator as? FeedAuth)?.save(login) }
            }
            val isPrivate = feed.unlisted || response.request.header("Authorization") != null || isPrivateAddress(url) || isPrivateAddress(response.request.url.toString())
            val movedTo = if (isPrivate) null else permanentAddress(response)?.takeIf { it != url }
            FetchResult.Fetched(feed, response.header("ETag"), response.header("Last-Modified"), isPrivate, movedTo)
        }
    }

    /** Where [response] came from, if every step on the way there was a permanent redirect. A temporary one says nothing about later. */
    private fun permanentAddress(response: Response): String? {
        val steps = generateSequence(response.priorResponse) { it.priorResponse }.toList()
        return if (steps.isNotEmpty() && steps.all { it.code == 301 || it.code == 308 }) response.request.url.toString() else null
    }

    private fun Feed.toShow(feedUrl: String, read: FetchResult.Fetched) = ShowEntity(
        feedUrl = feedUrl,
        title = title,
        author = author,
        description = description,
        imageUrl = imageUrl,
        link = link,
        serial = serial,
        categories = categories.joinToString("\n"),
        followed = false,
        followedAt = null,
        etag = read.etag,
        lastModified = read.lastModified,
        refreshedAt = System.currentTimeMillis(),
        guid = guid,
        isPrivate = read.isPrivate,
    )

    private fun FeedEpisode.toEntity(showId: Long) = EpisodeEntity(
        showId = showId,
        guid = guid,
        title = title,
        description = description,
        publishedAt = publishedAt,
        durationMs = durationMs,
        audioUrl = audioUrl,
        audioType = audioType,
        audioBytes = audioBytes,
        imageUrl = imageUrl,
        link = link,
        season = season,
        number = number,
        type = type,
        chaptersUrl = chaptersUrl,
        transcriptUrl = transcriptUrl,
        transcriptType = transcriptType,
        videoUrl = videoUrl,
        videoType = videoType,
    )

    companion object {
        private const val OldAfterMs = 60 * 60 * 1000L
        /** How far another address of a show has to be ahead before the show moves there. */
        private val BehindAfterMs = TimeUnit.DAYS.toMillis(7)
        private const val QuietMs = 10_000L
        /** How long a new episode stays in New. */
        const val NEW_DAYS = 30L

        /**
         * A feed address as typed or pasted: "feed://", "pcast://" and "itpc://" links become
         * https, a bare host gets https, and anything that still isn't http(s) is refused.
         */
        fun normalizeFeedUrl(raw: String): String? {
            var s = raw.trim()
            if (s.isEmpty() || s.any { it.isWhitespace() }) return null
            s = s.replaceFirst(Regex("(?i)^(feed|pcast|itpc|podcast):(?://)?"), "")
            if (!Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(s)) s = "https://$s"
            val url = s.toHttpUrlOrNull() ?: return null
            return url.takeIf { it.host.contains('.') && it.username.isEmpty() && it.password.isEmpty() }?.toString()
        }
    }
}

data class ImportSummary(val followed: Int, val failed: Int)

data class RefreshSummary(
    val checked: Int,
    val failed: Int,
    val newEpisodeIds: List<Long> = emptyList(),
) {
    /** Every feed failed: likely the connection, not the feeds. */
    val allFailed: Boolean get() = checked > 0 && failed == checked
}

/** Numbered serials can publish a whole season simultaneously. */
internal val serialOrder = compareBy<EpisodeEntity>(
    { it.season ?: Int.MAX_VALUE }, { it.number ?: Int.MAX_VALUE }, { it.publishedAt }, { it.id },
)

/** Four workers total, rather than one deferred per outline. Results retain input order;
 * cancellation propagates, rather than counting as a failed subscription. */
internal suspend fun importFeedsBounded(
    feeds: List<OpmlFeed>,
    onDone: (Int) -> Unit = {},
    follow: suspend (OpmlFeed) -> Unit,
): List<Boolean> = coroutineScope {
    Opml.validateFeeds(feeds)
    val results = BooleanArray(feeds.size)
    val done = AtomicInteger()
    val workers = minOf(4, feeds.size)
    (0 until workers).map { worker ->
        async {
            for (index in worker until feeds.size step workers) {
                ensureActive()
                results[index] = try {
                    follow(feeds[index])
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                onDone(done.incrementAndGet())
            }
        }
    }.awaitAll()
    results.toList()
}
