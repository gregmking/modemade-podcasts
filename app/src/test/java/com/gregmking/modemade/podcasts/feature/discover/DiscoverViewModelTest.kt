package com.gregmking.modemade.podcasts.feature.discover

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.search.AppleCharts
import com.gregmking.modemade.podcasts.data.search.ChartShows
import com.gregmking.modemade.podcasts.data.search.DiscoverRepository
import com.gregmking.modemade.podcasts.data.search.FakeWeb
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.PodcastIndex
import com.gregmking.modemade.podcasts.data.search.chartJson
import com.gregmking.modemade.podcasts.data.search.lookupJson
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class DiscoverViewModelTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var db: EarnestDatabase
    private var topFails = false
    private var categoryFails = false
    private val web = FakeWeb { url ->
        val category = "genre=" in url
        when {
            category && categoryFails || !category && topFails && "/lookup" !in url -> 500 to ""
            "/lookup" in url -> 200 to lookupJson(1, 2, 3, 4, 5)
            else -> 200 to chartJson(1, 2, 3, 4, 5)
        }
    }

    private fun repository() = DiscoverRepository(AppleCharts(web.client, folder.root, System::currentTimeMillis), PodcastIndex(web.client), PodcastRepository(db, web.client), ChartShows(PodcastIndex(web.client), folder.root.resolve("shows.json")))

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), EarnestDatabase::class.java).allowMainThreadQueries().build()
        runBlocking {
            db.shows().insert(ShowEntity(feedUrl = "https://a.example/feed", title = "Field Notes", author = null, description = null, imageUrl = null, link = null,
                categories = "Science", followed = true, followedAt = 1, etag = null, lastModified = null, refreshedAt = 1))
        }
    }

    @After fun tearDown() = db.close()

    private fun await(what: String, check: () -> Boolean) {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idle()
            if (check()) return
            Thread.sleep(10)
        }
        error("Never happened: $what")
    }

    @Test fun `one part that fails leaves the others alone, and trying again brings it back`() {
        topFails = true
        val vm = DiscoverViewModel(repository())
        vm.refresh()
        await("top fails") { vm.top.value == Section.Failed }
        await("suggestions load") { vm.suggestions.value.orNull()?.because == "Field Notes" }
        topFails = false
        await("done") { vm.refresh(); vm.top.value is Section.Ready }
        assertEquals(5, vm.top.value.orNull()?.size)
    }

    @Test fun `trying the chart again doesn't wait for the other parts`() {
        val slow = CountDownLatch(1)
        val charts = AtomicInteger()
        val stuck = FakeWeb { url ->
            when {
                "genre=" in url -> { slow.await(10, TimeUnit.SECONDS); 200 to chartJson(1, 2, 3) }
                "/lookup" in url -> 200 to lookupJson(1, 2, 3)
                else -> if (charts.getAndIncrement() == 0) 500 to "" else 200 to chartJson(1, 2, 3)
            }
        }
        val vm = DiscoverViewModel(DiscoverRepository(AppleCharts(stuck.client, folder.root, System::currentTimeMillis), PodcastIndex(stuck.client), PodcastRepository(db, stuck.client), ChartShows(PodcastIndex(stuck.client), folder.root.resolve("shows.json"))))
        vm.refresh()
        await("top fails") { vm.top.value == Section.Failed }
        await("suggestions are asked for") { stuck.asked.any { "genre=" in it } }
        vm.refresh()
        await("top loads") { vm.top.value is Section.Ready }
        assertEquals(Section.Loading, vm.suggestions.value)
        slow.countDown()
        await("suggestions load") { vm.suggestions.value is Section.Ready }
    }

    @Test fun `a list that fails can be asked for again`() {
        categoryFails = true
        val vm = ShowListViewModel(repository())
        vm.show(ShowSource.Chart(PodcastCategory.Science))
        await("fails") { vm.shows.value == Section.Failed }
        categoryFails = false
        vm.retry()
        await("loads") { vm.shows.value.orNull()?.size == 5 }
    }
}
