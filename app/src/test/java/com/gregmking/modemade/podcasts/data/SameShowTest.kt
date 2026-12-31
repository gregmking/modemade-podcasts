package com.gregmking.modemade.podcasts.data

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.gregmking.modemade.podcasts.data.backup.Backup
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ListenSessionEntity
import com.gregmking.modemade.podcasts.data.db.TranscriptEntity
import com.gregmking.modemade.podcasts.data.db.TranscriptLineEntity
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.data.opml.OpmlFeed
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import com.gregmking.modemade.podcasts.transcription.Transcriptions
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One show that comes in by several addresses: from an import, a search and Discover. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SameShowTest {
    @get:Rule val folder = TemporaryFolder()
    private class Item(val n: Int, val daysAgo: Long, val guid: String = "e$n", val host: String = "files.example", val title: String = "Episode $n")

    private val mine = "https://imported.example.com/feed"
    private val apple = "https://apple.example.com/feed"
    private val id = "917393e3-1b1e-5cef-ace4-edaa54e1f810"
    private val now = ZonedDateTime.now(ZoneOffset.UTC).withNano(0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** What each address answers with; any other is 404. */
    private val feeds = mutableMapOf<String, String>()
    /** Where an address sends on to, and how. One that points to itself only answers with the code. */
    private val redirects = mutableMapOf<String, Pair<Int, String>>()
    /** Addresses that take longer than anyone waits. */
    private val slow = mutableSetOf<String>()
    private val asked = CopyOnWriteArrayList<String>()
    private lateinit var db: EarnestDatabase
    private lateinit var repository: PodcastRepository
    private lateinit var settings: SettingsRepository
    private lateinit var downloads: DownloadRepository
    private lateinit var duplicates: LibraryDuplicates

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EarnestDatabase::class.java).allowMainThreadQueries().build()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            asked += chain.request().url.toString()
            if (chain.request().url.toString() in slow) Thread.sleep(6_500)
            answer(chain.request(), null)
        }.build()
        repository = PodcastRepository(db, client)
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("s.preferences_pb") }, scope)
        val audio = EpisodeAudio(context, client)
        downloads = DownloadRepository(context, db.episodes(), db.shows(), audio, settings, scope)
        duplicates = LibraryDuplicates(db, settings, downloads, audio, Transcriptions(context))
    }

    @After fun tearDown() { scope.cancel(); db.close() }

    private fun answer(request: Request, prior: Response?): Response {
        val url = request.url.toString()
        val base = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("").priorResponse(prior)
        redirects[url]?.takeIf { it.second == url }?.let { (code, _) ->
            return base.code(code).header("WWW-Authenticate", "Basic realm=\"feeds\"").body("".toResponseBody(null)).build()
        }
        redirects[url]?.let { (code, to) -> return answer(request.newBuilder().url(to).build(), base.code(code).build()) }
        val body = feeds[url]
        return base.header("ETag", "\"1\"").code(if (body == null) 404 else 200).body(body.orEmpty().toResponseBody("application/rss+xml".toMediaType())).build()
    }

    private fun items(newest: Int, daysAgo: Long = 0, count: Int = 5, host: String = "files.example", guid: String = "e") =
        (0 until count).map { Item(newest - it, daysAgo + it, "$guid${newest - it}", host) }

    private fun rss(items: List<Item>, title: String = "Harbor Lights", guid: String? = null, extra: String = "") =
        """<rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" xmlns:podcast="https://podcastindex.org/namespace/1.0"><channel><title>$title</title>$extra""" +
            guid?.let { "<podcast:guid>$it</podcast:guid>" }.orEmpty() +
            items.joinToString("") {
                "<item><title>${it.title}</title><guid>${it.guid}</guid><pubDate>${DateTimeFormatter.RFC_1123_DATE_TIME.format(now.minusDays(it.daysAgo))}</pubDate>" +
                    """<enclosure url="https://${it.host}/${it.n}.mp3" type="audio/mpeg"/></item>"""
            } + "</channel></rss>"

    private fun listing(url: String = apple, title: String = "Harbor Lights", guid: String? = null, appleId: Long? = 7, newestAt: Long? = null) =
        SearchResult(url, title, null, null, null, null, newestAt, appleId, guid)

    /** Follows a show in Discover, as FoundShows does. */
    private suspend fun tap(vararg listings: SearchResult) = repository.openShow(listings[0].feedUrl, listings = listings.toList()).also {
        val at = listings[0]
        if (repository.seemsBehind(it, at.feedUrl, at.newestAt)) repository.catchUp(it, at.feedUrl, at.newestAt)
        repository.follow(it)
    }

    /** Returns how many shows went into another. */
    private suspend fun join(downloading: Set<Long> = emptySet()): Int {
        val before = db.shows().count()
        duplicates.join { downloading }
        return before - db.shows().count()
    }
    private suspend fun show(id: Long) = db.shows().showNow(id)!!
    private suspend fun episodes(show: Long) = repository.episodes(show).first()

    /** Two copies of a show, as they were stored before shows were told apart this way. */
    private suspend fun twice(first: String, second: String): Pair<Long, Long> {
        feeds[mine] = first
        feeds[apple] = second
        val a = repository.follow(mine)
        // Under another name while it's added, so it isn't taken for the first.
        val before = show(a)
        db.shows().update(before.copy(title = "x", isPrivate = null))
        val b = repository.follow(apple)
        db.shows().update(before)
        assertNotEquals(a, b)
        return a to b
    }

    @Test fun `an imported show is the one in Discover, by its episodes`() = runBlocking {
        feeds[mine] = rss(items(9))
        feeds[apple] = rss(items(9))
        repository.importOpml(listOf(OpmlFeed(mine, "Harbor Lights")))
        val here = db.shows().followedNow().single()
        assertEquals(here.id, tap(listing()))
        assertEquals(1, db.shows().count())
        assertEquals("It stays where you follow it", mine, show(here.id).feedUrl)
        assertEquals(here.followedAt, show(here.id).followedAt)
        // Known from now on, without reading anything.
        assertEquals(here.id, repository.followed().first().find(listing()))
        assertEquals(here.id, repository.followed().first().find(listing("https://third.example.com/feed")))
    }

    @Test fun `a show followed from Discover is the one that is imported or added by address later`() = runBlocking {
        feeds[mine] = rss(items(9))
        feeds[apple] = rss(items(9))
        val here = tap(listing())
        repository.importOpml(listOf(OpmlFeed(mine, "Harbor Lights")))
        assertEquals(here, db.shows().followedNow().single().id)
        assertEquals(1, db.shows().count())
    }

    @Test fun `an id settles it without reading the other feed`() = runBlocking {
        feeds[mine] = rss(items(9), guid = id)
        val here = repository.follow(mine)
        assertEquals(here, tap(listing(), listing("https://index.example.com/feed", guid = id)))
        assertEquals(listOf(mine), asked)
        assertEquals(1, db.shows().count())
    }

    @Test fun `shows that only share a name, or only an id, are two`() = runBlocking {
        feeds[mine] = rss(items(9), guid = id)
        val here = repository.follow(mine)
        feeds[apple] = rss(items(9, host = "others.example", guid = "o"))
        assertNotEquals(here, tap(listing()))
        val copied = "https://copied.example.com/feed"
        feeds[copied] = rss(items(3, host = "copied.example", guid = "c"), title = "Harbor Lights Extra", guid = id)
        repository.follow(copied)
        assertEquals(3, db.shows().followedNow().size)
        assertEquals(0, join())
    }

    @Test fun `a paid feed stays apart from the public one`() = runBlocking {
        val paid = "https://www.patreon.com/rss/harbor?auth=abc"
        val unlisted = "https://members.example.com/feed"
        feeds[paid] = rss(items(9), guid = id)
        feeds[unlisted] = rss(items(9), guid = id, extra = "<itunes:block>Yes</itunes:block>")
        feeds[apple] = rss(items(9), guid = id)
        val ids = listOf(repository.follow(paid), repository.follow(unlisted), tap(listing(guid = id)))
        assertEquals(3, ids.toSet().size)
        assertEquals(0, join())
        assertNull(show(ids[0]).appleId)
    }

    @Test fun `a paid feed made from the public one's template stays apart as well`() = runBlocking {
        feeds[apple] = rss(items(9))
        val public = tap(listing())
        val paid = "https://www.patreon.com/rss/harbor?auth=abc"
        feeds[paid] = rss(items(9), extra = "<itunes:new-feed-url>$apple</itunes:new-feed-url>")
        assertNotEquals(public, repository.follow(paid))
        assertNull(show(public).formerUrls)
    }

    @Test fun `a paid feed that doesn't say so stays apart by the files it plays`() = runBlocking {
        val paid = "https://members.example.com/feed/8f3a11"
        feeds[apple] = rss(items(10), guid = id)
        val public = tap(listing(guid = id))
        feeds[paid] = rss(items(9, daysAgo = 1, host = "adfree.example"), guid = id)
        val mine = repository.follow(paid)
        assertNotEquals(public, mine)
        assertNull(show(public).formerUrls)
        assertEquals(0, join())
        assertEquals("adfree.example", episodes(mine).first().audioUrl.substringAfter("://").substringBefore('/'))
    }

    @Test fun `a new address given by hand takes over from one that died`() = runBlocking {
        feeds[mine] = rss(items(9, daysAgo = 3))
        val here = repository.follow(mine)
        feeds.remove(mine)
        val new = "https://new.example.com/feed"
        feeds[new] = rss(items(11, daysAgo = 1, count = 7))
        assertEquals(here, repository.follow(new))
        assertEquals(new, show(here).feedUrl)
        assertEquals("e11", episodes(here).first().guid)
        // One that was already known is tried once its own hasn't worked for long.
        feeds[mine] = rss(items(12, count = 8))
        feeds.remove(new)
        db.shows().setRefreshedAt(here, 1)
        assertEquals(here, repository.follow(mine))
        assertEquals(mine, show(here).feedUrl)
    }

    @Test fun `a paid show that fails for a while doesn't turn into the public one`() = runBlocking {
        val paid = "https://members.example.com/feed/8f3a11"
        feeds[paid] = rss(items(9, daysAgo = 20, host = "adfree.example"), guid = id)
        feeds[apple] = rss(items(11), guid = id)
        val here = repository.follow(paid)
        redirects[paid] = 503 to paid
        db.shows().setRefreshedAt(here, 1)
        val public = tap(listing(guid = id, newestAt = System.currentTimeMillis()))
        assertNotEquals("It opens next to it", here, public)
        assertEquals(paid, show(here).feedUrl)
        assertTrue(episodes(here).all { "adfree.example" in it.audioUrl })
        assertEquals(0, join())
    }

    @Test fun `a show whose host is gone for good moves to its new one, if you follow it`() = runBlocking {
        feeds[mine] = rss(items(9, daysAgo = 20), guid = id)
        feeds[apple] = rss(items(14, count = 10, daysAgo = 15, host = "newhost.example"), guid = id)
        val here = repository.follow(mine)
        feeds.remove(mine)
        db.shows().setRefreshedAt(here, 1)
        assertEquals(here, tap(listing(guid = id)))
        assertEquals(apple, show(here).feedUrl)
    }

    @Test fun `one failure doesn't turn a paid show you only looked at into the public one`() = runBlocking {
        val paid = "https://members.example.com/feed/8f3a11"
        feeds[paid] = rss(items(9, daysAgo = 20, host = "adfree.example"), guid = id)
        val here = repository.openShow(paid)
        feeds.remove(paid)
        db.shows().setRefreshedAt(here, 1)
        feeds[apple] = rss(items(11), guid = id)
        assertNotEquals(here, tap(listing(guid = id)))
        assertEquals(paid, show(here).feedUrl)
    }

    @Test fun `a new host opens next to a show whose old one died in some other way`() = runBlocking {
        val new = rss(items(14, count = 10, daysAgo = 15, host = "newhost.example"), guid = id)
        for (parked in listOf(false, true)) for (wasKnown in listOf(false, true)) {
            db.clearAllTables()
            redirects.remove(mine)
            feeds[mine] = rss(items(9, daysAgo = 20), guid = id)
            val old = repository.follow(mine)
            if (wasKnown) assertEquals(old, tap(listing(guid = id)))
            if (parked) feeds[mine] = "<html><body>Domain for sale</body></html>" else redirects[mine] = 403 to mine
            feeds[apple] = new
            // Not yet: it may only be out for a day.
            assertEquals(old, tap(listing(guid = id)))
            db.shows().setRefreshedAt(old, 1)
            val works = tap(listing(guid = id))
            assertNotEquals(old, works)
            assertEquals("e14", episodes(works).first().guid)
            assertEquals("What you had is still there", mine, show(old).feedUrl)
            assertEquals("Again it's the same one", works, tap(listing(guid = id)))
            assertEquals(works, repository.follow(apple))
            // By a third address, which only an id tells, there's still no third copy.
            feeds["https://index.example.com/feed"] = new
            assertEquals(works, tap(listing("https://index.example.com/feed", guid = id)))
            assertEquals(2, db.shows().count())
        }
    }

    @Test fun `a show that is only slow stays where it is`() = runBlocking {
        feeds[mine] = rss(items(60, count = 60), guid = id)
        val here = repository.openShow(mine)
        db.shows().setRefreshedAt(here, 1)
        slow += mine
        feeds[apple] = rss(items(61, count = 10, daysAgo = -1) , guid = id)
        assertEquals(here, tap(listing(guid = id)))
        assertEquals(mine, show(here).feedUrl)
        assertEquals(60, episodes(here).size)
    }

    @Test fun `a slow show you only looked at doesn't get a second copy`() = runBlocking {
        feeds[mine] = rss(items(9), guid = id)
        val here = repository.openShow(mine)
        db.shows().setRefreshedAt(here, 1)
        slow += mine
        feeds[apple] = rss(items(9, host = "elsewhere.example"), guid = id)
        assertEquals(here, tap(listing(guid = id)))
        assertEquals(1, db.shows().count())
    }

    @Test fun `one failure doesn't move a show to an address with less`() = runBlocking {
        val bonus = listOf(Item(100, 2, "bonus1"), Item(101, 4, "bonus2"))
        for (own in listOf(rss(items(60, count = 60)), rss(items(60, count = 40) + bonus))) {
            db.clearAllTables()
            redirects.remove(mine)
            feeds[mine] = own
            val here = repository.follow(mine)
            val before = episodes(here).size
            redirects[mine] = 503 to mine
            val new = "https://new.example.com/feed"
            feeds[new] = rss(listOf(Item(61, 0)) + items(60, count = 25))
            assertEquals(here, repository.follow(new))
            assertEquals(mine, show(here).feedUrl)
            redirects.remove(mine)
            repository.refresh(here)
            assertEquals(before, episodes(here).size)
        }
    }

    @Test fun `a dead show moves to an address that has the same episodes, before there's a newer one`() = runBlocking {
        for (byHand in listOf(false, true)) {
            db.clearAllTables()
            feeds[mine] = rss(items(9), guid = id)
            val here = repository.follow(mine)
            feeds.remove(mine)
            db.shows().setRefreshedAt(here, 1)
            feeds[apple] = rss(items(9), guid = id)
            assertEquals(here, if (byHand) repository.follow(apple) else tap(listing(guid = id)))
            assertEquals(apple, show(here).feedUrl)
        }
    }

    @Test fun `new episodes found while opening a show are told about`() = runBlocking {
        feeds[mine] = rss(items(9, daysAgo = 2), guid = id)
        val here = repository.follow(mine)
        db.shows().setRefreshedAt(here, 1)
        feeds[mine] = rss(items(10, daysAgo = 1), guid = id)
        val added = mutableListOf<Long>()
        repository.openShow(apple, listings = listOf(listing(guid = id)), onAdded = { added += it })
        assertEquals(listOf(episodes(here).first { it.guid == "e10" }.id), added)
    }

    @Test fun `an address goes with the show that opens by it, also when it sends on to another`() = runBlocking {
        feeds[mine] = rss(items(9, daysAgo = 20), guid = id)
        val old = repository.follow(mine)
        tap(listing(guid = id))
        redirects[mine] = 403 to mine
        db.shows().setRefreshedAt(old, 1)
        val target = "https://target.example.com/feed"
        feeds[target] = rss(items(14, count = 10, daysAgo = 15, host = "newhost.example"), guid = id)
        redirects[apple] = 301 to target
        val works = tap(listing(guid = id))
        assertNotEquals(old, works)
        assertEquals(works, repository.followed().first().find(listing(guid = id)))
        assertEquals(works, repository.followed().first().find(listing(target, guid = id)))
    }

    @Test fun `joining goes on with the feed that has every episode`() = runBlocking {
        for (first in listOf(10, 60)) {
            db.clearAllTables()
            twice(rss(items(60, count = first)), rss(items(60, count = 70 - first)))
            assertEquals(1, join())
            val show = db.shows().followedNow().single()
            assertEquals(if (first == 60) mine else apple, show.feedUrl)
            repository.refresh(show.id)
            assertEquals(60, episodes(show.id).size)
        }
    }

    @Test fun `copies stay apart when neither feed has every episode, or the one that does can't be read`() = runBlocking {
        val (a, b) = twice(rss(items(59, daysAgo = 1, count = 59)), rss(items(60, count = 10)))
        assertEquals(0, join())
        feeds[apple] = rss(items(60, count = 60))
        repository.refresh(b)
        db.shows().setRefreshedAt(b, 1)
        assertEquals(0, join())
        db.shows().setRefreshedAt(b, System.currentTimeMillis())
        assertEquals(1, join())
        assertEquals(apple, show(a).feedUrl)
    }

    @Test fun `joining copies with the same episodes goes on with the feed that still works`() = runBlocking {
        val (a, _) = twice(rss(items(9)), rss(items(9)))
        db.shows().setRefreshedAt(a, 1)
        assertEquals(1, join())
        assertEquals(apple, show(a).feedUrl)
    }

    @Test fun `a show opens though the directory's address asks for a sign-in`() = runBlocking {
        feeds[mine] = rss(items(9, daysAgo = 20), guid = id)
        val here = repository.follow(mine)
        redirects[apple] = 401 to apple
        assertEquals(here, tap(listing(guid = id, newestAt = System.currentTimeMillis())))
        assertEquals(mine, show(here).feedUrl)
    }

    @Test fun `a paid feed with bonus episodes stays apart, one with an episode you kept doesn't`() = runBlocking {
        val bonus = Item(100, 2, "bonus")
        val (_, b) = twice(rss(items(30, count = 25)), rss(items(30, count = 25) + bonus))
        assertEquals(0, join())
        repository.finish(episodes(b).first { it.guid == "bonus" }.id)
        assertEquals(1, join())
        val show = db.shows().followedNow().single()
        assertTrue(episodes(show.id).first { it.guid == "bonus" }.played)
        assertEquals("The next one still comes", apple, show.feedUrl)
    }

    @Test fun `an episode waiting in Up next stays unplayed`() = runBlocking {
        val (a, b) = twice(rss(items(9)), rss(items(9)))
        repository.finish(episodes(a).first().id)
        val waiting = episodes(b).first().id
        repository.savePosition(waiting, 60_000)
        settings.setQueue(listOf(waiting))
        assertEquals(1, join())
        val kept = episodes(a).first()
        assertEquals(waiting, kept.id)
        assertFalse(kept.played)
        assertEquals(60_000L, kept.positionMs)
    }

    @Test fun `a show never moves to a directory's address that stopped earlier`() = runBlocking {
        feeds[mine] = rss(items(11), guid = id)
        feeds[apple] = rss(items(7, daysAgo = 40), guid = id)
        val here = repository.follow(mine)
        // Another directory knows of newer episodes, at an address of its own.
        assertEquals(here, tap(listing(guid = id, newestAt = 1), listing("https://index.example.com/feed", guid = id, newestAt = System.currentTimeMillis() + 30 * 86_400_000L)))
        assertEquals(mine, show(here).feedUrl)
        // Its own can't be read just now, and hasn't been for long.
        val own = feeds.remove(mine)!!
        db.shows().setRefreshedAt(here, 1)
        tap(listing(guid = id, newestAt = 1))
        assertEquals(mine, show(here).feedUrl)
        assertEquals((7..11).map { "e$it" }.toSet(), episodes(here).map { it.guid }.toSet())
        feeds[mine] = own
        repository.refresh(here)
        assertEquals(5, episodes(here).size)
    }

    @Test fun `a feed behind the publisher's own address stays at that`() = runBlocking {
        val own = "https://publisher.example.com/feed"
        feeds[mine] = rss(items(9), extra = "<itunes:new-feed-url>$own</itunes:new-feed-url>")
        redirects[own] = 301 to mine
        val here = repository.follow(mine)
        repeat(4) {
            repository.refresh(here)
            assertEquals(own, show(here).feedUrl)
        }
    }

    @Test fun `a permanent redirect moves a show, a temporary one doesn't`() = runBlocking {
        val new = "https://new.example.com/feed"
        feeds[mine] = rss(items(9))
        val here = repository.follow(mine)
        feeds[new] = rss(items(9))
        redirects[mine] = 302 to new
        repository.refresh(here)
        assertEquals(mine, show(here).feedUrl)
        val between = "https://between.example.com/feed"
        redirects[mine] = 301 to between
        redirects[between] = 302 to new
        repository.refresh(here)
        assertEquals("One step is temporary", mine, show(here).feedUrl)
        redirects[between] = 308 to new
        repository.refresh(here)
        assertEquals(new, show(here).feedUrl)
        assertEquals(here, repository.follow(mine))
        assertEquals(5, episodes(here).size)
    }

    @Test fun `a redirect to something else doesn't take over a show's address`() = runBlocking {
        feeds[mine] = rss(items(9))
        val here = repository.follow(mine)
        val new = "https://new.example.com/feed"
        feeds[new] = rss(listOf(Item(1, 100, "z")), title = "Domain for sale")
        redirects[mine] = 301 to new
        repository.refresh(here)
        assertEquals(mine, show(here).feedUrl)
    }

    @Test fun `a new show is stored where its address sends on to for good`() = runBlocking {
        feeds[apple] = rss(items(9))
        redirects[mine] = 301 to apple
        val here = repository.follow(mine)
        assertEquals(apple, show(here).feedUrl)
        assertEquals(here, tap(listing()))
        assertEquals(here, repository.follow(mine))
        assertEquals(1, db.shows().count())
    }

    @Test fun `a show whose address has died moves to the one that works when you open it`() = runBlocking {
        feeds[mine] = rss(items(9, daysAgo = 30), guid = id)
        val here = repository.follow(mine)
        repository.finish(episodes(here).first().id)
        feeds.remove(mine)
        db.shows().setRefreshedAt(here, 1)
        feeds[apple] = rss(items(11, daysAgo = 28), guid = id)
        assertEquals(here, tap(listing(guid = id, newestAt = System.currentTimeMillis())))
        assertEquals(apple, show(here).feedUrl)
        assertEquals(here, repository.follow(mine))
        assertTrue(episodes(here).first { it.guid == "e9" }.played)
        assertTrue(episodes(here).any { it.guid == "e11" })
    }

    @Test fun `a show that keeps up stays at its own address`() = runBlocking {
        feeds[mine] = rss(items(9, daysAgo = 3), guid = id)
        feeds[apple] = rss(items(10), guid = id)
        val here = repository.follow(mine)
        assertEquals(here, tap(listing(guid = id, newestAt = System.currentTimeMillis())))
        assertEquals(mine, show(here).feedUrl)
        // Behind, but only because it hasn't been checked.
        db.shows().setRefreshedAt(here, 1)
        assertEquals(here, tap(listing(guid = id, newestAt = System.currentTimeMillis())))
        assertEquals(mine, show(here).feedUrl)
    }

    @Test fun `the publisher can still name an address a directory gave first`() = runBlocking {
        feeds[mine] = rss(items(9), guid = id)
        val here = repository.follow(mine)
        tap(listing(guid = id))
        feeds[apple] = rss(items(9), guid = id)
        feeds[mine] = rss(items(9), guid = id, extra = "<itunes:new-feed-url>$apple</itunes:new-feed-url>")
        repository.refresh(here)
        assertEquals(apple, show(here).feedUrl)
    }

    @Test fun `following a show again changes nothing`() = runBlocking {
        feeds[mine] = rss(items(9))
        val here = repository.follow(mine)
        val before = show(here)
        repository.follow(here)
        assertEquals(before, show(here))
    }

    @Test fun `joining keeps what you did with either copy`() = runBlocking {
        val (a, b) = twice(rss(items(9, daysAgo = 1, count = 6)), rss(items(10, count = 7)))
        val (mineBy, appleBy) = listOf(a, b).map { show -> episodes(show).associateBy { it.guid } }
        repository.savePosition(mineBy.getValue("e9").id, 60_000)
        repository.savePosition(appleBy.getValue("e9").id, 90_000)
        repository.finish(appleBy.getValue("e8").id)
        repository.setSaved(mineBy.getValue("e7").id, true)
        db.episodes().setDownloaded(appleBy.getValue("e6").id, 5L, 100L, false)
        db.transcripts().upsert(TranscriptEntity(appleBy.getValue("e5").id, TranscriptEntity.SOURCE_DEVICE, timed = true, createdAt = 1))
        db.transcripts().insertLines(listOf(TranscriptLineEntity(appleBy.getValue("e5").id, 0, 0, 1, null, "Hello")))
        db.chapters().replace(appleBy.getValue("e5").id, listOf(ChapterEntity(appleBy.getValue("e5").id, 0, "Start", null, null)))
        db.stats().insert(ListenSessionEntity(playedAt = 1, showId = b, feedUrl = apple, showTitle = "Harbor Lights", episodeId = appleBy.getValue("e8").id,
            episodeGuid = "e8", episodeTitle = "Episode 8", msPlayed = 5, trimmedMs = 0, adsSkippedMs = 0))
        repository.setNotifyNew(b, true)
        val queued = listOf(appleBy.getValue("e4").id, mineBy.getValue("e5").id)
        settings.setQueue(queued)

        assertEquals(1, join())
        val show = db.shows().followedNow().single()
        assertEquals(1, db.shows().count())
        assertEquals("The one followed first", a, show.id)
        assertEquals("Where the newer episodes are", apple, show.feedUrl)
        assertEquals(mine, show.formerUrls)
        assertTrue(show.notifyNew)
        val all = episodes(a).associateBy { it.guid }
        assertEquals((4..10).map { "e$it" }.toSet(), all.keys)
        assertEquals(90_000L, all.getValue("e9").positionMs)
        assertTrue(all.getValue("e8").played)
        assertTrue(all.getValue("e7").isSaved)
        assertTrue(all.getValue("e6").isDownloaded)
        assertEquals("Hello", db.transcripts().linesNow(all.getValue("e5").id).single().text)
        assertEquals("Start", repository.chapters(all.getValue("e5").id).first().single().title)
        assertEquals("Up Next still finds them", queued, listOf("e4", "e5").map { all.getValue(it).id })
        val listen = db.stats().allNow().single()
        assertEquals(listOf(a, all.getValue("e8").id), listOf(listen.showId, listen.episodeId))

        assertEquals("Again changes nothing", 0, join())
        repository.refresh(a)
        assertEquals(all.keys, episodes(a).map { it.guid }.toSet())
        assertTrue(episodes(a).first { it.guid == "e8" }.played)
        assertEquals(a, repository.follow(mine))
    }

    @Test fun `episodes with other ids are paired by when they came out and their file`() = runBlocking {
        val (a, b) = twice(rss(items(9)), rss(items(9, guid = "host2/")))
        repository.finish(episodes(b).first().id)
        assertEquals(1, join())
        assertEquals(5, episodes(a).size)
        assertTrue(episodes(a).first().played)
    }

    @Test fun `copies that are both in use wait`() = runBlocking {
        val (a, b) = twice(rss(items(9)), rss(items(9)))
        val both = listOf(episodes(a), episodes(b)).map { it.first().id }
        settings.setLastEpisodeId(both[0])
        assertEquals(0, join(setOf(both[1])))
        assertEquals(2, db.shows().followedNow().size)
        assertEquals(1, join())
        assertEquals(both[0], episodes(a).first().id)
    }

    @Test fun `what's in the player goes on from its own place`() = runBlocking {
        val (a, b) = twice(rss(items(9)), rss(items(9)))
        repository.finish(episodes(a).first().id)
        val playing = episodes(b).first().id
        repository.savePosition(playing, 2_400_000)
        settings.setLastEpisodeId(playing)
        assertEquals(1, join())
        val kept = episodes(a).first()
        assertEquals(playing, kept.id)
        assertFalse(kept.played)
        assertEquals(2_400_000L, kept.positionMs)
    }

    @Test fun `a finished transcript wins from one that was given up`() = runBlocking {
        val (a, b) = twice(rss(items(9)), rss(items(9)))
        val (done, given) = listOf(a, b).map { episodes(it).first().id }
        for ((episode, text) in listOf(done to "All of it", given to "Some")) {
            db.transcripts().upsert(TranscriptEntity(episode, TranscriptEntity.SOURCE_DEVICE, timed = true, complete = episode == done, createdAt = 1))
            db.transcripts().insertLines(listOf(TranscriptLineEntity(episode, 0, 0, 1, null, text)))
        }
        settings.setLastEpisodeId(given)
        assertEquals(1, join())
        assertEquals(given, episodes(a).first().id)
        assertTrue(db.transcripts().transcriptNow(given)!!.complete)
        assertEquals("All of it", db.transcripts().linesNow(given).single().text)
    }

    @Test fun `it says where episodes went, with the ids of the feed that's read from now on`() = runBlocking {
        val (a, b) = twice(rss(items(9, daysAgo = 1)), rss(items(10, count = 6, guid = "new/")))
        val new = episodes(b).associateBy { it.guid }
        val moved = duplicates.join { emptySet() }
        val all = episodes(a)
        assertEquals((5..10).map { "new/$it" }.toSet(), all.map { it.guid }.toSet())
        assertEquals(all.first { it.guid == "new/9" }.id, moved[new.getValue("new/9").id])
        assertNull("It only moved along", moved[new.getValue("new/10").id])
    }

    @Test fun `a backup with both copies brings back what you did with each, to be joined after`() = runBlocking {
        val (a, b) = twice(rss(items(9)), rss(items(9, guid = "host2/")))
        repository.finish(episodes(a)[0].id)
        repository.finish(episodes(b)[1].id)
        repository.setNotifyNew(a, true)
        val backup = Backup(ApplicationProvider.getApplicationContext(), db, repository, settings, ListeningStats(db))
        val file = backup.collect()
        db.clearAllTables()
        assertEquals(0, backup.restore(file).missingEpisodes)
        assertEquals(2, db.shows().followedNow().size)
        assertEquals(1, join())
        val show = db.shows().followedNow().single()
        assertTrue(show.notifyNew)
        assertEquals(listOf(true, true, false, false, false), episodes(show.id).map { it.played })
    }

    @Test fun `a download that waits is known in a process that just started`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManager.initialize(context, Configuration.Builder().build())
        val (a, b) = twice(rss(items(9)), rss(items(9)))
        downloads.enqueue(episodes(b).first().id)
        await { WorkManager.getInstance(context).getWorkInfosByTagFlow(DownloadRepository.TAG_DOWNLOAD).first().isNotEmpty() }
        val fresh = DownloadRepository(context, db.episodes(), db.shows(), EpisodeAudio(context, OkHttpClient()), settings, scope)
        val waiting = episodes(b).first().id
        assertEquals(setOf(waiting), fresh.underway())
        assertTrue("Not while the app is on screen, as it is in tests", duplicates.tryJoin().isEmpty())
        duplicates.join(fresh::underway)
        assertEquals(waiting, episodes(a).first().id)
    }

    private suspend fun await(check: suspend () -> Boolean) = withTimeout(10_000) { while (!check()) delay(20) }

    @Test fun `copies whose ids mean different episodes stay apart`() = runBlocking {
        val (_, _) = twice(rss(items(9, guid = "n"), guid = id),
            rss(listOf(Item(50, 0, "n5", "files2.example", "Something else"), Item(8, 1, "k8")), guid = id))
        assertEquals(0, join())
        assertEquals(2, db.shows().followedNow().size)
    }

    @Test fun `shows only looked at aren't joined with each other`() = runBlocking {
        val (a, b) = twice(rss(items(9)), rss(items(9)))
        repository.unfollow(a)
        repository.unfollow(b)
        assertEquals(0, join())
        repository.follow(b)
        assertEquals(1, join())
        assertEquals(b, db.shows().followedNow().single().id)
    }
}
