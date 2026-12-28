package com.gregmking.modemade.podcasts.feature.player

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.MaskingMediaSource
import androidx.media3.common.DeviceInfo
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SeekTargetTest {
    private val item = MediaItem.Builder().setMediaId("episode")
        .setMediaMetadata(MediaMetadata.Builder().setDurationMs(4000L).build()).build()
    private var duration = 1000L
    private var allowed = true
    private var info = DeviceInfo.UNKNOWN
    private var seek: Long? = null
    private var seekIndex: Int? = null
    private var timeline: Timeline = Timeline.EMPTY
    private val player = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
        when (method.name) {
            "getCurrentMediaItem" -> item
            "getCurrentMediaItemIndex" -> 0
            "getDuration" -> duration
            "isCommandAvailable" -> allowed
            "getDeviceInfo" -> info
            "getCurrentTimeline" -> timeline
            "getMediaMetadata" -> item.mediaMetadata
            "seekTo" -> { seek = args!!.last() as Long; seekIndex = if (args.size == 2) args[0] as Int else null; null }
            else -> error(method.name)
        }
    } as Player

    @Test fun repeatedOccurrenceAndCommandOrDurationChangesInvalidateHeldSeek() {
        val session = SeekSession(player)
        val held = session.target
        session.onMediaItemTransition(item, Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
        assertFalse(session.commit(held, .75f))
        assertNull(seek)
        assertTrue(session.commit(session.target, .5f))
        assertEquals(500L, seek ?: -1L)
        val next = session.target
        allowed = false
        assertFalse(session.commit(next, .9f))
        allowed = true
        duration = 0
        assertFalse(session.commit(next, .8f))
        assertEquals(500L, seek ?: -1L)
    }

    @Test fun seekingBeforeAudioLoadsNamesTheItemAndUsesTheListedLength() {
        duration = C.TIME_UNSET
        timeline = MaskingMediaSource.PlaceholderTimeline(item)
        val session = SeekSession(player)
        assertTrue(session.target.enabled)
        assertTrue(session.commit(session.target, .5f))
        assertEquals(2000L, seek)
        assertEquals(0, seekIndex)
    }

    @Test fun audioLoadingMidDragKeepsTheDragAndUsesTheRealLength() {
        duration = C.TIME_UNSET
        timeline = MaskingMediaSource.PlaceholderTimeline(item)
        val session = SeekSession(player)
        val held = session.target
        duration = 5000L
        timeline = Timeline.EMPTY
        assertTrue(session.commit(held, .5f))
        assertEquals(2500L, seek)
        assertNull(seekIndex)
    }

    @Test fun loadedAudioWithoutALengthStaysUnseekable() {
        duration = C.TIME_UNSET
        val session = SeekSession(player)
        assertFalse(session.target.enabled)
        assertFalse(session.commit(session.target, .5f))
        assertNull(seek)
    }

    @Test fun fixedRemoteRouteNeverMatchesLocalVolumeAndCannotSetAbsoluteVolume() {
        info = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE).setMinVolume(0).setMaxVolume(0).build()
        assertFalse(volumeRouteMatches(player, false))
        assertFalse(volumeRouteMatches(player, true))
        info = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE).setMaxVolume(20).build()
        assertFalse(volumeRouteMatches(player, false))
        assertTrue(volumeRouteMatches(player, true))
        allowed = false
        assertFalse(volumeRouteMatches(player, true))
    }
}
