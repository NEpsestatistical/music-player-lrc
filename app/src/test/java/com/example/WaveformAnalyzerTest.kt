package com.example

import androidx.media3.common.C
import com.example.player.WaveformBufferAnalyzer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WaveformAnalyzerTest {

    @Test
    fun analyzer_detectsSilencePauseAndBeatPeakFromPcm16Buffer() {
        var fakeTimeMs = 100L
        val analyzer = WaveformBufferAnalyzer(
            minEmitIntervalMs = 0L,
            timeMillisProvider = { fakeTimeMs },
        )
        analyzer.flush(sampleRateHz = 44100, channelCount = 2, encoding = C.ENCODING_PCM_16BIT)

        // 1. Feed silent 16-bit PCM buffer
        val silentBuffer = ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN)
        repeat(256) { silentBuffer.putShort(0) }
        silentBuffer.flip()
        analyzer.handleBuffer(silentBuffer)

        assertTrue(analyzer.state.value.isPause)
        assertFalse(analyzer.state.value.isBeatPeak)
        assertTrue(analyzer.state.value.currentLevel < 0.08f)

        // 2. Feed high-energy beat 16-bit PCM buffer
        fakeTimeMs += 30L
        val beatBuffer = ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN)
        repeat(256) { idx ->
            val sample: Short = if (idx % 2 == 0) 28000 else -28000
            beatBuffer.putShort(sample)
        }
        beatBuffer.flip()
        analyzer.handleBuffer(beatBuffer)

        assertFalse(analyzer.state.value.isPause)
        assertTrue(analyzer.state.value.isBeatPeak)
        assertTrue(analyzer.state.value.currentLevel >= 0.58f)
    }
}
