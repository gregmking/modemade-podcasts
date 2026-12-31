package com.gregmking.modemade.podcasts.feature.search

import com.gregmking.modemade.podcasts.data.ShowLookup
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.feedKey
import com.gregmking.modemade.podcasts.core.text.searchKey

/**
 * [found] with each show once. Podcast Index lists some at two addresses, with one Apple number or one id between
 * them. The one that stays is at the address you follow, if you do, or else the one that's still being updated.
 */
internal fun mergeListings(found: List<SearchResult>, followed: ShowLookup): List<SearchResult> {
    val groups = ArrayList<MutableList<SearchResult>>()
    val byMark = HashMap<Any, MutableList<SearchResult>>()
    for (show in found) {
        val marks = listOfNotNull(feedKey(show.feedUrl), show.appleId, show.guid?.lowercase()?.let { "guid:$it" })
        val group = marks.firstNotNullOfOrNull(byMark::get) ?: ArrayList<SearchResult>().also { groups += it }
        group += show
        marks.forEach { byMark.putIfAbsent(it, group) }
    }
    return groups.map { group -> group.firstOrNull { followed.at(it.feedUrl) != null } ?: group.firstOrNull { followed.find(it) != null } ?: group.maxBy { it.newestAt ?: 0L } }
}

/** The show that [query] is surely about: its name, or how that begins. Null when none is that close. */
internal fun bestMatch(query: String, shows: List<SearchResult>): SearchResult? {
    val wanted = nameKey(query)
    if (wanted.isEmpty()) return null
    val names = shows.map { it to nameKey(it.title) }
    return (names.firstOrNull { (_, name) -> name == wanted }
        ?: names.firstOrNull { (_, name) -> wanted.length >= ShortestStart && name.startsWith("$wanted ") }
        // Still typing the last word.
        ?: names.firstOrNull { (_, name) -> wanted.length >= ShortestStart && name.startsWith(wanted) })?.first
}

/** A name without what people leave out when they type it. */
private fun nameKey(name: String): String =
    searchKey(name).map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("").split(' ').filter { it.isNotEmpty() }.joinToString(" ").removePrefix("the ")

private const val ShortestStart = 3
