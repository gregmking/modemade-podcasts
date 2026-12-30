package com.gregmking.modemade.podcasts.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.podcasts.data.search.CategoryCount
import com.gregmking.modemade.podcasts.data.search.DiscoverRepository
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.PodcastTopic
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.Suggestions
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/** A part of a page that loads by itself, and fails by itself. */
sealed interface Section<out T> {
    data object Loading : Section<Nothing>
    data object Failed : Section<Nothing>
    data class Ready<T>(val value: T) : Section<T>
}

internal fun <T> Section<T>.orNull(): T? = (this as? Section.Ready)?.value

/** What Discover shows. Each part has a request of its own, so one that fails leaves the others alone. */
@HiltViewModel
class DiscoverViewModel @Inject constructor(private val repository: DiscoverRepository) : ViewModel() {
    val country: String get() = repository.country

    private val _top = MutableStateFlow<Section<List<SearchResult>>>(Section.Loading)
    val top: StateFlow<Section<List<SearchResult>>> = _top

    /** Null with nothing to go by. */
    private val _suggestions = MutableStateFlow<Section<Suggestions?>>(Section.Loading)
    val suggestions: StateFlow<Section<Suggestions?>> = _suggestions

    val categories: StateFlow<List<CategoryCount>> = repository.categories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _rising = MutableStateFlow<Section<List<SearchResult>>>(if (repository.hasRising) Section.Loading else Section.Ready(emptyList()))
    val rising: StateFlow<Section<List<SearchResult>>> = _rising

    private var loadingTop: Job? = null
    private var loadingSuggestions: Job? = null
    private var loadingRising: Job? = null
    private var risingAt = 0L

    /** Asks for what isn't here yet, or has become old, and isn't on its way. What is here stays until there's something newer. */
    fun refresh() {
        // Chosen without knowing what's in the chart, the other parts may repeat it.
        if (_top.value == Section.Failed && loadingTop?.isActive != true) { loadingSuggestions?.cancel(); loadingRising?.cancel(); loadingSuggestions = null; loadingRising = null; risingAt = 0 }
        val top = loadingTop?.takeIf { it.isActive } ?: viewModelScope.launch { _top.load { repository.topShows() } }.also { loadingTop = it }
        // The other parts leave out what's already on the page.
        suspend fun shown(): List<SearchResult> { top.join(); return _top.value.orNull().orEmpty().take(TopShown) }
        if (loadingSuggestions?.isActive != true) loadingSuggestions = viewModelScope.launch { _suggestions.load { repository.suggestions(shown()) } }
        if (loadingRising?.isActive != true && repository.hasRising && (_rising.value !is Section.Ready || System.currentTimeMillis() - risingAt !in 0 until RisingKept)) {
            loadingRising = viewModelScope.launch { _rising.load { repository.rising(shown()).also { risingAt = System.currentTimeMillis() } } }
        }
    }

    private suspend fun <T> MutableStateFlow<Section<T>>.load(ask: suspend () -> T) {
        if (value !is Section.Ready) value = Section.Loading
        value = try {
            Section.Ready(ask())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (value is Section.Ready) value else Section.Failed
        }
    }

    companion object {
        /** How many of the chart either look has on the page itself, at most. */
        internal const val TopShown = 10
        private val RisingKept = TimeUnit.HOURS.toMillis(1)
    }
}

/** A long list of shows on a page of its own. */
sealed interface ShowSource {
    data object Top : ShowSource
    data object Rising : ShowSource
    data class Chart(val category: PodcastCategory, val topic: PodcastTopic? = null) : ShowSource
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ShowListViewModel @Inject constructor(private val repository: DiscoverRepository) : ViewModel() {
    val country: String get() = repository.country
    val categories: StateFlow<List<CategoryCount>> = repository.categories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** What to show, and how often it was asked for again. */
    private val asked = MutableStateFlow<Pair<ShowSource, Int>?>(null)

    val shows: StateFlow<Section<List<SearchResult>>> = asked.filterNotNull().transformLatest { (source, _) ->
        emit(Section.Loading)
        emit(
            try {
                Section.Ready(
                    when (source) {
                        ShowSource.Top -> repository.topShows()
                        ShowSource.Rising -> repository.rising(emptyList())
                        is ShowSource.Chart -> repository.topShows(source.category, source.topic)
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Section.Failed
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Section.Loading)

    fun show(source: ShowSource) { if (asked.value?.first != source) asked.value = source to 0 }
    fun retry() { asked.value = asked.value?.let { (source, times) -> source to times + 1 } }
}
