package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.layout.safeDrawingPadding
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.design.api.rememberSoundLevels
import com.gregmking.modemade.podcasts.core.ui.AlertDialog
import androidx.compose.ui.platform.LocalDensity
import com.gregmking.modemade.podcasts.data.downloads.DownloadStatus
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.gregmking.modemade.podcasts.core.ui.TextButton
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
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
import com.gregmking.modemade.podcasts.core.design.CoverTheme
import com.gregmking.modemade.podcasts.core.design.isDark
import com.gregmking.modemade.podcasts.core.design.rememberCoverLook
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.EarnestSnackbarHost
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.LocalDownloads
import com.gregmking.modemade.podcasts.core.ui.LocalSnackbarHostState
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.data.ads.AdBreak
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
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun NowPlayingScreen(
    player: Player,
    vm: PlayerViewModel,
    transcriptVm: TranscriptViewModel,
    onClose: () -> Unit,
    onOpenEpisode: (Long) -> Unit,
    onOpenShow: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** The page is mostly on screen, so the system bars are drawn over it. */
    covers: Boolean = false,
    /** A finger is on the seek bar: the page must not move until it lifts. */
    onScrubbing: (Boolean) -> Unit = {},
    /** You said this stretch of the episode isn't an ad. */
    onNotAnAd: (Long, AdBreak) -> Unit = { id, ad -> vm.notAnAd(id, ad) },
) {
    val item = rememberCurrentMediaItemState(player)
    val metadata = item.mediaMetadata
    val episodeId = item.mediaItem?.episodeId
    val artUrl = metadata.artworkUri?.toString()
    val look = rememberCoverLook(artUrl)
    val episode by remember(episodeId) { vm.episode(episodeId) }.collectAsStateWithLifecycle(null)
    val allChapters by remember(episodeId) { vm.chapters(episodeId) }.collectAsStateWithLifecycle(emptyList())
    val chapters = remember(allChapters) { allChapters.filter { it.toc } }
    val skipAdButton by vm.skipAdButton.collectAsStateWithLifecycle()
    val adBreaks by remember(episodeId) { vm.adBreaks(episodeId) }.collectAsStateWithLifecycle(emptyList())
    val ads = if (!skipAdButton) emptyList() else adBreaks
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
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val hasVideo = metadata.hasVideo || episode?.episode?.hasVideo == true
    val isVideo = hasVideo && videoMode
    var fullscreenVideo by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isVideo, episodeId) { if (!isVideo) fullscreenVideo = false }
    // The transcript takes the cover's place. Fetched only once it's opened.
    var view by rememberSaveable { mutableStateOf(PlayerView.Cover) }
    val showTranscript = view == PlayerView.Transcript
    var transcriptSearchOpen by rememberSaveable { mutableStateOf(false) }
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
    val watching = isVideo && !showTranscript && covers && sheet == null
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
    if (warn) AlertDialog(
        onDismissRequest = { warn = false },
        title = { Text(stringResource(R.string.metered_video)) },
        text = { Text(stringResource(R.string.metered_detail)) },
        confirmButton = { TextButton({ warn = false; vm.setVideoMode(true) }) {
            Text(stringResource(R.string.watch_video))
        } },
        dismissButton = { TextButton({ warn = false }) { Text(stringResource(R.string.cancel)) } },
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
    val backSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    PredictiveBackHandler(enabled = showTranscript) { events ->
        try {
            events.collect { transcriptBackProgress.snapTo(Motion.PredictiveBack.transform(it.progress)) }
            view = PlayerView.Cover
            transcriptBackProgress.snapTo(0f)
        } catch (e: CancellationException) {
            backScope.launch { transcriptBackProgress.animateTo(0f, backSpec) }
            throw e
        }
    }
    // Close transcript search before dismissing the transcript itself.
    BackHandler(enabled = showTranscript && transcriptSearchOpen) { transcriptSearchOpen = false }
    BackHandler(enabled = view == PlayerView.Sleep) { view = PlayerView.Cover }

    val chapterArt by remember(allChapters) {
        derivedStateOf { allChapters.lastOrNull { it.startMs <= progress.currentPositionMs }?.imageUrl }
    }
    val activeArtUrl = chapterArt ?: artUrl
    val activeLook = rememberCoverLook(activeArtUrl) ?: look
    val appDark = MaterialTheme.colorScheme.isDark
    SystemBarIcons(lightIcons = if (covers) (fullscreenVideo || appDark) else appDark)

    val haptics = rememberHaptics()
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
    val adNow = remember(seekTarget, duration, ads) { derivedStateOf { val at = shown(); ads.firstOrNull { at in it } } }
    val back = rememberSeekBackButtonState(player)
    val forward = rememberSeekForwardButtonState(player)
    val sleep = rememberSleepState(timer, chapters, { player.currentPosition }, duration, speed)
    val recorded = remember(episodeId) { episodeId?.let(vm::levels) }
    val output = rememberPodcastOutput(player)
    val ready = episode
    val parts = PodcastPlayerParts(
        player = player, title = metadata.title?.toString().orEmpty(), show = metadata.artist?.toString().orEmpty(),
        onShow = metadata.showId?.let { id -> { onOpenShow(id) } }, showArtUrl = artUrl, pictureUrl = activeArtUrl,
        showPause = !playPause.showPlay, canPlay = playPause.isEnabled, onToggle = playPause::onClick, moving = active,
        back = SkipButton((back.seekBackAmountMs / 1_000).toInt(), back.isEnabled, back::onClick),
        forward = SkipButton((forward.seekForwardAmountMs / 1_000).toInt(), forward.isEnabled, forward::onClick),
        chapters = chapters, chapterNow = chapterNow, durationMs = duration, position = { progress.currentPositionMs },
        levels = rememberSoundLevels(recorded, { progress.currentPositionMs }, duration, active),
        seekKey = seekTarget, canSeek = seekTarget.enabled, onSeek = { seekSession.commit(seekTarget, it) },
        previewed = preview, onPreview = { preview.value = it }, onScrubbing = onScrubbing, elapsedText = elapsed, remainingText = remaining,
        ads = ads, adNow = adNow, onSkipAd = vm::skipAd, onNotAnAd = { ad -> episodeId?.let { onNotAnAd(it, ad) } },
        failed = failed, speed = speed, onSpeed = { sheet = Sheet.Speed }, sleep = sleep, onSleep = vm::setSleepTimer, output = output,
        hasVideo = hasVideo, watching = isVideo, onWatch = { video ->
            val network = preloadContext.getSystemService(android.net.ConnectivityManager::class.java)
            if (video && network?.isActiveNetworkMetered == true) warn = true else vm.setVideoMode(video)
        }, onFullscreen = { fullscreenVideo = true }, fullscreen = fullscreenVideo,
        view = view, setView = { view = it }, canSearch = transcript is TranscriptState.Ready, searching = transcriptSearchOpen,
        onSearch = { haptics.toggle(it); transcriptSearchOpen = it }, onClose = onClose,
        onQueue = { sheet = Sheet.UpNext }, onChapters = { sheet = Sheet.Chapters },
        more = { expanded, dismiss ->
            if (ready != null) MoreMenu(ready, expanded, dismiss, { player.currentPosition }, onOpenEpisode, onOpenShow, player.hasNextMediaItem(),
                { player.seekToNextMediaItem() }, chapters.isNotEmpty(), { sheet = Sheet.Chapters })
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
                ads = ads,
                searchOpen = transcriptSearchOpen,
                onCloseSearch = { transcriptSearchOpen = false },
            )
        },
    )

    CoverTheme(activeLook?.seed, dark = appDark) {
        AppSurface(modifier.fillMaxSize(), SurfaceTone.Page) {
            PlatformPodcastBackdrop(parts) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    val wide = maxWidth >= 600.dp && maxWidth > maxHeight
                    val large = LocalDensity.current.fontScale >= 1.3f
                    val roomy = !wide && !large && maxWidth in 340.dp..600.dp && maxHeight >= 700.dp
                    if (roomy) PlatformPodcastPlayer(parts)
                    else {
                        if (wide) PodcastWidePlayer(parts) else PodcastScrollingPlayer(parts)
                        if (view == PlayerView.Sleep) PlatformSleepPanel(parts) { view = PlayerView.Cover }
                    }
                }
            }
            // Messages from here (Undo) show over this page; the app's own host is underneath it.
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.BottomCenter) {
                EarnestSnackbarHost(LocalSnackbarHostState.current, Modifier.padding(12.dp))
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
            Sheet.Speed -> SpeedSheet(
                speed = speed,
                trimSilence = trimSilence,
                enhanceDialogue = enhanceDialogue,
                onSpeed = vm::setSpeed,
                onTrimSilence = vm::setTrimSilence,
                onEnhanceDialogue = vm::setEnhanceDialogue,
                onDismiss = { sheet = null },
            )
            Sheet.Chapters -> ChaptersSheet(
                chapters = chapters,
                positionMs = progress.currentPositionMs,
                durationMs = progress.durationMs.takeIf { it > 0 } ?: metadata.durationMs ?: 0L,
                playing = player.playWhenReady,
                onChapter = { player.playFrom(it.startMs) },
                onDismiss = { sheet = null },
                fallbackArtUrl = artUrl,
            )
            Sheet.UpNext -> UpNextSheet(player, onDismiss = { sheet = null })
            null -> {}
        }
    }
}

/** Light or dark status and navigation bar icons while this is shown; the app's own when it leaves. */
@Composable
private fun SystemBarIcons(lightIcons: Boolean) {
    val view = LocalView.current
    val appDark = MaterialTheme.colorScheme.isDark
    DisposableEffect(view, lightIcons, appDark) {
        val controller = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        fun set(light: Boolean) = controller?.run { isAppearanceLightStatusBars = !light; isAppearanceLightNavigationBars = !light }
        set(lightIcons)
        onDispose { set(appDark) }
    }
}

private enum class Sheet { Speed, Chapters, UpNext }

/** Everything that isn't worth a button of its own. */
@Composable
private fun MoreMenu(episode: EpisodeWithShow, open: Boolean, onDismiss: () -> Unit, position: () -> Long, onOpenEpisode: (Long) -> Unit, onOpenShow: (Long) -> Unit,
    hasNext: Boolean, onNext: () -> Unit, hasChapters: Boolean, onChapters: () -> Unit) {
    val context = LocalContext.current
    val actions = LocalPlayerActions.current
    val haptics = rememberHaptics()
    val ep = episode.episode
    val task = LocalDownloads.current.taskOf(ep.id)
    GroupedMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        groups = listOf(
            listOfNotNull(
                if (hasNext) MenuAction(R.string.next_episode, AppIcons.SkipNextFilled) { haptics.press(); onNext() } else null,
                if (hasChapters) MenuAction(R.string.chapters, AppIcons.Segment) { onChapters() } else null,
            ),
            listOfNotNull(
                MenuAction(
                    if (ep.played) R.string.mark_unplayed else R.string.mark_played,
                    if (ep.played) AppIcons.CheckCircleFilled else AppIcons.CheckCircle,
                ) { haptics.toggle(!ep.played); actions.setPlayed(ep.id, !ep.played) },
                MenuAction(
                    if (ep.isSaved) R.string.remove_saved else R.string.save_episode,
                    if (ep.isSaved) AppIcons.BookmarkFilled else AppIcons.Bookmark,
                ) { haptics.toggle(!ep.isSaved); actions.setSaved(ep.id, !ep.isSaved) },
                when {
                    task?.status == DownloadStatus.Failed -> MenuAction(R.string.retry_download, AppIcons.Sync) { actions.download(ep.id) }
                    task != null -> MenuAction(R.string.cancel_download, AppIcons.Close) { actions.cancelDownload(ep.id) }
                    ep.isDownloaded -> MenuAction(R.string.remove_download, AppIcons.Delete) { actions.removeDownload(ep.id) }
                    !ep.canDownload -> null
                    else -> MenuAction(R.string.download, AppIcons.Download) { haptics.press(); actions.download(ep.id) }
                },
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
