package com.gregmking.modemade.podcasts.data

import com.gregmking.modemade.podcasts.core.text.searchKey
import com.gregmking.modemade.podcasts.data.db.EpisodeMark
import com.gregmking.modemade.podcasts.data.db.ShowIds
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.feedKey
import java.security.MessageDigest

/*
 * How a show is recognized, whichever way it comes in. An address of a show in the library is that show. Failing
 * that it takes two things that agree: its name, and an id a directory knows it by or the same episodes. A name alone
 * never decides, since shows share those, and neither does an id alone, since feeds copy those from each other. A
 * private feed is only ever itself: a paid version without ads isn't the show everyone gets. Not every one says that
 * it's private, so an address you give yourself, and joining two shows in the library, go by the episodes' files.
 */

/** The shows in [all], to find one a directory lists. Where several fit, the first in the list is it. */
class ShowLookup(all: List<ShowIds>) {
    private val byAddress = HashMap<String, ShowIds>()
    private val byName: Map<String, List<ShowIds>> by lazy { all.filter { it.isPrivate == false }.groupBy { nameKey(it.title) } - "" }

    init {
        // Where a show is now comes before where another one used to be.
        for (show in all) byAddress.putIfAbsent(feedKey(show.feedUrl), show)
        for (show in all) for (other in show.otherUrls) byAddress.putIfAbsent(feedKey(other), show)
    }

    /** The show that has [feedUrl] as one of its addresses. */
    fun at(feedUrl: String): Long? = byAddress[feedKey(feedUrl)]?.id

    /** The show that any of [listings] is, which are what the directories say about one show. */
    fun find(listings: List<SearchResult>): Long? =
        listings.firstNotNullOfOrNull { at(it.feedUrl) } ?: listings.firstNotNullOfOrNull { byIds(it.title, listings)?.id }

    fun find(vararg listings: SearchResult?): Long? = find(listings.filterNotNull())

    private fun byIds(title: String, listings: List<SearchResult>): ShowIds? {
        val named = byName[nameKey(title)] ?: return null
        return named.firstOrNull { show -> listings.any { show.sharesId(it) } }
    }
}

/** Whether a directory knows this show by the same id, by Apple's number, or by an address it used to have. */
internal fun ShowIds.sharesId(listing: SearchResult): Boolean =
    (listing.guid != null && listing.guid.lowercase() in guids) ||
        (listing.appleId != null && listing.appleId == appleId) ||
        (listing.formerUrl != null && feedKey(listing.formerUrl).let { key -> urls.any { feedKey(it) == key } })

/** The show's own id, and those a directory gives it for its addresses when it has none. */
internal val ShowIds.guids: Set<String> get() = urls.mapTo(HashSet(), ::feedGuid).apply { guid?.let { add(it) } }

/** A show's name as compared: without case, accents, spaces and punctuation. Empty when nothing is left. */
internal fun nameKey(name: String) = searchKey(name).filter { it.isLetterOrDigit() }

/**
 * Whether feeds with these episodes, and the same name, are one show: over the time both cover, they came out at
 * the same moments and play the same files. One of them may have stopped long ago or keep only its latest episodes.
 * A version without ads, or with extra episodes, plays other files, so it's a show of its own.
 */
internal fun haveSameEpisodes(a: List<EpisodeMark>, b: List<EpisodeMark>): Boolean {
    val (one, two) = whereBothAre(a, b)?.map { list -> list.sortedByDescending { it.publishedAt }.take(Compared).mapTo(HashSet(), ::released) } ?: return false
    val missesAllowed = maxOf(one.size, two.size) / 10
    return one.isNotEmpty() && two.isNotEmpty() && (one - two).size <= missesAllowed && (two - one).size <= missesAllowed
}

/**
 * [haveSameEpisodes] without any exception, for joining two shows for good: an episode that only one has can be a
 * bonus one from a paid feed, and would go. Those you did something with stay, so they don't count.
 */
internal fun haveAllTheSameEpisodes(a: List<EpisodeMark>, b: List<EpisodeMark>): Boolean {
    val (one, two) = whereBothAre(a, b)?.map { list -> list.associateBy(::released) } ?: return false
    val shared = one.keys.count { it in two }
    return shared * 2 > maxOf(one.size, two.size) && one.all { it.key in two || it.value.kept } && two.all { it.key in one || it.value.kept }
}

/**
 * Whether every episode of [others] is in [all] too, so that nothing is lost by going on with the feed of [all].
 * Where that's so for neither, there's no feed that has them all.
 */
internal fun hasEveryEpisodeOf(all: List<EpisodeMark>, others: List<EpisodeMark>): Boolean =
    all.mapTo(HashSet(), ::released).containsAll(others.map(::released))

/** The episodes of each in the time both cover, or null when there's no such time. */
private fun whereBothAre(a: List<EpisodeMark>, b: List<EpisodeMark>): List<List<EpisodeMark>>? {
    val dated = listOf(a, b).map { list -> list.filter { it.publishedAt > 0L } }
    if (dated.any { it.isEmpty() }) return null
    val until = dated.minOf { list -> list.maxOf { it.publishedAt } }
    val since = dated.maxOf { list -> list.minOf { it.publishedAt } }
    return dated.map { list -> list.filter { it.publishedAt in since..until } }
}

private fun released(episode: EpisodeMark) = episode.publishedAt to audioKey(episode.audioUrl)

/** Whether these feeds have an episode in common, going by its id or when it came out. */
internal fun shareAnEpisode(a: List<EpisodeMark>, b: List<EpisodeMark>): Boolean {
    val guids = a.mapTo(HashSet()) { it.guid }
    val times = a.mapNotNullTo(HashSet()) { episode -> episode.publishedAt.takeIf { it > 0L } }
    return b.any { it.guid in guids || it.publishedAt in times }
}

/**
 * [url] without the counting services it passes through on the way ("counter.example/track/files.example/1.mp3"). What
 * comes after the "?" stays: some hosts give paid feeds the same file name, and only that says to leave out the ads.
 */
internal fun audioKey(url: String): String {
    val address = url.substringBefore('#').substringAfter("://")
    val parts = address.substringBefore('?').split('/')
    val host = parts.dropLast(1).indexOfLast { Host.matches(it) }.coerceAtLeast(0)
    return parts.drop(host).joinToString("/") + address.substringAfter('?', "").let { if (it.isEmpty()) "" else "?$it" }
}

/**
 * The id of a feed that doesn't have one of its own, as the podcast:guid standard makes it from the address: a
 * version 5 UUID of the address without its scheme and the slashes at its end.
 */
internal fun feedGuid(url: String): String {
    val hash = MessageDigest.getInstance("SHA-1").digest(PodcastNamespace + url.trim().substringAfter("://").trimEnd('/').toByteArray())
    hash[6] = (hash[6].toInt() and 0x0f or 0x50).toByte()
    hash[8] = (hash[8].toInt() and 0x3f or 0x80).toByte()
    val hex = hash.take(16).joinToString("") { "%02x".format(it) }
    return listOf(hex.substring(0, 8), hex.substring(8, 12), hex.substring(12, 16), hex.substring(16, 20), hex.substring(20)).joinToString("-")
}

/** Whether [url] looks like one given to a single listener. Not all do, so what the feed says counts as well. */
internal fun isPrivateAddress(url: String): Boolean = PrivateAddress.containsMatchIn(url)

/** Episodes compared: enough to be sure, without going by how an old archive was kept. */
private const val Compared = 20
private val Host = Regex("""(?!.*\.(mp3|m4a|mp4|aac|ogg)$)([a-z0-9-]+\.)+[a-z]{2,}""", RegexOption.IGNORE_CASE)

/** ead4c236-bf58-58c6-a2c6-a6b28d128cb6, the standard's own. */
private val PodcastNamespace = "ead4c236bf5858c6a2c6a6b28d128cb6".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

/** What services put in the addresses of paid feeds: github.com/Podcastindex-org/private-feed-blocklist, and any address that carries a key. */
private val PrivateAddress = Regex(
    listOf(
        """[?&](auth|auth_?token|token|access_?token|key|api_?key|secret|sig|signature|uid|uuid|user_?id|x-amz-signature)=""",
        """//rss\.stratechery\.com/""", """//my\.slate\.com/subscriptions/""", """substack\.com/.*/private/""", """supercast\.(tech|com)/feeds/""",
        """//private\.captivate\.fm/""", """supportingcast\.(fm|co|cc)/content/""", """babylonbee\.com/premium-feed""",
        """(api\.podcache\.net/shows|feeds\.redcircle\.com)/[a-z0-9-]*/pf/""", """//feed\.pod\.co/[a-z0-9-]{36}/[a-z0-9-]{36}""", """//atp\.fm/rss/.""",
        """mysteriousuniverse\.org/feed/mu""", """//access\.acast\.com/[^/]+/(?!default).""", """anchor\.fm/s/.*/podcast/(auth|private)""",
        """//subscribers\.transistor\.fm/""",
    ).joinToString("|"),
    RegexOption.IGNORE_CASE,
)
