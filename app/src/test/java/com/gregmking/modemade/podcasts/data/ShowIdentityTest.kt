package com.gregmking.modemade.podcasts.data

import com.gregmking.modemade.podcasts.data.db.EpisodeMark
import com.gregmking.modemade.podcasts.data.db.ShowIds
import com.gregmking.modemade.podcasts.data.search.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowIdentityTest {
    private fun show(id: Long, url: String, title: String = "Harbor Lights", former: String? = null, guid: String? = null, apple: Long? = null, private: Boolean? = false) =
        ShowIds(id, url, former, title, guid, apple, private, followed = true)

    private fun listing(url: String, title: String = "Harbor Lights", guid: String? = null, apple: Long? = null, former: String? = null) =
        SearchResult(url, title, null, null, null, null, appleId = apple, guid = guid, formerUrl = former)

    private fun marks(count: Int, host: String = "files.example", from: Int = 0) = (from until from + count).map { EpisodeMark("g$it", 1_000L * (it + 1), "https://$host/$it.mp3") }

    @Test fun `an address is enough, also an earlier one, however it's written`() {
        val lookup = ShowLookup(listOf(show(1, "https://a.example/feed", former = "https://old.example/feed\nhttps://older.example/feed")))
        assertEquals(1L, lookup.find(listing("http://www.a.example/feed/", title = "Another name")))
        assertEquals(1L, lookup.find(listing("https://older.example/feed", title = "Another name")))
        assertNull(lookup.find(listing("https://b.example/feed")))
    }

    @Test fun `an id counts only with the same name`() {
        val lookup = ShowLookup(listOf(show(1, "https://a.example/feed", guid = "id-1", apple = 7)))
        assertEquals(1L, lookup.find(listing("https://b.example/feed", title = "Hárbor lights!", guid = "ID-1")))
        assertEquals(1L, lookup.find(listing("https://b.example/feed", apple = 7)))
        assertEquals(1L, lookup.find(listing("https://b.example/feed", former = "http://a.example/feed")))
        assertNull(lookup.find(listing("https://b.example/feed", title = "Harbor Lights Daily", guid = "id-1", apple = 7)))
        assertNull("A name alone never is", lookup.find(listing("https://b.example/feed", apple = 8, guid = "id-2")))
    }

    @Test fun `a feed without an id has the one directories make from its address`() {
        // The standard's own example.
        assertEquals("9b024349-ccf0-5f69-a609-6b82873eab3c", feedGuid("https://podnews.net/rss/"))
        val lookup = ShowLookup(listOf(show(1, "https://new.example/feed", former = "https://podnews.net/rss")))
        assertEquals(1L, lookup.find(listing("https://b.example/feed", guid = "9b024349-ccf0-5f69-a609-6b82873eab3c")))
    }

    @Test fun `what Podcast Index says about a chart show finds the one you follow`() {
        val lookup = ShowLookup(listOf(show(1, "https://a.example/feed")))
        val apple = listing("https://apple.example/feed", apple = 7)
        assertNull(lookup.find(apple))
        assertEquals(1L, lookup.find(apple, listing("https://a.example/feed", apple = 7)))
    }

    @Test fun `a private feed, or one not read yet, is only itself`() {
        for (private in listOf(true, null)) {
            val lookup = ShowLookup(listOf(show(1, "https://paid.example/feed", guid = "id-1", apple = 7, private = private)))
            assertNull(lookup.find(listing("https://a.example/feed", guid = "id-1", apple = 7)))
            assertEquals(1L, lookup.find(listing("https://paid.example/feed")))
        }
    }

    @Test fun `private addresses are told from public ones`() {
        for (url in listOf(
            "https://www.patreon.com/rss/show?auth=abc", "https://feeds.npr.org/510289/podcast.xml?uid=1", "https://show.supercast.tech/feeds/abc",
            "https://acme.supportingcast.fm/content/eyJ.rss", "https://access.acast.com/rss/show/abc", "https://example.com/feed?a=1&token=x",
        )) assertTrue(url, isPrivateAddress(url))
        for (url in listOf(
            "https://feeds.simplecast.com/54nAGcIl", "https://access.acast.com/show/default", "https://feeds.npr.org/510289/podcast.xml",
            "https://example.com/?feed=podcast", "https://anchor.fm/s/abc/podcast/rss",
        )) assertFalse(url, isPrivateAddress(url))
    }

    @Test fun `the same episodes with the same files are one show`() {
        assertTrue("One keeps only its latest", haveSameEpisodes(marks(100), marks(5, from = 95)))
        assertTrue("One stopped earlier", haveSameEpisodes(marks(60), marks(100)))
        assertTrue("Counted on the way", haveSameEpisodes(marks(20), marks(20, host = "counter.example/track/files.example")))
        assertTrue("One of twenty differs", haveSameEpisodes(marks(20), marks(19)  + EpisodeMark("x", 20_000L, "https://other.example/x.mp3")))
        assertFalse("A version without ads", haveSameEpisodes(marks(20), marks(20, host = "adfree.example")))
        assertFalse("One that only asks for it differently", haveSameEpisodes(marks(20), marks(20).map { it.copy(audioUrl = it.audioUrl + "?feed=paid") }))
        assertFalse("One has more", haveSameEpisodes(marks(20), marks(20).filterIndexed { i, _ -> i % 3 != 0 }))
        assertFalse("Never at the same time", haveSameEpisodes(marks(5), marks(5, from = 50)))
        assertFalse(haveSameEpisodes(marks(5), emptyList()))
        assertFalse("Without dates", haveSameEpisodes(marks(5).map { it.copy(publishedAt = 0) }, marks(5).map { it.copy(publishedAt = 0) }))
    }

    @Test fun `counting services aren't part of a file's address`() {
        assertEquals("files.example/show/1.mp3?x=1", audioKey("https://counter.example/track/pod.example/e/files.example/show/1.mp3?x=1#t"))
        assertEquals("files.example/show/1.mp3", audioKey("http://files.example/show/1.mp3"))
    }
}
