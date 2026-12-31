package com.gregmking.modemade.podcasts.data.backup

import kotlinx.coroutines.flow.update
import android.content.Context
import android.net.Uri
import android.util.Xml
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.opml.Opml
import com.gregmking.modemade.podcasts.data.opml.OpmlException
import com.gregmking.modemade.podcasts.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** Something being written to or read from a file you picked. */
enum class Transfer { BackUp, Restore, ImportOpml, ExportOpml }

/** [done] shows of [total]. */
data class TransferProgress(val done: Int, val total: Int) {
    val fraction: Float get() = if (total > 0) done / total.toFloat() else 0f
}

/** How a [Transfer] went, for the message bar. */
sealed interface TransferResult {
    data class BackedUp(val contents: BackupContents) : TransferResult
    data class Restored(val result: RestoreResult) : TransferResult
    data class Imported(val followed: Int, val failed: Int) : TransferResult
    data object NoFeeds : TransferResult
    data object Exported : TransferResult
    data class Failed(val transfer: Transfer) : TransferResult
}

/**
 * Backups, restores, and OPML files, one at a time. Restoring reads every show's feed, which can
 * take minutes, so these belong to the app rather than to the screen that started them: leaving
 * Settings doesn't stop one partway, and its result is shown wherever you are by then.
 */
@Singleton
class LibraryTransfers @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val scope: CoroutineScope,
    private val backup: Backup,
    private val podcasts: PodcastRepository,
) {
    private val _running = MutableStateFlow<Transfer?>(null)
    val running: StateFlow<Transfer?> = _running.asStateFlow()

    private val _progress = MutableStateFlow<TransferProgress?>(null)

    /** How far the running transfer is, when that can be told. */
    val progress: StateFlow<TransferProgress?> = _progress.asStateFlow()

    private val finished = Channel<TransferResult>(Channel.BUFFERED)

    /** Each result once, kept until something is there to show it. */
    val results: Flow<TransferResult> = finished.receiveAsFlow()

    fun backUp(uri: Uri) = start(Transfer.BackUp) { backup.export(uri)?.let(TransferResult::BackedUp) }

    fun restore(uri: Uri) = start(Transfer.Restore) { backup.import(uri)?.let(TransferResult::Restored) }

    fun importOpml(uri: Uri) = start(Transfer.ImportOpml) {
        val feeds = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { Opml.parse(it, Xml.newPullParser()) } ?: throw OpmlException()
        }
        if (feeds.isEmpty()) {
            TransferResult.NoFeeds
        } else {
            val summary = run {
                _progress.value = TransferProgress(0, feeds.size)
                podcasts.importOpml(feeds) { done -> _progress.update { TransferProgress(maxOf(done, it?.done ?: 0), feeds.size) } }
            }
            TransferResult.Imported(summary.followed, summary.failed)
        }
    }

    fun exportOpml(uri: Uri) = start(Transfer.ExportOpml) {
        withContext(Dispatchers.IO) {
            if (writeOpmlDestination(produce = { podcasts.exportOpml() }, open = { context.contentResolver.openOutputStream(uri, "wt") }))
                TransferResult.Exported else null
        }
    }

    /** Runs [work], whose null means it failed, unless another transfer is still going. */
    private fun start(transfer: Transfer, work: suspend () -> TransferResult?) {
        if (!_running.compareAndSet(null, transfer)) return
        scope.launch {
            try {
                val result = try {
                    work()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                // The result first, so nothing shows the transfer as over before knowing how it went.
                finished.send(result ?: TransferResult.Failed(transfer))
            } finally {
                _progress.value = null
                _running.value = null
            }
        }
    }
}

/** Obtain a validated complete document and its bytes before requesting a truncating stream. */
internal suspend fun writeOpmlDestination(produce: suspend () -> String, open: () -> OutputStream?): Boolean {
    val document = produce()
    if (document.length > Opml.MAX_BYTES) throw OpmlException()
    val encoded = document.toByteArray(Charsets.UTF_8)
    if (encoded.size > Opml.MAX_BYTES) throw OpmlException()
    return open()?.use { it.write(encoded); true } ?: false
}
