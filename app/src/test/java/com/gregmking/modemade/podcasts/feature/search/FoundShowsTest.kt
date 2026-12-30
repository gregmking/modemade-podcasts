package com.gregmking.modemade.podcasts.feature.search

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.data.search.ChartCovers
import com.gregmking.modemade.podcasts.data.search.FakeWeb
import com.gregmking.modemade.podcasts.data.search.PodcastIndex
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FoundShowsTest {
    @get:Rule val folder = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var db: EarnestDatabase
    private lateinit var repository: PodcastRepository
    private lateinit var vm: FoundShowsViewModel
    private val events = CopyOnWriteArrayList<ShowEvent>()
    private val slow = CountDownLatch(1)
    @Volatile private var titles = listOf("Monday")
    @Volatile private var offline = false

    private val web = FakeWeb { url ->
        if ("slow" in url) slow.await(10, TimeUnit.SECONDS)
        if (offline) 500 to "" else 200 to feed(url)
    }

    /** The later in the list, the newer. */
    private fun feed(url: String) = """<?xml version="1.0"?><rss version="2.0"><channel><title>$url</title>""" + titles.mapIndexed { i, title ->
        """<item><title>$title</title><guid>$url$title</guid><pubDate>0${i + 1} Jun 2026 10:00:00 GMT</pubDate><enclosure url="$url/$title.mp3" type="audio/mpeg" length="1"/></item>"""
    }.joinToString("") + "</channel></rss>"

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EarnestDatabase::class.java).allowMainThreadQueries().build()
        repository = PodcastRepository(db, web.client)
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("s.preferences_pb") }, scope)
        val downloads = DownloadRepository(context, db.episodes(), db.shows(), EpisodeAudio(context, web.client), settings, scope)
        vm = FoundShowsViewModel(repository, ChartCovers(PodcastIndex(web.client), folder.root.resolve("covers.json")), downloads)
        scope.launch { vm.eventFlow.collect { events += it } }
    }

    @After fun tearDown() { slow.countDown(); scope.cancel(); db.close() }

    private fun await(what: String, check: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (check()) return
            Thread.sleep(10)
        }
        error("Never happened: $what")
    }

    private fun open(url: String): Long {
        vm.start(url, ShowTask.Open)
        await("$url opens") { events.isNotEmpty() && vm.busy.value.isEmpty() }
        return (events.removeAt(0) as ShowEvent.Open).showId
    }

    private fun playLatest(url: String): String {
        vm.start(url, ShowTask.PlayLatest)
        await("$url plays") { events.isNotEmpty() && vm.busy.value.isEmpty() }
        val id = (events.removeAt(0) as ShowEvent.Play).episodeId
        return runBlocking { repository.episode(id).first()!!.title }
    }

    @Test fun `Latest reads a show again that was opened long ago`() {
        val url = "https://a.example/feed"
        val id = open(url)
        titles = listOf("Monday", "Friday")
        assertEquals("Just read, so not asked for again", "Monday", playLatest(url))
        runBlocking { db.shows().setRefreshedAt(id, 1) }
        assertEquals("Friday", playLatest(url))
    }

    @Test fun `Latest plays what is here without a connection`() {
        val url = "https://a.example/feed"
        val id = open(url)
        runBlocking { db.shows().setRefreshedAt(id, 1) }
        offline = true
        assertEquals("Monday", playLatest(url))
    }

    @Test fun `a show still loading doesn't open once you went elsewhere`() {
        vm.start("https://slow.example/feed", ShowTask.Open)
        await("it loads") { vm.busy.value.isNotEmpty() }
        vm.moveOn()
        slow.countDown()
        await("it's done") { vm.busy.value.isEmpty() }
        assertTrue(events.isEmpty())
    }

    @Test fun `only the show opened last opens`() {
        vm.start("https://slow.example/feed", ShowTask.Open)
        vm.start("https://a.example/feed", ShowTask.Open)
        await("the quick one opens") { events.size == 1 }
        slow.countDown()
        await("both are done") { vm.busy.value.isEmpty() }
        assertEquals(1, events.size)
    }

    @Test fun `following goes on after you went elsewhere`() {
        vm.start("https://slow.example/feed", ShowTask.Follow)
        vm.moveOn()
        slow.countDown()
        await("it's followed") { runBlocking { repository.followedFeedUrls().first() }.isNotEmpty() }
    }
}
