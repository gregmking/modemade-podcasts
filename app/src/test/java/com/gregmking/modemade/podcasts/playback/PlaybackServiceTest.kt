package com.gregmking.modemade.podcasts.playback

import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.test.core.app.ApplicationProvider
import com.google.common.util.concurrent.ListenableFuture
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.backup.Backup
import com.gregmking.modemade.podcasts.data.backup.BackupContents
import com.gregmking.modemade.podcasts.data.backup.BackupFile
import com.gregmking.modemade.podcasts.data.backup.BackupQueueRef
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.settings.PlaybackSnapshot
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.time.Duration
import javax.inject.Inject

/** The playback service as it runs, with its own player, database and settings. Streams never load: nothing answers at their address. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = HiltTestApplication::class)
class PlaybackServiceTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var db: EarnestDatabase
    @Inject lateinit var repository: PodcastRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var backup: Backup

    private lateinit var service: ServiceController<PlaybackService>
    private lateinit var browser: MediaBrowser
    private lateinit var ids: List<Long>
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            val now = System.currentTimeMillis()
            suspend fun show(title: String) = db.shows().insert(
                ShowEntity(
                    feedUrl = "http://127.0.0.1:1/$title", title = title, author = null, description = null, imageUrl = null, link = null,
                    categories = "", followed = true, followedAt = 1, etag = null, lastModified = null, refreshedAt = now,
                ),
            )
            val notes = show("The Field Notes")
            val trail = show("Paper Trail")
            fun episode(show: Long, title: String, age: Long, position: Long = 0) = EpisodeEntity(
                showId = show, guid = title, title = title, description = null, publishedAt = now - age * 3_600_000, durationMs = 2_400_000,
                audioUrl = "http://127.0.0.1:1/$age.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null,
                season = null, number = null, type = null, chaptersUrl = null, isNew = true, positionMs = position, lastPlayedAt = position.takeIf { it > 0 },
            )
            ids = db.episodes().insert(
                listOf(
                    episode(notes, "The long way to the harbor", 1),
                    episode(trail, "Letters never sent", 2, position = 600_000),
                    episode(notes, "A natural history of the tide clock", 3),
                ),
            )
        }
        start()
    }

    @After fun tearDown() { stop(); db.close() }

    private fun start() {
        service = Robolectric.buildService(PlaybackService::class.java).create()
        val session = service.get().onGetSession(androidx.media3.session.MediaSession.ControllerInfo.createTestOnlyControllerInfo(context.packageName, 0, 0, 0, 0, true, Bundle.EMPTY, true))!!
        browser = MediaBrowser.Builder(context, session.token).buildAsync().await()
    }

    private fun stop() {
        browser.release()
        service.destroy()
        idle()
    }

    private fun idle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(5) }

    private fun until(what: String, tries: Int = 600, check: () -> Boolean) {
        repeat(tries) { if (check()) return; idle() }
        error("Never happened: $what")
    }

    private fun <T> ListenableFuture<T>.await(): T { until("an answer") { isDone }; return get() }

    private fun send(name: String, args: Bundle = Bundle.EMPTY) = browser.sendCustomCommand(SessionCommand(name, Bundle.EMPTY), args).await()

    private fun queue(player: Player = browser) = List(player.mediaItemCount) { player.getMediaItemAt(it).episodeId }

    @Test fun `quick extensions preserve the existing deadline`() {
        send(Commands.SET_SLEEP_TIMER, SleepArgs.bundle(15))
        until("timer") { SleepTimer.from(browser.sessionExtras).on }
        val end = SleepTimer.from(browser.sessionExtras).endsAt
        send(Commands.SET_SLEEP_TIMER, SleepArgs.bundle(SleepArgs.EXTEND_FIVE))
        send(Commands.SET_SLEEP_TIMER, SleepArgs.bundle(SleepArgs.EXTEND_FIFTEEN))
        until("extended timer") { SleepTimer.from(browser.sessionExtras).endsAt == end + 20 * 60_000L }
        send(Commands.SET_SLEEP_TIMER, SleepArgs.bundle(SleepArgs.OFF))
        until("cancelled timer") { !SleepTimer.from(browser.sessionExtras).on }
    }

    @Test fun `global speed applies everywhere and persists`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids.first(), null))
        until("loaded") { browser.currentMediaItem?.episodeId == ids.first() }
        browser.setPlaybackSpeed(1.5f)
        until("global speed saved") { runBlocking { settings.speed.first() == 1.5f } }
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("second episode keeps global speed") { browser.currentMediaItem?.episodeId == ids[1] && browser.playbackParameters.speed == 1.5f }
    }

    @Test fun `an episode plays from where you left it, with New after it`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("the queue") { queue() == listOf(ids[1], ids[2]) }
        assertEquals(600_000, browser.currentPosition)
        assertTrue(browser.playWhenReady)
    }

    @Test fun `a restart brings back the queue, paused where you stopped`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("the queue saved") { runBlocking { settings.queue.first() == listOf(ids[1], ids[2]) && settings.lastEpisodeId.first() == ids[1] } }
        stop()
        start()
        send(Commands.RESTORE)
        until("the queue") { queue() == listOf(ids[1], ids[2]) }
        assertEquals(600_000, browser.currentPosition)
        assertFalse(browser.playWhenReady)
    }

    /** The widget lets go of the service as soon as it's answered, so playback must already be on. */
    @Test fun `awaited Play has started playback by the time it answers`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("saved") { runBlocking { settings.lastEpisodeId.first() == ids[1] } }
        stop()
        start()
        send(Commands.RESTORE)
        val session = service.get().onGetSession(
            androidx.media3.session.MediaSession.ControllerInfo.createTestOnlyControllerInfo(context.packageName, 0, 0, 0, 0, true, Bundle.EMPTY, true),
        )!!
        assertFalse(session.player.playWhenReady)
        val answer = browser.sendCustomCommand(SessionCommand(Commands.PLAY, Bundle.EMPTY), Bundle.EMPTY)
        until("an answer") { if (answer.isDone) assertTrue(session.player.playWhenReady); answer.isDone }
        assertEquals(androidx.media3.session.SessionResult.RESULT_SUCCESS, answer.get().resultCode)
    }

    @Test fun `awaited Play with nothing loaded is refused`() {
        assertEquals(androidx.media3.session.SessionError.ERROR_INVALID_STATE, send(Commands.PLAY).resultCode)
    }

    /** The test's addresses never answer, as with no connection. */
    @Test fun `a restored episode can be moved before its audio loads`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("saved") { runBlocking { settings.lastEpisodeId.first() == ids[1] } }
        stop()
        start()
        send(Commands.RESTORE)
        until("the queue") { queue() == listOf(ids[1], ids[2]) }
        val seek = com.gregmking.modemade.podcasts.feature.player.SeekSession(browser)
        assertTrue(seek.commit(seek.target, 0.5f))
        until("the new place") { browser.currentPosition == 1_200_000L }
        assertEquals(ids[1], browser.currentMediaItem?.episodeId)
    }

    /** An episode that isn't in New, so it's only in the queue when it was put there. */
    private fun older(): Long = runBlocking {
        db.episodes().insert(
            listOf(
                EpisodeEntity(
                    showId = db.shows().followedNow().first().id, guid = "old", title = "Picked by hand", description = null,
                    publishedAt = 1_000, durationMs = 2_400_000, audioUrl = "http://127.0.0.1:1/old.mp3", audioType = null, audioBytes = null,
                    imageUrl = null, link = null, season = null, number = null, type = null, chaptersUrl = null,
                    videoUrl = "http://127.0.0.1:1/old.m3u8", videoType = "application/x-mpegURL",
                ),
            ),
        ).single()
    }

    private fun playFirstWithOnePicked(): Long {
        val old = older()
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("the queue") { queue() == ids }
        assertTrue(browser.addToUpNext(old))
        // Its title comes from the service, so by then it's really there.
        until("the picked one, last") { queue() == ids + old && browser.getMediaItemAt(3).mediaMetadata.title != null }
        return old
    }

    @Test fun `an episode put in Up next by hand stays when another is played`() {
        val old = playFirstWithOnePicked()
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("the picked one next, then New") { queue() == listOf(ids[1], old, ids[2]) }
        send(Commands.PLAY_NEW)
        until("the same with Play all") { queue() == listOf(ids[0], old, ids[1], ids[2]) }
        browser.setMediaItem(MediaItem.Builder().setMediaId(ids[2].toString()).build())
        until("and from the car") { queue() == listOf(ids[2], old) }
        // Once it's the one playing, it's no longer still to come.
        send(Commands.PLAY_EPISODE, Args.playEpisode(old, null))
        until("just once") { queue() == listOf(old) + ids }
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("New only") { queue() == listOf(ids[1], ids[2]) }
    }

    @Test fun `Play next on one that was following on makes it picked`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("the queue") { queue() == ids }
        assertTrue(browser.playNext(ids[1]))
        until("picked") { queue() == ids && browser.getMediaItemAt(1).mediaMetadata.run { isPicked && title != null } }
        // On its own the last of New has nothing after it.
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[2], null))
        until("still next") { queue() == listOf(ids[2], ids[1]) }
    }

    @Test fun `what you put in Up next is still yours after a restart`() {
        val old = playFirstWithOnePicked()
        until("saved") { runBlocking { settings.queue.first() == ids + old && settings.pickedInQueue.first() == setOf(old) } }
        stop()
        start()
        send(Commands.RESTORE)
        until("the queue") { queue() == ids + old }
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("the picked one next") { queue() == listOf(ids[1], old, ids[2]) }
    }

    @Test fun `a restored manual pick survives selecting another episode`() {
        val old = older()
        stop()
        runBlocking {
            val refs = db.episodes().queueRefs(ids + old).associateBy { it.id }
            fun ref(id: Long, picked: Boolean? = null): BackupQueueRef {
                val r = refs.getValue(id)
                return BackupQueueRef(r.feedUrl, r.guid, picked)
            }
            val file = BackupContents(1L, emptyMap(), emptyList(), emptyList(),
                listOf(ref(ids[0], false), ref(ids[1], false), ref(ids[2], false), ref(old, true)),
                ref(ids[0]), emptyList())
            val bytes = ByteArrayOutputStream().also { BackupFile.write(it, file) }.toByteArray()
            settings.forgetQueue()
            backup.restore(BackupFile.read(ByteArrayInputStream(bytes)))
            assertEquals(setOf(old), settings.pickedInQueue.first())
        }
        start()
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("restored manual pick, then New") { queue() == listOf(ids[1], old, ids[2]) }
    }

    @Test fun `a connected paused session receives late cloud picks before playback`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), emptySet(), ids[1]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == listOf(ids[1], ids[2]) }
        assertFalse(browser.playWhenReady)
        assertEquals(600_000, browser.currentPosition)
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], old, ids[2]), setOf(old), ids[1]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        until("late picked item appears in the already connected session") {
            queue() == listOf(ids[1], old, ids[2]) && browser.getMediaItemAt(1).mediaMetadata.isPicked
        }
        assertEquals(600_000, browser.currentPosition)
        assertFalse(browser.playWhenReady)
        browser.play()
        until("transport plays the reconciled queue") { browser.playWhenReady }
        assertEquals(listOf(ids[1], old, ids[2]), queue())
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("late manual pick survives selecting another episode") { queue() == listOf(ids[0], old, ids[1], ids[2]) }
        assertTrue(browser.getMediaItemAt(1).mediaMetadata.isPicked)
    }

    @Test fun `late restore never puts a cleared queue back into the live session`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), emptySet(), ids[1]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == listOf(ids[1], ids[2]) }
        browser.clearUpNext()
        until("clear persists and revokes the lease") {
            queue() == listOf(ids[1]) && runBlocking {
                settings.playbackRestoreState.first().let { it.queueLease == null && it.playback.queue == listOf(ids[1]) }
            }
        }
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], old, ids[2]), setOf(old), ids[1]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        // Give the settings collector and controller a chance to handle a retry emission.
        repeat(10) { idle() }
        assertEquals(listOf(ids[1]), queue())
        assertEquals(listOf(ids[1]), runBlocking { settings.queue.first() })
        assertFalse(browser.playWhenReady)
    }

    @Test fun `untrusted playlist edits are denied, keeping a pending restore`() {
        val token = "retry"
        val old = older()
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), emptySet(), ids[1]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == listOf(ids[1], ids[2]) }

        // Media3 1.11.1 requests command permission before invoking the async item resolver.
        val external = androidx.media3.session.MediaSession.ControllerInfo.createTestOnlyControllerInfo(
            "example.untrusted.controller", 1, 24680, 0, 0, false, Bundle.EMPTY, true,
        )
        val session = service.get().onGetSession(external)!!
        val callback = service.get().Callback()
        val requested = listOf(MediaItem.Builder().setMediaId(old.toString()).build())
        val commands = callback.onConnect(session, external).availablePlayerCommands
        assertFalse(commands.contains(Player.COMMAND_SET_MEDIA_ITEM))
        assertFalse(commands.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS))
        assertTrue(commands.contains(Player.COMMAND_PLAY_PAUSE))
        assertTrue(commands.contains(Player.COMMAND_SEEK_BACK))
        assertTrue(commands.contains(Player.COMMAND_SEEK_FORWARD))
        // Media3 dispatches clear/remove/move directly through CHANGE_MEDIA_ITEMS.
        for (operation in listOf("clear", "remove", "move")) {
            assertEquals(operation, androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED,
                callback.onPlayerCommandRequest(session, external, Player.COMMAND_CHANGE_MEDIA_ITEMS))
        }
        assertEquals(androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED,
            callback.onPlayerCommandRequest(session, external, Player.COMMAND_SET_MEDIA_ITEM))
        assertEquals(androidx.media3.session.SessionResult.RESULT_SUCCESS,
            callback.onPlayerCommandRequest(session, external, Player.COMMAND_PLAY_PAUSE))
        assertEquals(listOf(ids[1], ids[2]), queue())
        val set = runCatching { callback.onSetMediaItems(session, external, requested, 0, 0L).await() }.exceptionOrNull()
        assertTrue(set is java.util.concurrent.ExecutionException && set.cause is SecurityException)
        assertEquals(androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED,
            callback.onPlayerCommandRequest(session, external, Player.COMMAND_CHANGE_MEDIA_ITEMS))
        val add = runCatching { callback.onAddMediaItems(session, external, requested).await() }.exceptionOrNull()
        assertTrue(add is java.util.concurrent.ExecutionException && add.cause is SecurityException)

        runBlocking {
            val pending = settings.playbackRestoreState.first()
            assertEquals(token, pending.queueLease)
            assertEquals(token, pending.lastLease)
            assertEquals(token, pending.restoreToken)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], old, ids[2]), setOf(old), ids[1]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        until("actual late restore still reaches live session") { queue() == listOf(ids[1], old, ids[2]) }
        assertFalse(browser.playWhenReady)
        assertTrue(browser.getMediaItemAt(1).mediaMetadata.isPicked)
    }

    @Test fun `claimed own package is not identity and system resume is recent only`() {
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), emptySet(), ids[1]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == listOf(ids[1], ids[2]) }

        val ownUid = context.applicationInfo.uid
        fun caller(name: String, uid: Int, trusted: Boolean, verified: Boolean = true) =
            androidx.media3.session.MediaSession.ControllerInfo.createTestOnlyControllerInfo(
                name, 1, uid, 0, 0, trusted, Bundle.EMPTY, verified,
            )
        val spoof = caller(context.packageName, ownUid + 10_001, false, verified = false)
        val ownWithoutTrustFlag = caller(context.packageName, ownUid, false)
        val own = caller(context.packageName, ownUid, true)
        val system = caller("android", android.os.Process.SYSTEM_UID, true)
        val trustedOther = caller("example.notification.listener", ownUid + 10_002, true)
        val session = service.get().onGetSession(own)!!
        val callback = service.get().Callback()
        val restore = SessionCommand(Commands.RESTORE, Bundle.EMPTY)
        val permissionDenied = androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED
        val success = androidx.media3.session.SessionResult.RESULT_SUCCESS
        val recentParams = androidx.media3.session.MediaLibraryService.LibraryParams.Builder().setRecent(true).build()

        val spoofGrant = callback.onConnect(session, spoof)
        assertFalse(spoofGrant.availableSessionCommands.contains(restore))
        assertFalse(spoofGrant.availablePlayerCommands.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS))
        assertEquals(permissionDenied, callback.onCustomCommand(session, spoof, restore, Bundle.EMPTY).await().resultCode)
        assertEquals(permissionDenied, callback.onGetLibraryRoot(session, spoof, null).await().resultCode)

        // Own identity is the UID+package, not the optional trust flag; actual app controllers
        // are system-trusted and retain their normal player command grant.
        assertTrue(callback.onConnect(session, ownWithoutTrustFlag).availableSessionCommands.contains(restore))
        val ownGrant = callback.onConnect(session, own)
        assertTrue(ownGrant.availableSessionCommands.contains(restore))
        assertTrue(ownGrant.availablePlayerCommands.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS))
        assertEquals(success, callback.onCustomCommand(session, own, restore, Bundle.EMPTY).await().resultCode)
        assertEquals(CarLibrary.ROOT, callback.onGetLibraryRoot(session, own, null).await().value!!.mediaId)

        // A real trusted system policy identity can resolve the recent card, not private library.
        val systemGrant = callback.onConnect(session, system)
        assertFalse(systemGrant.availableSessionCommands.contains(restore))
        assertFalse(systemGrant.availablePlayerCommands.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS))
        assertTrue(systemGrant.availablePlayerCommands.contains(Player.COMMAND_PLAY_PAUSE))
        assertEquals(permissionDenied, callback.onGetLibraryRoot(session, system, null).await().resultCode)
        val recent = callback.onGetLibraryRoot(session, system, recentParams).await().value!!
        assertEquals("recent", recent.mediaId)
        val recentItems = callback.onGetChildren(session, system, recent.mediaId, 0, 10, recentParams).await().value!!
        assertEquals(listOf(ids[1]), recentItems.map { it.episodeId })
        assertEquals(permissionDenied, callback.onGetChildren(session, system, CarLibrary.ROOT, 0, 10, null).await().resultCode)
        assertEquals(permissionDenied, callback.onGetItem(session, system, ids[0].toString()).await().resultCode)
        assertEquals(permissionDenied, callback.onGetLibraryRoot(session, trustedOther, recentParams).await().resultCode)

        runBlocking {
            // Merely claiming the package string or asking for metadata did not revoke a lease.
            assertEquals(token, settings.playbackRestoreState.first().restoreToken)
            assertEquals(token, settings.playbackRestoreState.first().queueLease)
        }
        // A genuine system playback request still resumes the saved sequence and position.
        val resume = callback.onPlaybackResumption(session, system, true).await()
        assertEquals(listOf(ids[1], ids[2]), resume.mediaItems.map { it.episodeId })
        assertEquals(600_000L, resume.startPositionMs)
        assertNull(runBlocking { settings.playbackRestoreState.first().restoreToken })
    }

    @Test fun `selection claims a late pick before the timeline refreshes`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), emptySet(), ids[1]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == listOf(ids[1], ids[2]) }
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], old, ids[2]), setOf(old), ids[1]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        // No idle/wait for the service observer between the final write and selecting a different episode.
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("the latest saved pick and New") { queue() == listOf(ids[0], old, ids[1], ids[2]) }
        assertTrue(browser.getMediaItemAt(1).mediaMetadata.isPicked)
    }

    /** Reproduce Media3 command admission before its actual queued player operation. The
     * retry was committed, but the observer must not change indices mid-request. */
    private fun admitQueueEditBeforeObserver() {
        val own = androidx.media3.session.MediaSession.ControllerInfo.createTestOnlyControllerInfo(
            context.packageName, 1, context.applicationInfo.uid, 0, 0, true, Bundle.EMPTY, true,
        )
        val session = service.get().onGetSession(own)!!
        assertEquals(0, service.get().Callback().onPlayerCommandRequest(session, own, Player.COMMAND_CHANGE_MEDIA_ITEMS))
        repeat(5) { idle() }
    }

    @Test fun `add right after a cloud retry keeps the late and new picks`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), emptySet(), ids[1]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == listOf(ids[1], ids[2]) }
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2], old), setOf(old), ids[1]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        // Admit the edit before the observer sees the commit, then let the callback
        // dispatcher run; this deterministically keeps the user's old visible indices.
        admitQueueEditBeforeObserver()
        assertEquals(listOf(ids[1], ids[2]), queue())
        // Exercise the direct standard Media3 path (used by authorized external clients),
        // not the app-owned semantic helper, which also has its own regressions below.
        browser.addMediaItem(browser.mediaItemCount, MediaItem.Builder().setMediaId(ids[0].toString())
            .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder()
                .setExtras(Bundle().apply { putBoolean(Args.PICKED, true) }).build()).build())
        until("both manual picks remain live and persisted") {
            queue().toSet() == setOf(ids[1], ids[2], old, ids[0]) && queue().size == 4 &&
                runBlocking { settings.playbackSnapshot().let { it.queue.toSet() == queue().toSet() && it.picked == setOf(old, ids[0]) } }
        }
        assertEquals(600_000, browser.currentPosition)
        assertFalse(browser.playWhenReady)
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[2], null))
        until("both picks survive selecting a different episode") {
            browser.currentMediaItem?.episodeId == ids[2] && queue().containsAll(listOf(ids[0], old))
        }
    }

    @Test fun `direct reorder targets the visible identity across a late commit`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(ids, emptySet(), ids[0]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == ids }
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[0], old, ids[1], ids[2]), setOf(old), ids[0]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        admitQueueEditBeforeObserver()
        assertEquals(ids, queue())
        // Move C ahead of the visible B, not ahead of (or instead of) the unseen late pick.
        browser.moveMediaItem(2, 1)
        val wanted = listOf(ids[0], old, ids[2], ids[1])
        until("identity-based move retains the late manual pick") {
            queue() == wanted &&
                runBlocking { settings.playbackSnapshot().let { it.queue == wanted && it.picked == setOf(old) } }
        }
        assertFalse(browser.playWhenReady)
    }

    @Test fun `direct removal targets the visible item, not a late pick`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(ids, emptySet(), ids[0]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == ids }
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[0], old, ids[1], ids[2]), setOf(old), ids[0]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        admitQueueEditBeforeObserver()
        assertEquals(ids, queue())
        browser.removeMediaItem(1)
        val wanted = listOf(ids[0], old, ids[2])
        until("only the requested visible identity was removed") {
            queue() == wanted &&
                runBlocking { settings.playbackSnapshot().let { it.queue == wanted && it.picked == setOf(old) } }
        }
        assertFalse(browser.playWhenReady)
    }

    @Test fun `clear up next during a late cloud commit clears the whole recovered tail`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), emptySet(), ids[1]), token)
        }
        send(Commands.RESTORE)
        until("partial paused queue") { queue() == listOf(ids[1], ids[2]) }
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2], old), setOf(old), ids[1]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        val cleared = clearedItems(send(Commands.CLEAR_UP_NEXT, Bundle().apply { putLong("current", ids[1]) }).extras)
        assertEquals(setOf(ids[2], old), cleared.mapNotNull { it.episodeId }.toSet())
        assertTrue(cleared.first { it.episodeId == old }.mediaMetadata.isPicked)
        until("clear includes the late tail") {
            queue() == listOf(ids[1]) && runBlocking {
                settings.playbackSnapshot().let { it.queue == listOf(ids[1]) && it.picked.isEmpty() }
            }
        }
        assertFalse(browser.playWhenReady)
        browser.restoreUpNext(cleared)
        until("undo retains both previously cleared items and the late manual marker") {
            queue().toSet() == setOf(ids[1], ids[2], old) && browser.upNext().first { it.episodeId == old }.mediaMetadata.isPicked
        }
    }

    @Test fun `stale remove and move packets act on the intended identities`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(ids, emptySet(), ids[0]), token)
        }
        send(Commands.RESTORE)
        until("old client queue") { queue() == ids }
        // Capture B and C's destinations from the OLD client timeline, before the observer runs.
        val move = UpNextRequest(UpNextEdit.Move, ids[0], listOf(ids[2]), listOf(ids[1]))
        val remove = UpNextRequest(UpNextEdit.Remove, ids[0], listOf(ids[1]))
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[0], old, ids[1], ids[2]), setOf(old), ids[0]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        until("server timeline hydrated before stale packet arrives") { queue() == listOf(ids[0], old, ids[1], ids[2]) }
        assertEquals(0, send(Commands.EDIT_UP_NEXT, move.bundle()).resultCode)
        until("C moved before B, rather than moving the unseen late pick") { queue() == listOf(ids[0], old, ids[2], ids[1]) }
        val removed = send(Commands.EDIT_UP_NEXT, remove.bundle())
        assertEquals(0, removed.resultCode)
        assertNotNull(RemovedUpNext.read(removed.extras))
        until("only B removed and late pick persists") {
            queue() == listOf(ids[0], old, ids[2]) && runBlocking {
                settings.playbackSnapshot().let { it.queue == listOf(ids[0], old, ids[2]) && it.picked == setOf(old) }
            }
        }
    }

    @Test fun `stale identity request is rejected without revoking a pending cloud lease`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(ids, emptySet(), ids[0]), token)
        }
        send(Commands.RESTORE)
        until("old client queue") { queue() == ids }
        val stale = UpNextRequest(UpNextEdit.Move, ids[0], listOf(old), listOf(ids[1]))
        assertNotEquals(0, send(Commands.EDIT_UP_NEXT, stale.bundle()).resultCode)
        val changedCurrent = UpNextRequest(UpNextEdit.Remove, old, listOf(ids[1]))
        assertNotEquals(0, send(Commands.EDIT_UP_NEXT, changedCurrent.bundle()).resultCode)
        runBlocking {
            val state = settings.playbackRestoreState.first()
            assertEquals(token, state.queueLease)
            assertEquals(token, state.lastLease)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[0], old, ids[1], ids[2]), setOf(old), ids[0]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        until("retry still hydrates late entry") { queue() == listOf(ids[0], old, ids[1], ids[2]) }
    }

    @Test fun `Add then Play Up Next at once keeps both late and new picks`() {
        val old = older()
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[0], ids[1]), emptySet(), ids[0]), token)
        }
        send(Commands.RESTORE)
        until("partial queue") { queue() == listOf(ids[0], ids[1]) }
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[0], ids[1], old), setOf(old), ids[0]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        val add = browser.sendCustomCommand(SessionCommand(Commands.EDIT_UP_NEXT, Bundle.EMPTY),
            UpNextRequest(UpNextEdit.Insert, ids[0], listOf(ids[2]), picked = listOf(true)).bundle())
        val next = browser.sendCustomCommand(SessionCommand(Commands.EDIT_UP_NEXT, Bundle.EMPTY),
            UpNextRequest(UpNextEdit.Play, ids[0], listOf(ids[1])).bundle())
        assertEquals(0, add.await().resultCode)
        assertEquals(0, next.await().resultCode)
        until("intended next episode starts and future contains both picks") {
            browser.currentMediaItem?.episodeId == ids[1] && browser.upNextIdentities() == listOf(old, ids[2]) &&
                browser.upNext().all { it.mediaMetadata.isPicked }
        }
    }

    @Test fun `a cloud restore missing its last episode reaches an open session`() {
        val token = "retry"
        runBlocking {
            settings.beginCloudPlaybackRestore(token)
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[2]), setOf(ids[2]), null), token)
        }
        send(Commands.RESTORE)
        assertEquals(emptyList<Long>(), queue())
        runBlocking {
            settings.restorePlayback(PlaybackSnapshot(listOf(ids[1], ids[2]), setOf(ids[2]), ids[1]), token)
            settings.finishCloudPlaybackRestore(token)
        }
        until("a late last episode hydrates without reconnecting") { queue() == listOf(ids[1], ids[2]) }
        assertFalse(browser.playWhenReady)
        assertEquals(600_000, browser.currentPosition)
    }

    @Test fun `Clear can be undone, and what was picked stays picked`() {
        val old = playFirstWithOnePicked()
        val cleared = browser.clearUpNext()
        until("cleared") { queue() == listOf(ids[0]) }
        browser.restoreUpNext(cleared)
        until("back in order") { queue() == ids + old && browser.getMediaItemAt(3).mediaMetadata.title != null }
        assertEquals(listOf(false, false, false, true), List(4) { browser.getMediaItemAt(it).mediaMetadata.isPicked })
    }

    @Test fun `a chapter tap moves within the episode, keeping Up next and video`() {
        val old = older()
        send(Commands.PLAY_EPISODE, Args.playEpisode(old, 1_000))
        until("loaded") { queue() == listOf(old) + ids }
        browser.removeUpNext(ids[0])
        until("one taken out") { queue() == listOf(old, ids[1], ids[2]) }
        send(Commands.SET_VIDEO_MODE, Args.videoMode(true))
        until("video") { browser.currentMediaItem?.mediaMetadata?.isVideo == true }
        send(Commands.PLAY_EPISODE, Args.playEpisode(old, 60_000))
        until("moved") { browser.currentPosition == 60_000L }
        assertEquals(listOf(old, ids[1], ids[2]), queue())
        assertTrue(browser.currentMediaItem!!.mediaMetadata.isVideo)
    }

    @Test fun `Play all with the Started filter plays only what you've started`() {
        send(Commands.PLAY_NEW, Args.playNew(startedOnly = true))
        until("the one in progress") { queue() == listOf(ids[1]) && browser.currentPosition == 600_000L }
    }

    @Test fun `a dropped stream loads again by itself, and Play loads it at once`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("the stream failed", tries = 3_000) { browser.playerError != null && browser.playbackState == Player.STATE_IDLE }
        until("another try", tries = 3_000) { browser.playbackState == Player.STATE_BUFFERING }
        until("that failed too", tries = 3_000) { browser.playbackState == Player.STATE_IDLE }
        // The button shows Play now, so that's what one tap does.
        browser.togglePlay()
        until("loading") { browser.playbackState == Player.STATE_BUFFERING }
        assertTrue(browser.playWhenReady)
        assertEquals(ids[0], browser.currentMediaItem?.episodeId)
    }

    @Test fun `a transcript or chapter tap after a failed stream loads it again`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("the stream failed", tries = 3_000) { browser.playerError != null && browser.playbackState == Player.STATE_IDLE }
        browser.playFrom(30_000)
        until("loading from there") { browser.playbackState == Player.STATE_BUFFERING && browser.currentPosition == 30_000L }
    }

    @Test fun `the car browses New, In progress, Shows and Downloads`() {
        runBlocking { db.episodes().setDownloaded(ids[2], downloadedAt = 1_000L, downloadBytes = 2048L, autoDownloaded = false) }
        val root = browser.getLibraryRoot(null).await().value!!
        fun inside(id: String) = browser.getChildren(id, 0, 50, null).await().value!!
        val tabs = inside(root.mediaId)
        assertEquals(listOf("New", "In progress", "Shows", "Downloads"), tabs.map { it.mediaMetadata.title })
        assertEquals(ids, inside(tabs[0].mediaId).map { it.episodeId })
        assertEquals(listOf(ids[1]), inside(tabs[1].mediaId).map { it.episodeId })
        val shows = inside(tabs[2].mediaId)
        assertEquals(listOf("The Field Notes", "Paper Trail"), shows.map { it.mediaMetadata.title })
        assertEquals(listOf(ids[0], ids[2]), inside(shows[0].mediaId).map { it.episodeId })
        assertEquals(listOf(ids[2]), inside(tabs[3].mediaId).map { it.episodeId })
        // One page at a time.
        assertEquals(listOf(ids[2]), browser.getChildren(tabs[0].mediaId, 1, 2, null).await().value!!.map { it.episodeId })
    }

    private fun ask(words: String) = browser.setMediaItem(
        MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(words).build()).build(),
    )

    @Test fun `a serial starts with the first unplayed episode, in order`() {
        runBlocking {
            val show = db.shows().showNow(repository.episodeNow(ids.first())!!.showId)!!
            db.shows().update(show.copy(serial = true))
        }
        ask("The Field Notes")
        until("serial queue") { queue() == listOf(ids[2], ids[0]) }
    }

    @Test fun `asking for a show plays its newest unplayed episode`() {
        runBlocking { repository.finish(ids[0]) }
        ask("field notes")
        until("the episode") { queue().firstOrNull() == ids[2] }
    }

    @Test fun `asking for an episode plays it`() {
        ask("Letters never")
        until("the episode") { queue().firstOrNull() == ids[1] && browser.currentPosition == 600_000L }
    }

    @Test fun `asking for nothing in particular plays New`() {
        ask("")
        until("New") { queue() == ids }
    }

    @Test fun `picking an episode in the car plays it as the app does`() {
        browser.setMediaItem(MediaItem.Builder().setMediaId(ids[1].toString()).build())
        until("the queue") { queue() == listOf(ids[1], ids[2]) && browser.currentPosition == 600_000L }
    }

    @Test fun `skipping on keeps your place and moves the queue along`() {
        send(Commands.PLAY_NEW)
        until("New") { queue() == ids }
        browser.seekToNextMediaItem()
        until("the next one, where you left it") { browser.currentMediaItem?.episodeId == ids[1] && browser.currentPosition == 600_000L }
        assertFalse(runBlocking { repository.episodeNow(ids[0])!!.played })
    }

    @Test fun `an episode is first in History as soon as it plays from its start`() {
        runBlocking { db.episodes().setState(ids[0], played = false, positionMs = 0, lastPlayedAt = null) }
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("first in History") { runBlocking { repository.history(0).first().firstOrNull()?.episode?.id == ids[0] } }
        // Not from the save made every 10 seconds.
        assertEquals(1L, runBlocking { repository.episodeNow(ids[0])!!.positionMs })
    }

    @Test fun `moving your place while paused survives the app being closed`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("the queue saved") { runBlocking { settings.lastEpisodeId.first() == ids[1] } }
        browser.pause()
        until("paused") { !browser.playWhenReady }
        // By index: a plain seek is ignored until the stream has loaded.
        browser.seekTo(browser.currentMediaItemIndex, 900_000)
        until("the place saved") { runBlocking { repository.episodeNow(ids[1])?.positionMs == 900_000L } }
        browser.seekTo(browser.currentMediaItemIndex, 0)
        until("the start saved") { runBlocking { repository.episodeNow(ids[1])?.positionMs == 0L } }
    }

    @Test fun `playing something else keeps a paused episode's place`() {
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[1], null))
        until("in History") { runBlocking { repository.episodeNow(ids[1])!!.lastPlayedAt != 600_000L } }
        browser.pause()
        until("paused") { !browser.playWhenReady }
        // As it was before History was cleared, and with the player a little off the saved place.
        runBlocking { db.episodes().setState(ids[1], played = false, positionMs = 600_000, lastPlayedAt = 5) }
        // By index: a plain seek is ignored until the stream has loaded.
        browser.seekTo(browser.currentMediaItemIndex, 600_040)
        until("moved") { browser.currentPosition == 600_040L }
        send(Commands.PLAY_EPISODE, Args.playEpisode(ids[0], null))
        until("its place saved") { queue().firstOrNull() == ids[0] && runBlocking { repository.episodeNow(ids[1])!!.positionMs == 600_040L } }
        // Every save on the way out has landed once the next episode is in History.
        until("the next one in History") { runBlocking { repository.episodeNow(ids[0])!!.lastPlayedAt != null } }
        repeat(20) { idle() }
        assertEquals(5L, runBlocking { repository.episodeNow(ids[1])!!.lastPlayedAt })
    }

    @Test fun `switching between audio and video keeps position and queue`() {
        val videoEpId = runBlocking {
            val showId = db.shows().followedNow().first().id
            db.episodes().insert(
                listOf(
                    EpisodeEntity(
                        showId = showId, guid = "vid-hls", title = "Primary Tech Video", description = null,
                        publishedAt = System.currentTimeMillis(), durationMs = 3_600_000,
                        audioUrl = "http://127.0.0.1:1/ep.mp3", audioType = "audio/mpeg", audioBytes = null,
                        imageUrl = null, link = null, season = null, number = null, type = null, chaptersUrl = null,
                        videoUrl = "http://127.0.0.1:1/ep.m3u8", videoType = "application/x-mpegURL",
                        isNew = true, positionMs = 420_000,
                    ),
                ),
            ).single()
        }
        send(Commands.PLAY_EPISODE, Args.playEpisode(videoEpId, 420_000))
        until("audio loaded") { browser.currentMediaItem?.episodeId == videoEpId }
        assertTrue(browser.currentMediaItem!!.mediaMetadata.hasVideo)
        assertFalse(browser.currentMediaItem!!.mediaMetadata.isVideo)

        val audioMetadata = browser.currentMediaItem!!.mediaMetadata
        send(Commands.SET_VIDEO_MODE, Args.videoMode(true))
        until("switched to video") { browser.currentMediaItem?.mediaMetadata?.isVideo == true }
        // An extras-only change is invisible to Media3 Compose state equality.
        assertFalse(audioMetadata == browser.currentMediaItem?.mediaMetadata)
        assertEquals(videoEpId, browser.currentMediaItem?.episodeId)
        assertEquals(420_000L, browser.currentPosition)
        assertTrue(browser.playWhenReady)

        send(Commands.SET_VIDEO_MODE, Args.videoMode(false))
        until("switched back to audio") { browser.currentMediaItem?.mediaMetadata?.isVideo == false }
        assertEquals(videoEpId, browser.currentMediaItem?.episodeId)
        assertEquals(420_000L, browser.currentPosition)
    }

    @Test fun `starting playback automatically fetches publisher chapters and transcript`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val chaptersJson = """{"version":"1.2.0","chapters":[{"startTime":0,"title":"Intro"},{"startTime":120,"title":"Main"}]}"""
        val vtt = "WEBVTT\n\n00:00:00.000 --> 00:00:08.000\nWelcome to the show.\n\n00:02:00.000 --> 00:02:10.000\nMain topic begins.\n"
        server.createContext("/chapters.json") { ex ->
            val bytes = chaptersJson.toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.createContext("/transcript.vtt") { ex ->
            val bytes = vtt.toByteArray()
            ex.responseHeaders.add("Content-Type", "text/vtt")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val epId = runBlocking {
                val showId = db.shows().followedNow().first().id
                db.episodes().insert(
                    listOf(
                        EpisodeEntity(
                            showId = showId, guid = "auto-assets", title = "Auto Assets Episode", description = null,
                            publishedAt = System.currentTimeMillis(), durationMs = 1_800_000,
                            audioUrl = "http://127.0.0.1:1/auto.mp3", audioType = "audio/mpeg", audioBytes = null,
                            imageUrl = null, link = null, season = null, number = null, type = null,
                            chaptersUrl = "$base/chapters.json",
                            transcriptUrl = "$base/transcript.vtt",
                            transcriptType = "text/vtt",
                            isNew = true,
                        ),
                    ),
                ).single()
            }
            send(Commands.PLAY_EPISODE, Args.playEpisode(epId, null))
            until("publisher chapters fetched automatically") {
                runBlocking { db.chapters().forEpisode(epId).first().map { it.title } == listOf("Intro", "Main") }
            }
            until("publisher transcript fetched automatically") {
                runBlocking { db.transcripts().transcriptNow(epId)?.complete == true && db.transcripts().linesNow(epId).size == 2 }
            }
        } finally {
            server.stop(0)
        }
    }
}
