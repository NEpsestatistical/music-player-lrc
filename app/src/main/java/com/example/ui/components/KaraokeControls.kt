package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.lrc.LrcCodec
import com.example.model.AudioTrack
import com.example.model.LrcLine
import com.example.ui.StudioUiState
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DeepAmberContainer
import com.example.ui.theme.GlowGold
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkWhite
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmberInk
import com.example.ui.theme.SlateContainer
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioAmber
import kotlin.math.roundToInt

@Composable
fun KaraokeTogglePill(
    isKaraokeMode: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isKaraokeMode) DeepAmberContainer else SlateContainer,
        animationSpec = spring(),
        label = "karaoke_pill_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isKaraokeMode) StudioAmber else HairlineBorder,
        animationSpec = spring(),
        label = "karaoke_pill_border",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isKaraokeMode) GlowGold else InkSecondary,
        animationSpec = spring(),
        label = "karaoke_pill_fg",
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .minimumInteractiveComponentSize()
            .testTag("karaoke_mode_toggle"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = if (isKaraokeMode) Icons.Filled.Mic else Icons.Outlined.Mic,
                contentDescription = stringResource(R.string.cd_toggle_karaoke_mode),
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.karaoke_short_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
            )
        }
    }
}

@Composable
fun KaraokeConsoleCard(
    vocalReductionStrength: Float,
    pitchSemitones: Int,
    isStageExpanded: Boolean,
    onVocalReductionChange: (Float) -> Unit,
    onPitchChange: (Int) -> Unit,
    onToggleStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cutPercent = (vocalReductionStrength * 100f).roundToInt()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DeepAmberContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioAmber.copy(alpha = 0.18f),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = null,
                                tint = GlowGold,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.karaoke_mode_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = GlowGold,
                        )
                        Text(
                            text = stringResource(R.string.karaoke_mode_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioAmber,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleStage)
                        .minimumInteractiveComponentSize()
                        .testTag("karaoke_stage_toggle"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = if (isStageExpanded) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.cd_karaoke_stage_view),
                            tint = OnAmberInk,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isStageExpanded) "Exit Stage" else "Stage View",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = OnAmberInk,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Vocal Cut",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkWhite,
                        )
                        Text(
                            text = "$cutPercent%",
                            style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                            color = GlowGold,
                        )
                    }
                    Slider(
                        value = vocalReductionStrength.coerceIn(0f, 1f),
                        onValueChange = onVocalReductionChange,
                        colors = SliderDefaults.colors(
                            thumbColor = GlowGold,
                            activeTrackColor = StudioAmber,
                            inactiveTrackColor = SlateContainer,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("karaoke_vocal_cut_slider"),
                    )
                }

                PitchTransposeStepper(
                    pitchSemitones = pitchSemitones,
                    onPitchChange = onPitchChange,
                )
            }
        }
    }
}

@Composable
private fun PitchTransposeStepper(
    pitchSemitones: Int,
    onPitchChange: (Int) -> Unit,
) {
    val label = when {
        pitchSemitones > 0 -> "+$pitchSemitones st"
        pitchSemitones < 0 -> "$pitchSemitones st"
        else -> "0 st"
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "Key",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = GraphiteElevated,
            border = BorderStroke(1.dp, HairlineBorder),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = { onPitchChange((pitchSemitones - 1).coerceAtLeast(-6)) },
                    enabled = pitchSemitones > -6,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("karaoke_pitch_down"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Lower key by 1 semitone",
                        tint = if (pitchSemitones > -6) InkWhite else InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = label,
                    style = MonoTimecodeStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = if (pitchSemitones == 0) InkSecondary else GlowGold,
                    modifier = Modifier
                        .clickable(enabled = pitchSemitones != 0) { onPitchChange(0) }
                        .padding(horizontal = 4.dp),
                )
                IconButton(
                    onClick = { onPitchChange((pitchSemitones + 1).coerceAtMost(6)) },
                    enabled = pitchSemitones < 6,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("karaoke_pitch_up"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Raise key by 1 semitone",
                        tint = if (pitchSemitones < 6) InkWhite else InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun KaraokeStageView(
    track: AudioTrack,
    uiState: StudioUiState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onVocalReductionChange: (Float) -> Unit,
    onPitchChange: (Int) -> Unit,
    onExitStage: () -> Unit,
    onDisableKaraoke: () -> Unit,
    onOpenSearchLyrics: () -> Unit,
    onOpenPasteLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val lines = uiState.lines
    val activeIndex = uiState.activeLineIndex
    val cutPercent = (uiState.playback.vocalReductionStrength * 100f).roundToInt()

    val glowAlpha by animateFloatAsState(
        targetValue = if (uiState.playback.isPlaying) {
            (0.14f + uiState.waveform.currentLevel * 0.24f).coerceIn(0.12f, 0.42f)
        } else {
            0.08f
        },
        animationSpec = spring(),
        label = "karaoke_stage_glow",
    )

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && activeIndex < lines.size) {
            val target = (activeIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = ObsidianBg)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            StudioAmber.copy(alpha = glowAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.38f),
                        radius = size.maxDimension * 0.58f,
                    ),
                )
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Stage header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TrackArtwork(
                albumArtUri = track.albumArtUri,
                contentUri = track.contentUri,
                contentDescription = "Album artwork for ${track.title}",
                size = 48.dp,
                cornerRadius = 12.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Karaoke Stage • Vocal Cut $cutPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = GlowGold,
                )
            }
            OutlinedButton(
                onClick = onExitStage,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("karaoke_exit_stage_btn"),
            ) {
                Icon(Icons.Filled.FullscreenExit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Exit Stage")
            }
            Button(
                onClick = onDisableKaraoke,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DeepAmberContainer,
                    contentColor = GlowGold,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("karaoke_off_btn"),
            ) {
                Text("Mic Off")
            }
        }

        // Large sing-along lyrics stage
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalSurface.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.35f)),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (lines.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = GlowGold,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "Vocals are reduced — add lyrics to sing along",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkWhite,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenSearchLyrics,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioAmber,
                                    contentColor = OnAmberInk,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Search Lyrics")
                            }
                            OutlinedButton(
                                onClick = onOpenPasteLyrics,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Paste Lyrics")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(lines, key = { idx, item -> "stage_${item.id}_$idx" }) { index, line: LrcLine ->
                        val isActive = index == activeIndex
                        val isUpcoming = index == activeIndex + 1
                        val textColor by animateColorAsState(
                            targetValue = when {
                                isActive -> GlowGold
                                isUpcoming -> InkWhite
                                index < activeIndex -> InkMuted.copy(alpha = 0.55f)
                                else -> InkSecondary.copy(alpha = 0.75f)
                            },
                            animationSpec = spring(),
                            label = "stage_lyric_color",
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isActive) DeepAmberContainer.copy(alpha = 0.55f) else Color.Transparent,
                                )
                                .clickable(enabled = line.timestampMs != null) {
                                    line.timestampMs?.let(onSeekTo)
                                }
                                .padding(horizontal = 16.dp, vertical = if (isActive) 16.dp else 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = line.text,
                                style = if (isActive) {
                                    MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    )
                                } else {
                                    MaterialTheme.typography.titleMedium
                                },
                                color = textColor,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        // Compact Karaoke Mixer + Transport footer
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GraphiteElevated,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Vocal Cut",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkWhite,
                            )
                            Text(
                                text = "$cutPercent%",
                                style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                                color = GlowGold,
                            )
                        }
                        Slider(
                            value = uiState.playback.vocalReductionStrength.coerceIn(0f, 1f),
                            onValueChange = onVocalReductionChange,
                            colors = SliderDefaults.colors(
                                thumbColor = GlowGold,
                                activeTrackColor = StudioAmber,
                                inactiveTrackColor = SlateContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PitchTransposeStepper(
                        pitchSemitones = uiState.playback.pitchSemitones,
                        onPitchChange = onPitchChange,
                    )
                }

                StageTransportRow(
                    positionMs = uiState.playback.positionMs,
                    durationMs = uiState.playback.durationMs,
                    isPlaying = uiState.playback.isPlaying,
                    onSeekTo = onSeekTo,
                    onSeekRelative = onSeekRelative,
                    onTogglePlayPause = onTogglePlayPause,
                )
            }
        }
    }
}

@Composable
private fun StageTransportRow(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val sliderValue = if (dragging) dragFraction else (positionMs.toFloat() / safeDuration.toFloat())

    Column {
        Slider(
            value = sliderValue.coerceIn(0f, 1f),
            onValueChange = {
                dragging = true
                dragFraction = it
            },
            onValueChangeFinished = {
                dragging = false
                onSeekTo((dragFraction * safeDuration).toLong())
            },
            colors = SliderDefaults.colors(
                thumbColor = GlowGold,
                activeTrackColor = StudioAmber,
                inactiveTrackColor = SlateContainer,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = LrcCodec.formatDuration(positionMs),
                style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                color = GlowGold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onSeekRelative(-5000L) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Filled.Replay5, contentDescription = "Rewind 5 seconds", tint = InkSecondary)
                }
                Surface(
                    shape = CircleShape,
                    color = StudioAmber,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("karaoke_stage_play_pause"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = OnAmberInk,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { onSeekRelative(5000L) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Filled.Forward5, contentDescription = "Forward 5 seconds", tint = InkSecondary)
                }
            }
            Text(
                text = LrcCodec.formatDuration(durationMs),
                style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                color = InkMuted,
            )
        }
    }
}
