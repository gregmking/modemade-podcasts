package com.gregmking.modemade.podcasts.data.refresh

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gregmking.modemade.podcasts.data.LibraryDuplicates
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.RefreshSummary
import com.gregmking.modemade.podcasts.data.backup.LibrarySnapshot
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/** Checks followed shows for new episodes in the background, every few hours, when online. */
@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: PodcastRepository,
    private val downloads: DownloadRepository,
    private val notifier: EpisodeNotifier,
    private val library: LibrarySnapshot,
    private val duplicates: LibraryDuplicates,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val summary = downloads.autoDownloadAfter(RefreshSummary::newEpisodeIds) {
            val read = repository.refreshAll()
            // Reading a show can be what shows that it's another one's double. Before anything is told or
            // downloaded about its new episodes, so that neither is for one that goes.
            val joined = if (library.isSettled()) duplicates.tryJoin() else emptyMap()
            read.copy(newEpisodeIds = read.newEpisodeIds.map { joined[it] ?: it }.distinct()).also { notifier.notifyNewEpisodes(it.newEpisodeIds) }
        }
        // What's been played since the app was last on screen, for Android's backup.
        library.trySave()
        // Some feeds failing is normal (a host is down). All of them failing is more likely the
        // connection, so try again later.
        return if (summary.allFailed && runAttemptCount < 3) Result.retry() else Result.success()
    }

    companion object {
        private const val NAME = "refresh-shows"
        const val INTERVAL_HOURS = 4L

        /** Schedules the periodic check; keeps an existing schedule as it is. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
