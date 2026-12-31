package com.gregmking.modemade.podcasts.feature.search

import com.gregmking.modemade.podcasts.data.ShowLookup
import com.gregmking.modemade.podcasts.data.db.ShowIds
import com.gregmking.modemade.podcasts.data.search.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchMatchesTest {
    private fun show(title: String, url: String = "https://$title", newest: Long? = null, apple: Long? = null, guid: String? = null) =
        SearchResult(url, title, null, null, null, null, newest, apple, guid)

    private fun best(query: String, vararg titles: String) = bestMatch(query, titles.map { show(it) })?.title

    @Test fun `the same name wins, then one that begins with the search`() {
        assertEquals("Harbor", best("harbor", "Harbor Lights", "Harbor"))
        assertEquals("Harbor Lights", best("Hárbor", "The Harbormaster", "Harbor Lights"))
        assertEquals("The Daily", best("daily", "Tech Daily", "The Daily"))
        assertEquals("Harbor Lights", best("harbor li", "Safe Harbor", "Harbor Lights"))
    }

    @Test fun `nothing close is no match`() {
        assertNull(best("harbor", "Safe Harbor", "Sailing"))
        assertNull(best("ha", "Harbor Lights"))
        assertNull(best("!!", "Harbor Lights"))
    }

    @Test fun `a show listed twice is there once, in its first place`() {
        val old = show("A", "https://old/a", newest = 1, apple = 7)
        val new = show("A", "https://new/a", newest = 9, apple = 7)
        val other = show("B", "https://b", guid = "X")
        val same = show("B", "http://www.b/", guid = "x")
        assertEquals(listOf(new, other), mergeListings(listOf(old, other, new, same), ShowLookup(emptyList())))
        assertEquals("the one you follow stays", listOf(old, other), mergeListings(listOf(old, other, new, same), ShowLookup(listOf(ShowIds(1, "http://old/a/", null, "A", null, null, false, true)))))
    }
}
