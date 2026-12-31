package com.gregmking.modemade.podcasts.data.search

import com.gregmking.modemade.podcasts.data.PodcastRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Shows picked for you: what's popular in the category of [because], a show you follow. */
data class Suggestions(val because: String, val category: PodcastCategory, val shows: List<SearchResult>)

/** A category, and how many of the shows you follow are in it. */
data class CategoryCount(val category: PodcastCategory, val followed: Int)

/**
 * What the Discover page is made of. What you follow is only looked at here, on the phone: a chart request
 * says which country and category it's for, and nothing else.
 */
@Singleton
class DiscoverRepository @Inject constructor(
    private val charts: AppleCharts,
    private val index: PodcastIndex,
    private val podcasts: PodcastRepository,
    private val chartShows: ChartShows,
) {
    /** The phone's own country, whose charts are shown. */
    val country: String get() = Locale.getDefault().country.takeIf { it.length == 2 && it.all(Char::isLetter) } ?: "US"

    /** Whether there are new and rising shows to ask for, which only Podcast Index has. */
    val hasRising: Boolean get() = index.configured

    suspend fun topShows(): List<SearchResult> = charts.chart(country)

    suspend fun topShows(category: PodcastCategory, topic: PodcastTopic? = null): List<SearchResult> = charts.chart(country, topic?.number ?: category.number)

    /**
     * What's popular in the category of the followed show you played last, without [shown] and the shows you follow.
     * Null with nothing to go by, or too little to suggest.
     */
    suspend fun suggestions(shown: List<SearchResult>): Suggestions? {
        val (show, category) = podcasts.followedByLastPlayed().firstNotNullOfOrNull { show ->
            show.categoryList.firstNotNullOfOrNull(PodcastCategory::named)?.let { show to it }
        } ?: return null
        val chart = topShows(category)
        val followed = podcasts.followed().first()
        chartShows.load()
        val known = shown.mapTo(HashSet()) { feedKey(it.feedUrl) }
        val shows = chart.filter { feedKey(it.feedUrl) !in known && followed.find(it, chartShows.known.value[it.appleId]) == null }
        return if (shows.size < FewestSuggestions) null else Suggestions(show.title, category, shows)
    }

    /** Every category: those with most of the shows you follow first, then the ones most people listen to. */
    fun categories(): Flow<List<CategoryCount>> = podcasts.followedShows().map { all ->
        val counts = all.flatMap { it.show.categoryList.mapNotNull(PodcastCategory::named).distinct() }.groupingBy { it }.eachCount()
        (Popular + PodcastCategory.entries).distinct().map { CategoryCount(it, counts[it] ?: 0) }.sortedByDescending { it.followed }
    }

    /** Shows gaining listeners over the last two weeks in the phone's language, without [shown]. */
    suspend fun rising(shown: List<SearchResult>): List<SearchResult> {
        val locale = Locale.getDefault()
        val known = shown.mapTo(HashSet()) { feedKey(it.feedUrl) }
        val numbers = shown.mapNotNullTo(HashSet()) { it.appleId }
        return index.trending(
            // Feeds say "en" or "en-us", and only an exact match counts.
            languages = listOf(locale.language, "${locale.language}-${country.lowercase()}"),
            since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RisingDays),
            max = MostRising,
        ).filter { feedKey(it.feedUrl) !in known && (it.appleId == null || it.appleId !in numbers) }
    }

    private companion object {
        val Popular = listOf(
            PodcastCategory.News, PodcastCategory.Comedy, PodcastCategory.TrueCrime, PodcastCategory.SocietyCulture,
            PodcastCategory.Business, PodcastCategory.Sports, PodcastCategory.Science, PodcastCategory.History,
        )
        const val FewestSuggestions = 3
        const val RisingDays = 14L
        const val MostRising = 60
    }
}

/** [url] without what may differ between two directories' addresses for one feed. */
internal fun feedKey(url: String): String = url.trim().substringAfter("://").removePrefix("www.").trimEnd('/').lowercase()
