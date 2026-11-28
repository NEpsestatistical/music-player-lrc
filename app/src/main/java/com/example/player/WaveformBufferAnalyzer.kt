package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

data class WaveformSnapshot(
    val bars: List<Float> = List(BAR_COUNT) { 0f },
    val currentLevel: Float = 0f,
    val isBeatPeak: Boolean = false,
    val isPause: Boolean = true,
) {
    companion object {
        const val BAR_COUNT = 48
    }
}

/**
 * Consumes ExoPlayer's real-time PCM audio buffer via TeeAudioProcessor.AudioBufferSink
 * to compute normalized amplitude bars, beat peaks, and silence/pause indicators
 * without requiring RECORD_AUDIO permission.
 */
@OptIn(UnstableApi::class)
class WaveformBufferAnalyzer(
    private val minEmitIntervalMs: Long = 28L,
    private val timeMillisProvider: () -> Long = { System.currentTimeMillis() },
) : TeeAudioProcessor.AudioBufferSink {

    private val _state = MutableStateFlow(WaveformSnapshot())
    val state: StateFlow<WaveformSnapshot> = _state.asStateFlow()

    private val ringBars = FloatArray(WaveformSnapshot.BAR_COUNT)
    private var currentEncoding: Int = C.ENCODING_PCM_16BIT
    private var smoothedLevel: Float = 0f
    private var previousEnergy: Float = 0f
    private var lastEmitMs: Long = 0L

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        currentEncoding = encoding
        resetBars()
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        val sampleLevel = computeBufferAmplitude(buffer, currentEncoding)
        // Fast attack for crisp beat transients, smoother release for readable decay
        smoothedLevel = if (sampleLevel > smoothedLevel) {
            smoothedLevel * 0.30f + sampleLevel * 0.70f
        } else {
            smoothedLevel * 0.65f + sampleLevel * 0.35f
        }

        val beatDelta = smoothedLevel - previousEnergy
        val isBeat = smoothedLevel >= 0.58f || (beatDelta >= 0.16f && smoothedLevel >= 0.32f)
        val isPause = smoothedLevel < 0.08f
        previousEnergy = smoothedLevel

        // Shift ring buffer left and push latest amplitude on the right edge
        System.arraycopy(ringBars, 1, ringBars, 0, ringBars.size - 1)
        ringBars[ringBars.lastIndex] = smoothedLevel

        val now = timeMillisProvider()
        if (now - lastEmitMs >= minEmitIntervalMs) {
            lastEmitMs = now
            _state.value = WaveformSnapshot(
                bars = ringBars.toList(),
                currentLevel = smoothedLevel,
                isBeatPeak = isBeat,
                isPause = isPause,
            )
        }
    }

    fun onPlaybackPaused() {
        smoothedLevel = 0f
        previousEnergy = 0f
        _state.value = _state.value.copy(
            currentLevel = 0f,
            isBeatPeak = false,
            isPause = true,
        )
    }

    fun resetBars() {
        ringBars.fill(0f)
        smoothedLevel = 0f
        previousEnergy = 0f
        lastEmitMs = 0L
        _state.value = WaveformSnapshot()
    }

    internal fun computeBufferAmplitude(buffer: ByteBuffer, encoding: Int): Float {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val remaining = dup.remaining()
        if (remaining <= 0) return 0f

        var sumSquares = 0.0
        var peak = 0f
        var sampleCount = 0

        when (encoding) {
            C.ENCODING_PCM_FLOAT -> {
                val strideBytes = 4 * 4 // subsample every 4 floats for fast audio-thread execution
                while (dup.remaining() >= 4) {
                    val sample = abs(dup.getFloat()).coerceIn(0f, 1f)
                    sumSquares += sample * sample
                    if (sample > peak) peak = sample
                    sampleCount++
                    val skip = (strideBytes - 4).coerceAtMost(dup.remaining())
                    if (skip > 0) dup.position(dup.position() + skip)
                }
            }
            C.ENCODING_PCM_8BIT -> {
                while (dup.hasRemaining()) {
                    val unsigned = dup.get().toInt() and 0xFF
                    val norm = abs((unsigned - 128) / 128f)
                    sumSquares += norm * norm
                    if (norm > peak) peak = norm
                    sampleCount++
                    if (dup.remaining() >= 3) dup.position(dup.position() + 3)
                }
            }
            else -> {
                // Default 16-bit signed little-endian PCM
                val strideBytes = 4 * 2 // subsample every 4th 16-bit sample
                while (dup.remaining() >= 2) {
                    val sample = dup.getShort().toInt()
                    val norm = abs(sample / 32768f).coerceIn(0f, 1f)
                    sumSquares += norm * norm
                    if (norm > peak) peak = norm
                    sampleCount++
                    val skip = (strideBytes - 2).coerceAtMost(dup.remaining())
                    if (skip > 0) dup.position(dup.position() + skip)
                }
            }
        }

        if (sampleCount == 0) return 0f
        val rms = sqrt(sumSquares / sampleCount).toFloat()
        // Blend RMS and peak with mild boost so quiet vocals remain visible while beats punch
        val blended = (rms * 0.65f + peak * 0.35f) * 1.45f
        return blended.coerceIn(0f, 1f)
    }
}
