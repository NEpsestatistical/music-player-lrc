package com.example.lrc

import com.example.model.LrcLine
import com.example.model.LrcMetadata
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

object LrcCodec {

    private val TIME_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val META_TAG_REGEX = Regex("""^\[([a-zA-Z]+):(.*)]$""")

    fun parseLrc(raw: String): Pair<LrcMetadata, List<LrcLine>> {
        if (raw.isBlank()) return LrcMetadata() to emptyList()

        var title = ""
        var artist = ""
        var album = ""
        var offsetMs = 0L
        var lengthMs = 0L

        val parsedLines = mutableListOf<LrcLine>()
        val rawLines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n")

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val timeMatches = TIME_TAG_REGEX.findAll(trimmed).toList()
            if (timeMatches.isNotEmpty()) {
                val lyricText = TIME_TAG_REGEX.replace(trimmed, "").trim()
                for (match in timeMatches) {
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = match.groupValues[3]
                    val fracMs = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = ((minutes * 60L + seconds) * 1000L + fracMs).coerceAtLeast(0L)
                    if (lyricText.isNotEmpty()) {
                        parsedLines.add(
                            LrcLine(
                                id = UUID.randomUUID().toString(),
                                timestampMs = totalMs,
                                text = lyricText,
                            )
                        )
                    }
                }
            } else {
                val metaMatch = META_TAG_REGEX.matchEntire(trimmed)
                if (metaMatch != null) {
                    val key = metaMatch.groupValues[1].lowercase(Locale.ROOT)
                    val value = metaMatch.groupValues[2].trim()
                    when (key) {
                        "ti" -> title = value
                        "ar" -> artist = value
                        "al" -> album = value
                        "offset" -> offsetMs = value.toLongOrNull() ?: 0L
                        "length" -> lengthMs = parseLengthTag(value)
                    }
                } else {
                    parsedLines.add(
                        LrcLine(
                            id = UUID.randomUUID().toString(),
                            timestampMs = null,
                            text = trimmed,
                        )
                    )
                }
            }
        }

        val timed = parsedLines.filter { it.timestampMs != null }.sortedBy { it.timestampMs }
        val untimed = parsedLines.filter { it.timestampMs == null }
        val combined = if (timed.isNotEmpty() && untimed.isEmpty()) {
            timed
        } else if (timed.isEmpty()) {
            untimed
        } else {
            timed + untimed
        }

        return LrcMetadata(
            title = title,
            artist = artist,
            album = album,
            lengthMs = lengthMs,
            offsetMs = offsetMs,
        ) to combined
    }

    private fun parseLengthTag(value: String): Long {
        val parts = value.split(":")
        return if (parts.size == 2) {
            val min = parts[0].trim().toLongOrNull() ?: 0L
            val sec = parts[1].trim().toLongOrNull() ?: 0L
            (min * 60L + sec) * 1000L
        } else {
            0L
        }
    }

    fun formatTimestamp(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalCentiseconds = (safeMs / 10.0).roundToLong()
        val centiseconds = totalCentiseconds % 100
        val totalSeconds = totalCentiseconds / 100
        val seconds = totalSeconds % 60
        val minutes = totalSeconds / 60
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centiseconds)
    }

    fun formatStudioClock(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalCentiseconds = (safeMs / 10.0).roundToLong()
        val centiseconds = totalCentiseconds % 100
        val totalSeconds = totalCentiseconds / 100
        val seconds = totalSeconds % 60
        val minutes = totalSeconds / 60
        return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centiseconds)
    }

    fun formatDuration(ms: Long): String {
        val safeSec = (ms.coerceAtLeast(0L) / 1000L)
        val minutes = safeSec / 60
        val seconds = safeSec % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun serializeLrc(metadata: LrcMetadata, lines: List<LrcLine>): String {
        val sb = StringBuilder()
        if (metadata.title.isNotBlank()) sb.appendLine("[ti:${metadata.title}]")
        if (metadata.artist.isNotBlank()) sb.appendLine("[ar:${metadata.artist}]")
        if (metadata.album.isNotBlank()) sb.appendLine("[al:${metadata.album}]")
        if (metadata.lengthMs > 0L) sb.appendLine("[length:${formatDuration(metadata.lengthMs)}]")
        sb.appendLine("[re:LyricSync Studio]")

        val timedLines = lines.filter { it.timestampMs != null }.sortedBy { it.timestampMs }
        val untimedLines = lines.filter { it.timestampMs == null }

        for (line in timedLines) {
            val tag = formatTimestamp(line.timestampMs ?: 0L)
            sb.appendLine("$tag${line.text}")
        }
        for (line in untimedLines) {
            if (line.text.isNotBlank()) {
                sb.appendLine(line.text)
            }
        }
        return sb.toString().trimEnd()
    }

    fun findActiveLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        var activeIndex = -1
        for (i in lines.indices) {
            val ts = lines[i].timestampMs ?: continue
            if (ts <= positionMs) {
                if (activeIndex == -1 || ts >= (lines[activeIndex].timestampMs ?: Long.MIN_VALUE)) {
                    activeIndex = i
                }
            }
        }
        return activeIndex
    }
}
