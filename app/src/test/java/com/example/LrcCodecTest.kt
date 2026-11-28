package com.example

import com.example.lrc.LrcCodec
import com.example.model.LrcLine
import com.example.model.LrcMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcCodecTest {

    @Test
    fun parseLrc_extractsMetadataAndMultiTimestampLines() {
        val raw = """
            [ti:Midnight Studio]
            [ar:Amber Wave]
            [al:Obsidian Sessions]
            [00:12.34]First verse line
            [00:25.50][01:10.00]Repeated chorus line
            Untimed trailing line
        """.trimIndent()

        val (meta, lines) = LrcCodec.parseLrc(raw)

        assertEquals("Midnight Studio", meta.title)
        assertEquals("Amber Wave", meta.artist)
        assertEquals("Obsidian Sessions", meta.album)
        assertEquals(4, lines.size)
        assertEquals(12340L, lines[0].timestampMs)
        assertEquals("First verse line", lines[0].text)
        assertEquals(25500L, lines[1].timestampMs)
        assertEquals(70000L, lines[2].timestampMs)
        assertNull(lines[3].timestampMs)
        assertEquals("Untimed trailing line", lines[3].text)
    }

    @Test
    fun serializeLrc_formatsSortedTimestampsAndTags() {
        val meta = LrcMetadata(
            title = "Echo",
            artist = "Nova",
            album = "Night",
            lengthMs = 185000L,
        )
        val lines = listOf(
            LrcLine("2", 15250L, "Second line"),
            LrcLine("1", 4000L, "First line"),
        )

        val lrc = LrcCodec.serializeLrc(meta, lines)

        assertTrue(lrc.contains("[ti:Echo]"))
        assertTrue(lrc.contains("[ar:Nova]"))
        assertTrue(lrc.contains("[length:03:05]"))
        assertTrue(lrc.indexOf("[00:04.00]First line") < lrc.indexOf("[00:15.25]Second line"))
    }

    @Test
    fun findActiveLineIndex_returnsLatestMatchedCue() {
        val lines = listOf(
            LrcLine("1", 1000L, "Line 1"),
            LrcLine("2", 5000L, "Line 2"),
            LrcLine("3", 9000L, "Line 3"),
        )

        assertEquals(-1, LrcCodec.findActiveLineIndex(lines, 500L))
        assertEquals(0, LrcCodec.findActiveLineIndex(lines, 1000L))
        assertEquals(0, LrcCodec.findActiveLineIndex(lines, 4999L))
        assertEquals(1, LrcCodec.findActiveLineIndex(lines, 7500L))
        assertEquals(2, LrcCodec.findActiveLineIndex(lines, 12000L))
    }

    @Test
    fun sanitizeFileName_removesUnsafeCharactersAndAppendsLrc() {
        val name = com.example.data.LrcExporter.sanitizeFileName("Song: Live / 2026?", "Artist*Name")
        assertEquals("Artist_Name - Song_ Live _ 2026_.lrc", name)
    }
}
