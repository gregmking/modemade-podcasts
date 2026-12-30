package com.gregmking.modemade.podcasts.data.search

import com.gregmking.modemade.podcasts.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import com.gregmking.modemade.podcasts.data.network.await
import com.gregmking.modemade.podcasts.data.network.boundedString
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** A show found in a directory, before it's followed. */
@Serializable
data class SearchResult(
    val feedUrl: String,
    val title: String,
    val author: String?,
    val imageUrl: String?,
    val category: String?,
    val episodeCount: Int?,
    /** When its newest episode came out. */
    val newestAt: Long? = null,
    /** Apple's number for the show, and the one it carries itself: the same show may be listed at two addresses. */
    val appleId: Long? = null,
    val guid: String? = null,
)

/** Search isn't set up in this build: it was built without a Podcast Index key. */
class SearchNotConfiguredException : IOException("No Podcast Index key in this build")

/**
 * Podcast search through [Podcast Index](https://podcastindex.org), a free, open directory. Only
 * the search words, a language or a show's number go out, signed with the app's key as the API requires.
 */
@Singleton
class PodcastIndex @Inject constructor(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    val configured: Boolean get() = BuildConfig.PODCAST_INDEX_KEY.isNotEmpty() && BuildConfig.PODCAST_INDEX_SECRET.isNotEmpty()

    suspend fun search(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        if (!configured) throw SearchNotConfiguredException()
        val url = "https://api.podcastindex.org/api/1.0/search/byterm".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("max", "40")
            .build()
        parse(request(url))
    }

    suspend fun trending(category: String?): List<SearchResult> = withContext(Dispatchers.IO) {
        val url = "https://api.podcastindex.org/api/1.0/podcasts/trending".toHttpUrl().newBuilder()
            .addQueryParameter("max", "20")
            .apply { if (category != null) addQueryParameter("cat", category) }
            .build()
        parse(request(url))
    }

    /** Shows gaining listeners since [since], in any of [languages]. */
    suspend fun trending(languages: List<String>, since: Long, max: Int): List<SearchResult> = withContext(Dispatchers.IO) {
        val url = "https://api.podcastindex.org/api/1.0/podcasts/trending".toHttpUrl().newBuilder()
            .addQueryParameter("max", max.toString())
            .addQueryParameter("since", (since / 1000).toString())
            .addQueryParameter("lang", languages.distinct().joinToString(","))
            .build()
        parse(request(url))
    }

    @Serializable private class Categories(val feeds: List<Category> = emptyList())
    @Serializable private class Category(val name: String = "")

    suspend fun categories(): List<String> = withContext(Dispatchers.IO) {
        val body = request("https://api.podcastindex.org/api/1.0/categories/list".toHttpUrl())
        json.decodeFromString<Categories>(body).feeds.map { it.name }.filter { it.isNotBlank() }.distinct().sorted()
    }

    /** The show Apple numbers [id], or null when it isn't listed. */
    suspend fun byAppleId(id: Long): SearchResult? = withContext(Dispatchers.IO) {
        val url = "https://api.podcastindex.org/api/1.0/podcasts/byitunesid".toHttpUrl().newBuilder()
            .addQueryParameter("id", id.toString())
            .build()
        parseOne(request(url))
    }

    private suspend fun request(url: HttpUrl): String {
        if (!configured) throw SearchNotConfiguredException()
        val now = (System.currentTimeMillis() / 1000).toString()
        val request = Request.Builder().url(url)
            .header("X-Auth-Key", BuildConfig.PODCAST_INDEX_KEY)
            .header("X-Auth-Date", now)
            .header("Authorization", sha1(BuildConfig.PODCAST_INDEX_KEY + BuildConfig.PODCAST_INDEX_SECRET + now))
            .build()
        return client.newCall(request).await().use { response ->
            if (!response.isSuccessful) throw IOException("Podcast Index answered ${response.code}")
            response.body.boundedString(MaxBytes) ?: throw IOException("Podcast Index's answer is too long")
        }
    }

    internal fun parse(body: String): List<SearchResult> =
        json.decodeFromString<SearchResponse>(body).feeds.mapNotNull(::result).distinctBy { it.feedUrl }

    /** One show's answer. An unlisted show has an empty list in place of the show. */
    internal fun parseOne(body: String): SearchResult? =
        (json.decodeFromString<ShowResponse>(body).feed as? JsonObject)?.let { result(json.decodeFromJsonElement<IndexFeed>(it)) }

    private fun result(feed: IndexFeed): SearchResult? = if (feed.url.isBlank() || feed.title.isBlank() || feed.dead) null else SearchResult(
        feedUrl = feed.url,
        title = feed.title.trim(),
        author = (feed.author.ifBlank { feed.ownerName }).trim().ifEmpty { null },
        imageUrl = (feed.artwork.ifBlank { feed.image }).trim().ifEmpty { null },
        category = feed.categories?.values?.firstOrNull(),
        episodeCount = feed.episodeCount?.takeIf { it > 0 },
        newestAt = feed.newestAt?.takeIf { it > 0 }?.let { it * 1000 },
        appleId = feed.appleId?.takeIf { it > 0 },
        guid = feed.podcastGuid.trim().ifEmpty { null },
    )

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    @Serializable
    private class SearchResponse(val feeds: List<IndexFeed> = emptyList())

    @Serializable
    private class ShowResponse(val feed: JsonElement? = null)

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private class IndexFeed(
        val url: String = "",
        val title: String = "",
        val author: String = "",
        val ownerName: String = "",
        val image: String = "",
        val artwork: String = "",
        val categories: Map<String, String>? = null,
        val episodeCount: Int? = null,
        /** In seconds. Search and trending call it by different names. */
        @SerialName("newestItemPubdate") @JsonNames("newestItemPublishTime") val newestAt: Long? = null,
        @SerialName("itunesId") val appleId: Long? = null,
        val podcastGuid: String = "",
        @SerialName("dead") private val deadFlag: Int = 0,
    ) {
        val dead: Boolean get() = deadFlag != 0
    }
    private companion object {
        // Forty shows with long descriptions stay well under this.
        const val MaxBytes = 4 * 1024 * 1024
    }
}
