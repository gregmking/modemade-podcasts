package com.gregmking.modemade.podcasts.data.search

import android.content.Context
import com.gregmking.modemade.podcasts.data.network.await
import com.gregmking.modemade.podcasts.data.network.boundedString
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The most popular shows in a country, from Apple Podcasts' public charts. A chart names its shows
 * without saying where their feeds are, so each is followed by one lookup for all of them.
 *
 * Charts change slowly and Apple asks for few requests, so each is kept for a day. One that can't be
 * renewed is still shown after that.
 */
@Singleton
class AppleCharts internal constructor(private val client: OkHttpClient, private val folder: File, private val clock: () -> Long) {
    @Inject constructor(client: OkHttpClient, @ApplicationContext context: Context) :
        this(client, context.cacheDir.resolve("charts"), System::currentTimeMillis)

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    /** One for each chart, so a slow one doesn't hold up the others. */
    private val locks = ConcurrentHashMap<File, Mutex>()
    private val turns = Mutex()
    private val asked = ArrayDeque<Long>()

    /** The chart for [country] (two letters), or one category or topic of it by Apple's [number]. Empty where Apple has none. */
    suspend fun chart(country: String, number: Int? = null): List<SearchResult> = withContext(Dispatchers.IO) {
        val place = country.lowercase()
        require(place.matches(Regex("[a-z]{2}")))
        val file = folder.resolve(if (number == null) "$place.json" else "$place-$number.json")
        read(file)?.takeIf(::isFresh)?.let { return@withContext it.shows }
        locks.getOrPut(file, ::Mutex).withLock {
            // Another page may have asked for the same one meanwhile.
            val saved = read(file)
            if (saved != null && isFresh(saved)) return@withLock saved.shows
            val fresh = try {
                load(place, number)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withLock saved?.shows ?: throw e
            }
            if (fresh.isEmpty()) saved?.shows.orEmpty() else fresh.also { write(file, Saved(clock(), it)) }
        }
    }

    private suspend fun load(country: String, number: Int?): List<SearchResult> {
        val genre = if (number == null) "" else "genre=$number/"
        val chart = request("https://itunes.apple.com/$country/rss/toppodcasts/limit=$ChartSize/${genre}json".toHttpUrl()) ?: return emptyList()
        val ids = chartIds(chart)
        if (ids.isEmpty()) return emptyList()
        val lookup = request(
            "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
                .addQueryParameter("id", ids.joinToString(","))
                .addQueryParameter("country", country)
                .addQueryParameter("entity", "podcast")
                .build(),
        ) ?: throw IOException("Apple has a chart but no shows for it")
        return shows(ids, lookup)
    }

    /** The answer at [url], or null where Apple has no store for the country, which it says with a 400. */
    private suspend fun request(url: HttpUrl): String? {
        waitForTurn()
        return client.newCall(Request.Builder().url(url).build()).await().use { response ->
            if (response.code == 400 || response.code == 404) return@use null
            if (!response.isSuccessful) throw IOException("Apple answered ${response.code}")
            response.body.boundedString(MaxBytes) ?: throw IOException("Apple's answer is too long")
        }
    }

    /** Apple allows about twenty requests a minute. */
    private suspend fun waitForTurn() = turns.withLock {
        while (asked.isNotEmpty() && clock() - asked.first() !in 0 until Minute) asked.removeFirst()
        if (asked.size >= RequestsAMinute) {
            delay(Minute - (clock() - asked.first()))
            asked.removeFirst()
        }
        asked.addLast(clock())
    }

    /** The shows' numbers in chart order. A chart with one show has it on its own instead of in a list. */
    internal fun chartIds(body: String): List<Long> {
        val entries = when (val entry: JsonElement? = json.decodeFromString<Chart>(body).feed.entry) {
            is JsonArray -> entry
            is JsonObject -> listOf(entry)
            else -> emptyList()
        }
        return entries.mapNotNull { json.decodeFromJsonElement<Entry>(it).id.attributes.number.toLongOrNull() }.distinct()
    }

    /** The shows in a lookup's answer, put back in the order of [ids]. Those without a feed address can't be followed, so they go. */
    internal fun shows(ids: List<Long>, body: String): List<SearchResult> {
        val byId = json.decodeFromString<Lookup>(body).results.associateBy { it.collectionId }
        return ids.mapNotNull(byId::get).filter { it.feedUrl.isNotBlank() && it.collectionName.isNotBlank() }.distinctBy { it.feedUrl }.map {
            SearchResult(
                feedUrl = it.feedUrl,
                title = it.collectionName.trim(),
                author = it.artistName.trim().ifEmpty { null },
                // Apple's artwork isn't ours to show. See ChartCovers.
                imageUrl = null,
                category = it.primaryGenreName.trim().ifEmpty { null },
                episodeCount = it.trackCount?.takeIf { count -> count > 0 },
                newestAt = runCatching { Instant.parse(it.releaseDate).toEpochMilli() }.getOrNull(),
                appleId = it.collectionId,
            )
        }
    }

    private fun isFresh(saved: Saved) = clock() - saved.savedAt in 0 until KeepFor

    private fun read(file: File): Saved? = try {
        if (file.length() in 1..MaxBytes.toLong()) json.decodeFromString<Saved>(file.readText()) else null
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun write(file: File, saved: Saved) = file.replaceText(json.encodeToString(Saved.serializer(), saved))

    @Serializable private class Saved(val savedAt: Long, val shows: List<SearchResult>)
    @Serializable private class Chart(val feed: ChartFeed = ChartFeed())
    @Serializable private class ChartFeed(val entry: JsonElement? = null)
    @Serializable private class Entry(val id: EntryId = EntryId())
    @Serializable private class EntryId(val attributes: EntryNumber = EntryNumber())
    @Serializable private class EntryNumber(@SerialName("im:id") val number: String = "")
    @Serializable private class Lookup(val results: List<LookupShow> = emptyList())
    @Serializable private class LookupShow(
        val collectionId: Long = 0,
        val collectionName: String = "",
        val artistName: String = "",
        val feedUrl: String = "",
        val primaryGenreName: String = "",
        val releaseDate: String = "",
        val trackCount: Int? = null,
    )

    companion object {
        const val ChartSize = 50
        // The longest of either answer is about 110 KB.
        private const val MaxBytes = 2 * 1024 * 1024
        private const val RequestsAMinute = 20
        private val Minute = TimeUnit.MINUTES.toMillis(1)
        private val KeepFor = TimeUnit.HOURS.toMillis(24)
    }
}

/** Replaces what is in a cache file in one step, so that nobody reads half of it. A full disk only means it isn't kept. */
internal fun File.replaceText(text: String) {
    try {
        parentFile?.mkdirs()
        val part = File.createTempFile("part", null, parentFile)
        part.writeText(text)
        if (!part.renameTo(this)) part.delete()
    } catch (_: IOException) {
        // It is asked for again next time.
    }
}
