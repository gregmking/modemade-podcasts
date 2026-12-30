package com.gregmking.modemade.podcasts.feature.search

import kotlinx.coroutines.isActive
import androidx.lifecycle.ViewModel
import com.gregmking.modemade.podcasts.data.network.LoginRequired
import com.gregmking.modemade.podcasts.data.network.FeedLogin
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.podcasts.data.NotAFeedException
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.search.PodcastIndex
import com.gregmking.modemade.podcasts.data.search.SearchNotConfiguredException
import com.gregmking.modemade.podcasts.data.search.SearchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Narrows search to one kind of result. */
enum class SearchScope { Shows, YourEpisodes }

/** What the search view shows for the current query. */
sealed interface SearchState {
    /** Nothing typed yet. */
    data object Idle : SearchState
    data object Loading : SearchState
    data class Results(
        val query: String,
        /** The show it's surely about, which isn't among [shows]. */
        val best: SearchResult?,
        val shows: List<SearchResult>,
        val episodes: List<EpisodeWithShow>,
        val scope: SearchScope?,
        /** The query looks like a feed address; offer to add it directly. */
        val feedUrl: String?,
    ) : SearchState {
        val count: Int get() = shows.size + episodes.size + if (best == null) 0 else 1
    }
    data class Failed(val query: String, val reason: Reason, val feedUrl: String?, val episodes: List<EpisodeWithShow>) : SearchState
    enum class Reason { Offline, NotConfigured }
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val index: PodcastIndex,
    private val repository: PodcastRepository,
    private val recent: RecentSearches,
) : ViewModel() {
    val recentTerms: StateFlow<List<String>> = recent.terms

    /** What's typed was worth searching for: the keyboard's search button, or a result opened. */
    fun remember() = recent.add(request.value.text)
    fun forget(term: String) = recent.remove(term)

    private data class Request(val text: String, val scope: SearchScope?)
    private val request = MutableStateFlow(Request("", null))
    private val _scope = MutableStateFlow<SearchScope?>(null)

    /** The kind of result to show, or null for both. */
    val scope: StateFlow<SearchScope?> = _scope
    private val _state = MutableStateFlow<SearchState>(SearchState.Idle)

    /** The results, with your episodes among them kept current as you play or mark them. */
    val state: StateFlow<SearchState> = _state.flatMapLatest { s ->
        when {
            s is SearchState.Results && s.episodes.isNotEmpty() -> repository.live(s.episodes).map { s.copy(episodes = it) }
            s is SearchState.Failed && s.episodes.isNotEmpty() -> repository.live(s.episodes).map { s.copy(episodes = it) }
            else -> flowOf(s)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchState.Idle)

    /** The last full results, so changing [scope] doesn't ask Podcast Index again. */
    private var found: SearchState.Results? = null

    init {
        viewModelScope.launch {
            // Debounce the pair. Resetting the filter must never submit the previous local-only
            // query to the directory, even when clearing and closing search in the same frame.
            request.debounce { if (it.text.isEmpty()) 0L else 400L }.collectLatest { (q, scope) ->
                if (q.isEmpty()) { _state.value = SearchState.Idle; return@collectLatest }
                if (scope == SearchScope.YourEpisodes) {
                    // Only this phone is searched, so nothing is sent.
                    _state.value = SearchState.Results(q, null, emptyList(), repository.searchEpisodes(q), scope, feedUrl = null)
                    return@collectLatest
                }
                found?.takeIf { it.query == q }?.let {
                    _state.value = if (scope == null) it else it.copy(episodes = emptyList(), scope = scope)
                    return@collectLatest
                }
                _state.value = SearchState.Loading
                val address = looksLikeAddress(q)
                val feedUrl = if (address) PodcastRepository.normalizeFeedUrl(q) else null
                val episodes = repository.searchEpisodes(q)
                _state.value = try {
                    val shows = if (address) emptyList() else mergeListings(index.search(q), repository.followedFeedUrls().first())
                    val best = bestMatch(q, shows)
                    SearchState.Results(q, best, shows.filter { it !== best }, episodes, scope = null, feedUrl).also { found = it }
                        .let { if (scope == null) it else it.copy(episodes = emptyList(), scope = scope) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: SearchNotConfiguredException) {
                    SearchState.Failed(q, SearchState.Reason.NotConfigured, feedUrl, episodes.takeIf { scope == null }.orEmpty())
                } catch (_: Exception) {
                    SearchState.Failed(q, SearchState.Reason.Offline, feedUrl, episodes.takeIf { scope == null }.orEmpty())
                }
            }
        }
    }

    fun setQuery(text: String) {
        val term = text.trim()
        if (term.isEmpty()) _scope.value = null
        // A pasted feed should work even after searching just the local library.
        if (looksLikeAddress(term)) _scope.value = null
        request.value = Request(term, _scope.value)
    }

    fun setScope(scope: SearchScope?) {
        _scope.value = scope
        request.update { it.copy(scope = scope) }
    }

    private fun looksLikeAddress(q: String) =
        "://" in q || addressPrefix.containsMatchIn(q)

    private companion object {
        // Accept a bare host with a port, query or fragment as well as the conventional /feed.
        val addressPrefix = Regex("""(?i)^(?:(?:feed|itpc|podcast|pcast):|[^\s/:@]+(?:\.[^\s/.:?#@]+)+(?::\d+)?(?:[/?#]|$))""")
    }
}
