package com.gregmking.modemade.podcasts.data.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.AtomicFile
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.di.ApplicationScope
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID
import java.io.FilterOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The library as Android's own cloud backup keeps it (see data_extraction_rules.xml): the same
 * contents as a backup file, compressed. The database itself won't do. Its latest changes sit in a
 * second file until SQLite folds them in, and every episode's show notes can take it past the
 * 25 MB Android allows, which stops the backup altogether.
 *
 * On a new phone Android puts the file back before Podcasts can be opened, and [LibraryBackupAgent]
 * leaves a mark. The next start, in [begin], finds the mark, and [RestoreLibraryWorker] reads the shows' feeds again and puts your place in them.
 */
@Singleton
class LibrarySnapshot @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val scope: CoroutineScope,
    private val backup: Backup,
    private val settings: SettingsRepository,
    private val db: EarnestDatabase,
) {
    private val file = snapshotFile(context)
    private val restoredMark = restoredMark(context)

    /**
     * Where this install has got to with a file Android put back: [PENDING], [DONE], or the
     * addresses of the shows still to be read, one per line. Never backed up itself.
     */
    private val stateFile = File(context.noBackupFilesDir, "library-restore")
    private val tokenFile = File(context.noBackupFilesDir, "library-restore-token")
    /** Shows that couldn't be read by the last try, with your place in their episodes. */
    private val unreadFile = File(context.noBackupFilesDir, "library-unread.json.gz")
    private val lock = Mutex()
    private var watching: Job? = null

    private fun marker(file: File): String? = try {
        AtomicFile(file).openRead().bufferedReader().use { it.readText() }
    } catch (_: FileNotFoundException) { null }

    private fun writeMarker(file: File, value: String) {
        val atomic = AtomicFile(file)
        val out = atomic.startWrite()
        try {
            out.write(value.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(out)
        } catch (e: Throwable) {
            atomic.failWrite(out)
            throw e
        }
    }

    private fun state(): String? = marker(stateFile)

    private suspend fun startPlaybackRestore(): String {
        val token = UUID.randomUUID().toString()
        settings.beginCloudPlaybackRestore(token)
        writeMarker(tokenFile, token)
        return token
    }

    private suspend fun finishRestore(token: String?) {
        // Mark complete first, so a process death can't reactivate a finished lease.
        writeMarker(stateFile, DONE)
        token?.let { settings.finishCloudPlaybackRestore(it) }
        AtomicFile(tokenFile).delete()
    }

    /** Call when the app starts. True if there's a library to bring back, which takes a connection. */
    suspend fun begin(): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            // In this order: the mark is always there before the file is.
            val library = file.exists()
            val restored = restoredMark.exists()
            // Android is putting the files back right now. They may not be whole, and the settings
            // read here may be from before, so nothing is touched until the next start.
            if (restored && restoringHere) return@withContext false
            if (restored || state() == null) {
                // Restored settings bring a queue of episodes by the old phone's ids.
                if ((restored || library) && db.shows().count() == 0) settings.forgetQueue()
                // Without a mark, the file was put back while an earlier version was installed.
                if (library) {
                    startPlaybackRestore()
                    writeMarker(stateFile, PENDING)
                } else finishRestore(marker(tokenFile))
                if (restored) restoredMark.delete()
            }
            if (state() == DONE) {
                marker(tokenFile)?.let { settings.finishCloudPlaybackRestore(it); AtomicFile(tokenFile).delete() }
                watchUnread()
                false
            } else true
        }
    }

    /** Brings the file up to date with the library. Leaves one that's still to be restored alone. */
    suspend fun save(): Unit = lock.withLock {
        withContext(Dispatchers.IO) {
            if (state() != DONE || restoredMark.exists()) return@withContext
            val unread = settleUnread()
            val here = backup.collect()
            val contents = if (unread == null) here else here.plusUnread(unread)
            // Android may have begun to put the file back while the library was read.
            synchronized(markLock) { if (!restoredMark.exists()) write(file, contents) }
        }
    }

    /**
     * Whether nothing is still being restored. What you did is listed by feed address and episode id until then, so
     * shows can't be joined yet. What was left for a show that has been read since is put in its place first.
     */
    suspend fun isSettled(): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            try {
                (state() == DONE && !restoredMark.exists() && !backup.isRestoring).also { if (it) settleUnread() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't put back what was left", e)
                false
            }
        }
    }

    private fun write(to: File, contents: BackupContents) {
        to.parentFile?.mkdirs()
        val target = AtomicFile(to)
        val out = target.startWrite()
        try {
            // Closing the compressor closes the file too, so it's finished by hand instead.
            val zip = GZIPOutputStream(out)
            BackupFile.write(object : FilterOutputStream(zip) {
                override fun write(b: ByteArray, off: Int, len: Int) = zip.write(b, off, len)
                override fun close() = zip.finish()
            }, contents)
            target.finishWrite(out)
        } catch (e: Throwable) {
            target.failWrite(out)
            throw e
        }
    }

    /** What's still unread stays in Android's copy, so another new phone gets it too. */
    private fun BackupContents.plusUnread(unread: BackupContents): BackupContents {
        val listed = shows.mapTo(HashSet()) { it.feedUrl }
        val known = episodes.mapTo(HashSet()) { it.feedUrl to it.guid }
        return copy(
            shows = shows + unread.shows.filter { it.feedUrl !in listed },
            episodes = episodes + unread.episodes.filter { (it.feedUrl to it.guid) !in known },
        )
    }

    /**
     * Puts your place back in shows that have been read since, and forgets the ones you've
     * unfollowed. Returns what's still unread, if anything. Call with the [lock] held.
     */
    private suspend fun settleUnread(): BackupContents? {
        val unread = try {
            GZIPInputStream(AtomicFile(unreadFile).openRead()).use(BackupFile::read)
        } catch (_: FileNotFoundException) {
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't read the shows left to restore", e)
            AtomicFile(unreadFile).delete()
            return null
        }
        val read = HashSet<String>()
        val left = HashSet<String>()
        for (show in unread.shows) {
            val here = db.shows().byAnyFeedUrl(show.feedUrl)
            when {
                here != null && here.refreshedAt > 0L -> read += show.feedUrl
                // Only its saved episodes brought it here, so it isn't listed until you open it.
                !show.followed || here?.followed == true -> left += show.feedUrl
            }
        }
        if (left.size == unread.shows.size) return unread
        backup.restoreEpisodes(unread.episodes.filter { it.feedUrl in read })
        if (left.isEmpty()) {
            AtomicFile(unreadFile).delete()
            return null
        }
        return unread.onlyShows(left, retainPlayback = false).also { write(unreadFile, it) }
    }

    /** Waits for shows left unread to be read, however that comes about, until none are left. */
    private fun watchUnread() {
        if (watching?.isActive == true || !unreadFile.exists()) return
        watching = scope.launch {
            try {
                db.shows().readCount().distinctUntilChanged().first {
                    lock.withLock { withContext(Dispatchers.IO) { settleUnread() == null } }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't finish restoring the library", e)
            }
        }
    }

    /** [save], where not managing to is no reason to stop. */
    suspend fun trySave() {
        try {
            save()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save the library for Android's backup", e)
        }
    }

    /** [trySave], without waiting for it: the app is leaving the screen. */
    fun saveSoon() {
        scope.launch { trySave() }
    }

    /**
     * Puts the library back from the file. True once there's nothing more to do; false to try
     * again later for shows that couldn't be read. After the [lastTry] those are listed anyway,
     * and your place in them is kept until they can be read.
     */
    suspend fun restore(lastTry: Boolean): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            val state = state()
            if (state == null || state == DONE) return@withContext true
            // A legacy pending marker can safely reserve an empty queue once. A retry marker
            // without a token cannot establish whether playback was edited, so stays show-only.
            val token = marker(tokenFile) ?: if (state == PENDING) startPlaybackRestore() else null
            val saved = try {
                GZIPInputStream(AtomicFile(file).openRead()).use(BackupFile::read)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't read the library Android restored", e)
                finishRestore(token)
                return@withContext true
            }
            // The settings came back by themselves.
            val wanted = saved.copy(settings = emptyMap())
            val retry = if (state == PENDING) wanted else wanted.onlyShows(state.lines().toSet(), retainPlayback = token != null)
            val result = backup.restore(retry, cloudToken = token)
            val done = result.failedFeeds.isEmpty() || lastTry
            if (done) {
                if (result.failedFeeds.isNotEmpty()) {
                    val unread = wanted.onlyShows(result.failedFeeds, retainPlayback = false)
                    write(unreadFile, unread)
                    backup.keepUnread(unread.shows)
                }
                finishRestore(token)
                watchUnread()
            } else writeMarker(stateFile, result.failedFeeds.joinToString("\n"))
            done
        }
    }

    /** Just [feeds], once the rest is back: anything you've changed since stands. */
    private fun BackupContents.onlyShows(feeds: Set<String>, retainPlayback: Boolean) = copy(
        shows = shows.filter { it.feedUrl in feeds },
        episodes = episodes.filter { it.feedUrl in feeds },
        // Resolve the entire original sequence against the database now, not just this
        // retry's feeds. The DataStore lease prevents overwriting any changed user state.
        queue = if (retainPlayback) queue else emptyList(),
        lastEpisode = if (retainPlayback) lastEpisode else null,
        listens = emptyList(),
    )

    internal companion object {
        /** In the app's files; named in data_extraction_rules.xml. */
        const val PATH = "backup/library.json.gz"
        private const val PENDING = "pending"
        private const val DONE = "done"
        private const val TAG = "LibrarySnapshot"

        fun snapshotFile(context: Context) = File(context.filesDir, PATH)

        /** There from before Android puts the first file back until [begin] has dealt with it. Never backed up. */
        fun restoredMark(context: Context) = File(context.noBackupFilesDir, "files-restored")

        /** Held to leave the mark, and to write the file only while there is none. */
        private val markLock = Any()

        /** Whether this process is the one Android puts the files back in. */
        @Volatile var restoringHere = false

        /** Call before each file Android puts back. */
        fun restoring(context: Context) {
            synchronized(markLock) {
                restoringHere = true
                restoredMark(context).writeText("")
            }
        }
    }
}

/**
 * Notes that Android is putting the app's files back. [LibrarySnapshot] can't tell by looking for its
 * file when the app starts: from Android 16 on, Android may start the app for the restore itself,
 * before the file is there or whole. Which files are backed up is left to data_extraction_rules.xml.
 */
class LibraryBackupAgent : BackupAgent() {
    override fun onRestoreFile(data: ParcelFileDescriptor?, size: Long, destination: File?, type: Int, mode: Long, mtime: Long) {
        LibrarySnapshot.restoring(this)
        super.onRestoreFile(data, size, destination, type, mode, mtime)
    }

    // Only for key-value backups, which Podcasts doesn't use (fullBackupOnly).
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit
    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit
}

/** Follows your shows again on a new phone, once it's online (see [LibrarySnapshot]). */
@HiltWorker
class RestoreLibraryWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val library: LibrarySnapshot,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        if (library.restore(lastTry = runAttemptCount >= MAX_RETRIES)) Result.success() else Result.retry()

    companion object {
        private const val NAME = "restore-library"
        private const val MAX_RETRIES = 4

        fun schedule(context: Context) {
            val request = OneTimeWorkRequestBuilder<RestoreLibraryWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
