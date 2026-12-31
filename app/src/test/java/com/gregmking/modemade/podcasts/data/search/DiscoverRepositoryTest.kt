package com.gregmking.modemade.podcasts.data.search

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DiscoverRepositoryTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var db: EarnestDatabase
    private lateinit var discover: DiscoverRepository
    private var chart = longArrayOf(1, 2, 3, 4, 5)
    private val web = FakeWeb { url -> 200 to if ("/lookup" in url) lookupJson(*chart) else chartJson(*chart) }

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), EarnestDatabase::class.java).allowMainThreadQueries().build()
        discover = DiscoverRepository(AppleCharts(web.client, folder.root, System::currentTimeMillis), PodcastIndex(web.client), PodcastRepository(db, web.client), ChartShows(PodcastIndex(web.client), folder.root.resolve("shows.json")))
    }

    @After fun tearDown() = db.close()

    private suspend fun follow(title: String, categories: String, url: String = "https://private.example/$title", playedAt: Long? = null, followedAt: Long = 1) {
        val id = db.shows().insert(
            ShowEntity(
                feedUrl = url, title = title, author = null, description = null, imageUrl = null, link = null,
                categories = categories, followed = true, followedAt = followedAt, etag = null, lastModified = null, refreshedAt = 1,
            ),
        )
        db.episodes().insert(
            listOf(
                EpisodeEntity(
                    showId = id, guid = "a", title = "One", description = null, publishedAt = 1, durationMs = null,
                    audioUrl = "https://example.com/a.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null,
                    season = null, number = null, type = null, chaptersUrl = null, lastPlayedAt = playedAt,
                ),
            ),
        )
    }

    @Test fun `suggestions follow the show played last that has a category, and send only the category`() = runBlocking {
        follow("Older", "History", playedAt = 5)
        follow("Field Notes", "Unknown\nScience", playedAt = 10)
        follow("Uncategorised", "", playedAt = 20)
        val found = discover.suggestions(emptyList())!!
        assertEquals("Field Notes", found.because)
        assertEquals(PodcastCategory.Science, found.category)
        assertEquals(5, found.shows.size)
        assertEquals("https://itunes.apple.com/us/rss/toppodcasts/limit=50/genre=1533/json", web.asked[0])
        assertEquals(2, web.asked.size)
        assertTrue(web.asked.none { "Field" in it || "private.example" in it || "Notes" in it })
    }

    @Test fun `suggestions leave out what you follow and what is already shown`() = runBlocking {
        follow("Field Notes", "Science", url = "http://www.example.com/2/", playedAt = 10)
        val shown = SearchResult("https://example.com/4", "Show 4", null, null, null, null)
        assertEquals(listOf(1L, 3L, 5L), discover.suggestions(listOf(shown))!!.shows.map { it.appleId })
        val more = SearchResult("https://example.com/5", "Show 5", null, null, null, null)
        assertNull("Two are too few", discover.suggestions(listOf(shown, more)))
    }

    @Test fun `without follows there are no suggestions and nothing is asked`() = runBlocking {
        assertNull(discover.suggestions(emptyList()))
        assertTrue(web.asked.isEmpty())
    }

    @Test fun `categories you follow most come first, then the usual favorites`() = runBlocking {
        follow("A", "Science\nHistory")
        follow("B", "Science")
        follow("C", "TV & Film")
        val all = discover.categories().first()
        assertEquals(19, all.size)
        assertEquals(CategoryCount(PodcastCategory.Science, 2), all[0])
        assertEquals(listOf(PodcastCategory.History, PodcastCategory.TVFilm, PodcastCategory.News, PodcastCategory.Comedy), all.drop(1).take(4).map { it.category })
    }
}
