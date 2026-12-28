package com.gregmking.modemade.podcasts.feature.player

import android.app.Application
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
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
    private val item = MediaItem.Builder().setMediaId("episode").build()
    private var duration = 1000L
    private var allowed = true
    private var info = DeviceInfo.UNKNOWN
    private var seek: Long? = null
    private val player = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
        when (method.name) {
            "getCurrentMediaItem" -> item
            "getCurrentMediaItemIndex" -> 0
            "getDuration" -> duration
            "isCommandAvailable" -> allowed
            "getDeviceInfo" -> info
            "seekTo" -> { seek = args?.first() as Long; null }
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
