package com.gregmking.modemade.podcasts.data.search

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PodcastIndexTest {
    @Test fun readsSearchResults() {
        val body = """
            {"status":"true","count":3,"feeds":[
              {"id":1,"title":"Paper Trail","url":"https://example.com/feed","author":"June Ashby",
               "image":"https://example.com/a.jpg","artwork":"https://example.com/big.jpg",
               "categories":{"77":"History"},"episodeCount":142,"dead":0,"extra":"ignored"},
              {"id":2,"title":"Paper Trail","url":"https://example.com/feed","author":""},
              {"id":3,"title":"Gone","url":"https://example.com/gone","dead":1},
              {"id":4,"title":"Small Engines","url":"https://example.com/se","author":"","ownerName":"Ana Ruiz",
               "image":"","artwork":"","categories":null,"episodeCount":0}
            ]}
        """.trimIndent()
        val results = PodcastIndex(OkHttpClient()).parse(body)
        assertEquals(listOf("Paper Trail", "Small Engines"), results.map { it.title })
        assertEquals("https://example.com/big.jpg", results[0].imageUrl)
        assertEquals("History", results[0].category)
        assertEquals(142, results[0].episodeCount)
        assertEquals("Ana Ruiz", results[1].author)
        assertNull(results[1].imageUrl)
        assertNull(results[1].episodeCount)
    }

    @Test fun readsDatesAndNumbers() {
        val index = PodcastIndex(OkHttpClient())
        val searched = index.parse("""{"feeds":[{"title":"A","url":"https://example.com/a","newestItemPubdate":1767000000,"itunesId":42,"podcastGuid":"g-1","originalUrl":"https://old.example.com/a"}]}""").single()
        assertEquals(1767000000000L, searched.newestAt)
        assertEquals(42L, searched.appleId)
        assertEquals("g-1", searched.guid)
        assertEquals("https://old.example.com/a", searched.formerUrl)
        val trending = index.parse("""{"feeds":[{"title":"A","url":"https://example.com/a","newestItemPublishTime":1767000000,"itunesId":null}]}""").single()
        assertEquals(1767000000000L, trending.newestAt)
        assertNull(trending.appleId)
        assertNull(trending.guid)
    }

    @Test fun readsOneShowOrNone() {
        val index = PodcastIndex(OkHttpClient())
        assertEquals("https://example.com/a.jpg", index.parseOne("""{"status":"true","feed":{"title":"A","url":"https://example.com/a","image":"https://example.com/a.jpg"}}""")?.imageUrl)
        assertNull(index.parseOne("""{"status":"true","feed":[]}"""))
    }
}
