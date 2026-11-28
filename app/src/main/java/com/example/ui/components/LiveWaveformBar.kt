package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.player.WaveformSnapshot
import com.example.ui.theme.DeepAmberContainer
import com.example.ui.theme.GlowGold
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSynced
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateContainer
import com.example.ui.theme.StudioAmber

@Composable
fun LiveWaveformCard(
    waveform: WaveformSnapshot,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val (statusLabel, badgeBg, badgeFg) = when {
        !isPlaying -> Triple("PAUSED", SlateContainer, InkMuted)
        waveform.isBeatPeak -> Triple("BEAT PEAK", DeepAmberContainer, GlowGold)
        waveform.isPause -> Triple("SILENCE / PAUSE", SlateContainer, InkMuted)
        else -> Triple("LIVE AUDIO", MintContainer, MintSynced)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GraphiteElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPlaying && waveform.isBeatPeak) StudioAmber else HairlineBorder,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_waveform_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "AUDIO BUFFER WAVEFORM",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    val bars = waveform.bars
                    if (bars.isEmpty()) return@Canvas

                    val centerY = size.height / 2f
                    val totalBars = bars.size
                    val slotWidth = size.width / totalBars.toFloat()
                    val barWidth = (slotWidth * 0.62f).coerceAtLeast(2f)
                    val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                    // Subtle center baseline
                    drawLine(
                        color = HairlineBorder,
                        start = Offset(0f, centerY),
                        end = Offset(size.width, centerY),
                        strokeWidth = 1.dp.toPx(),
                    )

                    for (i in bars.indices) {
                        val amp = bars[i].coerceIn(0f, 1f)
                        val barHeight = (amp * size.height).coerceAtLeast(3.dp.toPx())
                        val left = i * slotWidth + (slotWidth - barWidth) / 2f
                        val top = centerY - barHeight / 2f

                        val barColor = when {
                            amp < 0.08f -> HairlineBorder
                            amp >= 0.58f -> GlowGold
                            else -> StudioAmber
                        }

                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner,
                        )
                    }

                    // Active playhead indicator on the newest sample edge
                    val headX = size.width - 1.dp.toPx()
                    drawLine(
                        color = if (waveform.isBeatPeak && isPlaying) GlowGold else StudioAmber.copy(alpha = 0.7f),
                        start = Offset(headX, 0f),
                        end = Offset(headX, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }
        }
    }
}
