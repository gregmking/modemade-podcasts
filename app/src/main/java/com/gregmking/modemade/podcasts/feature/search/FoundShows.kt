package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.LocalSnackbarHostState
import com.gregmking.modemade.podcasts.core.ui.notice
import com.gregmking.modemade.podcasts.data.NotAFeedException
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.network.FeedLogin
import com.gregmking.modemade.podcasts.data.network.LoginRequired
import com.gregmking.modemade.podcasts.data.search.ChartCovers
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.feedKey
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What to do with a show once its feed has been read. */
enum class ShowTask { Open, Follow, PlayLatest }

/** What came of it, for the page to carry out. */
sealed interface ShowEvent {
    data class Open(val showId: Long) : ShowEvent
    data class Unfollow(val showId: Long) : ShowEvent
    data class Play(val episodeId: Long) : ShowEvent
    data class Failed(val notAFeed: Boolean) : ShowEvent
}

/** Opens, follows and plays shows from a directory, which this app may not have read yet. */
@HiltViewModel
class FoundShowsViewModel @Inject constructor(private val repository: PodcastRepository, private val covers: ChartCovers) : ViewModel() {
    /** The feeds you follow, by [feedKey], with the address each is followed by. */
    val followed: StateFlow<Map<String, String>> = repository.followedFeedUrls().map { all -> all.associateBy(::feedKey) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The feeds being read, by [feedKey]. */
    private val _busy = MutableStateFlow<Set<String>>(emptySet())
    val busy: StateFlow<Set<String>> = _busy

    /** The episodes that Latest played, by [feedKey]. */
    private val _latest = MutableStateFlow<Map<String, Long>>(emptyMap())
    val latest: StateFlow<Map<String, Long>> = _latest

    /** A private feed asking who you are, and what to do once it knows. */
    class Prompt(val request: LoginRequired, val url: String, val task: ShowTask)
    val prompt = MutableStateFlow<Prompt?>(null)

    private val events = Channel<ShowEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    suspend fun cover(appleId: Long): String? = covers.cover(appleId)

    fun start(feedUrl: String, task: ShowTask, login: FeedLogin? = null) = whileBusy(feedUrl, task) {
        val id = repository.openShow(known(feedUrl), login)
        when (task) {
            ShowTask.Open -> events.send(ShowEvent.Open(id))
            ShowTask.Follow -> repository.follow(id)
            ShowTask.PlayLatest -> repository.episodes(id).first().filter { it.type != "trailer" }.maxByOrNull { it.publishedAt }?.let { newest ->
                _latest.update { it + (feedKey(feedUrl) to newest.id) }
                events.send(ShowEvent.Play(newest.id))
            }
        }
    }

    fun unfollow(feedUrl: String) = whileBusy(feedUrl, ShowTask.Follow) { events.send(ShowEvent.Unfollow(repository.openShow(known(feedUrl)))) }

    /** Directories may have a show you follow at a slightly different address. */
    private suspend fun known(feedUrl: String): String = repository.followedFeedUrls().first().let { all ->
        if (feedUrl in all) feedUrl else feedKey(feedUrl).let { key -> all.firstOrNull { feedKey(it) == key } } ?: feedUrl
    }

    private fun whileBusy(feedUrl: String, task: ShowTask, block: suspend () -> Unit) {
        val key = feedKey(feedUrl)
        if (key in _busy.value) return
        _busy.update { it + key }
        viewModelScope.launch {
            try {
                block()
            } catch (e: LoginRequired) {
                prompt.value = Prompt(e, feedUrl, task)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                events.send(ShowEvent.Failed(notAFeed = e is NotAFeedException))
            } finally {
                _busy.update { it - key }
            }
        }
    }
}

/** The shows on a page of results or charts: how each stands, and what can be done with it. */
@Stable
internal class FoundShows(
    private val followed: Map<String, String>,
    private val busy: Set<String>,
    private val latest: Map<String, Long>,
    /** The cover of a show from Apple's charts, whose own pictures aren't ours to show. */
    val cover: suspend (appleId: Long) -> String?,
    val open: (feedUrl: String) -> Unit,
    val play: (feedUrl: String) -> Unit,
    val setFollowed: (feedUrl: String, follow: Boolean) -> Unit,
) {
    fun isFollowed(feedUrl: String): Boolean = feedKey(feedUrl) in followed
    fun isBusy(feedUrl: String): Boolean = feedKey(feedUrl) in busy
    fun latestOf(feedUrl: String): Long? = latest[feedKey(feedUrl)]
}

/** The [FoundShows] of a page, which also asks for a login and says what went wrong. */
@Composable
internal fun rememberFoundShows(onOpenShow: (Long) -> Unit, vm: FoundShowsViewModel = hiltViewModel()): FoundShows {
    val actions = LocalPlayerActions.current
    val snackbar = LocalSnackbarHostState.current
    val resources = LocalResources.current
    val openShow by rememberUpdatedState(onOpenShow)
    LaunchedEffect(vm, actions, snackbar) {
        vm.eventFlow.collect { event ->
            when (event) {
                is ShowEvent.Open -> openShow(event.showId)
                is ShowEvent.Unfollow -> actions.unfollow(event.showId)
                is ShowEvent.Play -> actions.play(event.episodeId, null)
                // Not waited for, so the next event isn't held back by the message.
                is ShowEvent.Failed -> launch { snackbar.notice(resources.getString(if (event.notAFeed) R.string.not_a_feed else R.string.show_load_failed)) }
            }
        }
    }
    val prompt by vm.prompt.collectAsStateWithLifecycle()
    prompt?.let { pending ->
        FeedLoginDialog(pending.request, { vm.prompt.value = null }) {
            vm.prompt.value = null
            vm.start(pending.url, pending.task, it)
        }
    }
    val followed by vm.followed.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val latest by vm.latest.collectAsStateWithLifecycle()
    return remember(vm, followed, busy, latest) {
        FoundShows(followed, busy, latest, vm::cover, { vm.start(it, ShowTask.Open) }, { vm.start(it, ShowTask.PlayLatest) },
            { url, follow -> if (follow) vm.start(url, ShowTask.Follow) else vm.unfollow(url) })
    }
}
