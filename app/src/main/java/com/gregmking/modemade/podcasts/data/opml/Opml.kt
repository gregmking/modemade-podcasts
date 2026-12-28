package com.gregmking.modemade.podcasts.data.opml

import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CancellationException

/** One show in an OPML file. */
data class OpmlFeed(val url: String, val title: String?)

/** The file isn't OPML Earnest can read. */
class OpmlException(cause: Throwable? = null) : Exception("Not an OPML file", cause)

/**
 * OPML, the file podcast apps use to move subscriptions between them. Reading takes every
 * outline with a feed address, however the other app nested them in folders.
 */
object Opml {
    // Count folder and duplicate outlines too; a complete bounded document is required.
    internal const val MAX_BYTES = 8 * 1024 * 1024
    internal const val MAX_OUTLINES = 10_000
    internal const val MAX_FIELD_CHARS = 16 * 1024
    internal const val MAX_DEPTH = 64
    private const val MAX_EVENTS = 100_000
    private const val MAX_ATTRIBUTES = 64

    fun parse(input: InputStream, parser: XmlPullParser): List<OpmlFeed> {
        val feeds = mutableListOf<OpmlFeed>()
        var sawOpml = false
        var closedOpml = false
        var outlines = 0
        var events = 0
        try {
            val bytes = input.readNBytes(MAX_BYTES + 1)
            if (bytes.size > MAX_BYTES) throw OpmlException()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(bytes), null)
            while (true) {
                val event = parser.nextToken()
                if (++events > MAX_EVENTS || parser.depth > MAX_DEPTH) throw OpmlException()
                if (event == XmlPullParser.END_DOCUMENT) break
                if (event == XmlPullParser.DOCDECL) throw OpmlException()
                if (parser.depth == 0 && event == XmlPullParser.TEXT && !parser.text.isNullOrBlank()) throw OpmlException()
                if (event == XmlPullParser.END_TAG && parser.depth == 1) closedOpml = true
                if (event != XmlPullParser.START_TAG) continue
                if (parser.attributeCount > MAX_ATTRIBUTES ||
                    (0 until parser.attributeCount).any { parser.getAttributeValue(it).length > MAX_FIELD_CHARS }) {
                    throw OpmlException()
                }
                if (parser.depth == 1) {
                    if (sawOpml || !parser.name.equals("opml", ignoreCase = true)) throw OpmlException()
                    sawOpml = true
                }
                if (parser.name.equals("outline", ignoreCase = true)) {
                    if (++outlines > MAX_OUTLINES) throw OpmlException()
                    val url = attr(parser, "xmlUrl") ?: attr(parser, "xmlurl") ?: attr(parser, "url")?.takeIf { attr(parser, "type") == "rss" }
                    if (url != null) feeds += OpmlFeed(url, attr(parser, "title") ?: attr(parser, "text"))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: OpmlException) {
            throw e
        } catch (e: Exception) {
            throw OpmlException(e)
        }
        if (!sawOpml || !closedOpml) throw OpmlException()
        return feeds.distinctBy { it.url }
    }

    /** Validate directly constructed feed lists before any follow begins. */
    internal fun validateFeeds(feeds: List<OpmlFeed>) {
        if (feeds.size > MAX_OUTLINES || feeds.any {
                it.url.length > MAX_FIELD_CHARS || (it.title?.length ?: 0) > MAX_FIELD_CHARS
            } || feeds.sumOf { it.url.length.toLong() + (it.title?.length ?: 0) } > MAX_BYTES) throw OpmlException()
    }

    /** An OPML 2.0 file listing [feeds], as other podcast apps expect it. */
    fun write(feeds: List<OpmlFeed>, created: String): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<opml version=\"2.0\">\n")
        append("  <head>\n    <title>Modemade Podcasts subscriptions</title>\n    <dateCreated>").append(escape(created)).append("</dateCreated>\n  </head>\n")
        append("  <body>\n")
        for (feed in feeds) {
            val title = escape(feed.title ?: feed.url)
            append("    <outline type=\"rss\" text=\"").append(title).append("\" title=\"").append(title)
                .append("\" xmlUrl=\"").append(escape(feed.url)).append("\"/>\n")
        }
        append("  </body>\n</opml>\n")
    }

    private fun attr(p: XmlPullParser, name: String): String? =
        p.getAttributeValue(null, name)?.trim()?.takeIf { it.isNotEmpty() }

    private fun escape(s: String) = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
        // Characters XML 1.0 doesn't allow at all.
        .filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }
}
