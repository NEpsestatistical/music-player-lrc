package com.example

import com.example.lrc.SyncEngine
import com.example.model.LrcLine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SyncEngineTest {

    @Test
    fun syncEngine_interpolatesMillisecondsWithPlaybackSpeed() = runTest {
        var fakeNanos = 1_000_000_000L
        val engine = SyncEngine(
            scope = backgroundScope,
            nanoTimeProvider = { fakeNanos },
            tickIntervalMs = 16L,
        )

        engine.syncWithPlayer(
            playerPositionMs = 10_000L,
            durationMs = 180_000L,
            isPlaying = true,
            playbackSpeed = 1.0f,
            forceSnap = true,
        )

        fakeNanos += 425_000_000L // +425ms
        assertEquals(10_425L, engine.currentPositionMs())

        // Switch to 0.75x slow-down sync speed at current anchor
        engine.syncWithPlayer(
            playerPositionMs = 10_425L,
            durationMs = 180_000L,
            isPlaying = true,
            playbackSpeed = 0.75f,
            forceSnap = true,
        )
        fakeNanos += 1_000_000_000L // +1000ms wall time -> +750ms audio time
        assertEquals(11_175L, engine.currentPositionMs())

        engine.reset()
    }

    @Test
    fun syncEngine_capturesTapStampAndRestoresOnUndo() = runTest {
        var fakeNanos = 5_000_000_000L
        val engine = SyncEngine(
            scope = backgroundScope,
            nanoTimeProvider = { fakeNanos },
        )

        engine.syncWithPlayer(
            playerPositionMs = 2_000L,
            durationMs = 60_000L,
            isPlaying = true,
            playbackSpeed = 1.0f,
            forceSnap = true,
        )

        val lines = listOf(
            LrcLine("1", null, "First line"),
            LrcLine("2", null, "Second line"),
        )

        fakeNanos += 350_000_000L // 2350ms
        val stamp1 = engine.captureTapStamp(lines, cursorIndex = 0)
        assertNotNull(stamp1)
        assertEquals(2_350L, stamp1!!.stampedTimestampMs)
        assertEquals(1, stamp1.nextCursorIndex)

        fakeNanos += 1_200_000_000L // 3550ms
        val stamp2 = engine.captureTapStamp(stamp1.updatedLines, cursorIndex = stamp1.nextCursorIndex)
        assertNotNull(stamp2)
        assertEquals(3_550L, stamp2!!.stampedTimestampMs)

        val (afterUndo, restoredCursor) = engine.undoLastStamp(stamp2.updatedLines, stamp2.nextCursorIndex)
        assertEquals(1, restoredCursor)
        assertEquals(2_350L, afterUndo[0].timestampMs)
        assertNull(afterUndo[1].timestampMs)

        engine.reset()
    }
}
