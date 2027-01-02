package com.gregmking.modemade.podcasts.data.feed

import com.gregmking.modemade.podcasts.data.transcript.TranscriptFormats
import com.gregmking.modemade.web.FeedDate
import com.gregmking.modemade.web.FeedException
import com.gregmking.modemade.web.FeedXml
import com.gregmking.modemade.web.attribute
import com.gregmking.modemade.web.elementText
import com.gregmking.modemade.web.skipElement
import java.io.InputStream
import java.util.Locale
import org.xmlpull.v1.XmlPullParser

/**
 * Reads a podcast's RSS feed: the channel, its items with audio enclosures, and the iTunes,
 * Podcasting 2.0 and Podlove extensions that podcast apps rely on. Items without audio are
 * skipped. Real feeds are often sloppy, so dates, durations and numbers are read leniently and a
 * bad value is dropped rather than failing the feed.
 */
object FeedParser {
    private const val ITUNES = "http://www.itunes.com/dtds/podcast-1.0.dtd"
    // The podcast namespace goes by a few addresses, and feeds use all of them.
    private val PODCAST = setOf(
        "https://podcastindex.org/namespace/1.0",
        "http://podcastindex.org/namespace/1.0",
        "https://github.com/Podcastindex-org/podcast-namespace/blob/main/docs/1.0.md",
    )
    private const val CONTENT = "http://purl.org/rss/1.0/modules/content/"
    private const val PSC = "http://podlove.org/simple-chapters"
    private const val MEDIA = "http://search.yahoo.com/mrss/"

    // Beside the limits of FeedXml: tiny tags can expand into many objects in memory.
    internal const val MAX_ITEMS = 20_000
    /** A show's id is a UUID. Anything else, such as a name, could be another show's as well. */
    private val Guid = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
    private const val MAX_CATEGORIES = 256
    private const val MAX_CHAPTERS_PER_ITEM = 1_000
    private const val MAX_CHAPTERS_PER_FEED = 50_000

    /** [parser] is Android's own (Xml.newPullParser()) in the app, and kXML in tests. */
    fun parse(
        input: InputStream,
        parser: XmlPullParser,
        encoding: String? = null,
        maxBytes: Int = FeedXml.MAX_BYTES,
        checkActive: () -> Unit = {},
    ): Feed =
        FeedXml.read(input, parser, encoding, maxBytes, checkActive) { p ->
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                if (p.eventType == XmlPullParser.START_TAG && p.name == "channel") return@read readChannel(p)
            }
            null
        } ?: throw FeedException("Not a podcast feed: no RSS channel")

    private fun readChannel(p: XmlPullParser): Feed {
        var title: String? = null
        var author: String? = null
        var description: String? = null
        var summary: String? = null
        var itunesImage: String? = null
        var rssImage: String? = null
        var fallbackImage: String? = null
        var link: String? = null
        var newFeedUrl: String? = null
        var serial = false
        var guid: String? = null
        var unlisted = false
        val categories = mutableListOf<String>()
        val episodes = mutableListOf<FeedEpisode>()
        var items = 0
        var chapterCount = 0
        val depth = p.depth
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.END_TAG && p.depth == depth) break
            if (p.eventType != XmlPullParser.START_TAG) continue
            val ns = p.namespace.orEmpty()
            when {
                ns.isEmpty() && p.name == "item" -> {
                    if (++items > MAX_ITEMS) throw FeedException("Too many RSS items")
                    readItem(p)?.let { episode ->
                        chapterCount += episode.chapters.size
                        if (chapterCount > MAX_CHAPTERS_PER_FEED) throw FeedException("Too many RSS chapters")
                        episodes += episode
                    }
                }
                ns.isEmpty() && p.name == "title" -> title = p.elementText()
                ns.isEmpty() && p.name == "description" -> description = p.elementText()
                ns.isEmpty() && p.name == "link" -> link = p.elementText()
                ns.isEmpty() && p.name == "image" -> rssImage = readRssImage(p)
                ns == ITUNES && p.name == "type" -> serial = p.elementText().equals("serial", ignoreCase = true)
                ns == ITUNES && p.name == "author" -> author = p.elementText()
                ns == ITUNES && p.name == "summary" -> summary = p.elementText()
                ns == ITUNES && p.name == "image" -> { itunesImage = p.attribute("href") ?: itunesImage; p.skipElement() }
                ns == ITUNES && p.name == "new-feed-url" -> newFeedUrl = p.elementText()
                ns == ITUNES && p.name == "block" -> unlisted = p.elementText().trim().equals("yes", ignoreCase = true)
                ns in PODCAST && p.name == "guid" -> guid = p.elementText().trim().lowercase().takeIf(Guid::matches)
                ns == MEDIA && p.name == "thumbnail" -> { fallbackImage = fallbackImage ?: p.attribute("url"); p.skipElement() }
                ns in PODCAST && p.name == "images" -> { fallbackImage = fallbackImage ?: bestSrcsetImage(p.attribute("srcset")); p.skipElement() }
                // Top-level categories only; a nested one is a subcategory of the one around it.
                ns == ITUNES && p.name == "category" && p.depth == depth + 1 -> {
                    p.attribute("text")?.let {
                        if (it !in categories) {
                            if (categories.size >= MAX_CATEGORIES) throw FeedException("Too many RSS categories")
                            categories += it
                        }
                    }
                }
                else -> if (!(ns == ITUNES && p.name == "category")) p.skipElement()
            }
        }
        return Feed(
            title = title?.takeIf { it.isNotBlank() } ?: throw FeedException("Feed has no title"),
            author = author.orBlankNull(),
            description = (description.orBlankNull() ?: summary.orBlankNull()),
            imageUrl = (itunesImage ?: rssImage ?: fallbackImage).orBlankNull(),
            link = link.orBlankNull(),
            categories = categories,
            serial = serial,
            guid = guid,
            unlisted = unlisted,
            newFeedUrl = newFeedUrl.orBlankNull(),
            episodes = episodes,
        )
    }

    private fun readItem(p: XmlPullParser): FeedEpisode? {
        var guid: String? = null
        var title: String? = null
        var description: String? = null
        var encoded: String? = null
        var summary: String? = null
        var pubDate: String? = null
        var duration: String? = null
        var audioUrl: String? = null
        var audioType: String? = null
        var audioBytes: Long? = null
        var audioSure = false
        var video: VideoCandidate? = null
        var itunesImage: String? = null
        var fallbackImage: String? = null
        var link: String? = null
        var season: Int? = null
        var number: Int? = null
        var type: String? = null
        var chaptersUrl: String? = null
        var chapters: List<FeedChapter> = emptyList()
        var transcript: Pair<String, String?>? = null
        val depth = p.depth
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.END_TAG && p.depth == depth) break
            if (p.eventType != XmlPullParser.START_TAG) continue
            val ns = p.namespace.orEmpty()
            when {
                ns.isEmpty() && p.name == "guid" -> guid = p.elementText()
                ns.isEmpty() && p.name == "title" -> title = p.elementText()
                ns.isEmpty() && p.name == "description" -> description = p.elementText()
                ns.isEmpty() && p.name == "pubDate" -> pubDate = p.elementText()
                ns.isEmpty() && p.name == "link" -> link = p.elementText()
                ns.isEmpty() && p.name == "image" -> fallbackImage = fallbackImage ?: readRssImage(p)
                // The first enclosure that says it's audio wins, or else the first that could be; video
                // enclosures are captured too.
                ns.isEmpty() && p.name == "enclosure" -> {
                    val url = p.attribute("url")
                    val mime = p.attribute("type")
                    if (url != null) {
                        when {
                            isVideoMime(mime) || (!isAudioMime(mime) && isHlsMime(mime, url)) -> {
                                video = pickVideo(video, VideoCandidate(url, mime, isHls = isHlsMime(mime, url), height = 0, bitrate = 0))
                            }
                            !audioSure && (isAudio(mime, url) || (audioUrl == null && couldBeAudio(mime, url))) -> {
                                audioSure = isAudio(mime, url)
                                audioUrl = url
                                audioType = mime
                                audioBytes = p.attribute("length")?.toLongOrNull()?.takeIf { it > 0 }
                            }
                        }
                    }
                    p.skipElement()
                }
                ns == CONTENT && p.name == "encoded" -> encoded = p.elementText()
                ns == ITUNES && p.name == "summary" -> summary = p.elementText()
                ns == ITUNES && p.name == "title" -> title = title ?: p.elementText()
                ns == ITUNES && p.name == "duration" -> duration = p.elementText()
                ns == ITUNES && p.name == "image" -> { itunesImage = p.attribute("href") ?: itunesImage; p.skipElement() }
                ns == ITUNES && p.name == "season" -> season = p.elementText().trim().toIntOrNull()
                ns == ITUNES && p.name == "episode" -> number = p.elementText().trim().toIntOrNull()
                ns == ITUNES && p.name == "episodeType" -> type = p.elementText().trim().lowercase(Locale.ROOT)
                ns in PODCAST && p.name == "chapters" -> { chaptersUrl = p.attribute("url"); p.skipElement() }
                ns in PODCAST && p.name == "images" -> { fallbackImage = fallbackImage ?: bestSrcsetImage(p.attribute("srcset")); p.skipElement() }
                // Podcasting 2.0 alternate enclosures (e.g. Transistor / Apple Podcasts HLS video or MP4 video).
                ns in PODCAST && p.name == "alternateEnclosure" -> {
                    val alt = readAlternateEnclosure(p)
                    if (alt != null) {
                        if (alt.isVideo) {
                            video = pickVideo(video, VideoCandidate(alt.url, alt.mime, isHls = alt.isHls, height = alt.height, bitrate = alt.bitrate))
                        } else if (audioUrl == null && alt.isAudio) {
                            audioUrl = alt.url
                            audioType = alt.mime
                            audioBytes = alt.length
                        }
                    }
                }
                // An episode may offer several: keep the one that reads best (timed, with speakers).
                ns in PODCAST && p.name == "transcript" -> {
                    val url = p.attribute("url").orBlankNull()
                    val mime = p.attribute("type")
                    val rank = TranscriptFormats.rank(mime)
                    if (url != null && rank != null && (transcript == null || rank < TranscriptFormats.rank(transcript.second)!!)) {
                        transcript = url to TranscriptFormats.normalize(mime)
                    }
                    p.skipElement()
                }
                ns == PSC && p.name == "chapters" -> chapters = readPodloveChapters(p)
                ns == MEDIA && p.name == "thumbnail" -> { fallbackImage = fallbackImage ?: p.attribute("url"); p.skipElement() }
                // Some feeds put audio, video, or episode artwork in Media RSS (top-level or inside media:group).
                ns == MEDIA && p.name == "content" -> {
                    val m = readMediaContent(p)
                    if (m.image != null) fallbackImage = fallbackImage ?: m.image
                    if (m.video != null) video = pickVideo(video, m.video)
                    if (audioUrl == null && m.audioUrl != null) {
                        audioUrl = m.audioUrl
                        audioType = m.audioType
                    }
                    p.skipElement()
                }
                ns == MEDIA && p.name == "group" -> {
                    val depthGroup = p.depth
                    while (p.next() != XmlPullParser.END_DOCUMENT) {
                        if (p.eventType == XmlPullParser.END_TAG && p.depth == depthGroup) break
                        if (p.eventType != XmlPullParser.START_TAG) continue
                        val gns = p.namespace.orEmpty()
                        when {
                            gns == MEDIA && p.name == "thumbnail" -> fallbackImage = fallbackImage ?: p.attribute("url")
                            gns == MEDIA && p.name == "content" -> {
                                val m = readMediaContent(p)
                                if (m.image != null) fallbackImage = fallbackImage ?: m.image
                                if (m.video != null) video = pickVideo(video, m.video)
                                if (audioUrl == null && m.audioUrl != null) {
                                    audioUrl = m.audioUrl
                                    audioType = m.audioType
                                }
                            }
                        }
                        p.skipElement()
                    }
                }
                else -> p.skipElement()
            }
        }
        // Video-only feeds have no separate audio enclosure; play their stream as audio too.
        val audio = audioUrl?.trim()?.takeIf { it.isNotEmpty() } ?: video?.url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val resolvedAudioType = if (audioUrl != null) audioType else video?.mime
        val name = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return FeedEpisode(
            guid = guid?.trim()?.takeIf { it.isNotEmpty() } ?: audio,
            title = name,
            // content:encoded is usually the richest; descriptions are often a shortened copy.
            description = encoded.orBlankNull() ?: description.orBlankNull() ?: summary.orBlankNull(),
            publishedAt = pubDate?.let(FeedDate::parse) ?: 0L,
            durationMs = duration?.let(::parseDuration),
            audioUrl = audio,
            audioType = resolvedAudioType,
            audioBytes = audioBytes,
            imageUrl = (itunesImage ?: fallbackImage).orBlankNull(),
            link = link.orBlankNull(),
            season = season,
            number = number,
            type = type,
            chaptersUrl = chaptersUrl.orBlankNull(),
            chapters = chapters,
            transcriptUrl = transcript?.first,
            transcriptType = transcript?.second,
            videoUrl = video?.url?.trim()?.takeIf { it.isNotEmpty() },
            videoType = video?.mime,
        )
    }

    private data class VideoCandidate(val url: String, val mime: String?, val isHls: Boolean, val height: Int, val bitrate: Long)

    private data class MediaContent(
        val image: String? = null,
        val video: VideoCandidate? = null,
        val audioUrl: String? = null,
        val audioType: String? = null,
    )

    private fun readMediaContent(p: XmlPullParser): MediaContent {
        val url = p.attribute("url") ?: return MediaContent()
        val mime = p.attribute("type")
        val medium = p.attribute("medium")
        return when {
            medium.equals("image", ignoreCase = true) || mime?.startsWith("image/", ignoreCase = true) == true -> MediaContent(image = url)
            medium.equals("audio", ignoreCase = true) || isAudioMime(mime) -> MediaContent(audioUrl = url, audioType = mime)
            medium.equals("video", ignoreCase = true) || isVideoMime(mime) || isHlsMime(mime, url) -> {
                val h = p.attribute("height")?.toIntOrNull() ?: 0
                val b = p.attribute("bitrate")?.toLongOrNull() ?: 0L
                MediaContent(video = VideoCandidate(url, mime, isHls = isHlsMime(mime, url), height = h, bitrate = b))
            }
            else -> MediaContent()
        }
    }

    private data class AlternateEnclosure(
        val url: String,
        val mime: String?,
        val length: Long?,
        val height: Int,
        val bitrate: Long,
        val isHls: Boolean,
        val isVideo: Boolean,
        val isAudio: Boolean,
    )

    private fun readAlternateEnclosure(p: XmlPullParser): AlternateEnclosure? {
        val mime = p.attribute("type")
        val length = p.attribute("length")?.toLongOrNull()?.takeIf { it > 0 }
        val height = p.attribute("height")?.toIntOrNull() ?: 0
        val bitrate = p.attribute("bitrate")?.toLongOrNull() ?: 0L
        val title = p.attribute("title").orEmpty()
        var url: String? = null
        val depth = p.depth
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.END_TAG && p.depth == depth) break
            if (p.eventType != XmlPullParser.START_TAG) continue
            val ns = p.namespace.orEmpty()
            if (ns in PODCAST && p.name == "source") {
                val uri = p.attribute("uri")
                // Prefer standard HTTP(S) streams over torrent/ipfs sources.
                if (uri != null && (uri.startsWith("https://", ignoreCase = true) || uri.startsWith("http://", ignoreCase = true))) {
                    url = url ?: uri
                }
            }
            p.skipElement()
        }
        val chosen = url ?: return null
        val hls = isHlsMime(mime, chosen)
        val audioOnlyTitle = title.contains("audio", ignoreCase = true) && !title.contains("video", ignoreCase = true)
        val isAudio = isAudioMime(mime) || (hls && audioOnlyTitle && height == 0)
        val isVideo = !isAudio && (isVideoMime(mime) || (hls && (height > 0 || !audioOnlyTitle)))
        return AlternateEnclosure(chosen, mime, length, height, bitrate, hls, isVideo, isAudio)
    }

    /** Prefers adaptive HLS streams, then the highest resolution / bitrate progressive video. */
    private fun pickVideo(current: VideoCandidate?, next: VideoCandidate): VideoCandidate {
        if (current == null) return next
        if (next.isHls != current.isHls) return if (next.isHls) next else current
        if (next.height != current.height) return if (next.height > current.height) next else current
        if (next.bitrate != current.bitrate) return if (next.bitrate > current.bitrate) next else current
        return current
    }

    private fun isAudioMime(mime: String?): Boolean = mime?.startsWith("audio/", ignoreCase = true) == true

    /** Says it's audio, by its type or by its file name when the type is missing or wrong. */
    private fun isAudio(mime: String?, url: String): Boolean = isAudioMime(mime) || extension(url) in AUDIO_FILES

    /** Doesn't say it's something else: artwork, a transcript or a document. */
    private fun couldBeAudio(mime: String?, url: String): Boolean =
        extension(url) !in OTHER_FILES && OTHER_TYPES.none { mime?.trim()?.startsWith(it, ignoreCase = true) == true }

    private fun extension(url: String): String =
        url.substringBefore('?').substringBefore('#').substringAfterLast('/').substringAfterLast('.', "").lowercase(Locale.ROOT)

    private val AUDIO_FILES = setOf("mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "flac", "wav")
    private val OTHER_FILES = setOf("jpg", "jpeg", "png", "gif", "webp", "svg", "pdf", "epub", "zip", "txt", "htm", "html", "srt", "vtt", "json")
    private val OTHER_TYPES = listOf("image/", "text", "application/pdf", "application/epub", "application/zip", "application/json", "application/srt")

    private fun isVideoMime(mime: String?): Boolean = mime?.startsWith("video/", ignoreCase = true) == true

    private fun isHlsMime(mime: String?, url: String): Boolean {
        val m = mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        if (m == "application/x-mpegurl" || m == "application/vnd.apple.mpegurl" || m == "audio/mpegurl") return true
        val path = url.substringBefore('?').substringBefore('#')
        return path.endsWith(".m3u8", ignoreCase = true)
    }

    /** Picks the widest image URL from a Podcasting 2.0 `srcset` attribute. */
    private fun bestSrcsetImage(srcset: String?): String? {
        if (srcset.isNullOrBlank()) return null
        return srcset.split(',').mapNotNull { entry ->
            val parts = entry.trim().split(Regex("\\s+"))
            val url = parts.firstOrNull()?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) } ?: return@mapNotNull null
            val width = parts.getOrNull(1)?.removeSuffix("w")?.toIntOrNull() ?: 0
            url to width
        }.maxByOrNull { it.second }?.first
    }

    private fun readRssImage(p: XmlPullParser): String? {
        var url: String? = null
        val depth = p.depth
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.END_TAG && p.depth == depth) break
            if (p.eventType == XmlPullParser.START_TAG) {
                if (p.name == "url") url = p.elementText() else p.skipElement()
            }
        }
        return url
    }

    private fun readPodloveChapters(p: XmlPullParser): List<FeedChapter> {
        val chapters = mutableListOf<FeedChapter>()
        val depth = p.depth
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.END_TAG && p.depth == depth) break
            if (p.eventType != XmlPullParser.START_TAG) continue
            if (p.name == "chapter") {
                val start = p.attribute("start")?.let(::parseClock)
                val title = p.attribute("title")
                if (start != null && !title.isNullOrBlank()) {
                    if (chapters.size >= MAX_CHAPTERS_PER_ITEM) throw FeedException("Too many episode chapters")
                    chapters += FeedChapter(start, title.trim(), p.attribute("href").orBlankNull(), p.attribute("image").orBlankNull())
                }
            }
            p.skipElement()
        }
        return chapters.sortedBy { it.startMs }
    }

    private fun String?.orBlankNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    /** "1:02:15", "62:15", "3735" (seconds) or "3735.5", in milliseconds; null when unreadable or zero. */
    fun parseDuration(raw: String): Long? = parseClock(raw)?.takeIf { it > 0 }

    /** A clock time or a count of seconds in milliseconds, zero included. */
    private fun parseClock(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val parts = s.split(':')
        if (parts.size > 3) return null
        var seconds = 0.0
        for (part in parts) {
            val v = part.trim().toDoubleOrNull() ?: return null
            if (v < 0) return null
            seconds = seconds * 60 + v
        }
        return (seconds * 1000).toLong()
    }
}
