package com.example

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.example.player.VocalReducerAudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

class VocalReducerAudioProcessorTest {

    private fun buildStereoSineBuffer(
        sampleRate: Int,
        freqHz: Double,
        frames: Int,
        leftScale: Double = 1.0,
        rightScale: Double = 1.0,
        amplitude: Double = 20000.0,
    ): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = sin(2.0 * PI * freqHz * i / sampleRate) * amplitude
            buffer.putShort((s * leftScale).roundToInt().coerceIn(-32768, 32767).toShort())
            buffer.putShort((s * rightScale).roundToInt().coerceIn(-32768, 32767).toShort())
        }
        buffer.flip()
        return buffer
    }

    private fun peakAmplitude(buffer: ByteBuffer): Int {
        val dup = buffer.duplicate().order(ByteOrder.nativeOrder())
        var maxPeak = 0
        while (dup.remaining() >= 2) {
            val v = abs(dup.getShort().toInt())
            if (v > maxPeak) maxPeak = v
        }
        return maxPeak
    }

    @Test
    fun disabledKaraokeMode_passesStereoAudioThroughUnchanged() {
        val processor = VocalReducerAudioProcessor()
        processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        processor.setKaraokeEnabled(false)

        val input = buildStereoSineBuffer(sampleRate = 44100, freqHz = 1000.0, frames = 512)
        val expectedPeak = peakAmplitude(input)

        processor.queueInput(input)
        val output = processor.output
        assertEquals(expectedPeak, peakAmplitude(output))
    }

    @Test
    fun enabledKaraokeMode_attenuatesCenteredMidVocalsWhilePreservingSideInstruments() {
        val processor = VocalReducerAudioProcessor()
        processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        processor.setKaraokeEnabled(true)
        processor.setReductionStrength(1.0f)

        // Centered 1 kHz vocal signal (L == R)
        val centeredVocal = buildStereoSineBuffer(
            sampleRate = 44100,
            freqHz = 1000.0,
            frames = 1024,
            leftScale = 1.0,
            rightScale = 1.0,
        )
        val vocalInputPeak = peakAmplitude(centeredVocal)
        processor.queueInput(centeredVocal)
        val vocalOutput = processor.output
        // Skip first few samples of filter warmup by inspecting tail half
        vocalOutput.position(1024 * 2)
        val vocalOutputPeak = peakAmplitude(vocalOutput)
        assertTrue(
            "Expected centered 1 kHz vocals to drop sharply, input=$vocalInputPeak output=$vocalOutputPeak",
            vocalOutputPeak < vocalInputPeak * 0.25,
        )

        // Panned stereo instrument (L = +A, R = -A)
        processor.flush()
        val stereoInstrument = buildStereoSineBuffer(
            sampleRate = 44100,
            freqHz = 1000.0,
            frames = 1024,
            leftScale = 1.0,
            rightScale = -1.0,
        )
        val instrumentInputPeak = peakAmplitude(stereoInstrument)
        processor.queueInput(stereoInstrument)
        val instrumentOutputPeak = peakAmplitude(processor.output)
        assertTrue(
            "Expected stereo-panned instruments to remain strong, input=$instrumentInputPeak output=$instrumentOutputPeak",
            instrumentOutputPeak >= instrumentInputPeak * 0.9,
        )
    }

    @Test
    fun enabledKaraokeMode_preservesLowFrequencyBassAndHandlesMonoSafely() {
        val processor = VocalReducerAudioProcessor()
        processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        processor.setKaraokeEnabled(true)
        processor.setReductionStrength(1.0f)

        // Centered 55 Hz bass signal
        val bassBuffer = buildStereoSineBuffer(
            sampleRate = 44100,
            freqHz = 55.0,
            frames = 2048,
            leftScale = 1.0,
            rightScale = 1.0,
        )
        val bassInputPeak = peakAmplitude(bassBuffer)
        processor.queueInput(bassBuffer)
        val bassOut = processor.output
        bassOut.position(2048 * 2) // inspect steady state
        val bassOutputPeak = peakAmplitude(bassOut)
        assertTrue(
            "Expected low-frequency bass to stay audible, input=$bassInputPeak output=$bassOutputPeak",
            bassOutputPeak > bassInputPeak * 0.65,
        )

        // Mono track bypasses cleanly
        val monoProcessor = VocalReducerAudioProcessor()
        val configured = monoProcessor.configure(AudioFormat(44100, 1, C.ENCODING_PCM_16BIT))
        assertEquals(AudioFormat.NOT_SET, configured)
        monoProcessor.flush()
        assertFalse(monoProcessor.isActive)
    }
}
