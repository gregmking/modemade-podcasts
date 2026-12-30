package com.gregmking.modemade.podcasts.data

import com.gregmking.modemade.podcasts.data.opml.Opml
import com.gregmking.modemade.podcasts.data.opml.OpmlFeed
import com.gregmking.modemade.podcasts.data.opml.OpmlException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpmlImportTest {
    @Test fun boundedWorkersPreserveOrderedPartialResults() = runBlocking {
        val active = AtomicInteger()
        val peak = AtomicInteger()
        val feeds = (0..23).map { OpmlFeed("https://example.com/$it", null) }
        val told = mutableListOf<Int>()
        val results = importFeedsBounded(feeds, { told += it }) {
            val count = active.incrementAndGet()
            peak.updateAndGet { old -> maxOf(old, count) }
            try {
                delay(5)
                if (it.url.substringAfterLast('/').toInt() % 3 == 0) throw IOException("synthetic failure")
            } finally { active.decrementAndGet() }
        }
        assertEquals((0..23).map { it % 3 != 0 }, results)
        assertTrue(peak.get() in 1..4)
        // Shows that couldn't be read count too, or the count would never get to the end.
        assertEquals((1..24).toList(), told)
    }

    @Test fun invalidDirectImportNeverStartsAnyFollow() = runBlocking {
        var calls = 0
        val feeds = List(Opml.MAX_OUTLINES + 1) { OpmlFeed("https://example.com/$it", null) }
        val error = runCatching { importFeedsBounded(feeds) { calls++ } }.exceptionOrNull()
        assertTrue(error is OpmlException)
        assertEquals(0, calls)
    }

    @Test fun cancellationDoesNotBecomePartialFailureSummary() = runBlocking {
        val error = runCatching {
            importFeedsBounded(listOf(OpmlFeed("https://example.com/a", null))) {
                throw CancellationException("synthetic cancellation")
            }
        }.exceptionOrNull()
        assertTrue(error is CancellationException)
    }
}
