package com.gregmking.modemade.podcasts.data.search

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What Podcast Index says about the shows in Apple's charts: their covers, and the address and id it knows them by,
 * which may be the ones you follow a show by. Looked up for the shows on screen, a few at a time, and remembered.
 */
@Singleton
class ChartShows internal constructor(private val index: PodcastIndex, private val file: File) {
    @Inject constructor(index: PodcastIndex, @ApplicationContext context: Context) : this(index, context.cacheDir.resolve("charts/shows.json"))

    private val lock = Mutex()
    private val turns = Semaphore(4)
    private var isRead = false
    private val _known = MutableStateFlow<Map<Long, SearchResult>>(emptyMap())

    /** Those looked up so far, by Apple's number. */
    val known: StateFlow<Map<Long, SearchResult>> = _known

    /** Shows that aren't listed. They may be tomorrow, or have a cover then, so that is only remembered until the app closes. */
    private val unlisted = HashSet<Long>()

    /** The address of the cover of the show Apple numbers [appleId], or null when there's none to be had. */
    suspend fun cover(appleId: Long): String? = withContext(Dispatchers.IO) {
        lock.withLock {
            read()
            _known.value[appleId]?.let { return@withContext it.imageUrl }
            if (appleId in unlisted) return@withContext null
        }
        if (!index.configured) return@withContext null
        try {
            val found = turns.withPermit { index.byAppleId(appleId) }
            lock.withLock {
                if (found == null) unlisted += appleId else {
                    _known.update { (it + (appleId to found)).entries.toList().takeLast(MaxKept).associate { (id, show) -> id to show } }
                    file.replaceText(Json.encodeToString(_known.value.filterValues { it.imageUrl != null }))
                }
            }
            found?.imageUrl
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** Brings back what was remembered, for [known]. */
    suspend fun load() = withContext(Dispatchers.IO) { lock.withLock { read() } }

    private fun read() {
        if (isRead) return
        isRead = true
        try {
            if (file.length() in 1..MaxBytes) _known.value = Json.decodeFromString<Map<Long, SearchResult>>(file.readText())
        } catch (_: IOException) {
        } catch (_: IllegalArgumentException) {
        }
    }

    private companion object {
        const val MaxKept = 1000
        const val MaxBytes = 2L * 1024 * 1024
    }
}
