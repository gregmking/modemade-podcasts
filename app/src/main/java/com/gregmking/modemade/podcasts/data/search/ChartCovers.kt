package com.gregmking.modemade.podcasts.data.search

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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

/** Covers for the shows in Apple's charts, from Podcast Index: looked up for the shows on screen, a few at a time, and remembered. */
@Singleton
class ChartCovers internal constructor(private val index: PodcastIndex, private val file: File) {
    @Inject constructor(index: PodcastIndex, @ApplicationContext context: Context) : this(index, context.cacheDir.resolve("charts/covers.json"))

    private val lock = Mutex()
    private val turns = Semaphore(4)
    private var known: LinkedHashMap<Long, String>? = null

    /** The address of the cover of the show Apple numbers [appleId], or null when there's none to be had. */
    suspend fun cover(appleId: Long): String? = withContext(Dispatchers.IO) {
        lock.withLock { covers()[appleId] }?.let { return@withContext it.ifEmpty { null } }
        if (!index.configured) return@withContext null
        try {
            val found = turns.withPermit { index.byAppleId(appleId) }?.imageUrl
            lock.withLock {
                val covers = covers()
                covers[appleId] = found.orEmpty()
                while (covers.size > MaxKept) covers.remove(covers.keys.first())
                // A show without a cover today may have one tomorrow, so that is only remembered until the app closes.
                if (found != null) file.replaceText(Json.encodeToString(covers.filterValues { it.isNotEmpty() }))
            }
            found
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun covers(): LinkedHashMap<Long, String> = known ?: try {
        LinkedHashMap(if (file.length() in 1..MaxBytes) Json.decodeFromString<Map<Long, String>>(file.readText()) else emptyMap())
    } catch (_: IOException) {
        LinkedHashMap()
    } catch (_: IllegalArgumentException) {
        LinkedHashMap()
    }.also { known = it }

    private companion object {
        const val MaxKept = 1000
        const val MaxBytes = 2L * 1024 * 1024
    }
}
