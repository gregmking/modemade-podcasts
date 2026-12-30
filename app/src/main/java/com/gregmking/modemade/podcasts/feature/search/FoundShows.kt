package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.notice
import com.gregmking.modemade.podcasts.data.NotAFeedException
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.data.network.FeedLogin
import com.gregmking.modemade.podcasts.data.network.LoginRequired
import com.gregmking.modemade.podcasts.data.search.ChartCovers
import com.gregmking.modemade.podcasts.data.search.feedKey
import com.gregmking.modemade.podcasts.feature.player.PlayerActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What to do with a show once its feed has been read. */
enum class ShowTask { Open, Follow, PlayLatest }

/** What came of it, for the page to carry out. */
sealed interface ShowEvent {
    data class Open(val showId: Long) : ShowEvent
    data class Unfollow(val showId: Long) : ShowEvent
    data class Play(val episodeId: Long) : ShowEvent
    data class Failed(val notAFeed: Boolean) : ShowEvent
    /** A private feed asked who you are when you had already gone elsewhere. */
    data object NeedsLogin : ShowEvent
}

/** Opens, follows and plays shows from a directory, which this app may not have read yet. One for the whole app, so leaving a page doesn't stop what was asked for there. */
@HiltViewModel
class FoundShowsViewModel @Inject constructor(
    private val repository: PodcastRepository,
    private val covers: ChartCovers,
    private val downloads: DownloadRepository,
) : ViewModel() {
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

    /** Asked one after the other. */
    private val _prompts = MutableStateFlow<List<Prompt>>(emptyList())
    val prompts: StateFlow<List<Prompt>> = _prompts

    /** The show you're waiting to see, and the one to hear, by [feedKey]. */
    private var opening: String? = null
    private var playing: String? = null

    /** How often you went elsewhere. */
    private var moves = 0

    private val events = Channel<ShowEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    suspend fun cover(appleId: Long): String? = covers.cover(appleId)

    /** You went elsewhere, so a show that is still loading shouldn't open or play over that. */
    fun moveOn() { opening = null; playing = null; moves++ }

    /** Something else plays now, which a show that is still loading shouldn't cut off. */
    fun playbackChanged() { playing = null }

    fun answered(prompt: Prompt) = _prompts.update { it - prompt }

    fun start(feedUrl: String, task: ShowTask, login: FeedLogin? = null) {
        when (task) {
            ShowTask.Open -> opening = feedKey(feedUrl)
            ShowTask.PlayLatest -> playing = feedKey(feedUrl)
            ShowTask.Follow -> {}
        }
        whileBusy(feedUrl, task) { carryOut(feedUrl, task, login) }
    }

    private suspend fun carryOut(feedUrl: String, task: ShowTask, login: FeedLogin?) {
        val id = repository.openShow(known(feedUrl), login)
        when (task) {
            ShowTask.Open -> if (stillWanted(feedUrl, task)) events.send(ShowEvent.Open(id))
            ShowTask.Follow -> repository.follow(id)
            ShowTask.PlayLatest -> {
                readAgain(id, login)
                repository.episodes(id).first().filter { it.type != "trailer" }.maxByOrNull { it.publishedAt }?.let { newest ->
                    if (!stillWanted(feedUrl, task)) return@let
                    _latest.update { it + (feedKey(feedUrl) to newest.id) }
                    events.send(ShowEvent.Play(newest.id))
                }
            }
        }
    }

    /** A show opened before may have newer episodes by now. Without a good connection, the ones it has will do; the rest arrive later. */
    private suspend fun readAgain(showId: Long, login: FeedLogin?) {
        if (!repository.isOld(showId)) return
        try {
            withTimeoutOrNull(LongestWait) { downloads.autoDownloadAfter({ ids: List<Long> -> ids }) { repository.refreshWithNewIds(showId, login) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: LoginRequired) {
            throw e
        } catch (_: Exception) {
        }
    }

    private fun stillWanted(feedUrl: String, task: ShowTask) = when (task) {
        ShowTask.Open -> opening == feedKey(feedUrl)
        ShowTask.PlayLatest -> playing == feedKey(feedUrl)
        ShowTask.Follow -> true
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
        val before = moves
        viewModelScope.launch {
            try {
                block()
            } catch (e: LoginRequired) {
                if (stillWanted(feedUrl, task)) {
                    if (moves == before) _prompts.update { it + Prompt(e, feedUrl, task) } else events.send(ShowEvent.NeedsLogin)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (stillWanted(feedUrl, task)) events.send(ShowEvent.Failed(notAFeed = e is NotAFeedException))
            } finally {
                _busy.update { it - key }
            }
            if (task == ShowTask.PlayLatest && playing == key) playing = null
            if (opening == key) {
                opening = null
                // Tapped while something else was done with it.
                if (task != ShowTask.Open) start(feedUrl, ShowTask.Open)
            }
        }
    }

    private companion object {
        /** How long Latest looks for newer episodes, in ms, before it plays what is here. */
        const val LongestWait = 4_000L
    }
}

/** The shows on a page of results or charts: how each stands, and what can be done with it. */
@Stable
internal class FoundShows(
    private val followed: State<Map<String, String>>,
    private val busy: State<Set<String>>,
    private val latest: State<Map<String, Long>>,
    /** The cover of a show from Apple's charts, whose own pictures aren't ours to show. */
    val cover: suspend (appleId: Long) -> String?,
    val open: (feedUrl: String) -> Unit,
    val play: (feedUrl: String) -> Unit,
    val setFollowed: (feedUrl: String, follow: Boolean) -> Unit,
) {
    fun isFollowed(feedUrl: String): Boolean = feedKey(feedUrl) in followed.value
    fun isBusy(feedUrl: String): Boolean = feedKey(feedUrl) in busy.value
    fun latestOf(feedUrl: String): Long? = latest.value[feedKey(feedUrl)]

    /** The same shows, with something to do [first] when one is opened. */
    fun opening(first: () -> Unit) = FoundShows(followed, busy, latest, cover, { first(); open(it) }, play, setFollowed)
}

/**
 * The [FoundShows] of the whole app, which also asks for a login and says what went wrong. [place] is where you are:
 * a show that is still loading when that changes no longer opens or plays, nor plays once [nowPlaying] is another episode.
 */
@Composable
internal fun rememberFoundShows(place: () -> Any?, nowPlaying: () -> Long?, actions: PlayerActions, snackbar: SnackbarHostState, onOpenShow: (Long) -> Unit, vm: FoundShowsViewModel = hiltViewModel()): FoundShows {
    val resources = LocalResources.current
    val openShow by rememberUpdatedState(onOpenShow)
    val where by rememberUpdatedState(place)
    val hearing by rememberUpdatedState(nowPlaying)
    LaunchedEffect(vm) { snapshotFlow { where() }.drop(1).collect { vm.moveOn() } }
    LaunchedEffect(vm) { snapshotFlow { hearing() }.drop(1).collect { vm.playbackChanged() } }
    LaunchedEffect(vm, actions, snackbar) {
        vm.eventFlow.collect { event ->
            when (event) {
                is ShowEvent.Open -> openShow(event.showId)
                is ShowEvent.Unfollow -> actions.unfollow(event.showId)
                is ShowEvent.Play -> actions.play(event.episodeId, null)
                // Not waited for, so the next event isn't held back by the message.
                ShowEvent.NeedsLogin -> launch { snackbar.notice(resources.getString(R.string.show_needs_login)) }
                is ShowEvent.Failed -> launch { snackbar.notice(resources.getString(if (event.notAFeed) R.string.not_a_feed else R.string.show_load_failed)) }
            }
        }
    }
    val prompts by vm.prompts.collectAsStateWithLifecycle()
    prompts.firstOrNull()?.let { pending ->
        key(pending) { FeedLoginDialog(pending.request, { vm.answered(pending) }) {
            vm.answered(pending)
            vm.start(pending.url, pending.task, it)
        } }
    }
    val followed = vm.followed.collectAsStateWithLifecycle()
    val busy = vm.busy.collectAsStateWithLifecycle()
    val latest = vm.latest.collectAsStateWithLifecycle()
    return remember(vm, followed, busy, latest) {
        FoundShows(followed, busy, latest, vm::cover, { vm.start(it, ShowTask.Open) }, { vm.start(it, ShowTask.PlayLatest) },
            { url, follow -> if (follow) vm.start(url, ShowTask.Follow) else vm.unfollow(url) })
    }
}
