package com.gregmking.modemade.podcasts.feature.episode

import com.gregmking.modemade.podcasts.core.design.rememberTapHaptics
import com.gregmking.modemade.podcasts.core.ui.rememberTaskOf
import com.gregmking.modemade.podcasts.feature.episodes.playedAction
import com.gregmking.modemade.podcasts.feature.episodes.downloadAction
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import androidx.compose.runtime.Immutable
import android.text.format.Formatter
import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.design.SkinText
import com.gregmking.modemade.podcasts.core.ui.Icon
import com.gregmking.modemade.podcasts.core.ui.Text
import com.gregmking.modemade.design.api.AppLoadingPage
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.podcasts.core.ui.DownloadMark
import com.gregmking.modemade.podcasts.core.ui.PlatformPage
import com.gregmking.modemade.podcasts.core.design.SegmentInnerCorner
import com.gregmking.modemade.podcasts.core.design.EpisodeButtonsReach
import com.gregmking.modemade.podcasts.core.design.EpisodeInset
import com.gregmking.modemade.podcasts.core.design.EpisodeNotesInset
import com.gregmking.modemade.podcasts.core.design.ShowSide
import com.gregmking.modemade.podcasts.core.ui.icon
import com.gregmking.modemade.podcasts.core.ui.label
import com.gregmking.modemade.podcasts.data.downloads.DownloadStatus
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppDialog
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import com.gregmking.modemade.podcasts.core.ui.IconButton
import com.gregmking.modemade.podcasts.core.ui.IconToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.openSafely
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.ConnectedButton
import com.gregmking.modemade.podcasts.core.ui.ConnectedButtons
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.LocalDownloads
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.authorIfNotTitle
import com.gregmking.modemade.podcasts.core.ui.publishDate
import com.gregmking.modemade.podcasts.core.ui.runningTime
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.ai.TranscriptAnalyzer
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.db.TranscriptEntity
import com.gregmking.modemade.podcasts.data.transcript.TranscriptRepository
import com.gregmking.modemade.podcasts.feature.episodes.ChapterRow
import com.gregmking.modemade.podcasts.feature.episodes.EpisodeProgress
import com.gregmking.modemade.podcasts.feature.episodes.sectionHeader
import com.gregmking.modemade.podcasts.feature.episodes.shareIntent
import com.gregmking.modemade.podcasts.feature.home.EmptyState
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = EpisodeViewModel.Factory::class)
class EpisodeViewModel @AssistedInject constructor(
    @Assisted private val episodeId: Long,
    private val repository: PodcastRepository,
    private val transcripts: TranscriptRepository,
    private val analyzer: TranscriptAnalyzer,
) : ViewModel() {
    val episode: StateFlow<EpisodeWithShow?> = repository.episodeWithShow(episodeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    /** The episode was looked for and isn't there, rather than still loading. */
    val missing: StateFlow<Boolean> = repository.episodeWithShow(episodeId).map { it == null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val chapters: StateFlow<List<ChapterEntity>> = repository.chapters(episodeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val transcript: StateFlow<TranscriptEntity?> = transcripts.transcriptRecord(episodeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Who makes the show. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val author: StateFlow<String?> = repository.episodeWithShow(episodeId)
        .map { it?.episode?.showId }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.show(id).map { it?.author } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val e = repository.episode(episodeId).first() ?: return@launch
            launch { repository.loadChapters(e) }
            if (e.transcriptUrl != null) launch { transcripts.ensureShowTranscript(e) }
        }
    }

    /** Makes chapters from the transcript, if the episode has none, while the episode page is in the foreground. */
    fun analyzeTranscript() {
        viewModelScope.launch { analyzer.analyze(episodeId) }
    }

    @AssistedFactory
    interface Factory {
        fun create(episodeId: Long): EpisodeViewModel
    }
}

/**
 * An episode's page: its artwork and show, when it came out and how long it is, Play (or Resume,
 * or Pause) beside Mark played, its chapters, and its show notes with working links and times.
 */
@Composable
fun EpisodeScreen(
    episodeId: Long,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenShow: (Long) -> Unit,
    onOpenTranscript: (episodeId: Long, title: String) -> Unit,
    vm: EpisodeViewModel = hiltViewModel<EpisodeViewModel, EpisodeViewModel.Factory>(key = "episode-$episodeId") { it.create(episodeId) },
) {
    val item by vm.episode.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    val allChapters by vm.chapters.collectAsStateWithLifecycle()
    val chapters = remember(allChapters) { allChapters.filter { it.toc } }
    val hasChapterArt = remember(chapters) { chapters.any { !it.imageUrl.isNullOrBlank() } }
    val autoChapters = chapters.firstOrNull()?.source == ChapterEntity.CHAPTERS_MODEL
    val storedTranscript by vm.transcript.collectAsStateWithLifecycle()
    val transcriptReady = storedTranscript?.let { it.complete && it.timed } == true
    LaunchedEffect(episodeId, transcriptReady) {
        if (transcriptReady) vm.analyzeTranscript()
    }
    val author by vm.author.collectAsStateWithLifecycle()
    val nowPlaying = LocalNowPlaying.current
    val downloads = LocalDownloads.current
    val actions = LocalPlayerActions.current
    val haptics = rememberUiHaptics()
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val uriHandler = LocalUriHandler.current
    val taps = rememberTapHaptics()
    var menuOpen by remember { mutableStateOf(false) }
    var confirmRemoveDownload by remember { mutableStateOf(false) }

    val toolbarActions: @Composable RowScope.() -> Unit = {
                val e = item
                if (e != null) {
                    val ep = e.episode
                    val task = downloads.taskOf(ep.id)
                    val downloadProgress = task?.progress
                    IconToggleButton(
                        checked = ep.isSaved,
                        onCheckedChange = { haptics(UiHaptic.Select); actions.setSaved(ep.id, it) },
                    ) {
                        Icon(
                            painterResource(if (ep.isSaved) AppIcons.BookmarkFilled else AppIcons.Bookmark),
                            contentDescription = stringResource(if (ep.isSaved) R.string.remove_saved else R.string.save_episode),
                            tint = if (ep.isSaved) Modemade.tokens.colors.accent else Modemade.tokens.colors.secondaryText,
                        )
                    }
                    if (!PlatformWays.toolsInPage) when {
                        task != null && task.status != DownloadStatus.Running -> {
                            val retry = task.status == DownloadStatus.Failed
                            IconButton(onClick = {
                                haptics(UiHaptic.Press)
                                if (retry) actions.download(ep.id) else actions.cancelDownload(ep.id)
                            }) {
                                val action = stringResource(if (retry) R.string.retry_download else R.string.cancel_download)
                                Icon(painterResource(task.status.icon), "${stringResource(task.status.label)}. $action",
                                    tint = if (retry) Modemade.tokens.colors.error else Modemade.tokens.colors.accent)
                            }
                        }
                        downloadProgress != null -> IconButton(
                            onClick = { actions.cancelDownload(ep.id) },
                        ) {
                            DownloadMark(downloadProgress, stringResource(R.string.cancel_download))
                        }
                        // One tap away from deleting the file, so it asks first.
                        ep.isDownloaded -> IconButton(
                            onClick = { haptics(UiHaptic.Press); confirmRemoveDownload = true },
                        ) {
                            Icon(
                                painterResource(AppIcons.DownloadDone),
                                contentDescription = stringResource(R.string.remove_download),
                                tint = Modemade.tokens.colors.accent,
                            )
                        }
                        ep.canDownload -> IconButton(
                            onClick = { haptics(UiHaptic.Press); actions.download(ep.id) },
                        ) {
                            Icon(
                                painterResource(AppIcons.Download),
                                contentDescription = stringResource(R.string.download),
                            )
                        }
                    }
                    if (!PlatformWays.toolsInPage) IconButton(onClick = { context.startActivity(shareIntent(e)) }) {
                        Icon(painterResource(AppIcons.Share), contentDescription = stringResource(R.string.share))
                    }
                    if (confirmRemoveDownload) AppDialog(
                        stringResource(R.string.remove_download_title), stringResource(R.string.remove_download_message),
                        stringResource(R.string.remove), stringResource(R.string.cancel),
                        onConfirm = { confirmRemoveDownload = false; actions.removeDownload(ep.id) },
                        onDismiss = { confirmRemoveDownload = false }, destructive = true,
                    )
                }
                if (e != null) Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(painterResource(AppIcons.MoreVert), contentDescription = stringResource(R.string.more_options))
                    }
                    GroupedMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        groups = listOf(
                            listOfNotNull(
                                MenuAction(R.string.play_next, AppIcons.PlaylistPlay) { actions.playNext(episodeId) }.takeIf { !nowPlaying.isCurrent(episodeId) },
                                when {
                                    nowPlaying.isCurrent(episodeId) -> null
                                    nowPlaying.isUpNext(episodeId) -> MenuAction(R.string.remove_from_queue, AppIcons.RemoveFromQueue) { actions.removeFromUpNext(episodeId) }
                                    else -> MenuAction(R.string.add_to_queue, AppIcons.AddToQueue) { actions.addToUpNext(episodeId) }
                                },
                                playedAction(e.episode, actions, taps).takeIf { PlatformWays.toolsInPage },
                            ),
                            listOfNotNull(
                                MenuAction(R.string.share, AppIcons.Share) { context.startActivity(shareIntent(e)) }.takeIf { PlatformWays.toolsInPage },
                                MenuAction(R.string.share_time, AppIcons.Share) {
                                    val at = actions.positionOf(episodeId) ?: e.episode.positionMs
                                    context.startActivity(shareIntent(e, at))
                                }.takeIf { nowPlaying.isCurrent(episodeId) || e.episode.positionMs > 0L },
                                MenuAction(R.string.go_to_show, AppIcons.Podcasts) { onOpenShow(e.episode.showId) },
                                e.episode.link?.let { link -> MenuAction(R.string.open_website, AppIcons.OpenInNew) { uriHandler.openSafely(link) } },
                            ),
                        ).filter { it.isNotEmpty() },
                    )
                }
            }

    PlatformPage("", null, large = false, onBack = onBack, modifier = Modifier.padding(start = contentPadding.calculateStartPadding(layoutDirection), end = contentPadding.calculateEndPadding(layoutDirection)),
        actions = toolbarActions) {
        val e = item
        if (e == null && missing) {
            EmptyState(stringResource(R.string.episode_missing_title), stringResource(R.string.episode_missing_message), scene = EmptyScene.Shows)
            return@PlatformPage
        }
        if (e == null) {
            AppLoadingPage(stringResource(R.string.loading_episode), scene = EmptyScene.Shows, top = 0.dp, bottom = contentPadding.calculateBottomPadding())
            return@PlatformPage
        }
        val episode = e.episode
        val current = nowPlaying.isCurrent(episode.id)
        val playing = current && nowPlaying.playing
        // Where you are: live while it's the episode loaded, otherwise where you stopped.
        val position by produceState(episode.positionMs, episode.positionMs, current, playing) {
            do {
                value = actions.positionOf(episode.id) ?: episode.positionMs
                delay(500)
            } while (playing)
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                contentPadding = PaddingValues(start = ShowSide, end = ShowSide, bottom = contentPadding.calculateBottomPadding() + 24.dp),
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
            ) {
                item(key = "header") {
                    PlatformEpisodeHead(episodeHead(e, author, position, playing, { onOpenShow(episode.showId) }, {
                        if (current) actions.togglePause() else actions.play(episode.id, null)
                    }) { actions.setPlayed(episode.id, !episode.played) })
                }
                item(key = "transcript") {
                    val transcriptNote = when {
                        storedTranscript?.source == TranscriptEntity.SOURCE_DEVICE -> R.string.transcript_from_device
                        storedTranscript != null || episode.transcriptUrl != null -> R.string.transcript_from_show
                        else -> null
                    }
                    PlatformTranscriptRow(stringResource(R.string.transcript), transcriptNote?.let { stringResource(it) }, Modifier.padding(top = 20.dp),
                        if (PlatformWays.toolsInPage) episodeDownload(episode) { confirmRemoveDownload = true } else null) {
                        onOpenTranscript(episode.id, episode.title)
                    }
                }
                if (chapters.isNotEmpty()) {
                    if (autoChapters) {
                        item(key = "heading:chapters", contentType = "header") {
                            Column(Modifier.padding(start = EpisodeNotesInset, top = 20.dp, bottom = 8.dp)) {
                                Text(
                                    stringResource(R.string.chapters),
                                    style = Modemade.tokens.typography.label,
                                    color = Modemade.tokens.colors.accent,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(
                                    stringResource(R.string.chapters_auto_generated),
                                    style = Modemade.tokens.typography.caption,
                                    color = Modemade.tokens.colors.secondaryText,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    } else {
                        sectionHeader("chapters") { stringResource(R.string.chapters) }
                    }
                    val here = if (current) chapters.indexOfLast { it.startMs <= position } else -1
                    itemsIndexed(chapters, key = { _, c -> "chapter:" + c.startMs }) { i, chapter ->
                        ChapterRow(
                            chapter, i, chapters.size,
                            current = i == here,
                            playing = playing,
                            container = Modemade.tokens.colors.surface,
                            onClick = { actions.play(episode.id, chapter.startMs) },
                            showArtwork = hasChapterArt,
                            fallbackArtUrl = e.imageUrl,
                        )
                    }
                }
                episode.description?.let { html ->
                    sectionHeader("notes") { stringResource(R.string.show_notes) }
                    item(key = "notes") {
                        val linkColor = Modemade.tokens.colors.accent
                        val text = remember(html, episode.durationMs, linkColor, actions) {
                            AnnotatedString.fromHtml(html.trim()).withTimestamps(
                                episode.durationMs,
                                TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold)),
                            ) { ms -> actions.play(episode.id, ms) }
                        }
                        Text(
                            text,
                            style = Modemade.tokens.typography.body,
                            modifier = Modifier.padding(horizontal = EpisodeNotesInset),
                        )
                    }
                }
            }
        }
    }
}

/** What an episode's page starts with. The skin lays it out. */
@Immutable
internal class EpisodeHeadParts(
    val item: EpisodeWithShow,
    val author: String?,
    val position: Long,
    /** When it came out, which one it is and how long, then how much of it is left. */
    val details: List<String>,
    /** "12 min left", once it is started. */
    val left: String?,
    val playing: Boolean,
    val onShow: () -> Unit,
    val play: ConnectedButton,
    val markPlayed: ConnectedButton,
    /** Puts it up next, or takes it out. Null for the one that's on. */
    val queue: ConnectedButton?,
)

@Composable
private fun episodeHead(item: EpisodeWithShow, author: String?, position: Long, playing: Boolean, onShow: () -> Unit, onPlay: () -> Unit, onPlayed: () -> Unit): EpisodeHeadParts {
    val episode = item.episode
    val nowPlaying = LocalNowPlaying.current
    val actions = LocalPlayerActions.current
    val current = nowPlaying.isCurrent(episode.id)
    val queued = nowPlaying.isUpNext(episode.id)
    val left = if (!episode.played && position > 0 && episode.durationMs != null)
        stringResource(R.string.time_left, runningTime((episode.durationMs - position).coerceAtLeast(0))) else null
    return EpisodeHeadParts(
        item, authorIfNotTitle(author, item.showTitle), position,
        details = listOfNotNull(
            publishDate(episode.publishedAt).takeIf { it.isNotEmpty() },
            when {
                episode.season != null && episode.number != null -> stringResource(R.string.season_episode, episode.season, episode.number)
                episode.number != null -> stringResource(R.string.episode_number, episode.number)
                else -> null
            },
            episode.durationMs?.let { runningTime(it) },
            if (episode.played) stringResource(R.string.played) else left,
        ),
        left = left, playing = playing, onShow = onShow,
        play = ConnectedButton(
            icon = if (playing) AppIcons.PauseFilled else AppIcons.PlayArrowFilled,
            label = stringResource(
                when {
                    playing -> R.string.pause
                    current || (episode.positionMs > 0 && !episode.played) -> R.string.resume
                    else -> R.string.play
                },
            ),
            onClick = onPlay,
        ),
        markPlayed = ConnectedButton(
            icon = if (episode.played) AppIcons.CheckCircleFilled else AppIcons.CheckCircle,
            label = stringResource(if (episode.played) R.string.mark_unplayed else R.string.mark_played),
            onClick = onPlayed,
        ),
        queue = if (current) null else ConnectedButton(
            icon = if (queued) AppIcons.RemoveFromQueue else AppIcons.AddToQueue,
            label = stringResource(if (queued) R.string.swipe_unqueue else R.string.swipe_queue),
        ) { if (queued) actions.removeFromUpNext(episode.id) else actions.addToUpNext(episode.id) },
    )
}

/** Its show, then its name, and under that how far you are and two buttons. */
@Composable
internal fun EpisodeHead(parts: EpisodeHeadParts) {
    val e = parts.item
    Column(Modifier.fillMaxWidth().padding(horizontal = EpisodeInset, vertical = 8.dp)) {
        Row(
            Modifier.clip(RoundedCornerShape(SegmentInnerCorner)).clickable(onClick = parts.onShow),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Artwork(e.imageUrl, 56.dp)
            Column(Modifier.weight(1f, fill = false)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        e.showTitle,
                        style = SkinText.name,
                        color = Modemade.tokens.colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(painterResource(AppIcons.ChevronRight), contentDescription = null, tint = Modemade.tokens.colors.accent, modifier = Modifier.size(20.dp))
                }
                parts.author?.let {
                    Text(it, style = Modemade.tokens.typography.supporting, color = Modemade.tokens.colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Text(e.episode.title, style = SkinText.episode, modifier = Modifier.padding(top = 20.dp).semantics { heading() })
        Text(
            parts.details.joinToString(PlatformWays.between),
            style = Modemade.tokens.typography.supporting,
            color = Modemade.tokens.colors.secondaryText,
            modifier = Modifier.padding(top = 8.dp),
        )
        EpisodeProgress(e.episode.copy(positionMs = parts.position), Modifier.fillMaxWidth().padding(top = 12.dp))
        ConnectedButtons(parts.play, parts.markPlayed, Modifier.padding(top = 20.dp).bleed(EpisodeButtonsReach))
    }
}

/** What a tap does about the download, and how that is going. Null for an episode that can't be downloaded. */
@Composable
private fun episodeDownload(episode: EpisodeEntity, onRemove: () -> Unit): EpisodeDownload? {
    val task = LocalDownloads.current.rememberTaskOf(episode.id)
    val action = downloadAction(episode, task, LocalPlayerActions.current, rememberTapHaptics()) ?: return null
    val bytes = if (episode.isDownloaded) episode.downloadBytes else episode.audioBytes
    return EpisodeDownload(
        stringResource(action.label), if (task != null) stringResource(task.status.label) else bytes?.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(LocalContext.current, it) },
        progress = task?.takeIf { it.status == DownloadStatus.Running && it.progress > 0f }?.let { { it.progress } },
        onClick = if (task == null && episode.isDownloaded) onRemove else action.onClick,
    )
}

/** An episode's download, for a skin that has it in the page: what a tap does, and how it stands. */
@Immutable
internal class EpisodeDownload(val label: String, val detail: String?, val progress: (() -> Float)?, val onClick: () -> Unit)
