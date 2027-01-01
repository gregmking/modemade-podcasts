package com.gregmking.modemade.podcasts.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.feed.FeedParser
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fetch through the real HTTP/OkHttp path (including transparent gzip decoding). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FeedBoundsTest {
    private lateinit var server: HttpServer
    private lateinit var db: EarnestDatabase
    private lateinit var repository: PodcastRepository
    private lateinit var url: String

    private data class Reply(
        val xml: String,
        val etag: String,
        val padding: Int = 0,
        val chunked: Boolean = false,
        val gzip: Boolean = false,
    )

    @Volatile private var reply = Reply(rss("Original", listOf("first", "second")), "\"original\"")
    @Volatile private var requestedEtag: String? = null
    @Volatile private var requestedLastModified: String? = null

    @Before fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/", ::answer)
            start()
        }
        url = "http://127.0.0.1:${server.address.port}/feed"
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), EarnestDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = PodcastRepository(db, OkHttpClient())
    }

    @After fun tearDown() {
        server.stop(0)
        db.close()
    }

    private fun answer(exchange: HttpExchange) {
        try {
            val response = reply
            requestedEtag = exchange.requestHeaders.getFirst("If-None-Match")
            requestedLastModified = exchange.requestHeaders.getFirst("If-Modified-Since")
            exchange.responseHeaders.add("Content-Type", "application/rss+xml; charset=utf-8")
            exchange.responseHeaders.add("ETag", response.etag)
            exchange.responseHeaders.add("Last-Modified", if (response.etag == "\"original\"") ORIGINAL_DATE else REPLACEMENT_DATE)
            if (response.gzip) exchange.responseHeaders.add("Content-Encoding", "gzip")
            val xml = response.xml.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(200, if (response.chunked || response.gzip) 0L else xml.size.toLong() + response.padding)
            val out = if (response.gzip) GZIPOutputStream(exchange.responseBody) else exchange.responseBody
            out.use {
                it.write(xml)
                val spaces = ByteArray(8192) { ' '.code.toByte() }
                var left = response.padding
                while (left > 0) {
                    val count = minOf(left, spaces.size)
                    it.write(spaces, 0, count)
                    left -= count
                }
            }
        } catch (_: IOException) {
            // An over-limit response may be closed early by the client.
        } finally {
            exchange.close()
        }
    }

    private fun rss(title: String, guids: List<String>): String =
        "<rss><channel><title>$title</title>" +
            guids.joinToString("") { guid ->
                """<item><title>$guid</title><guid>$guid</guid><enclosure url="https://example.com/$guid.mp3" type="audio/mpeg"/></item>"""
            } + "</channel></rss>"

    private suspend fun oversizedRefresh(chunked: Boolean = false, gzip: Boolean = false) {
        val showId = repository.follow(url)
        val first = repository.episodes(showId).first().first()
        repository.savePosition(first.id, 90_000)
        val beforeShow = db.shows().showNow(showId)!!
        val beforeEpisodes = repository.episodes(showId).first()
        reply = Reply(rss("Replacement", listOf("replacement")), "\"replacement\"", com.gregmking.modemade.web.FeedXml.MAX_BYTES, chunked, gzip)
        assertTrue(repository.refreshAll().allFailed)
        // A partial feed would delete unused old episodes and update these validators. Neither
        // must change, and listening state must remain intact.
        assertEquals(beforeShow, db.shows().showNow(showId))
        assertEquals(beforeEpisodes, repository.episodes(showId).first())
        assertEquals("\"original\"", requestedEtag)
        assertEquals(ORIGINAL_DATE, requestedLastModified)
    }

    @Test fun `oversized fixed length RSS fails without changing cached state`() = runBlocking {
        oversizedRefresh()
    }

    @Test fun `oversized chunked RSS fails without changing cached state`() = runBlocking {
        oversizedRefresh(chunked = true)
    }

    @Test fun `oversized gzip RSS fails after decoding without changing cached state`() = runBlocking {
        oversizedRefresh(gzip = true)
    }

    @Test fun `ordinary compressed and chunked RSS still refresh successfully`() = runBlocking {
        val showId = repository.follow(url)
        reply = Reply(rss("Larger archive", List(1_000) { "episode-$it" }), "\"updated\"", gzip = true)
        val refreshed = repository.refreshAll()
        assertEquals(0, refreshed.failed)
        assertEquals(1_000, repository.episodes(showId).first().size)
        reply = Reply(rss("Chunked archive", listOf("new")), "\"chunked\"", chunked = true)
        assertEquals(0, repository.refreshAll().failed)
        assertEquals("Chunked archive", db.shows().showNow(showId)!!.title)
        assertEquals(listOf("new"), repository.episodes(showId).first().map { it.guid })
    }

    private companion object {
        const val ORIGINAL_DATE = "Wed, 01 Jan 2025 00:00:00 GMT"
        const val REPLACEMENT_DATE = "Thu, 02 Jan 2025 00:00:00 GMT"
    }
}
