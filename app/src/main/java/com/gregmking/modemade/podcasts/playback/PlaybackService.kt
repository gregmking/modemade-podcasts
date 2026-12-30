package com.gregmking.modemade.podcasts.playback

import android.os.PowerManager
import android.os.SystemClock
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.gregmking.modemade.podcasts.MainActivity
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.data.ListeningStats
import com.gregmking.modemade.podcasts.data.listeningTime
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.ads.AdRepository
import com.gregmking.modemade.podcasts.data.art.CoverFiles
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.network.NetworkModule
import com.gregmking.modemade.podcasts.data.transcript.TranscriptRepository
import com.gregmking.modemade.podcasts.di.ApplicationScope
import com.gregmking.modemade.podcasts.playback.widget.EarnestWidget
import com.gregmking.modemade.podcasts.playback.widget.WidgetState
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.settings.PlaybackRestoreState
import com.gregmking.modemade.podcasts.settings.PlaybackSnapshot
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient

/**
 * Plays episodes, streamed from each show's host. The media session gives the lock screen,
 * notification, Bluetooth, earbuds and the system's resume card the same controls as the app,
 * with skip back and forward in place of previous and next.
 *
 * Where you are in an episode is saved as it plays, so it picks up there next time, from here
 * or from any list. An episode that plays to its end (or, with that setting on, to its last
 * minute) is marked played, and with Keep playing on, the next one from New follows. The episodes
 * still to come are kept too, so a restart carries on where this left off, and those you put in
 * Up next yourself stay there when you play something else.
 *
 * Android Auto browses and plays through the same session (see [CarLibrary]), and the home screen
 * widget shows what it's told from here.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaLibraryService() {

    @Inject lateinit var repository: PodcastRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var client: OkHttpClient
    @Inject lateinit var car: CarLibrary
    @Inject lateinit var covers: CoverFiles
    @Inject lateinit var audio: EpisodeAudio
    @Inject lateinit var transcripts: TranscriptRepository
    @Inject lateinit var ads: AdRepository
    @Inject lateinit var stats: ListeningStats
    @Inject lateinit var episodeLevels: EpisodeLevels
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    private val scope = MainScope()
    private lateinit var localPlayer: ExoPlayer
    private lateinit var player: Player
    private var session: MediaLibrarySession? = null

    /** The episode loaded now, and where it was a moment ago (kept while it plays, for saving). */
    private var currentId: Long? = null
    private var lastPositionMs = 0L
    private var lastDurationMs = C.TIME_UNSET

    /** [currentId] has played since its place was last saved on pausing. Until it plays again, saving isn't listening. */
    private var heard = false

    /** Marked played for being near its end; going back from there puts it in progress again. */
    private var nearEndId: Long? = null
    private var trimSilence = false
    private var skipBackMs = SettingsRepository.DEFAULT_SKIP_BACK * 1_000L
    private var skipForwardMs = SettingsRepository.DEFAULT_SKIP_FORWARD * 1_000L

    private var listeningSince = 0L
    private var listeningPosition = 0L
    private var listeningShow = ""
    private var listeningEpisodeId: Long? = null

    private fun recordListening(continuePlaying: Boolean, discontinuity: Boolean = false) {
        val now = android.os.SystemClock.elapsedRealtime()
        val position = player.currentPosition
        if (listeningSince != 0L && now > listeningSince) {
            val elapsed = now - listeningSince
            val speed = player.playbackParameters.speed
            val extra = position - listeningPosition - (elapsed * speed).toLong()
            val isLocal = player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL
            val trimmed = if (!discontinuity && isLocal && localPlayer.skipSilenceEnabled && extra > 100) listeningTime(extra, speed) else 0L
            val show = listeningShow
            val epId = listeningEpisodeId
            appScope.launch { stats.recordListening(epId, show, elapsed, trimmed) }
        }
        listeningSince = if (continuePlaying) now else 0L
        listeningPosition = position
        listeningShow = player.currentMediaItem?.mediaMetadata?.artist?.toString().orEmpty()
        listeningEpisodeId = player.currentMediaItem?.episodeId
    }

    private val activelyPlaying = kotlinx.coroutines.flow.MutableStateFlow(false)
    private var sleepTimer = SleepTimer.OFF
    private var sleeping: Job? = null
    private var ticking: Job? = null
    private lateinit var adSkipper: AdSkipper
    private val enhanceDialogueProcessor = EnhanceDialogueProcessor()

    /**
     * Streams through the app's HTTP client, but plays the phone's copy of an episode when one was
     * kept for its transcript, so the transcript's times match what's heard.
     */
    private fun episodeAudioSource(): DataSource.Factory =
        ResolvingDataSource.Factory(DefaultDataSource.Factory(this, OkHttpDataSource.Factory(NetworkModule.uncached(client)))) { spec ->
            val scheme = spec.uri.scheme
            if (scheme != "http" && scheme != "https") spec
            else audio.copyOf(spec.uri.toString())?.let { spec.withUri(Uri.fromFile(it)) } ?: spec
        }

    override fun onCreate() {
        super.onCreate()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(enhanceDialogueProcessor, LevelProcessor(episodeLevels)))
                .build()
        }
        localPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(episodeAudioSource()))
            .setAudioAttributes(SPEECH, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true) // pause when headphones disconnect
            .setWakeMode(C.WAKE_MODE_NETWORK) // streaming: keep Wi-Fi up with the screen off
            .setSeekBackIncrementMs(SettingsRepository.DEFAULT_SKIP_BACK * 1_000L)
            .setSeekForwardIncrementMs(SettingsRepository.DEFAULT_SKIP_FORWARD * 1_000L)
            .build()
        player = runCatching {
            val remote = RemoteCastPlayer.Builder(this)
                .setMediaItemConverter(CastMediaItemConverter())
                .setSeekBackIncrementMs(SettingsRepository.DEFAULT_SKIP_BACK * 1_000L)
                .setSeekForwardIncrementMs(SettingsRepository.DEFAULT_SKIP_FORWARD * 1_000L)
                .build()
            CastPlayer.Builder(this)
                .setLocalPlayer(localPlayer)
                .setRemotePlayer(remote)
                .build()
        }.getOrElse { localPlayer }
        player.addListener(listener)
        player.addListener(StreamRecovery(player, scope, AndroidPhone(this)))
        adSkipper = AdSkipper(player, scope, ads, settings).also { it.start() }

        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_NOW_PLAYING).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Skip forward inside an ad goes to its end, from the app, the notification, earbuds or a car.
        // Also keeps custom skip intervals working while casting remotely.
        val sessionPlayer = object : ForwardingPlayer(player) {
            // Before ordinary Play starts, atomically claim the latest resolved cloud queue.
            // This also covers notification, headset and widget transport through the session.
            override fun play() = playFromTransport()

            override fun pause() {
                transportRequestGeneration++
                touchCloudPlayback()
                super.pause()
            }

            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (playWhenReady) playFromTransport()
                else {
                    transportRequestGeneration++
                    touchCloudPlayback()
                    super.setPlayWhenReady(false)
                }
            }

            override fun addMediaItem(mediaItem: MediaItem) = addMediaItems(listOf(mediaItem))
            override fun addMediaItem(index: Int, mediaItem: MediaItem) = addMediaItems(index, listOf(mediaItem))
            override fun addMediaItems(mediaItems: List<MediaItem>) = addMediaItems(player.mediaItemCount, mediaItems)
            override fun addMediaItems(index: Int, mediaItems: List<MediaItem>) {
                if (mediaItems.isEmpty()) return
                val edit = CloudQueueEdit.insert(liveQueue(), index, mediaItems, player.currentMediaItem?.episodeId)
                editCloudQueue(edit) { player.addMediaItems(index, mediaItems) }
            }

            override fun removeMediaItem(index: Int) {
                val edit = CloudQueueEdit.remove(liveQueue(), index, index + 1)
                editCloudQueue(edit) { player.removeMediaItem(index) }
            }

            override fun removeMediaItems(fromIndex: Int, toIndex: Int) {
                val edit = CloudQueueEdit.remove(liveQueue(), fromIndex, toIndex)
                editCloudQueue(edit) { player.removeMediaItems(fromIndex, toIndex) }
            }

            override fun clearMediaItems() {
                editCloudQueue(CloudQueueEdit.ClearAll) { player.clearMediaItems() }
            }

            override fun moveMediaItem(currentIndex: Int, newIndex: Int) = moveMediaItems(currentIndex, currentIndex + 1, newIndex)
            override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) {
                val edit = CloudQueueEdit.move(liveQueue(), fromIndex, toIndex, newIndex)
                editCloudQueue(edit) { player.moveMediaItems(fromIndex, toIndex, newIndex) }
            }

            override fun replaceMediaItem(index: Int, mediaItem: MediaItem) = replaceMediaItems(index, index + 1, listOf(mediaItem))
            override fun replaceMediaItems(fromIndex: Int, toIndex: Int, mediaItems: List<MediaItem>) {
                val edit = CloudQueueEdit.replace(liveQueue(), fromIndex, toIndex, mediaItems, player.currentMediaItem?.episodeId)
                editCloudQueue(edit) { player.replaceMediaItems(fromIndex, toIndex, mediaItems) }
            }

            override fun getSeekBackIncrement(): Long =
                if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) skipBackMs else super.getSeekBackIncrement()

            override fun getSeekForwardIncrement(): Long =
                if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) skipForwardMs else super.getSeekForwardIncrement()

            override fun seekBack() {
                if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                    player.seekTo((player.currentPosition - skipBackMs).coerceAtLeast(0L))
                } else {
                    super.seekBack()
                }
            }

            override fun seekForward() {
                val ad = adSkipper.adAt(player.currentPosition)
                if (ad != null) {
                    val skipped = listeningTime(ad.endMs - player.currentPosition, player.playbackParameters.speed)
                    val epId = player.currentMediaItem?.episodeId
                    player.seekTo(ad.endMs)
                    appScope.launch { stats.recordAdSkip(epId, skipped) }
                    return
                }
                if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                    val dur = player.duration
                    val target = player.currentPosition + skipForwardMs
                    player.seekTo(if (dur > 0L) target.coerceAtMost(dur) else target)
                } else {
                    super.seekForward()
                }
            }
        }
        session = MediaLibrarySession.Builder(this, sessionPlayer, Callback())
            .setSessionActivity(open)
            .setMediaButtonPreferences(skipButtons(SettingsRepository.DEFAULT_SKIP_BACK, SettingsRepository.DEFAULT_SKIP_FORWARD))
            .build()

        // A cloud retry may complete after the app's first controller has restored a partial
        // queue (or nothing at all). Keep that untouched paused timeline in sync.
        scope.launch {
            settings.playbackRestoreState.collectLatest { state ->
                if (state.restoreToken != null && !cloudPlaybackTouched) {
                    hydrateCloudPlayback(state, cloudPlaybackRevision, claimed = false)
                }
            }
        }

        scope.launch {
            settings.speed.collect {
                if (player.playbackParameters.speed != it) player.setPlaybackSpeed(it)
            }
        }
        scope.launch {
            settings.trimSilence.collect {
                trimSilence = it
                localPlayer.skipSilenceEnabled = it && player.currentMediaItem?.mediaMetadata?.isVideo != true
            }
        }
        scope.launch {
            settings.enhanceDialogue.collect { enhanceDialogueProcessor.enabled = it }
        }
        // The skip lengths apply at once, in the app and on the system's controls.
        scope.launch {
            combine(settings.skipBackSeconds, settings.skipForwardSeconds, ::Pair).collect { (back, forward) ->
                skipBackMs = back * 1_000L
                skipForwardMs = forward * 1_000L
                localPlayer.setSeekBackIncrementMs(skipBackMs)
                localPlayer.setSeekForwardIncrementMs(skipForwardMs)
                session?.setMediaButtonPreferences(skipButtons(back, forward))
                if (widget != null) updateWidget()
            }
        }
        // A list open in the car follows what arrives and what you've heard.
        scope.launch {
            repository.newEpisodes().map { new -> new.filter { !it.episode.played }.map { it.episode.id } }.distinctUntilChanged().collect {
                session?.notifyChildrenChanged(CarLibrary.TAB_NEW, it.size, null)
            }
        }
        scope.launch {
            repository.downloadedCount().distinctUntilChanged().collect {
                session?.notifyChildrenChanged(CarLibrary.TAB_DOWNLOADS, it, null)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onDestroy() {
        recordListening(false)
        // The last save goes to the app's scope: this service's is cancelled below.
        val id = currentId
        val position = player.currentPosition
        if (id != null && player.playbackState != Player.STATE_ENDED && position > 0) {
            savePlace(id, position, player.duration, appScope)
        }
        widget?.let { last ->
            val context = applicationContext
            appScope.launch(Dispatchers.IO) { EarnestWidget.updateAll(context, last.copy(playing = false), covers.saved(last.artUrl)) }
        }
        // A direct edit already accepted into the visible player may still await its cloud
        // claim. Save that live state on service teardown before releasing the player.
        if (pendingQueueEdits != null) {
            val finalPlayback = livePlayback()
            appScope.launch { settings.persistClaimedPlayback(finalPlayback) }
        }
        session?.release()
        session = null
        player.release()
        if (player !== localPlayer) localPlayer.release()
        scope.cancel()
        super.onDestroy()
    }

    /** Stop when the app is swiped away while paused; keep playing if it's playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    /** Skip back and forward, where the system's controls put previous and next. */
    private fun skipButtons(back: Int, forward: Int): ImmutableList<CommandButton> = ImmutableList.of(
        CommandButton.Builder(
            // The system draws its own icon where it has one for the length, else a plain arrow.
            when (back) {
                5 -> CommandButton.ICON_SKIP_BACK_5
                10 -> CommandButton.ICON_SKIP_BACK_10
                15 -> CommandButton.ICON_SKIP_BACK_15
                30 -> CommandButton.ICON_SKIP_BACK_30
                else -> CommandButton.ICON_SKIP_BACK
            },
        )
            .setPlayerCommand(Player.COMMAND_SEEK_BACK)
            .setDisplayName(resources.getQuantityString(R.plurals.skip_back, back, back))
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton.Builder(
            when (forward) {
                5 -> CommandButton.ICON_SKIP_FORWARD_5
                10 -> CommandButton.ICON_SKIP_FORWARD_10
                15 -> CommandButton.ICON_SKIP_FORWARD_15
                30 -> CommandButton.ICON_SKIP_FORWARD_30
                else -> CommandButton.ICON_SKIP_FORWARD
            },
        )
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName(resources.getQuantityString(R.plurals.skip_forward, forward, forward))
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
    )

    /** The player's state as the widget last showed it, and the work of showing it. */
    private var widget: WidgetState? = null
    private var showing: Job? = null
    private var widgetTime: Job? = null
    private val powerManager by lazy { getSystemService(PowerManager::class.java) }
    private var following: Job? = null
    private var widgetChapters: List<ChapterEntity> = emptyList()

    /** Moves the widget's time and progress along while there's one to see. Its clock runs by itself. */
    private fun keepWidgetTime(playing: Boolean) {
        widgetTime?.cancel()
        widgetTime = if (!playing) null else scope.launch {
            while (true) {
                delay(WIDGET_STEP_MS)
                if (powerManager.isInteractive && EarnestWidget.isPinned(this@PlaybackService)) updateWidget(moved = true)
            }
        }
    }

    /** The playing episode's chapters, for the widget to mark where they start. */
    private fun followChapters(id: Long?) {
        following?.cancel()
        widgetChapters = emptyList()
        following = if (id == null) null else scope.launch {
            repository.chapters(id).collect { all -> widgetChapters = all.filter { it.toc }; updateWidget() }
        }
    }

    private fun updateWidget(moved: Boolean = false) {
        val meta = player.currentMediaItem?.mediaMetadata
        val duration = if (meta == null) 0L else player.duration.takeIf { it > 0L } ?: meta.durationMs ?: 0L
        val state = WidgetState(
            title = meta?.title?.toString(),
            show = meta?.artist?.toString(),
            artUrl = meta?.artworkUri?.toString(),
            playing = meta != null && !Util.shouldShowPlayButton(player),
            skipBack = (skipBackMs / 1_000).toInt(),
            skipForward = (skipForwardMs / 1_000).toInt(),
            positionMs = if (meta == null) 0L else player.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            chapters = if (duration == 0L) emptyList() else widgetChapters.map { it.startMs.toFloat() / duration }.filter { it in 0f..1f },
            at = SystemClock.elapsedRealtime(),
        )
        if (!moved && state.still() == widget?.still()) return
        widget = state
        showing?.cancel()
        showing = scope.launch(Dispatchers.IO) {
            val art = covers.saved(state.artUrl)
            EarnestWidget.updateAll(this@PlaybackService, state, art)
            // New artwork can take a while, so it follows.
            if (art == null) covers.file(state.artUrl)?.let { ensureActive(); EarnestWidget.updateAll(this@PlaybackService, state, it) }
        }
    }

    /** Where [first] starts: at [startMs], where it is now if it's already playing, or where you left it. */
    private suspend fun startOf(first: EpisodeWithShow, startMs: Long?): Long {
        saveCurrent()
        val here = player.currentPosition.takeIf { currentId == first.episode.id && player.playbackState != Player.STATE_ENDED && it > 0 }
        val start = startMs ?: here ?: first.episode.positionMs.takeIf { !first.episode.played } ?: 0L
        // In progress again, so it's in the right lists and your place in it is kept.
        if (first.episode.played) repository.startAgain(first.episode.id, start)
        return start
    }

    private suspend fun play(queue: List<EpisodeWithShow>, startMs: Long?) {
        val start = startOf(queue.firstOrNull() ?: return, startMs)
        val items = withPicked(queue)
        applyVideoTrackState(video = false)
        player.setMediaItems(items, 0, start)
        player.prepare()
        player.play()
    }

    /** Plays the episode that's already loaded, keeping Up next and video as they are. False if it's another one. */
    private suspend fun playLoaded(id: Long, startMs: Long?): Boolean {
        if (currentId != id || player.currentMediaItem?.episodeId != id || player.playbackState == Player.STATE_ENDED) return false
        // By index: a plain seek is ignored until the stream has loaded.
        if (startMs != null) player.seekTo(player.currentMediaItemIndex, startMs)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
        if (repository.episodeNow(id)?.played == true) repository.startAgain(id, startMs ?: player.currentPosition)
        return true
    }

    /** [queue] with the episodes you put in Up next yourself right after its first. */
    private suspend fun withPicked(queue: List<EpisodeWithShow>): List<MediaItem> {
        val first = queue.firstOrNull() ?: return emptyList()
        val picked = pickedUpNext().filter { it.episode.id != first.episode.id }
        val pickedIds = picked.mapTo(HashSet()) { it.episode.id }
        return listOf(first.toMediaItem()) + picked.map { it.toMediaItem(picked = true) } +
            queue.drop(1).filter { it.episode.id !in pickedIds }.map { it.toMediaItem() }
    }

    /** The episodes still to come that you put there yourself; from the saved queue if nothing is loaded yet. */
    private suspend fun pickedUpNext(): List<EpisodeWithShow> {
        if (player.mediaItemCount > 0) {
            return repository.episodesNow(player.upNext().filter { it.mediaMetadata.isPicked }.mapNotNull { it.episodeId })
        }
        val snapshot = settings.playbackSnapshot()
        // A cloud restore can resolve picked episodes before it finds the old current item.
        // An explicit new playback selection should keep those already resolved picks too.
        if (snapshot.last == null) {
            return repository.episodesNow(snapshot.queue.filter { it in snapshot.picked }).filterNot { it.episode.played }
        }
        return savedQueue(snapshot).filter { it.episode.id in snapshot.picked && it.episode.id != snapshot.last }
    }

    /**
     * Switches the current episode between audio and video, preserving exact position, play state
     * and the rest of the queue. Video-only feeds simply enable or disable the video track without
     * re-buffering; dual-stream feeds (such as HLS video + MP3 audio) swap the active item's URI.
     */
    private suspend fun setVideoMode(video: Boolean) {
        val id = currentId ?: player.currentMediaItem?.episodeId ?: return
        val episode = repository.episodesNow(listOf(id)).firstOrNull() ?: return
        if (!episode.episode.hasVideo) return
        val index = player.currentMediaItemIndex
        if (index !in 0 until player.mediaItemCount) return
        val current = player.getMediaItemAt(index)
        if (current.episodeId != id) return
        if (current.mediaMetadata.isVideo == video) return
        applyVideoTrackState(video)
        val updated = episode.toMediaItem(video = video, picked = current.mediaMetadata.isPicked)
        if (episode.episode.playbackUrl == episode.episode.videoUrl) {
            player.replaceMediaItem(index, current.buildUpon().setMediaMetadata(updated.mediaMetadata).build())
        } else {
            val position = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.playWhenReady
            val items = List(player.mediaItemCount) { i -> if (i == index) updated else player.getMediaItemAt(i) }
            player.setMediaItems(items, index, position)
            player.prepare()
            player.playWhenReady = wasPlaying
        }
    }

    /** Keeps video decoding off in audio mode, and pauses silence trimming while video plays so A/V stays synced. */
    private fun applyVideoTrackState(video: Boolean) {
        val params = player.trackSelectionParameters
        val videoDisabled = !video
        if (params.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO) != videoDisabled) {
            player.trackSelectionParameters = params.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, videoDisabled)
                .build()
        }
        localPlayer.skipSilenceEnabled = trimSilence && !video
    }

    /** The last episode and those after it, as they were when the app last ran; empty if there's nothing to resume. */
    private suspend fun savedQueue(): List<EpisodeWithShow> = savedQueue(settings.playbackSnapshot())

    private suspend fun savedQueue(snapshot: PlaybackSnapshot): List<EpisodeWithShow> {
        val last = snapshot.last ?: return emptyList()
        return resumeQueue(snapshot.queue, last, repository.episodesNow((snapshot.queue + last).distinct()))
    }

    /** [savedQueue] for the player, with what you put there yourself still marked so. */
    private suspend fun List<EpisodeWithShow>.toSavedItems(): List<MediaItem> {
        val picked = settings.pickedInQueue.first()
        return map { it.toMediaItem(picked = it.episode.id in picked) }
    }

    // Only while setting the initial paused timeline; ordinary user/transport actions revoke
    // any cloud backup lease when they change the saved playback state.
    private var restoringPausedQueue = false
    private var restoringCloudQueue = false
    private var cloudPlaybackTouched = false
    private var cloudPlaybackRevision = 0L
    private var appliedCloudPlayback: PlaybackSnapshot? = null
    private var hydratedCloudTimeline: PlaybackSnapshot? = null
    private val pendingQueueInteractions = mutableSetOf<MediaSession.ControllerInfo>()
    private var pendingQueueEdits: PendingCloudQueueEdits? = null
    private var applyingQueueEdit = false
    private val semanticQueueMutex = Mutex()
    private var semanticQueueEditInProgress = false
    private var transportRequestGeneration = 0L

    private class PendingCloudQueueEdits(
        val revision: Long,
        val edits: MutableList<CloudQueueEdit> = mutableListOf(),
        val done: CompletableDeferred<Unit> = CompletableDeferred(),
    )

    // Admission precedes the async Media3 item resolver. Freeze only the observer (not the
    // lease) until we see the actual accepted edit; an empty/failed request changes nothing.
    private fun beginQueueInteraction(controller: MediaSession.ControllerInfo) {
        if (!cloudPlaybackTouched) pendingQueueInteractions += controller
    }

    private fun endQueueInteraction(controller: MediaSession.ControllerInfo) {
        if (!pendingQueueInteractions.remove(controller) || pendingQueueInteractions.isNotEmpty() || cloudPlaybackTouched) return
        scope.launch {
            hydrateCloudPlayback(settings.playbackRestoreState.first(), cloudPlaybackRevision, claimed = false)
        }
    }

    private fun liveQueue() = List(player.mediaItemCount) { player.getMediaItemAt(it) }

    private fun livePlayback(): PlaybackSnapshot {
        val items = liveQueue()
        return PlaybackSnapshot(items.mapNotNull { it.episodeId },
            items.filter { it.mediaMetadata.isPicked }.mapNotNullTo(HashSet()) { it.episodeId },
            player.currentMediaItem?.episodeId)
    }

    /**
     * Let accepted direct edits update the visible player immediately, so follow-up edits
     * still see the right indices. Hold their persistence while claiming the latest cloud
     * commit; replay the captured identities (not indices) once on that latest queue.
     */
    private fun editCloudQueue(edit: CloudQueueEdit?, operation: () -> Unit) {
        val existing = pendingQueueEdits
        if (edit == null) { operation(); return }
        if (player.playWhenReady || player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE ||
            (cloudPlaybackTouched && existing == null)) {
            touchCloudPlayback()
            operation()
            return
        }
        val pending = existing ?: PendingCloudQueueEdits(++cloudPlaybackRevision).also {
            pendingQueueEdits = it
            cloudPlaybackTouched = true
        }
        pending.edits += edit
        applyingQueueEdit = true
        try {
            operation()
        } catch (e: RuntimeException) {
            pending.edits.removeAt(pending.edits.lastIndex)
            throw e
        } finally {
            applyingQueueEdit = false
            if (existing == null) scope.launch { finishCloudQueueEdits(pending) }
        }
    }

    private suspend fun finishCloudQueueEdits(pending: PendingCloudQueueEdits) {
        try {
            val latest = settings.relinquishCloudPlaybackRestore()
            if (latest.restoreToken != null && pending.revision == cloudPlaybackRevision &&
                !player.playWhenReady && player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
                val rows = if (latest.playback.last == null) {
                    repository.episodesNow(latest.playback.queue).filterNot { it.episode.played }
                } else savedQueue(latest.playback)
                val merged = rows.map { it.toMediaItem(picked = it.episode.id in latest.playback.picked) }.toMutableList()
                if (pending.revision == cloudPlaybackRevision && !player.playWhenReady &&
                    player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
                    // No suspensions from here until releasing pending: any new accepted edit
                    // was appended above and is included, even if it arrived during the DB read.
                    pending.edits.forEach { it.apply(merged) }
                    val current = player.currentMediaItem
                    if (current != null && merged.none { it.episodeId == current.episodeId }) {
                        merged.add(0, current)
                    }
                    val index = merged.indexOfFirst { it.episodeId == current?.episodeId }.coerceAtLeast(0)
                    if (merged.map { it.episodeId to it.mediaMetadata.isPicked } !=
                        liveQueue().map { it.episodeId to it.mediaMetadata.isPicked }) {
                        val position = if (current != null) player.currentPosition.coerceAtLeast(0L) else 0L
                        applyingQueueEdit = true
                        try {
                            player.setMediaItems(merged, index, position)
                            if (merged.isNotEmpty()) player.prepare()
                        } finally {
                            applyingQueueEdit = false
                        }
                    }
                }
            }
        } finally {
            // The atomic claim cleared the lease. Persist the actual final timeline, including
            // subsequent direct user edits if the reconciliation was invalidated.
            if (pendingQueueEdits === pending) pendingQueueEdits = null
            try { if (session != null) settings.persistClaimedPlayback(livePlayback()) }
            finally { pending.done.complete(Unit) }
        }
    }

    // Media3 forwarding layers may deliver a playlist callback after setMediaItems returns.
    // Suppress only the exact hydrated timeline until a real command claims playback.
    private fun isCloudHydrationEcho(): Boolean {
        if (restoringCloudQueue || applyingQueueEdit || pendingQueueEdits != null) return true
        if (cloudPlaybackTouched || player.playWhenReady) return false
        val expected = hydratedCloudTimeline ?: return false
        if (player.currentMediaItem?.episodeId != expected.last || player.mediaItemCount != expected.queue.size) return false
        return expected.queue.indices.all { index ->
            val item = player.getMediaItemAt(index)
            item.episodeId == expected.queue[index] && item.mediaMetadata.isPicked == (item.episodeId in expected.picked)
        }
    }

    /**
     * Reconcile an untouched paused local session from one atomic settings snapshot. A newer
     * restore emission cancels the observer; a user action invalidates any in-flight Room read.
     * The current episode's real position survives adding late queue entries. Do not echo a
     * normalized partial timeline back into DataStore, even when the final lease just finished.
     */
    private suspend fun hydrateCloudPlayback(state: PlaybackRestoreState, revision: Long, claimed: Boolean) {
        if (state.restoreToken == null || state.playback == appliedCloudPlayback) return
        if (revision != cloudPlaybackRevision || (!claimed && (cloudPlaybackTouched || pendingQueueInteractions.isNotEmpty() || semanticQueueEditInProgress)) || player.playWhenReady ||
            player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) return

        val queue = savedQueue(state.playback)
        if (queue.isEmpty()) return
        val items = queue.map { it.toMediaItem(picked = it.episode.id in state.playback.picked) }

        if (!claimed && settings.playbackRestoreState.first() != state) return
        if (revision != cloudPlaybackRevision || (!claimed && (cloudPlaybackTouched || pendingQueueInteractions.isNotEmpty() || semanticQueueEditInProgress)) || player.playWhenReady ||
            player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) return

        val first = queue.first().episode
        val here = player.currentMediaItem?.episodeId == first.id
        val position = if (here) player.currentPosition.coerceAtLeast(0L) else first.positionMs
        val liveMatches = here && player.currentMediaItemIndex == 0 && player.mediaItemCount == items.size &&
            items.indices.all { index ->
                val loaded = player.getMediaItemAt(index)
                loaded.episodeId == items[index].episodeId &&
                    loaded.mediaMetadata.isPicked == items[index].mediaMetadata.isPicked
            }
        appliedCloudPlayback = state.playback
        hydratedCloudTimeline = PlaybackSnapshot(queue.map { it.episode.id },
            queue.map { it.episode.id }.toSet().intersect(state.playback.picked), first.id)
        if (liveMatches) return
        restoringPausedQueue = true
        restoringCloudQueue = true
        try {
            player.setMediaItems(items, 0, position)
            player.prepare()
        } finally {
            restoringCloudQueue = false
            restoringPausedQueue = false
        }
    }

    /** A synchronous transport/queue change wins over any delayed cloud reconciliation. */
    private fun touchCloudPlayback() {
        cloudPlaybackRevision++
        if (cloudPlaybackTouched) return
        cloudPlaybackTouched = true
        scope.launch { settings.relinquishCloudPlaybackRestore() }
    }

    /** Explicit playback can use the latest completed portion, then ends the restore's lease. */
    private suspend fun claimCloudPlayback(hydrate: Boolean = true): Boolean {
        val requestedAt = cloudPlaybackRevision
        pendingQueueEdits?.done?.await()
        // A later stop/selection while this command waited must win.
        if (requestedAt != cloudPlaybackRevision) return false
        val revision = ++cloudPlaybackRevision
        if (!cloudPlaybackTouched) {
            cloudPlaybackTouched = true
            val state = settings.relinquishCloudPlaybackRestore()
            if (hydrate) hydrateCloudPlayback(state, revision, claimed = true)
        }
        return revision == cloudPlaybackRevision
    }

    private fun playFromTransport() {
        val generation = ++transportRequestGeneration
        if (cloudPlaybackTouched && pendingQueueEdits == null && !semanticQueueMutex.isLocked) {
            cloudPlaybackRevision++
            player.play()
        } else scope.launch(start = CoroutineStart.UNDISPATCHED) {
            semanticQueueMutex.withLock {
                if (generation == transportRequestGeneration && claimCloudPlayback() &&
                    generation == transportRequestGeneration) player.play()
            }
        }
    }

    /** Own-app queue commands carry IDs from the client, so an observer-first restore cannot
     * turn a stale controller index into a different episode. Validate before claiming. */
    private suspend fun executeUpNextRequest(request: UpNextRequest): SessionResult = semanticQueueMutex.withLock {
        val rejected = SessionResult(SessionError.ERROR_BAD_VALUE)
        pendingQueueEdits?.done?.await()
        semanticQueueEditInProgress = true
        try {
            val revision = cloudPlaybackRevision
            if (player.currentMediaItem?.episodeId != request.current || request.current == null ||
                request.current in request.ids) return@withLock rejected

            val rows = repository.episodesNow(request.ids).associateBy { it.episode.id }
            if (revision != cloudPlaybackRevision || player.currentMediaItem?.episodeId != request.current) return@withLock rejected

            val live = player.upNext()
            val liveIds = live.mapNotNull { it.episodeId }
            fun applicable(ids: List<Long>, picked: Set<Long>): Boolean = when (request.edit) {
                UpNextEdit.Next -> rows.containsKey(request.ids.single())
                UpNextEdit.Insert -> request.ids.indices.any { i ->
                    val id = request.ids[i]
                    rows.containsKey(id) && (id !in ids || (request.picked[i] && id !in picked))
                }
                UpNextEdit.Remove -> request.ids.any { it in ids }
                UpNextEdit.Move, UpNextEdit.Play -> request.ids.single() in ids
                UpNextEdit.Clear -> ids.isNotEmpty()
            }

            if (!cloudPlaybackTouched) {
                val captured = settings.tryRelinquishCloudPlaybackRestore { state ->
                    if (state.restoreToken == null) applicable(liveIds, live.filter { it.mediaMetadata.isPicked }.mapNotNullTo(HashSet()) { it.episodeId })
                    else {
                        val saved = state.playback
                        if (saved.last != request.current) false
                        else {
                            val upcoming = saved.queue.dropWhile { it != saved.last }.drop(1)
                                .filter { id -> request.edit == UpNextEdit.Remove || id !in request.ids ||
                                    (rows[id]?.episode?.played != true && rows[id] != null) }
                            applicable(upcoming, saved.picked)
                        }
                    }
                } ?: return@withLock rejected
                cloudPlaybackTouched = true
                if (revision != cloudPlaybackRevision) return@withLock rejected
                hydrateCloudPlayback(captured, revision, claimed = true)
            }
            if (revision != cloudPlaybackRevision || player.currentMediaItem?.episodeId != request.current) return@withLock rejected

            // All indices below come from the current authoritative queue, never the client.
            fun upcomingIndex(id: Long): Int? = (player.currentMediaItemIndex + 1 until player.mediaItemCount)
                .firstOrNull { player.getMediaItemAt(it).episodeId == id }
            fun anchor(before: List<Long>): Int = before.firstNotNullOfOrNull(::upcomingIndex) ?: player.mediaItemCount
            when (request.edit) {
                UpNextEdit.Next -> {
                    val id = request.ids.single()
                    val row = rows[id] ?: return@withLock rejected
                    val target = player.currentMediaItemIndex + 1
                    val source = upcomingIndex(id)
                    if (source != null && player.getMediaItemAt(source).mediaMetadata.isPicked) {
                        if (source != target) player.moveMediaItem(source, target)
                    } else {
                        if (source != null) player.removeMediaItem(source)
                        player.addMediaItem(target, row.toMediaItem(picked = true))
                    }
                }
                UpNextEdit.Insert -> {
                    val added = mutableListOf<MediaItem>()
                    var updated = false
                    for ((i, id) in request.ids.withIndex()) {
                        val row = rows[id] ?: continue
                        val found = upcomingIndex(id)
                        if (found == null) added += row.toMediaItem(picked = request.picked[i])
                        else if (request.picked[i] && !player.getMediaItemAt(found).mediaMetadata.isPicked) {
                            player.replaceMediaItem(found, row.toMediaItem(picked = true))
                            updated = true
                        }
                    }
                    if (added.isNotEmpty()) player.addMediaItems(anchor(request.before), added)
                    else if (!updated) return@withLock rejected
                }
                UpNextEdit.Remove -> {
                    val removed = player.upNext().filter { it.episodeId in request.ids }
                    if (removed.isEmpty()) return@withLock rejected
                    val single = removed.singleOrNull()
                    val position = single?.episodeId?.let(::upcomingIndex)?.let { index ->
                        RemovedUpNext(index - player.currentMediaItemIndex - 1,
                            (index + 1 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).episodeId },
                            single.mediaMetadata.isPicked)
                    }
                    player.removePlayedFromQueue(request.ids.toSet())
                    if (position != null) return@withLock SessionResult(SessionResult.RESULT_SUCCESS, position.bundle())
                }
                UpNextEdit.Move -> {
                    val id = request.ids.single()
                    val source = upcomingIndex(id) ?: return@withLock rejected
                    val remaining = player.upNextIdentities().filterNot { it == id }
                    val destination = request.before.firstNotNullOfOrNull { before ->
                        remaining.indexOf(before).takeIf { it >= 0 }
                    } ?: remaining.size
                    val target = player.currentMediaItemIndex + 1 + destination
                    if (source != target) player.moveMediaItem(source, target)
                }
                UpNextEdit.Clear -> {
                    val cleared = player.clearUpNext().mapNotNull { item ->
                        item.episodeId?.let { it to item.mediaMetadata.isPicked }
                    }
                    if (cleared.isEmpty()) return@withLock rejected
                    return@withLock SessionResult(SessionResult.RESULT_SUCCESS, Bundle().apply {
                        putLongArray(Args.CLEARED_IDS, cleared.map { it.first }.toLongArray())
                        putBooleanArray(Args.CLEARED_PICKED, cleared.map { it.second }.toBooleanArray())
                    })
                }
                UpNextEdit.Play -> {
                    val index = upcomingIndex(request.ids.single()) ?: return@withLock rejected
                    player.seekTo(index, 0)
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.play()
                }
            }
            SessionResult(SessionResult.RESULT_SUCCESS)
        } finally {
            semanticQueueEditInProgress = false
            if (!cloudPlaybackTouched && pendingQueueInteractions.isEmpty()) scope.launch {
                hydrateCloudPlayback(settings.playbackRestoreState.first(), cloudPlaybackRevision, claimed = false)
            }
        }
    }

    private suspend fun claimCloudPlaybackAfterQueueCommands(): Boolean = semanticQueueMutex.withLock { claimCloudPlayback() }

    /** Puts the last queue back, paused where you stopped, so the mini player shows it. */
    private suspend fun restore() {
        val revision = cloudPlaybackRevision
        val state = settings.playbackRestoreState.first()
        if (!cloudPlaybackTouched && state.restoreToken != null) {
            hydrateCloudPlayback(state, revision, claimed = false)
            return
        }
        if (player.mediaItemCount > 0) return
        val queue = savedQueue(state.playback)
        val items = queue.map { it.toMediaItem(picked = it.episode.id in state.playback.picked) }
        if (items.isEmpty() || player.mediaItemCount > 0 || revision != cloudPlaybackRevision) return
        restoringPausedQueue = true
        try {
            player.setMediaItems(items, 0, queue.first().episode.positionMs)
            player.prepare()
        } finally {
            restoringPausedQueue = false
        }
    }

    /** An episode reached the front: pick it up where you left it, pull its publisher assets, and put it in History if it's playing. */
    private suspend fun begin(id: Long, fromQueue: Boolean) {
        val saved = repository.episodeNow(id) ?: return
        if (currentId != id) return
        // Automatically fetch any publisher-provided chapters and transcript so ad detection works immediately.
        scope.launch { repository.loadChapters(saved) }
        if (saved.transcriptUrl != null) scope.launch { transcripts.ensureShowTranscript(saved) }
        if (fromQueue && !saved.played && player.currentPosition < saved.positionMs) {
            if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
                localPlayer.seekTo(saved.positionMs)
            } else {
                player.seekTo(player.currentMediaItemIndex, saved.positionMs)
            }
        }
        if (!player.playWhenReady) return
        if (saved.played) repository.startAgain(id, player.currentPosition) else repository.savePosition(id, player.currentPosition)
    }

    private fun saveCurrent() {
        val id = currentId ?: return
        val here = player.currentMediaItem?.episodeId == id
        savePlace(id, if (here) player.currentPosition else lastPositionMs, if (here) player.duration else lastDurationMs)
    }

    /** Keeps your place in an episode, or marks it played when all that's left is its last minute. */
    private fun savePlace(id: Long, positionMs: Long, durationMs: Long, scope: CoroutineScope = this.scope) {
        if (positionMs <= 0) return
        val listened = heard
        when {
            // Already marked played when it paused there.
            !listened && nearEndId == id && nearEnd(positionMs, durationMs) -> Unit
            nearEnd(positionMs, durationMs) -> {
                nearEndId = id
                scope.launch { repository.finish(id) }
            }
            nearEndId == id -> {
                nearEndId = null
                scope.launch { repository.startAgain(id, positionMs) }
            }
            listened -> scope.launch { repository.savePosition(id, positionMs) }
            else -> scope.launch { repository.keepPosition(id, positionMs) }
        }
    }

    /** Your place was moved while paused. That isn't listening, so it never marks the episode played. */
    private fun saveMovedPlace(positionMs: Long) {
        val id = currentId ?: return
        when {
            nearEnd(positionMs, player.duration) -> Unit
            // It was marked played when it paused near its end: back in progress.
            nearEndId == id -> savePlace(id, positionMs, player.duration)
            else -> scope.launch { repository.keepPosition(id, positionMs) }
        }
    }

    /** While playing: note the position every second and save it every 10, so little is lost. */
    private fun whilePlaying(playing: Boolean) {
        ticking?.cancel()
        ticking = if (!playing) null else scope.launch {
            var n = 0
            while (true) {
                delay(1_000)
                lastPositionMs = player.currentPosition
                lastDurationMs = player.duration
                if (++n % 10 == 0) {
                    saveCurrent()
                    recordListening(true)
                }
            }
        }
    }

    /** Starts the timer for [minutes], until the episode ends ([SleepArgs.END_OF_EPISODE]), or turns it off. */
    private fun setSleepTimer(minutes: Int) {
        sleeping?.cancel()
        sleeping = null
        localPlayer.pauseAtEndOfMediaItems = minutes == SleepArgs.END_OF_EPISODE || minutes == SleepArgs.END_OF_CHAPTER
        sleepTimer = when {
            minutes == SleepArgs.END_OF_CHAPTER -> SleepTimer(endOfChapter = true)
            minutes == SleepArgs.EXTEND_FIVE || minutes == SleepArgs.EXTEND_FIFTEEN ->
                SleepTimer(endsAt = maxOf(sleepTimer.endsAt, System.currentTimeMillis()) - minutes * 60_000L, lengthMs = sleepTimer.lengthMs - minutes * 60_000L)
            minutes == SleepArgs.END_OF_EPISODE -> SleepTimer(endOfEpisode = true)
            minutes > 0 -> SleepTimer(endsAt = System.currentTimeMillis() + minutes * 60_000L, lengthMs = minutes * 60_000L)
            else -> SleepTimer.OFF
        }
        if (sleepTimer.endOfChapter) sleeping = scope.launch {
            val id = currentId ?: return@launch
            val at = player.currentPosition
            // The last chapter uses the same pause-at-end path as End of episode.
            val end = repository.chapters(id).first().firstOrNull { it.toc && it.startMs > at }?.startMs ?: return@launch
            while (id == currentId) {
                // A paused or buffering player should not wake twice a second overnight.
                activelyPlaying.first { it }
                if (currentId != id) return@launch
                val left = end - player.currentPosition
                if (left <= 0) {
                    player.pause()
                    setSleepTimer(SleepArgs.OFF)
                    break
                }
                delay((left / player.playbackParameters.speed).toLong().coerceIn(30, 500))
            }
        }
        if (sleepTimer.endsAt > 0) sleeping = scope.launch {
            // Checks the clock rather than trusting one long delay, which stops while the phone sleeps.
            while (true) {
                val left = sleepTimer.endsAt - System.currentTimeMillis()
                if (left <= 0) break
                delay(left.coerceAtMost(30_000))
            }
            // Fade out locally over a few seconds rather than cut off mid-sentence;
            // while casting remotely, pause directly without spamming Cast volume RPCs.
            if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
                val volume = player.volume
                try {
                    if (player.isPlaying) {
                        for (step in 1..FADE_STEPS) {
                            player.volume = volume * (1f - step.toFloat() / FADE_STEPS)
                            delay(FADE_MS / FADE_STEPS)
                        }
                    }
                    player.pause()
                } finally {
                    // Also when the timer is cancelled or changed mid-fade: never leave it near silent.
                    player.volume = volume
                }
            } else {
                player.pause()
            }
            sleeping = null
            sleepTimer = SleepTimer.OFF
            publishSleepTimer()
        }
        publishSleepTimer()
    }

    private fun publishSleepTimer() {
        session?.setSessionExtras(sleepTimer.toBundle())
    }

    /** The current episode played out: it's marked played, and leaves the player if it was the last. */
    private fun finishCurrent(then: () -> Unit) {
        currentId?.let { id -> scope.launch { repository.finish(id) } }
        currentId = null
        lastPositionMs = 0
        then()
    }

    private fun unload() {
        player.clearMediaItems()
        scope.launch { settings.setLastEpisodeId(null) }
    }

    /** Media3's claimed package string can be unverified; Binder UID is available on our minSdk. */
    private fun MediaSession.ControllerInfo.isOurs() =
        packageName == this@PlaybackService.packageName && uid == this@PlaybackService.applicationInfo.uid

    /** Android Auto is separately verified by both package and UID/system-app status. */
    private fun MediaSession.ControllerInfo.isCar() = Car.isCar(this@PlaybackService, packageName, uid)

    private fun MediaSession.ControllerInfo.canManageQueue() = isOurs() || isCar()

    /** A trusted system component may discover the recent resume card, not browse the library. */
    private fun MediaSession.ControllerInfo.isTrustedSystem(): Boolean {
        if (!isTrusted || uid < 0) return false
        if (uid == android.os.Process.SYSTEM_UID) return true
        val pm = packageManager
        if (pm.getPackagesForUid(uid)?.contains(packageName) != true) return false
        val app = try { pm.getApplicationInfo(packageName, 0) }
            catch (_: android.content.pm.PackageManager.NameNotFoundException) { return false }
        return app.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or
            android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    }

    /** Keeps the playing episode's real length, once the player knows it, so lists and Now Playing agree. */
    private fun saveLength() {
        val id = player.currentMediaItem?.episodeId ?: return
        val duration = player.duration
        if (duration > 0) scope.launch { repository.setDuration(id, duration) }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_MEDIA_METADATA_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED, Player.EVENT_PLAYBACK_SUPPRESSION_REASON_CHANGED,
                )
            ) updateWidget()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && (sleepTimer.endOfEpisode || sleepTimer.endOfChapter)) {
                // The timer stopped it at the end of the episode: the next one waits, paused.
                setSleepTimer(SleepArgs.OFF)
                finishCurrent { if (player.hasNextMediaItem()) player.seekToNextMediaItem() else unload() }
            } else if (playWhenReady) {
                touchCloudPlayback()
                // Played on after being marked played: you're listening to it again.
                val id = currentId ?: return
                val at = player.currentPosition
                scope.launch { if (repository.episodeNow(id)?.played == true) repository.startAgain(id, at) }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val previous = currentId
            if (previous != mediaItem?.episodeId) {
                followChapters(mediaItem?.episodeId)
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && (sleepTimer.endOfEpisode || sleepTimer.endOfChapter)) {
                    // Remote Cast players don't expose pauseAtEndOfMediaItems, so stop on auto-advance.
                    player.pause()
                    setSleepTimer(SleepArgs.OFF)
                } else if (sleepTimer.endOfChapter) {
                    setSleepTimer(SleepArgs.OFF)
                }
                recordListening(player.isPlaying, discontinuity = true)
            }
            if (previous != null && previous != mediaItem?.episodeId) {
                // Played to its end, or skipped from: finished, or saved where it was.
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    scope.launch { repository.finish(previous) }
                } else {
                    savePlace(previous, lastPositionMs, lastDurationMs)
                }
            }
            // The same episode again (switching between audio and video) hasn't been saved in between.
            if (previous != mediaItem?.episodeId) heard = player.isPlaying
            currentId = mediaItem?.episodeId
            applyVideoTrackState(mediaItem?.mediaMetadata?.isVideo == true)
            saveLength()
            lastPositionMs = player.currentPosition
            lastDurationMs = player.duration
            val loaded = currentId
            val pausedRestore = restoringPausedQueue
            if (!isCloudHydrationEcho()) scope.launch { settings.setLastEpisodeId(loaded, fromPausedRestore = pausedRestore) }
            session?.notifyChildrenChanged(CarLibrary.TAB_PROGRESS, Int.MAX_VALUE, null)
            // Set with a place of its own when it was chosen; otherwise the queue got here by itself.
            val fromQueue = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
            currentId?.let { id -> scope.launch { begin(id, fromQueue) } }
        }

        override fun onTracksChanged(tracks: Tracks) {
            // Chapters in the audio file itself (including embedded ID3 chapter artwork), used when the feed gives none.
            val id = currentId ?: return
            if (!AudioChapters.hasChapters(tracks)) return
            scope.launch(Dispatchers.IO) {
                if (repository.hasFeedChapters(id)) return@launch
                val found = AudioChapters.from(tracks, covers::savePicture)
                if (found.size >= 2 || found.any { it.imageUrl != null }) repository.offerAudioChapters(id, found)
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            // The next episode is made ready while this one still plays, so its length can arrive here.
            saveLength()
            if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED || isCloudHydrationEcho()) return
            if (!restoringPausedQueue) touchCloudPlayback()
            val items = List(player.mediaItemCount) { player.getMediaItemAt(it) }
            val picked = items.filter { it.mediaMetadata.isPicked }.mapNotNull { it.episodeId }
            val pausedRestore = restoringPausedQueue
            scope.launch { settings.setQueue(items.mapNotNull { it.episodeId }, picked, fromPausedRestore = pausedRestore) }
        }

        override fun onPlaybackStateChanged(state: Int) {
            when (state) {
                Player.STATE_READY -> saveLength()
                Player.STATE_ENDED -> {
                    // The last episode in the player ended: mark it played and unload it.
                    finishCurrent(::unload)
                }
                Player.STATE_BUFFERING, Player.STATE_IDLE -> Unit
            }
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) updateWidget(moved = true)
            if (reason != Player.DISCONTINUITY_REASON_SILENCE_SKIP) recordListening(player.isPlaying, discontinuity = true)
            // Moved while paused, when nothing else notes the place: it's what's saved if another episode is played next.
            if (reason == Player.DISCONTINUITY_REASON_SEEK && !restoringPausedQueue && !applyingQueueEdit &&
                oldPosition.mediaItemIndex != newPosition.mediaItemIndex) touchCloudPlayback()
            if (reason == Player.DISCONTINUITY_REASON_SEEK && player.currentMediaItem?.episodeId == currentId) {
                lastPositionMs = newPosition.positionMs
                // Saved now too, in case the app is closed before it plays again.
                if (!player.isPlaying && !restoringPausedQueue && !applyingQueueEdit &&
                    oldPosition.mediaItemIndex == newPosition.mediaItemIndex) saveMovedPlace(newPosition.positionMs)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            activelyPlaying.value = isPlaying
            updateWidget(moved = true)
            keepWidgetTime(isPlaying)
            recordListening(isPlaying)
            if (isPlaying) {
                heard = true
            } else {
                lastPositionMs = player.currentPosition
                lastDurationMs = player.duration
                if (player.playbackState != Player.STATE_ENDED) saveCurrent()
                heard = false
            }
            whilePlaying(isPlaying)
        }

        override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
            if (deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) touchCloudPlayback()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            // Speed set from the system controls or the app is kept for next time.
            recordListening(player.isPlaying, discontinuity = true)
            scope.launch { settings.setSpeed(playbackParameters.speed) }
        }

        override fun onPlayerError(error: PlaybackException) {
            // A stream that won't load (offline, moved, host down) stops where it is, and the
            // episode and its position stay. StreamRecovery tries again; so does Play.
            Log.w(TAG, "Playback stopped", error)
            saveCurrent()
        }
    }

    internal inner class Callback : MediaLibrarySession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            // Only a verified own UID and package receives private commands. Independently
            // verified Android Auto gets full browse; trusted system components only recent
            // resume browse; other apps retain ordinary transport.
            if (!controller.isOurs()) {
                val canManageQueue = controller.canManageQueue()
                val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.let { commands ->
                    // Media3 remove/clear/move bypass onSet/onAddMediaItems. The command grant
                    // itself must exclude playlist mutation for a controller outside the trusted
                    // library boundary, while retaining ordinary transport.
                    if (canManageQueue) commands else commands.buildUpon()
                        .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                        .remove(Player.COMMAND_SET_MEDIA_ITEM)
                        .build()
                }
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                    .setAvailablePlayerCommands(playerCommands)
                    .setAvailableSessionCommands(
                        if (canManageQueue || controller.isTrustedSystem()) MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                        else MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS,
                    )
                    .build()
            }
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(Commands.PLAY_EPISODE, Bundle.EMPTY))
                .add(SessionCommand(Commands.PLAY_NEW, Bundle.EMPTY))
                .add(SessionCommand(Commands.RESTORE, Bundle.EMPTY))
                .add(SessionCommand(Commands.PLAY, Bundle.EMPTY))
                .add(SessionCommand(Commands.SET_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(Commands.SET_VIDEO_MODE, Bundle.EMPTY))
                .add(SessionCommand(Commands.CLEAR_UP_NEXT, Bundle.EMPTY))
                .add(SessionCommand(Commands.EDIT_UP_NEXT, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int,
        ): Int {
            // These direct commands cannot await DataStore. Invalidate immediately; normal
            // player listeners will persist the user's new timeline and position.
            val playlistCommand = playerCommand == Player.COMMAND_CHANGE_MEDIA_ITEMS ||
                playerCommand == Player.COMMAND_SET_MEDIA_ITEM
            // Media3 calls this before onSet/onAdd, and also for direct clear/remove/move
            // which have no resolver callback at all. Deny before invalidating cloud state.
            if (playlistCommand && !controller.canManageQueue()) {
                return SessionError.ERROR_PERMISSION_DENIED
            }
            // Accepted indexed edits first freeze cloud reconciliation; the identity-aware
            // forwarding path claims the current snapshot before applying them.
            if (playerCommand == Player.COMMAND_CHANGE_MEDIA_ITEMS) beginQueueInteraction(controller)
            if (playerCommand in setOf(
                    Player.COMMAND_SEEK_TO_MEDIA_ITEM, Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM, Player.COMMAND_STOP,
                )
            ) touchCloudPlayback()
            return super.onPlayerCommandRequest(session, controller, playerCommand)
        }

        override fun onPlayerInteractionFinished(session: MediaSession, controller: MediaSession.ControllerInfo, playerCommands: Player.Commands) {
            if (playerCommands.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS)) endQueueInteraction(controller)
        }

        override fun onDisconnected(session: MediaSession, controller: MediaSession.ControllerInfo) {
            endQueueInteraction(controller)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> = scope.future {
            if (!controller.isOurs()) return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
            when (customCommand.customAction) {
                Commands.PLAY_EPISODE -> semanticQueueMutex.withLock {
                    if (!claimCloudPlayback()) return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val id = args.getLong(Args.EPISODE_ID)
                    val start = if (args.containsKey(Args.START_MS)) args.getLong(Args.START_MS) else null
                    if (!playLoaded(id, start)) play(repository.playQueue(id, settings.keepPlaying.first()), start)
                }
                Commands.PLAY_NEW -> semanticQueueMutex.withLock {
                    if (!claimCloudPlayback()) return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val startedOnly = args.getBoolean(Args.STARTED_ONLY)
                    play(repository.newQueue().filter { !startedOnly || it.episode.positionMs > 0 }, null)
                }
                Commands.RESTORE -> restore()
                Commands.PLAY -> {
                    val generation = ++transportRequestGeneration
                    val started = semanticQueueMutex.withLock {
                        // A pause or another play sent while this waited wins.
                        if (generation != transportRequestGeneration || !claimCloudPlayback() ||
                            generation != transportRequestGeneration || player.mediaItemCount == 0) false
                        else {
                            if (player.playbackState == Player.STATE_IDLE) player.prepare()
                            player.play()
                            true
                        }
                    }
                    if (!started) return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                }
                Commands.SET_SLEEP_TIMER -> setSleepTimer(SleepArgs.minutes(args))
                Commands.SET_VIDEO_MODE -> semanticQueueMutex.withLock { if (claimCloudPlayback()) setVideoMode(args.getBoolean(Args.VIDEO_MODE)) }
                Commands.EDIT_UP_NEXT -> {
                    val request = UpNextRequest.read(args) ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    return@future executeUpNextRequest(request)
                }
                Commands.CLEAR_UP_NEXT -> {
                    val expected = args.getLong("current", -1L).takeIf { it > 0L }
                        ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    // Unlike a range removal, Clear intentionally includes the whole latest
                    // upcoming queue, but not a different episode's queue after a stale click.
                    return@future executeUpNextRequest(UpNextRequest(UpNextEdit.Clear, expected, emptyList()))
                }
                else -> return@future SessionResult(SessionError.ERROR_NOT_SUPPORTED)
            }
            SessionResult(SessionResult.RESULT_SUCCESS)
        }

        /** The system's resume card and a headset button after a restart: the last queue, where you stopped. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            if (!controller.canManageQueue() && !controller.isTrustedSystem()) throw SecurityException("Not allowed to resume the library")
            if (isForPlayback && !semanticQueueMutex.withLock { claimCloudPlayback(hydrate = false) }) throw IllegalStateException("Playback changed")
            val queue = savedQueue().ifEmpty { throw IllegalStateException("Nothing to resume") }
            MediaSession.MediaItemsWithStartPosition(queue.toSavedItems(), 0, queue.first().episode.positionMs)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            if (!browser.canManageQueue() && !(browser.isTrustedSystem() && params?.isRecent == true)) {
                return@future LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
            }
            val root = car.item(CarLibrary.ROOT) ?: return@future LibraryResult.ofError(SessionError.ERROR_UNKNOWN)
            LibraryResult.ofItem(if (params?.isRecent == true) root.buildUpon().setMediaId(RECENT_ROOT).build() else root, params)
        }

        private suspend fun recentItem() = player.currentMediaItem ?: savedQueue().firstOrNull()?.toMediaItem()

        /** The system's "recent" root holds just the last episode, for the resume card. */
        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            if (!browser.canManageQueue() && !(browser.isTrustedSystem() && parentId == RECENT_ROOT)) {
                return@future LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
            }
            val items = if (parentId == RECENT_ROOT) {
                listOfNotNull(recentItem())
            } else {
                car.children(parentId, page, pageSize)
            }
            LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            if (!browser.canManageQueue()) {
                // System resume may ask for the current item by its exact id, never arbitrary
                // library items by guessed ids.
                val recent = if (browser.isTrustedSystem()) recentItem() else null
                return@future if (recent != null && recent.mediaId == mediaId) LibraryResult.ofItem(recent, null)
                    else LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
            }
            car.item(mediaId)?.let { LibraryResult.ofItem(it, null) } ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> = scope.future {
            if (!browser.canManageQueue()) return@future LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
            session.notifySearchResultChanged(browser, query, car.search(query).size, params)
            LibraryResult.ofVoid()
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            if (!browser.canManageQueue()) return@future LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
            LibraryResult.ofItemList(ImmutableList.copyOf(car.search(query).drop(page * pageSize).take(pageSize)), params)
        }

        /**
         * An episode picked in the car, or something asked for by voice: it plays as it would in
         * the app. With nothing named, or nothing found, carry on with the last episode, or New.
         */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            if (!controller.canManageQueue()) throw SecurityException("Not allowed to choose what plays")
            if (!claimCloudPlaybackAfterQueueCommands()) throw IllegalStateException("Playback changed")
            val request = mediaItems.firstOrNull()
            val asked = request?.requestMetadata
            val id = request?.episodeId ?: asked?.searchQuery?.let { car.spoken(it, asked.extras) }
            val chosen = id?.let { repository.playQueue(it, settings.keepPlaying.first()) }.orEmpty()
            val saved = if (chosen.isEmpty()) savedQueue() else emptyList()
            val queue = chosen.ifEmpty { saved }.ifEmpty { repository.newQueue() }
            val first = queue.firstOrNull() ?: throw IllegalStateException("Nothing to play")
            val start = startOf(first, null)
            MediaSession.MediaItemsWithStartPosition(if (saved.isEmpty()) withPicked(queue) else saved.toSavedItems(), 0, start)
        }

        /** Items a controller adds by id alone (as the system does) get their address and details from the database. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = scope.future {
            if (!controller.canManageQueue()) throw SecurityException("Not allowed to add episodes")
            val byId = repository.episodesNow(mediaItems.mapNotNull { it.episodeId }).associateBy { it.episode.id }
            // Whatever is added is picked, unless it's only being put back (Undo) and wasn't.
            mediaItems.mapNotNull { item ->
                item.episodeId?.let(byId::get)?.toMediaItem(picked = item.mediaMetadata.extras?.getBoolean(Args.PICKED, true) ?: true)
            }
        }
    }

    private companion object {
        const val TAG = "PlaybackService"
        const val RECENT_ROOT = "recent"
        const val FADE_MS = 4_000L
        const val WIDGET_STEP_MS = 8_000L
        const val FADE_STEPS = 40
        val SPEECH: AudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
    }
}
