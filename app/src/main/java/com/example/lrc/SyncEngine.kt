package com.example.lrc

import android.os.SystemClock
import com.example.model.LrcLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class SyncClockSnapshot(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 1.0f,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class TapStampResult(
    val updatedLines: List<LrcLine>,
    val stampedIndex: Int,
    val stampedTimestampMs: Long,
    val nextCursorIndex: Int,
)

private data class StampUndoEntry(
    val index: Int,
    val previousTimestampMs: Long?,
    val previousCursorIndex: Int,
)

/**
 * High-precision millisecond timer and Tap-to-Sync coordinator.
 *
 * Anchors playback position to a monotonic nanosecond clock and interpolates
 * elapsed milliseconds between audio engine calibration ticks (~60 Hz UI timer),
 * capturing exact sub-frame timestamps at the moment the user taps to sync a lyric line.
 */
class SyncEngine(
    private val scope: CoroutineScope,
    private val nanoTimeProvider: () -> Long = { SystemClock.elapsedRealtimeNanos() },
    private val tickIntervalMs: Long = 16L,
) {
    private val _clockState = MutableStateFlow(SyncClockSnapshot())
    val clockState: StateFlow<SyncClockSnapshot> = _clockState.asStateFlow()

    private var anchorPositionMs: Long = 0L
    private var anchorNanoTime: Long = nanoTimeProvider()
    private var playbackSpeed: Float = 1.0f
    private var durationMs: Long = 0L
    private var isPlaying: Boolean = false

    private var timerJob: Job? = null
    private val undoStack = ArrayDeque<StampUndoEntry>()

    /**
     * Synchronizes the timer anchor with the audio player's state and position.
     * Re-anchors immediately on seeks, speed changes, play/pause transitions,
     * or when clock drift exceeds 35ms.
     */
    fun syncWithPlayer(
        playerPositionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        playbackSpeed: Float = this.playbackSpeed,
        forceSnap: Boolean = false,
    ) {
        val safePos = playerPositionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val safeSpeed = playbackSpeed.coerceIn(0.5f, 2.0f)

        val currentEstimated = computeCurrentPositionMs()
        val driftMs = abs(safePos - currentEstimated)
        val stateChanged = (isPlaying != this.isPlaying) || (safeSpeed != this.playbackSpeed)

        this.durationMs = safeDur
        this.playbackSpeed = safeSpeed
        this.isPlaying = isPlaying

        if (forceSnap || stateChanged || !isPlaying || driftMs > 35L) {
            anchorPositionMs = safePos
            anchorNanoTime = nanoTimeProvider()
        }

        emitSnapshot(computeCurrentPositionMs())

        if (isPlaying) {
            startTimerLoop()
        } else {
            stopTimerLoop()
        }
    }

    /**
     * Computes the exact interpolated playback timestamp in milliseconds right now.
     */
    fun currentPositionMs(): Long {
        val computed = computeCurrentPositionMs()
        return if (durationMs > 0L) computed.coerceIn(0L, durationMs) else computed.coerceAtLeast(0L)
    }

    /**
     * Captures the exact millisecond timestamp at the instant the user taps,
     * stamps the lyric line at [cursorIndex], pushes an undo record, and advances the cursor.
     */
    fun captureTapStamp(
        lines: List<LrcLine>,
        cursorIndex: Int,
    ): TapStampResult? {
        if (lines.isEmpty()) return null
        val safeIndex = cursorIndex.coerceIn(0, lines.lastIndex)
        val exactMs = currentPositionMs()

        undoStack.addLast(
            StampUndoEntry(
                index = safeIndex,
                previousTimestampMs = lines[safeIndex].timestampMs,
                previousCursorIndex = safeIndex,
            )
        )
        if (undoStack.size > 100) {
            undoStack.removeFirst()
        }

        val updated = lines.mapIndexed { index, line ->
            if (index == safeIndex) line.copy(timestampMs = exactMs) else line
        }
        val nextCursor = (safeIndex + 1).coerceAtMost(updated.lastIndex)

        return TapStampResult(
            updatedLines = updated,
            stampedIndex = safeIndex,
            stampedTimestampMs = exactMs,
            nextCursorIndex = nextCursor,
        )
    }

    /**
     * Reverts the most recent Tap-to-Sync stamp, restoring its previous timestamp (or null)
     * and returning the updated lines and restored cursor index.
     */
    fun undoLastStamp(
        lines: List<LrcLine>,
        currentCursorIndex: Int,
    ): Pair<List<LrcLine>, Int> {
        if (lines.isEmpty()) return lines to 0

        val entry = undoStack.removeLastOrNull()
        if (entry != null && entry.index in lines.indices) {
            val restored = lines.mapIndexed { index, line ->
                if (index == entry.index) line.copy(timestampMs = entry.previousTimestampMs) else line
            }
            return restored to entry.previousCursorIndex
        }

        val safeCursor = currentCursorIndex.coerceIn(0, lines.lastIndex)
        val fallbackIndex = if (safeCursor > 0 && lines[safeCursor].timestampMs == null) {
            safeCursor - 1
        } else {
            safeCursor
        }
        val updated = lines.mapIndexed { index, line ->
            if (index == fallbackIndex) line.copy(timestampMs = null) else line
        }
        return updated to fallbackIndex
    }

    fun clearUndoHistory() {
        undoStack.clear()
    }

    fun reset() {
        stopTimerLoop()
        undoStack.clear()
        anchorPositionMs = 0L
        anchorNanoTime = nanoTimeProvider()
        durationMs = 0L
        isPlaying = false
        emitSnapshot(0L)
    }

    private fun computeCurrentPositionMs(): Long {
        if (!isPlaying) return anchorPositionMs
        val elapsedNanos = (nanoTimeProvider() - anchorNanoTime).coerceAtLeast(0L)
        val elapsedMs = ((elapsedNanos / 1_000_000.0) * playbackSpeed).roundToLong()
        val raw = anchorPositionMs + elapsedMs
        return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw.coerceAtLeast(0L)
    }

    private fun startTimerLoop() {
        if (timerJob?.isActive == true) return
        timerJob = scope.launch {
            while (isActive && isPlaying) {
                emitSnapshot(computeCurrentPositionMs())
                delay(tickIntervalMs)
            }
        }
    }

    private fun stopTimerLoop() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun emitSnapshot(posMs: Long) {
        val clamped = if (durationMs > 0L) posMs.coerceIn(0L, durationMs) else posMs.coerceAtLeast(0L)
        _clockState.update {
            it.copy(
                positionMs = clamped,
                durationMs = durationMs,
                isPlaying = isPlaying,
                playbackSpeed = playbackSpeed,
            )
        }
    }

    companion object {
        fun formatPreciseMillisClock(ms: Long): String {
            val safeMs = ms.coerceAtLeast(0L)
            val millis = safeMs % 1000L
            val totalSeconds = safeMs / 1000L
            val seconds = totalSeconds % 60L
            val minutes = totalSeconds / 60L
            return String.format(Locale.US, "%02d:%02d.%03d", minutes, seconds, millis)
        }
    }
}
