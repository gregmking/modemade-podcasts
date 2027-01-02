package com.gregmking.modemade.podcasts.feature.player

import com.gregmking.modemade.design.api.decisions
import com.gregmking.modemade.podcasts.core.design.rememberTapHaptics
import com.gregmking.modemade.podcasts.core.ui.PlatformSheet
import androidx.media3.ui.compose.state.rememberNextButtonState
import androidx.compose.foundation.layout.ColumnScope
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.motion.PredictiveBack
import androidx.compose.foundation.layout.safeDrawingPadding
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.design.api.rememberSoundLevels
import androidx.compose.ui.platform.LocalDensity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberCurrentMediaItemState
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import androidx.media3.ui.compose.state.rememberSeekBackButtonState
import androidx.media3.ui.compose.state.rememberSeekForwardButtonState
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.feature.episodes.downloadAction
import com.gregmking.modemade.podcasts.feature.episodes.playedAction
import com.gregmking.modemade.podcasts.feature.episodes.savedAction
import com.gregmking.modemade.design.api.AppDialog
import com.gregmking.modemade.design.api.ThemeSystemBarIcons
import com.gregmking.modemade.podcasts.core.design.CoverTheme
import com.gregmking.modemade.podcasts.core.design.isDark
import com.gregmking.modemade.podcasts.core.design.rememberCoverLook
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.design.api.AppMessageBar
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.LocalDownloads
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.feature.episodes.shareIntent
import com.gregmking.modemade.podcasts.feature.transcript.MeteredTranscribeDialog
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptState
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptView
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptViewModel
import com.gregmking.modemade.podcasts.playback.episodeId
import com.gregmking.modemade.podcasts.playback.hasVideo
import com.gregmking.modemade.podcasts.playback.isVideo
import com.gregmking.modemade.podcasts.playback.playFrom
import com.gregmking.modemade.podcasts.playback.showId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Now Playing. This works out what there is to show and what each control does; the page itself is the
 * skin's, PlatformPodcastPlayer, or one of the shared layouts when the window is wide, short or in large text.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun NowPlayingScreen(
    player: Player,
    vm: PlayerViewModel,
    transcriptVm: TranscriptViewModel,
    /** Null where the player has a place of its own beside the app, and stays there. */
    onClose: (() -> Unit)?,
    onOpenEpisode: (Long) -> Unit,
    onOpenShow: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** The page is mostly on screen, so the system bars are drawn over it. */
    covers: Boolean = false,
    /** A finger is on the seek bar: the page must not move until it lifts. */
    onScrubbing: (Boolean) -> Unit = {},
    pages: PlayerPages = rememberPlayerPages(),
    /** Back leaves what is open in the player. Beside the app, its pages may come first. */
    takesBack: Boolean = true,
) {
    val beside = onClose == null
    val item = rememberCurrentMediaItemState(player)
    val metadata = item.mediaMetadata
    val episodeId = item.mediaItem?.episodeId
    val artUrl = metadata.artworkUri?.toString()
    val look = rememberCoverLook(artUrl)
    val episode by remember(episodeId) { vm.episode(episodeId) }.collectAsStateWithLifecycle(null)
    val loadedChapters by remember(episodeId) { vm.chapters(episodeId) }.collectAsStateWithLifecycle(null)
    val allChapters = loadedChapters.orEmpty()
    val chapters = remember(allChapters) { allChapters.filter { it.toc } }
    // MediaMetadata equality ignores extras. An audio/video swap can keep the same
    // episode ID, title and artwork, so observe the actual item on player events.
    var videoMode by remember(player) { mutableStateOf(player.currentMediaItem?.mediaMetadata?.isVideo == true) }
    var videoSize by remember(player) { mutableStateOf(player.videoSize) }
    var active by remember(player) { mutableStateOf(player.isPlaying) }
    var speed by remember(player) { mutableStateOf(player.playbackParameters.speed) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                videoMode = player.currentMediaItem?.mediaMetadata?.isVideo == true
            }
            override fun onVideoSizeChanged(size: androidx.media3.common.VideoSize) { videoSize = size }
            override fun onIsPlayingChanged(isPlaying: Boolean) { active = isPlaying }
            override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
                speed = playbackParameters.speed
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val trimSilence by vm.trimSilence.collectAsStateWithLifecycle()
    val enhanceDialogue by vm.enhanceDialogue.collectAsStateWithLifecycle()
    val timer by vm.sleepTimer.collectAsStateWithLifecycle()
    val progress = rememberProgressStateWithTickInterval(player, tickIntervalMs = 500)
    val playPause = rememberPlayPauseButtonState(player)
    val failed = rememberPlayerError(player)
    var sheet by pages::panel
    val hasVideo = metadata.hasVideo || episode?.episode?.hasVideo == true
    val isVideo = hasVideo && videoMode
    var fullscreenVideo by pages::fullscreen
    LaunchedEffect(isVideo, episodeId) { if (!isVideo) fullscreenVideo = false }
    // The transcript takes the cover's place. Fetched only once it's opened.
    var view by pages::view
    val showTranscript = view == PlayerView.Transcript
    val listOpen = view == PlayerView.UpNext || view == PlayerView.Chapters
    // The next episode may have none to show.
    LaunchedEffect(loadedChapters) { if (loadedChapters != null && chapters.isEmpty() && view == PlayerView.Chapters) view = PlayerView.Cover }
    var transcriptSearchOpen by pages::searching
    LaunchedEffect(showTranscript, episodeId) {
        if (!showTranscript) transcriptSearchOpen = false
        if (showTranscript && episodeId != null) transcriptVm.show(episodeId)
    }
    val transcript by transcriptVm.state.collectAsStateWithLifecycle()
    LaunchedEffect(transcript) {
        if (transcript !is TranscriptState.Ready) transcriptSearchOpen = false
    }
    // Preload chapter artwork into Coil's cache so transitions happen instantly without a blank frame.
    val preloadContext = LocalContext.current
    LaunchedEffect(allChapters) {
        val loader = SingletonImageLoader.get(preloadContext)
        allChapters.mapNotNull { it.imageUrl }.distinct().forEach { url ->
            loader.enqueue(ImageRequest.Builder(preloadContext).data(url).build())
        }
    }
    val activity = androidx.activity.compose.LocalActivity.current as? com.gregmking.modemade.podcasts.MainActivity
    val watching = isVideo && !showTranscript && !listOpen && covers && sheet == null
    val ratio = if (videoSize.height > 0) videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height else 16f / 9
    LaunchedEffect(activity, watching, active, playPause.showPlay, ratio) {
        activity?.updatePip(watching && active, !playPause.showPlay, ratio)
    }
    DisposableEffect(activity) {
        onDispose { activity?.updatePip(false, false, 16f / 9) }
    }
    LaunchedEffect(activity?.floating, isVideo) {
        // There is no video to display when the queue rolls into an audio episode.
        if (activity?.floating == true && !isVideo) activity.moveTaskToBack(true)
    }
    if (activity?.floating == true && isVideo) {
        androidx.media3.ui.compose.PlayerSurface(player = player, modifier = Modifier.fillMaxSize())
        return
    }
    MeteredTranscribeDialog(transcriptVm)
    var warn by remember(episodeId) { mutableStateOf(false) }
    if (warn) AppDialog(
        title = stringResource(R.string.metered_video),
        message = stringResource(R.string.metered_detail),
        confirmLabel = stringResource(R.string.watch_video),
        dismissLabel = stringResource(R.string.cancel),
        onConfirm = { warn = false; vm.setVideoMode(true) },
        onDismiss = { warn = false },
    )
    // Keep the screen awake while watching video on Now Playing.
    KeepScreenOn(isVideo && !showTranscript && !playPause.showPlay && covers)
    // Lock PlayerSheet's vertical drag while fullscreen video is open.
    val currentOnScrubbing by rememberUpdatedState(onScrubbing)
    DisposableEffect(fullscreenVideo) {
        // Kept from when it was locked: by the time it's let go, fullscreenVideo is already false.
        val locked = fullscreenVideo
        if (locked) currentOnScrubbing(true)
        onDispose { if (locked) currentOnScrubbing(false) }
    }
    // Back leaves the transcript for the cover first, with a predictive back gesture preview.
    val transcriptBackProgress = remember { Animatable(0f) }
    val backScope = rememberCoroutineScope()
    val backSpec = Motion.color<Float>()
    PredictiveBackHandler(enabled = takesBack && showTranscript) { events ->
        try {
            events.collect { transcriptBackProgress.snapTo(PredictiveBack.transform(it.progress)) }
            view = PlayerView.Cover
            transcriptBackProgress.snapTo(0f)
        } catch (e: CancellationException) {
            backScope.launch { transcriptBackProgress.animateTo(0f, backSpec) }
            throw e
        }
    }
    // Close transcript search before dismissing the transcript itself.
    BackHandler(enabled = takesBack && showTranscript && transcriptSearchOpen) { transcriptSearchOpen = false }
    BackHandler(enabled = takesBack && view != PlayerView.Cover && !showTranscript) { view = PlayerView.Cover }

    val chapterArt by remember(allChapters) {
        derivedStateOf { allChapters.lastOrNull { it.startMs <= progress.currentPositionMs }?.imageUrl }
    }
    val activeArtUrl = chapterArt ?: artUrl
    val activeLook = rememberCoverLook(activeArtUrl) ?: look
    val appDark = Modemade.tokens.colors.isDark
    ThemeSystemBarIcons(dark = if (covers) (fullscreenVideo || appDark) else appDark)

    val haptics = rememberUiHaptics()
    val duration = progress.durationMs.takeIf { it > 0 } ?: metadata.durationMs ?: 0L
    val seekSession = rememberSeekSession(player)
    val seekTarget = seekSession.target
    val preview = remember(seekTarget) { mutableStateOf<Float?>(null) }
    fun shown(): Long = preview.value?.let { (it * duration).toLong() } ?: progress.currentPositionMs
    val elapsed = remember(seekTarget, duration) { derivedStateOf { clockTime(shown()) } }
    val remaining = remember(seekTarget, duration) { derivedStateOf {
        // Counted from the time shown as played, so the two always add up.
        if (duration <= 0) null else clockTime(((duration + 500) / 1000 - (shown() + 500) / 1000).coerceAtLeast(0) * 1000)
    } }
    val chapterNow = remember(seekTarget, duration, chapters) { derivedStateOf { val at = shown(); chapters.indexOfLast { it.startMs <= at }.coerceAtLeast(0) } }
    val back = rememberSeekBackButtonState(player)
    val forward = rememberSeekForwardButtonState(player)
    val next = rememberNextButtonState(player)
    // A list in the player takes the cover's place, as the transcript does. Elsewhere it is a panel over it.
    val inPlayer = Modemade.decisions.listsInPlayer
    fun openList(list: PlayerView, panel: PlayerPanel) { if (!inPlayer) sheet = panel else view = if (view == list) PlayerView.Cover else list }
    val chapterList: @Composable ColumnScope.() -> Unit = {
        ChapterList(chapters, progress.currentPositionMs, progress.durationMs.takeIf { it > 0 } ?: metadata.durationMs ?: 0L, player.playWhenReady,
            { player.playFrom(it.startMs) }, artUrl)
    }
    val sleep = rememberSleepState(timer, chapters, { player.currentPosition }, duration, speed)
    val recorded = remember(episodeId) { episodeId?.let(vm::levels) }
    val output = rememberPodcastOutput(player)
    val ready = episode
    val parts = PodcastPlayerParts(
        player = player, title = metadata.title?.toString().orEmpty(), show = metadata.artist?.toString().orEmpty(),
        onShow = (episode?.episode?.showId ?: metadata.showId)?.let { id -> { onOpenShow(id) } }, showArtUrl = artUrl, pictureUrl = activeArtUrl,
        showPause = !playPause.showPlay, canPlay = playPause.isEnabled, onToggle = playPause::onClick, moving = active,
        back = SkipButton((back.seekBackAmountMs / 1_000).toInt(), back.isEnabled, back::onClick),
        forward = SkipButton((forward.seekForwardAmountMs / 1_000).toInt(), forward.isEnabled, forward::onClick),
        chapters = chapters, chapterNow = chapterNow, durationMs = duration, position = { progress.currentPositionMs },
        levels = rememberSoundLevels(recorded, { progress.currentPositionMs }, duration, active),
        seekKey = seekTarget, canSeek = seekTarget.enabled, onSeek = { seekSession.commit(seekTarget, it) },
        previewed = preview, onPreview = { preview.value = it }, onScrubbing = onScrubbing, elapsedText = elapsed, remainingText = remaining,
        failed = failed, speed = speed, onSpeed = { sheet = PlayerPanel.Speed }, sleep = sleep, onSleep = vm::setSleepTimer, output = output,
        hasVideo = hasVideo, watching = isVideo, onWatch = { video ->
            val network = preloadContext.getSystemService(android.net.ConnectivityManager::class.java)
            if (video && network?.isActiveNetworkMetered == true) warn = true else vm.setVideoMode(video)
        }, onFullscreen = { fullscreenVideo = true }, fullscreen = fullscreenVideo,
        view = view, setView = { view = it }, canSearch = transcript is TranscriptState.Ready, searching = transcriptSearchOpen,
        onSearch = { haptics(UiHaptic.Select); transcriptSearchOpen = it }, onClose = onClose,
        onQueue = { openList(PlayerView.UpNext, PlayerPanel.UpNext) }, onChapters = { openList(PlayerView.Chapters, PlayerPanel.Chapters) },
        more = { expanded, dismiss ->
            if (ready != null) MoreMenu(ready, expanded, dismiss, { player.currentPosition }, onOpenEpisode, onOpenShow, player.hasNextMediaItem(),
                { player.seekToNextMediaItem() }, chapters.isNotEmpty(), { openList(PlayerView.Chapters, PlayerPanel.Chapters) })
        }, canOpenMore = ready != null,
        transcript = { stage ->
            val away = transcriptBackProgress.value
            TranscriptView(
                state = transcript,
                episode = episode,
                positionMs = { progress.currentPositionMs },
                onSeek = { player.playFrom(it) },
                onRetry = transcriptVm::retry,
                onTranscribe = { transcriptVm.transcribe() },
                onStop = transcriptVm::stop,
                modifier = stage.graphicsLayer {
                    val s = 1f - 0.08f * away
                    scaleX = s
                    scaleY = s
                    alpha = 1f - 0.35f * away
                },
                searchOpen = transcriptSearchOpen,
                onCloseSearch = { transcriptSearchOpen = false },
            )
        },
        hasNext = next.isEnabled, onNext = next::onClick,
        queue = { UpNextList(player) }, chapterList = chapterList,
    )

    CoverTheme(activeLook?.seed, dark = appDark) {
        AppSurface(modifier.fillMaxSize(), SurfaceTone.Page) {
            PlatformPodcastBackdrop(parts) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    val wide = maxWidth >= 600.dp && maxWidth > maxHeight
                    val large = LocalDensity.current.fontScale >= 1.3f
                    val roomy = !wide && !large && maxWidth in 340.dp..600.dp && maxHeight >= if (beside) 600.dp else 700.dp
                    if (roomy) PlatformPodcastPlayer(parts)
                    else {
                        if (wide) PodcastWidePlayer(parts) else PodcastScrollingPlayer(parts)
                        when (view) {
                            PlayerView.Sleep -> PlatformSleepPanel(parts) { view = PlayerView.Cover }
                            PlayerView.UpNext -> UpNextSheet(player) { view = PlayerView.Cover }
                            PlayerView.Chapters -> PlatformSheet({ view = PlayerView.Cover }, chapterList)
                            PlayerView.Cover, PlayerView.Transcript -> {}
                        }
                    }
                }
            }
            // Messages from here (Undo) show over this page; the app's own host is underneath it. Beside it, that one is in sight.
            if (!beside) Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.BottomCenter) {
                AppMessageBar(stringResource(R.string.close), Modifier.padding(vertical = 12.dp).widthIn(max = 560.dp))
            }
            if (fullscreenVideo && isVideo) {
                FullscreenVideoOverlay(
                    player = player,
                    title = metadata.title?.toString().orEmpty(),
                    show = metadata.artist?.toString().orEmpty(),
                    progress = progress,
                    metadataDurationMs = metadata.durationMs,
                    onSwitchToAudio = {
                        fullscreenVideo = false
                        vm.setVideoMode(false)
                    },
                    onExit = { fullscreenVideo = false },
                )
            }
        }
        when (sheet) {
            PlayerPanel.Speed -> SpeedSheet(
                speed = speed,
                trimSilence = trimSilence,
                enhanceDialogue = enhanceDialogue,
                onSpeed = vm::setSpeed,
                onTrimSilence = vm::setTrimSilence,
                onEnhanceDialogue = vm::setEnhanceDialogue,
                onDismiss = { sheet = null },
            )
            PlayerPanel.Chapters -> ChaptersSheet(
                chapters = chapters,
                positionMs = progress.currentPositionMs,
                durationMs = progress.durationMs.takeIf { it > 0 } ?: metadata.durationMs ?: 0L,
                playing = player.playWhenReady,
                onChapter = { player.playFrom(it.startMs) },
                onDismiss = { sheet = null },
                fallbackArtUrl = artUrl,
            )
            PlayerPanel.UpNext -> UpNextSheet(player, onDismiss = { sheet = null })
            null -> {}
        }
    }
}

/** Everything that isn't worth a button of its own. */
@Composable
private fun MoreMenu(episode: EpisodeWithShow, open: Boolean, onDismiss: () -> Unit, position: () -> Long, onOpenEpisode: (Long) -> Unit, onOpenShow: (Long) -> Unit,
    hasNext: Boolean, onNext: () -> Unit, hasChapters: Boolean, onChapters: () -> Unit) {
    val context = LocalContext.current
    val actions = LocalPlayerActions.current
    val haptics = rememberTapHaptics()
    val ep = episode.episode
    val task = LocalDownloads.current.taskOf(ep.id)
    GroupedMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        groups = listOf(
            listOfNotNull(
                if (hasNext) MenuAction(R.string.next_episode, AppIcons.SkipNextFilled) { haptics(UiHaptic.Press); onNext() } else null,
                if (hasChapters) MenuAction(R.string.chapters, AppIcons.Segment) { onChapters() } else null,
            ),
            listOfNotNull(
                playedAction(ep, actions, haptics),
                savedAction(ep, actions, haptics),
                downloadAction(ep, task, actions, haptics),
            ),
            listOf(
                MenuAction(R.string.episode_details, AppIcons.Info) { onOpenEpisode(ep.id) },
                MenuAction(R.string.go_to_show, AppIcons.Podcasts) { onOpenShow(ep.showId) },
                MenuAction(R.string.share_time, AppIcons.Share) { context.startActivity(shareIntent(episode, position())) },
                MenuAction(R.string.share, AppIcons.Share) { context.startActivity(shareIntent(episode)) },
            ),
        ),
    )
}
