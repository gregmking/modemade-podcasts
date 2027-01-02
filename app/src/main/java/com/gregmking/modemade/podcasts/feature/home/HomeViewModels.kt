package com.gregmking.modemade.podcasts.feature.home

import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.podcasts.data.downloads.DownloadStatus
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.RefreshSummary
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.db.ShowSummary
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.settings.ShowsSort
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Collator
import javax.inject.Inject

/** The result of a pull to refresh, shown once. */
enum class RefreshProblem { SomeFailed, Offline }

/** Pull to refresh for the tabs: checks every followed show. */
abstract class RefreshingViewModel(
    private val repository: PodcastRepository,
    private val downloads: DownloadRepository,
) : ViewModel() {
    val refreshing = MutableStateFlow(false)
    val problem = MutableStateFlow<RefreshProblem?>(null)

    fun refresh() {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            try {
                val summary = downloads.autoDownloadAfter(RefreshSummary::newEpisodeIds) { repository.refreshAll() }
                problem.value = when {
                    summary.allFailed -> RefreshProblem.Offline
                    summary.failed > 0 -> RefreshProblem.SomeFailed
                    else -> null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                problem.value = RefreshProblem.Offline
            } finally {
                refreshing.value = false
            }
        }
    }

    /** [shown] has been put in a message. A newer problem stays, to be shown next. */
    fun problemShown(shown: RefreshProblem) { problem.compareAndSet(shown, null) }
}

/** New: episodes filtered All, Unplayed or Started. It opens on Unplayed. */
enum class NewFilter { All, Unplayed, Started }

/** The episode you left off in, and its chapters. */
data class Unfinished(val item: EpisodeWithShow, val chapters: List<ChapterEntity>)

data class NewState(
    val episodes: List<EpisodeWithShow>,
    /** How many there are before filtering. */
    val total: Int,
    val filter: NewFilter,
    /** What to go back to first. It isn't also in [episodes]. */
    val unfinished: Unfinished? = null,
    val following: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NewViewModel @Inject constructor(
    repository: PodcastRepository,
    settings: SettingsRepository,
    downloads: DownloadRepository,
) : RefreshingViewModel(repository, downloads) {
    private val filter = MutableStateFlow(NewFilter.Unplayed)

    // Marking an episode as played puts it first in History, so the one you left off in can be further down.
    private val unfinished = if (PlatformWays.newByDay) flowOf(null) else settings.historyClearedAt.flatMapLatest { repository.history(it) }
        .map { all -> all.firstOrNull { !it.episode.played }?.takeIf { (it.episode.lastPlayedAt ?: 0L) > System.currentTimeMillis() - RECENT_MS } }
        .distinctUntilChanged()
        .flatMapLatest { item -> if (item == null) flowOf(null) else repository.chapters(item.episode.id).map { Unfinished(item, it) } }

    val state: StateFlow<NewState?> = combine(
        repository.newEpisodes(), filter, unfinished, repository.followedShows().map { it.isNotEmpty() }.distinctUntilChanged(),
    ) { all, f, last, following ->
        val rest = all.filter { it.episode.id != last?.item?.episode?.id }
        val shown = when (f) {
            NewFilter.All -> rest
            NewFilter.Unplayed -> rest.filter { !it.episode.played }
            NewFilter.Started -> rest.filter { !it.episode.played && it.episode.positionMs > 0 }
        }
        NewState(shown, rest.size, f, last, following)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setFilter(f: NewFilter) { filter.value = f }

    private companion object {
        /** Left longer than this, an episode is one you stopped listening to. */
        val RECENT_MS = TimeUnit.DAYS.toMillis(30)
    }
}

data class ShowsState(val shows: List<ShowSummary>, val sort: ShowsSort, val grid: Boolean)

@HiltViewModel
class ShowsViewModel @Inject constructor(
    repository: PodcastRepository,
    private val settings: SettingsRepository,
    downloads: DownloadRepository,
) : RefreshingViewModel(repository, downloads) {
    private val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }

    val state: StateFlow<ShowsState?> = combine(repository.followedShows(), settings.showsSort, settings.showsGrid) { shows, sort, grid ->
        val sorted = when (sort) {
            ShowsSort.Recent -> shows.sortedWith(compareByDescending<ShowSummary> { it.latestAt ?: 0L }.thenBy(collator) { it.show.title })
            ShowsSort.Title -> shows.sortedWith(compareBy(collator) { it.show.title.removePrefix("The ") })
            ShowsSort.Followed -> shows.sortedByDescending { it.show.followedAt ?: 0L }
        }
        ShowsState(sorted, sort, grid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setSort(sort: ShowsSort) { viewModelScope.launch { settings.setShowsSort(sort) } }
    fun setGrid(grid: Boolean) { viewModelScope.launch { settings.setShowsGrid(grid) } }
}

data class HistoryState(
    val inProgress: List<EpisodeWithShow>,
    val played: List<EpisodeWithShow>,
    val saved: Int = 0,
    val downloaded: Int = 0,
    val downloading: Int = 0,
    val failed: Int = 0,
    val queued: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: PodcastRepository,
    private val settings: SettingsRepository,
    downloads: DownloadRepository,
) : ViewModel() {
    private val kept = combine(
        repository.savedCount(),
        repository.downloadedCount(),
        downloads.tasks.map { tasks -> tasks.values.groupingBy { it.status }.eachCount() },
    ) { saved, downloaded, active -> Triple(saved, downloaded, active) }
        .distinctUntilChanged() // Room re-reports these on every episode change, such as a saved position.

    val state: StateFlow<HistoryState?> = combine(settings.historyClearedAt.flatMapLatest { repository.history(it) }, kept) { all, (saved, downloaded, counts) ->
        val (played, inProgress) = all.partition { it.episode.played }
        val running = counts[DownloadStatus.Running] ?: 0
        val failed = counts[DownloadStatus.Failed] ?: 0
        HistoryState(inProgress, played, saved, downloaded, running, failed, counts.values.sum() - running - failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun clear() { viewModelScope.launch { settings.setHistoryClearedAt(System.currentTimeMillis()) } }
}
