package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.roundToInt

/**
 * Real-time stereo center-channel vocal attenuator for Karaoke Mode.
 *
 * Uses Mid-Side decomposition:
 * - Side = 0.5 * (L - R) preserves stereo-panned instruments, reverb, and percussion while
 *   canceling centered lead vocals.
 * - A 1st-order low-pass filter (~180 Hz) on Mid = 0.5 * (L + R) preserves centered kick drum
 *   and bassline so the backing track stays punchy.
 * - Blends smoothly between original audio and vocal-reduced output via [strength] (0f..1f)
 *   for click-free toggling without resetting ExoPlayer's audio pipeline.
 */
@OptIn(UnstableApi::class)
class VocalReducerAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var karaokeEnabled: Boolean = false

    @Volatile
    private var strength: Float = DEFAULT_STRENGTH

    private var lowPassAlpha: Float = 0.025f
    private var lowPassMidState: Float = 0f

    fun setKaraokeEnabled(enabled: Boolean) {
        karaokeEnabled = enabled
    }

    fun isKaraokeEnabled(): Boolean = karaokeEnabled

    fun setReductionStrength(value: Float) {
        strength = value.coerceIn(0f, 1f)
    }

    fun getReductionStrength(): Float = strength

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val isSupportedEncoding =
            inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
                inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT

        if (!isSupportedEncoding || inputAudioFormat.channelCount != 2) {
            return AudioFormat.NOT_SET
        }

        val cutoffHz = BASS_PRESERVE_CUTOFF_HZ
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        lowPassAlpha = ((2.0 * PI * cutoffHz) / sampleRate).toFloat().coerceIn(0.002f, 0.25f)
        lowPassMidState = 0f
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val activeStrength = if (karaokeEnabled) strength.coerceIn(0f, 1f) else 0f

        if (activeStrength <= 0.001f) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val gainCompensation = 1f + (0.14f * activeStrength)

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> processPcm16(inputBuffer, outputBuffer, activeStrength, gainCompensation)
            C.ENCODING_PCM_FLOAT -> processPcmFloat(inputBuffer, outputBuffer, activeStrength, gainCompensation)
            else -> outputBuffer.put(inputBuffer)
        }

        outputBuffer.flip()
    }

    private fun processPcm16(
        input: ByteBuffer,
        output: ByteBuffer,
        blend: Float,
        gain: Float,
    ) {
        val dryWeight = 1f - blend
        while (input.remaining() >= 4) {
            val left = input.getShort() / 32768f
            val right = input.getShort() / 32768f

            val mid = 0.5f * (left + right)
            val side = 0.5f * (left - right)
            lowPassMidState += lowPassAlpha * (mid - lowPassMidState)

            val wetLeft = (side + lowPassMidState) * gain
            val wetRight = (-side + lowPassMidState) * gain

            val outLeft = (left * dryWeight + wetLeft * blend).coerceIn(-1f, 1f)
            val outRight = (right * dryWeight + wetRight * blend).coerceIn(-1f, 1f)

            output.putShort((outLeft * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
            output.putShort((outRight * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
        }
        while (input.hasRemaining()) {
            output.put(input.get())
        }
    }

    private fun processPcmFloat(
        input: ByteBuffer,
        output: ByteBuffer,
        blend: Float,
        gain: Float,
    ) {
        val dryWeight = 1f - blend
        while (input.remaining() >= 8) {
            val left = input.getFloat()
            val right = input.getFloat()

            val mid = 0.5f * (left + right)
            val side = 0.5f * (left - right)
            lowPassMidState += lowPassAlpha * (mid - lowPassMidState)

            val wetLeft = (side + lowPassMidState) * gain
            val wetRight = (-side + lowPassMidState) * gain

            val outLeft = (left * dryWeight + wetLeft * blend).coerceIn(-1f, 1f)
            val outRight = (right * dryWeight + wetRight * blend).coerceIn(-1f, 1f)

            output.putFloat(outLeft)
            output.putFloat(outRight)
        }
        while (input.hasRemaining()) {
            output.put(input.get())
        }
    }

    override fun onFlush() {
        lowPassMidState = 0f
    }

    override fun onReset() {
        lowPassMidState = 0f
    }

    companion object {
        const val DEFAULT_STRENGTH = 0.85f
        private const val BASS_PRESERVE_CUTOFF_HZ = 180.0
    }
}
