package com.gregmking.modemade.podcasts.transcription

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.transcription.TranscriptionWorker.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class TranscriptionNotificationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    private fun stop(worker: String): PendingIntent =
        PendingIntent.getBroadcast(context, 0, Intent("stop.$worker").setPackage(context.packageName), PendingIntent.FLAG_IMMUTABLE)

    @Test fun `concurrent workers update and retire only their own notification`() {
        val stopFirst = stop("first")
        val stopSecond = stop("second")
        val firstId = UUID.randomUUID()
        val first = TranscriptionNotification(context, firstId, stopFirst)
        val second = TranscriptionNotification(context, UUID.randomUUID(), stopSecond)
        val initialFirst = first.foregroundInfo(Stage.Model, 0f)
        val initialSecond = second.foregroundInfo(Stage.Audio, 0.25f, "Second episode")
        assertNotEquals(initialFirst.notificationId, initialSecond.notificationId)
        assertNull(initialFirst.notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        assertTrue(initialFirst.notificationId in 100_000_000 until 1_000_000_000)
        assertTrue(initialSecond.notificationId in 100_000_000 until 1_000_000_000)

        manager.notify(initialFirst.notificationId, initialFirst.notification)
        manager.notify(initialSecond.notificationId, initialSecond.notification)

        val updated = first.foregroundInfo(Stage.Transcribe, 0.5f, "First episode")
        assertEquals(initialFirst.notificationId, updated.notificationId)
        manager.notify(updated.notificationId, updated.notification)

        val active = manager.activeNotifications.associate { it.id to it.notification }
        assertEquals(2, active.size)
        assertEquals(50, active.getValue(updated.notificationId).extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(25, active.getValue(initialSecond.notificationId).extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals("First episode", active.getValue(updated.notificationId).extras.getCharSequence(Notification.EXTRA_SUB_TEXT).toString())
        assertEquals("Second episode", active.getValue(initialSecond.notificationId).extras.getCharSequence(Notification.EXTRA_SUB_TEXT).toString())
        assertEquals(stopFirst, active.getValue(updated.notificationId).actions.single().actionIntent)
        assertEquals(stopSecond, active.getValue(initialSecond.notificationId).actions.single().actionIntent)

        manager.cancel(updated.notificationId)
        assertEquals(listOf(initialSecond.notificationId), manager.activeNotifications.map { it.id })

        // A replacement worker receives a fresh ID even while an earlier completion may still
        // have a notification cancellation queued in WorkManager.
        val replacement = TranscriptionNotification(context, UUID.randomUUID(), stop("replacement")).foregroundInfo(Stage.Model, 0f)
        assertNotEquals(updated.notificationId, replacement.notificationId)
        assertNotEquals(initialSecond.notificationId, replacement.notificationId)
    }

    @Test fun `a new execution removes a stale notice only for the same work`() {
        val workId = UUID.randomUUID()
        val stopAction = stop("rescheduled")
        val old = TranscriptionNotification(context, workId, stopAction).foregroundInfo(Stage.Audio, 0.25f)
        val unrelated = TranscriptionNotification(context, UUID.randomUUID(), stop("other")).foregroundInfo(Stage.Model, 0f)
        manager.notify(old.notificationId, old.notification)
        manager.notify(unrelated.notificationId, unrelated.notification)

        val replacement = TranscriptionNotification(context, workId, stopAction).foregroundInfo(Stage.Model, 0f)
        assertNotEquals(old.notificationId, replacement.notificationId)
        assertNotEquals(unrelated.notificationId, replacement.notificationId)
        assertEquals(listOf(unrelated.notificationId), manager.activeNotifications.map { it.id })
        manager.notify(replacement.notificationId, replacement.notification)
        // Simulate a late cancellation from the previous execution.
        manager.cancel(old.notificationId)

        val active = manager.activeNotifications.associate { it.id to it.notification }
        assertEquals(setOf(unrelated.notificationId, replacement.notificationId), active.keys)
        assertEquals(stopAction, active.getValue(replacement.notificationId).actions.single().actionIntent)
    }
}
