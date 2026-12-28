package com.gregmking.modemade.podcasts.data.backup

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Generous limits for a portable library snapshot, enforced on decoded bytes (including cloud
 * gzip data) before JSON materializes strings. These are much larger than a typical library.
 * Counts are independent of file size so tiny adversarial records cannot create unbounded work.
 */
internal data class BackupLimits(
    val bytes: Int = 64 * 1024 * 1024,
    val valueBytes: Int = 128 * 1024,
    val depth: Int = 64,
    val events: Int = 6_000_000,
    val shows: Int = 20_000,
    val episodes: Int = 250_000,
    val queue: Int = 20_000,
    val listens: Int = 250_000,
    val fields: Int = 256,
)

/**
 * Streaming byte/lexical guard in front of Android JsonReader. JsonReader still validates the
 * entire syntax; this only bounds the amount it may allocate for a quoted/unquoted token and
 * unknown a nested value it may skip. UTF-8 is the portable backup encoding.
 */
internal class BackupLimitedInput(
    private val source: InputStream,
    private val limits: BackupLimits,
) : InputStream() {
    private val budget = BackupByteBudget(limits)
    override fun read(): Int = source.read().also { if (it >= 0) budget.accept(it) }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        val count = source.read(b, off, minOf(len, budget.remaining + 1))
        if (count > 0) for (i in off until off + count) budget.accept(b[i].toInt() and 0xff)
        return count
    }

    override fun close() = source.close()
}

/** Generated backups meet the same decoded limits as the importer. */
internal class BackupLimitedOutput(private val sink: OutputStream, limits: BackupLimits) : OutputStream() {
    private val budget = BackupByteBudget(limits)

    override fun write(value: Int) {
        budget.accept(value and 0xff)
        sink.write(value)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        for (i in off until off + len) budget.accept(b[i].toInt() and 0xff)
        sink.write(b, off, len)
    }

    override fun flush() = sink.flush()
    override fun close() = sink.close()
}

private class BackupByteBudget(private val limits: BackupLimits) {
    private var bytes = 0
    val remaining get() = limits.bytes - bytes
    private var quoted = false
    private var escaped = false
    private var token = 0
    private var nesting = 0
    private var events = 0

    fun accept(value: Int) {
        if (++bytes > limits.bytes) exceeded("decoded bytes")
        if (quoted) {
            if (!escaped && value == '"'.code) {
                quoted = false
                token = 0
                return
            }
            if (++token > limits.valueBytes) exceeded("field length")
            escaped = !escaped && value == '\\'.code
            return
        }
        when (value) {
            '"'.code -> { quoted = true; token = 0 }
            '{'.code, '['.code -> {
                token = 0
                if (++nesting > limits.depth) exceeded("nesting")
                event()
            }
            '}'.code, ']'.code -> {
                token = 0
                nesting--
                event()
            }
            ','.code, ':'.code -> { token = 0; event() }
            ' '.code, '\n'.code, '\r'.code, '\t'.code -> token = 0
            else -> if (++token > limits.valueBytes) exceeded("field length")
        }
    }

    private fun event() {
        if (++events > limits.events) exceeded("JSON event count")
    }

    private fun exceeded(kind: String): Nothing = throw IOException("Backup exceeds $kind limit")
}
