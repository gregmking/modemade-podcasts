package com.gregmking.modemade.podcasts.data.backup

import com.gregmking.modemade.podcasts.data.opml.Opml
import com.gregmking.modemade.podcasts.data.opml.OpmlException
import com.gregmking.modemade.podcasts.data.opml.OpmlFeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibraryTransferOpmlExportTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun invalidOpmlNeverOpensExistingDestination() = runBlocking {
        val file = folder.newFile("subscriptions.opml")
        file.writeText("existing export")
        var opens = 0
        val problem = runCatching {
            writeOpmlDestination({ Opml.write(listOf(OpmlFeed("https://example.com/feed", "X".repeat(Opml.MAX_FIELD_CHARS + 1))), "date") }) {
                opens++
                file.outputStream()
            }
        }.exceptionOrNull()
        assertTrue(problem is OpmlException)
        assertEquals(0, opens)
        assertEquals("existing export", file.readText())
    }

    @Test fun validStagedOpmlWritesExactlyOnce() = runBlocking {
        val file = folder.newFile("subscriptions.opml")
        var opens = 0
        val expected = Opml.write(listOf(OpmlFeed("https://example.com/feed?q=1&x=2", "東京")), "date")
        assertTrue(writeOpmlDestination({ expected }) { opens++; file.outputStream() })
        assertEquals(1, opens)
        assertEquals(expected, file.readText())
    }
}
