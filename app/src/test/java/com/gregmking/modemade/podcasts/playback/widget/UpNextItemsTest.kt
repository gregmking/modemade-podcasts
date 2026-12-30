package com.gregmking.modemade.podcasts.playback.widget

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What Up next shows, from the saved queue and the library. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class UpNextItemsTest {
    @get:Rule val folder = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var db: EarnestDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var repository: PodcastRepository
    private lateinit var ids: List<Long>

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), EarnestDatabase::class.java).build()
        repository = PodcastRepository(db, OkHttpClient())
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("s.preferences_pb") }, scope)
        val show = db.shows().insert(ShowEntity(feedUrl = "https://a.example/feed", title = "Field Notes", author = null, description = null, imageUrl = null, link = null, categories = "", followed = true, followedAt = 1L, etag = null, lastModified = null, refreshedAt = 0L))
        ids = db.episodes().insert(listOf("One", "Two", "Three", "Four", "Five").mapIndexed { at, title ->
            EpisodeEntity(showId = show, guid = title, title = title, description = null, publishedAt = at.toLong(), durationMs = 600_000L, audioUrl = "https://a.example/$title.mp3",
                audioType = null, audioBytes = null, imageUrl = null, link = null, season = null, number = null, type = null, chaptersUrl = null)
        })
    }

    @After fun tearDown() { scope.cancel(); db.close() }

    private fun shows(vararg titles: String) = runBlocking {
        assertEquals(titles.toList(), withTimeout(10_000) { UpNextWidget.items(settings, repository).first { items -> items.map { it.title } == titles.toList() } }.map { it.title })
    }

    @Test fun `the three after the one in the player, in the queue's order`() = runBlocking {
        shows()
        settings.setQueue(listOf(ids[4], ids[0], ids[3], ids[1], ids[2]))
        settings.setLastEpisodeId(ids[4])
        shows("One", "Four", "Two")
        settings.setLastEpisodeId(ids[1])
        shows("Three")
    }

    @Test fun `it follows what's played and how much is left`() = runBlocking {
        settings.setQueue(ids)
        settings.setLastEpisodeId(ids[0])
        shows("Two", "Three", "Four")
        val changes = UpNextWidget.items(settings, repository)
        db.episodes().setPlayed(ids[1], true, 5L)
        shows("Three", "Four", "Five")
        db.episodes().keepPosition(ids[2], 240_000L)
        assertEquals(360_000L, withTimeout(10_000) { changes.first { it.first().leftMs != 600_000L } }.first().leftMs)
    }
}
