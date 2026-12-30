package com.gregmking.modemade.podcasts.data.search

import kotlinx.coroutines.runBlocking
import okhttp3.Headers.Companion.toHeaders
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

/** Answers every request from [answer] without reaching the network, and keeps their addresses in [asked]. */
internal class FakeWeb(private val headers: Map<String, String> = emptyMap(), private val answer: (String) -> Pair<Int, String>) {
    val asked = java.util.concurrent.CopyOnWriteArrayList<String>()
    val client: OkHttpClient = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
        val url = chain.request().url.toString()
        asked += url
        val (code, body) = answer(url)
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("").headers(headers.toHeaders())
            .body(body.toResponseBody("text/javascript".toMediaType())).build()
    }).build()
}

internal fun chartJson(vararg ids: Long) = """{"feed":{"entry":[${ids.joinToString(",", transform = ::entryJson)}]}}"""
private fun entryJson(id: Long) = """{"im:name":{"label":"Show $id"},"id":{"label":"x","attributes":{"im:id":"$id"}}}"""
internal fun lookupJson(vararg ids: Long) = """{"resultCount":${ids.size},"results":[${ids.joinToString(",", transform = ::showJson)}]}"""
private fun showJson(id: Long) = """{"kind":"podcast","collectionId":$id,"collectionName":"Show $id","artistName":"Maker $id",
    "feedUrl":"https://example.com/$id","primaryGenreName":"Daily News","releaseDate":"2026-12-29T10:45:00Z","trackCount":12}"""

class AppleChartsTest {
    @get:Rule val folder = TemporaryFolder()
    private var now = 1_000_000_000L
    private var online = true

    private fun web(chart: String, lookup: String) = FakeWeb { url ->
        if (!online) throw IOException("offline")
        200 to if ("/lookup" in url) lookup else chart
    }

    private fun charts(web: FakeWeb) = AppleCharts(web.client, folder.root) { now }

    @Test fun `shows keep the order of the chart and need a feed address`() = runBlocking {
        val noFeed = """{"collectionId":3,"collectionName":"No feed","artistName":"Someone"}"""
        val web = web(chartJson(2, 3, 1), lookupJson(1, 2).replace("\"results\":[", "\"results\":[$noFeed,"))
        val shows = charts(web).chart("US", 1489)
        assertEquals(listOf(2L, 1L), shows.map { it.appleId })
        assertEquals("https://example.com/2", shows[0].feedUrl)
        assertEquals("Maker 2", shows[0].author)
        assertEquals("Daily News", shows[0].category)
        assertEquals(12, shows[0].episodeCount)
        assertEquals(java.time.Instant.parse("2026-12-29T10:45:00Z").toEpochMilli(), shows[0].newestAt)
        assertNull("Apple's artwork is not used", shows[0].imageUrl)
        assertEquals("https://itunes.apple.com/us/rss/toppodcasts/limit=50/genre=1489/json", web.asked[0])
        assertEquals(2, web.asked.size)
    }

    @Test fun `a chart may have one show, or none`() = runBlocking {
        val one = """{"feed":{"entry":{"id":{"attributes":{"im:id":"7"}}}}}"""
        assertEquals(listOf("Show 7"), charts(web(one, lookupJson(7))).chart("mt").map { it.title })
        val none = web("""{"feed":{"title":{"label":"x"}}}""", lookupJson())
        assertEquals(emptyList<SearchResult>(), charts(none).chart("sm"))
        assertEquals("Nothing to look up", 1, none.asked.size)
    }

    @Test fun `a country without a store has an empty chart, not a failure`() = runBlocking {
        assertTrue(charts(FakeWeb { 400 to "" }).chart("cu").isEmpty())
    }

    @Test fun `an answer that is too long is refused`() {
        val web = web(" ".repeat(2 * 1024 * 1024 + 1), "")
        assertThrows(IOException::class.java) { runBlocking { charts(web).chart("us") } }
    }

    @Test fun `a chart is kept for a day, and longer when it cannot be renewed`() = runBlocking {
        val web = web(chartJson(1), lookupJson(1))
        charts(web).chart("us")
        now += 23 * 60 * 60 * 1000L
        assertEquals(1, charts(web).chart("us").size)
        assertEquals(2, web.asked.size)
        now += 2 * 60 * 60 * 1000L
        online = false
        assertEquals("The last chart is still there offline", listOf("Show 1"), charts(web).chart("us").map { it.title })
        online = true
        charts(web).chart("us")
        assertEquals(5, web.asked.size)
    }

    @Test fun `offline without a kept chart fails`() {
        online = false
        assertThrows(IOException::class.java) { runBlocking { charts(web("", "")).chart("us") } }
    }

    @Test fun `a damaged kept chart is asked for again`() = runBlocking {
        folder.root.resolve("us.json").writeText("{\"savedAt\":")
        assertEquals(1, charts(web(chartJson(1), lookupJson(1))).chart("us").size)
    }

    @Test fun `every category and topic has its own number`() {
        assertEquals(19, PodcastCategory.entries.size)
        val numbers = PodcastCategory.entries.map { it.number } + PodcastTopic.entries.map { it.number }
        assertEquals(numbers.size, numbers.distinct().size)
        assertEquals("Each topic is in one category", PodcastTopic.entries, PodcastCategory.entries.flatMap { it.topics })
    }

    @Test fun `categories are known by the names feeds and Podcast Index use`() {
        assertEquals(PodcastCategory.SocietyCulture, PodcastCategory.named("Society & Culture"))
        assertEquals(PodcastCategory.SocietyCulture, PodcastCategory.named("culture"))
        assertEquals(PodcastCategory.TVFilm, PodcastCategory.named(" TV & Film "))
        assertEquals(PodcastCategory.TVFilm, PodcastCategory.named("Film"))
        assertNull(PodcastCategory.named("Bitcoin"))
        for (category in PodcastCategory.entries) assertEquals(category, PodcastCategory.named(category.title))
    }
}
