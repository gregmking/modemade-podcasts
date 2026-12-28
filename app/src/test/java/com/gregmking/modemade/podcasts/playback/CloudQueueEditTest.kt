package com.gregmking.modemade.podcasts.playback

import android.app.Application
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CloudQueueEditTest {
    private fun item(id: Long, manual: Boolean = false) = MediaItem.Builder().setMediaId(id.toString())
        .setMediaMetadata(MediaMetadata.Builder().setExtras(Bundle().apply { putBoolean(Args.PICKED, manual) }).build()).build()
    private val visible get() = listOf(item(1), item(2), item(3))
    private val restored get() = mutableListOf(item(1), item(9, true), item(2), item(3))

    @Test fun aLatePickIsNotReplacedByAnIndexedAppend() {
        val queue = restored
        CloudQueueEdit.insert(visible, 3, listOf(item(4, true)), 1)!!.apply(queue)
        assertEquals(listOf(1L, 9L, 2L, 3L, 4L), queue.map { it.episodeId })
        assertEquals(setOf(9L, 4L), queue.filter { it.mediaMetadata.isPicked }.map { it.episodeId }.toSet())
    }

    @Test fun individualRemovalAndMovesFollowIdentitiesNotOldIndices() {
        val queue = restored
        CloudQueueEdit.remove(visible, 2, 3)!!.apply(queue)
        assertEquals(listOf(1L, 9L, 2L), queue.map { it.episodeId })
        val moveQueue = restored
        CloudQueueEdit.move(visible, 2, 3, 1)!!.apply(moveQueue)
        assertEquals(listOf(1L, 9L, 3L, 2L), moveQueue.map { it.episodeId })
    }

    @Test fun anIndexedTailRemovalDoesNotAccidentallyClearAnUnseenPick() {
        val queue = restored
        CloudQueueEdit.remove(visible, 1, 3)!!.apply(queue)
        assertEquals(listOf(1L, 9L), queue.map { it.episodeId })
        CloudQueueEdit.ClearAll.apply(queue)
        assertTrue(queue.isEmpty())
    }

    @Test fun anExplicitPickAlreadyResolvedByRetryIsDeduplicatedAndMarkedManual() {
        val queue = restored
        CloudQueueEdit.insert(visible, 3, listOf(item(9, true)), 1)!!.apply(queue)
        assertEquals(listOf(1L, 2L, 3L, 9L), queue.map { it.episodeId })
        assertTrue(queue.last().mediaMetadata.isPicked)
    }
}
