package com.gregmking.modemade.podcasts.data.ai

import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.TranscriptDao
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device transcript analysis: once an episode has a complete, timed transcript (either fetched
 * automatically from the show's feed or transcribed manually on the phone), runs on-device Gemini
 * Nano to generate chapters when the episode has no publisher, ID3, or show-notes chapters. Call
 * while the app is in the foreground.
 */
@Singleton
class TranscriptAnalyzer @Inject constructor(
    private val podcasts: PodcastRepository,
    private val transcripts: TranscriptDao,
    private val chapterModel: ChapterModel,
) {
    private val active = ConcurrentHashMap.newKeySet<Long>()

    suspend fun analyze(episodeId: Long) {
        val transcript = transcripts.transcriptNow(episodeId) ?: return
        if (!transcript.complete || !transcript.timed) return
        if (transcript.chaptersChecked) return
        if (!active.add(episodeId)) return
        try {
            // Make sure feed/JSON/show-notes chapters have loaded before deciding chapters are missing.
            podcasts.episodeNow(episodeId)?.let { podcasts.loadChapters(it) }
            if (podcasts.hasChapters(episodeId)) {
                transcripts.setChaptersChecked(episodeId)
            } else if (chapterModel.available()) {
                val generated = chapterModel.find(transcripts.linesNow(episodeId)) ?: return
                if (generated.size >= 2) podcasts.offerModelChapters(episodeId, generated)
                transcripts.setChaptersChecked(episodeId)
            }
        } finally {
            active.remove(episodeId)
        }
    }
}
