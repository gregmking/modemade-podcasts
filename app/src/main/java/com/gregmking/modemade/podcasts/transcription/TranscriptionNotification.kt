package com.gregmking.modemade.podcasts.transcription

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/** One foreground notification per worker execution, including its own Stop action. */
internal class TranscriptionNotification(
    private val context: Context,
    private val workId: UUID,
    private val cancel: PendingIntent,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notificationId = allocateId(manager, workId)

    fun foregroundInfo(stage: TranscriptionWorker.Stage, fraction: Float, episodeTitle: String? = null): ForegroundInfo {
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.transcribing_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(AppIcons.Transcribe)
            .setContentTitle(context.getString(R.string.transcribing))
            .setContentText(context.getString(stage.label))
            .setSubText(episodeTitle)
            .setProgress(100, (fraction * 100).toInt(), stage == TranscriptionWorker.Stage.Unpack)
            .setOngoing(true)
            .setSilent(true)
            .addExtras(Bundle().apply { putString(WORK_ID, workId.toString()) })
            .addAction(0, context.getString(R.string.stop), cancel)
            .build()
        return ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        private const val CHANNEL = "transcription"
        private const val WORK_ID = "com.gregmking.modemade.podcasts.transcription.WORK_ID"
        // New-episode notifications are below 68 million, downloads start at one billion,
        // and the media notification has a small fixed ID. Reserve the gap for transcriptions.
        private val nextId = AtomicInteger(100_000_000)

        private fun allocateId(manager: NotificationManager, workId: UUID): Int {
            val active = manager.activeNotifications
            val activeIds = active.mapTo(mutableSetOf()) { it.id }
            // A rescheduled WorkRequest may still have an old notice from an interrupted
            // execution. Retire only that work's notices, without touching other episodes.
            active.filter { it.notification.channelId == CHANNEL && it.notification.extras.getString(WORK_ID) == workId.toString() }
                .forEach { manager.cancel(it.id) }
            // Do not reuse IDs when a worker finishes: WorkManager removes its notification
            // asynchronously. Also skip any still-posted notifications after a process restart.
            while (true) {
                val id = nextId.getAndIncrement()
                check(id < 1_000_000_000) { "Transcription notification ID range exhausted" }
                if (id !in activeIds) return id
            }
        }
    }
}
