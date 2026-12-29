package com.gregmking.modemade.podcasts.playback

import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.gregmking.modemade.design.api.LevelStore
import com.gregmking.modemade.design.api.LevelTap
import com.gregmking.modemade.design.api.RecordedLevels
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

/** How loud the episodes played lately were, for the player's progress bar. Kept in memory only. */
@Singleton
class EpisodeLevels @Inject constructor() {
    private val store = LevelStore()

    fun of(episodeId: Long): RecordedLevels = store.of(episodeId.toString())
}

/**
 * Notes how loud each moment is as it goes by, and passes the audio on untouched. It reads what the player
 * has already decoded, so it needs no microphone and no permission.
 */
@UnstableApi
internal class LevelProcessor(private val levels: EpisodeLevels) : BaseAudioProcessor() {
    private val tap = LevelTap()

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount > 0) inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) =
        tap.start(episodeOf(streamMetadata)?.let(levels::of), streamMetadata.positionOffsetUs, inputAudioFormat.sampleRate)

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val channels = inputAudioFormat.channelCount
        var at = inputBuffer.position()
        repeat(size / (channels * 2)) {
            var square = 0f
            repeat(channels) {
                val sample = inputBuffer.getShort(at) / 32768f
                square += sample * sample
                at += 2
            }
            tap.frame(square / channels)
        }
        replaceOutputBuffer(size).put(inputBuffer).flip()
    }

    private fun episodeOf(metadata: AudioProcessor.StreamMetadata): Long? {
        val uid = metadata.periodUid ?: return null
        val timeline = metadata.timeline
        if (timeline.isEmpty) return null
        val period = timeline.getPeriodByUid(uid, Timeline.Period())
        return timeline.getWindow(period.windowIndex, Timeline.Window()).mediaItem.episodeId
    }
}
