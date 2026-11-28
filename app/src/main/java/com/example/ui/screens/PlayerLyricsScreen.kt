package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lrc.LrcCodec
import com.example.model.AudioTrack
import com.example.model.LrcLine
import com.example.ui.StudioUiState
import com.example.ui.components.KaraokeConsoleCard
import com.example.ui.components.KaraokeStageView
import com.example.ui.components.KaraokeTogglePill
import com.example.ui.components.TrackArtwork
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

@Composable
fun PlayerLyricsScreen(
    uiState: StudioUiState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleKaraokeMode: () -> Unit,
    onVocalReductionChange: (Float) -> Unit,
    onPitchChange: (Int) -> Unit,
    onToggleKaraokeStage: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    onOpenGoogleSearch: () -> Unit,
    onOpenPasteLyrics: () -> Unit,
    onOpenSyncStudio: () -> Unit,
    onOpenDownloadPreview: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = uiState.playback.currentTrack

    BackHandler(enabled = uiState.playback.isKaraokeMode && uiState.isKaraokeStageExpanded) {
        onToggleKaraokeStage()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CharcoalSurface, ObsidianBg),
                )
            ),
    ) {
        if (track == null) {
            NoTrackSelectedState(
                onOpenLibrary = onOpenLibrary,
                modifier = Modifier.fillMaxSize(),
            )
            return@Box
        }

        if (uiState.playback.isKaraokeMode && uiState.isKaraokeStageExpanded) {
            KaraokeStageView(
                track = track,
                uiState = uiState,
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onSeekRelative = onSeekRelative,
                onVocalReductionChange = onVocalReductionChange,
                onPitchChange = onPitchChange,
                onExitStage = onToggleKaraokeStage,
                onDisableKaraoke = onToggleKaraokeMode,
                onOpenSearchLyrics = onOpenLyricsSearch,
                onOpenPasteLyrics = onOpenPasteLyrics,
                modifier = Modifier.fillMaxSize(),
            )
            return@Box
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PlayerDeckCard(
                            track = track,
                            uiState = uiState,
                            compact = false,
                            onTogglePlayPause = onTogglePlayPause,
                            onSeekTo = onSeekTo,
                            onSeekRelative = onSeekRelative,
                            onSkipPrevious = onSkipPrevious,
                            onSkipNext = onSkipNext,
                            onSetSpeed = onSetSpeed,
                            onToggleKaraokeMode = onToggleKaraokeMode,
                        )
                        AnimatedVisibility(visible = uiState.playback.isKaraokeMode) {
                            KaraokeConsoleCard(
                                vocalReductionStrength = uiState.playback.vocalReductionStrength,
                                pitchSemitones = uiState.playback.pitchSemitones,
                                isStageExpanded = uiState.isKaraokeStageExpanded,
                                onVocalReductionChange = onVocalReductionChange,
                                onPitchChange = onPitchChange,
                                onToggleStage = onToggleKaraokeStage,
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        PlayerActionStrip(
                            hasLyrics = uiState.hasAnyLyrics,
                            onSearchLyrics = onOpenLyricsSearch,
                            onPasteLyrics = onOpenPasteLyrics,
                            onSyncStudio = onOpenSyncStudio,
                            onDownloadLrc = onOpenDownloadPreview,
                        )
                    }
                    LyricsViewport(
                        lines = uiState.lines,
                        activeIndex = uiState.activeLineIndex,
                        sourceLabel = uiState.lyricsSourceLabel,
                        isAutoFetching = uiState.isAutoFetchingLyrics,
                        onSeekToLine = { ts -> onSeekTo(ts) },
                        onSearchLyrics = onOpenLyricsSearch,
                        onSearchGoogle = onOpenGoogleSearch,
                        onPasteLyrics = onOpenPasteLyrics,
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PlayerDeckCard(
                        track = track,
                        uiState = uiState,
                        compact = true,
                        onTogglePlayPause = onTogglePlayPause,
                        onSeekTo = onSeekTo,
                        onSeekRelative = onSeekRelative,
                        onSkipPrevious = onSkipPrevious,
                        onSkipNext = onSkipNext,
                        onSetSpeed = onSetSpeed,
                        onToggleKaraokeMode = onToggleKaraokeMode,
                    )
                    AnimatedVisibility(visible = uiState.playback.isKaraokeMode) {
                        KaraokeConsoleCard(
                            vocalReductionStrength = uiState.playback.vocalReductionStrength,
                            pitchSemitones = uiState.playback.pitchSemitones,
                            isStageExpanded = uiState.isKaraokeStageExpanded,
                            onVocalReductionChange = onVocalReductionChange,
                            onPitchChange = onPitchChange,
                            onToggleStage = onToggleKaraokeStage,
                        )
                    }
                    PlayerActionStrip(
                        hasLyrics = uiState.hasAnyLyrics,
                        onSearchLyrics = onOpenLyricsSearch,
                        onPasteLyrics = onOpenPasteLyrics,
                        onSyncStudio = onOpenSyncStudio,
                        onDownloadLrc = onOpenDownloadPreview,
                    )
                    LyricsViewport(
                        lines = uiState.lines,
                        activeIndex = uiState.activeLineIndex,
                        sourceLabel = uiState.lyricsSourceLabel,
                        isAutoFetching = uiState.isAutoFetchingLyrics,
                        onSeekToLine = { ts -> onSeekTo(ts) },
                        onSearchLyrics = onOpenLyricsSearch,
                        onSearchGoogle = onOpenGoogleSearch,
                        onPasteLyrics = onOpenPasteLyrics,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerDeckCard(
    track: AudioTrack,
    uiState: StudioUiState,
    compact: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleKaraokeMode: () -> Unit,
) {
    val durationMs = uiState.playback.durationMs.coerceAtLeast(1L)
    val positionMs = uiState.playback.positionMs.coerceIn(0L, durationMs)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val sliderValue = if (dragging) dragFraction else (positionMs.toFloat() / durationMs.toFloat())
    val displayedPosMs = if (dragging) (dragFraction * durationMs).toLong() else positionMs

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GraphiteElevated,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (compact) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TrackArtwork(
                        albumArtUri = track.albumArtUri,
                        contentUri = track.contentUri,
                        contentDescription = "Album artwork for ${track.title}",
                        size = 68.dp,
                        cornerRadius = 14.dp,
                        showAmbientGlow = true,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = InkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        SyncStatusBadge(track.syncStatus)
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KaraokeTogglePill(
                            isKaraokeMode = uiState.playback.isKaraokeMode,
                            onToggle = onToggleKaraokeMode,
                        )
                        SpeedPillButton(
                            speed = uiState.playback.playbackSpeed,
                            onSetSpeed = onSetSpeed,
                        )
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TrackArtwork(
                        albumArtUri = track.albumArtUri,
                        contentUri = track.contentUri,
                        contentDescription = "Album artwork for ${track.title}",
                        size = 164.dp,
                        cornerRadius = 20.dp,
                        showAmbientGlow = true,
                    )
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "${track.artist} • ${track.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SyncStatusBadge(track.syncStatus)
                        KaraokeTogglePill(
                            isKaraokeMode = uiState.playback.isKaraokeMode,
                            onToggle = onToggleKaraokeMode,
                        )
                        SpeedPillButton(
                            speed = uiState.playback.playbackSpeed,
                            onSetSpeed = onSetSpeed,
                        )
                    }
                }
            }

            Column {
                Slider(
                    value = sliderValue.coerceIn(0f, 1f),
                    onValueChange = {
                        dragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        onSeekTo((dragFraction * durationMs).toLong())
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
                ) {
                    Text(
                        text = LrcCodec.formatDuration(displayedPosMs),
                        style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                        color = GlowGold,
                    )
                    Text(
                        text = LrcCodec.formatDuration(durationMs),
                        style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                        color = InkMuted,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_prev_button"),
                ) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track", tint = InkWhite)
                }
                IconButton(
                    onClick = { onSeekRelative(-5000L) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_rewind_5s"),
                ) {
                    Icon(Icons.Filled.Replay5, contentDescription = "Rewind 5 seconds", tint = InkSecondary)
                }
                Surface(
                    shape = CircleShape,
                    color = StudioAmber,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (uiState.playback.isPlaying) "Pause" else "Play",
                            tint = OnAmberInk,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { onSeekRelative(5000L) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_forward_5s"),
                ) {
                    Icon(Icons.Filled.Forward5, contentDescription = "Forward 5 seconds", tint = InkSecondary)
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_next_button"),
                ) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next track", tint = InkWhite)
                }
            }
        }
    }
}

@Composable
private fun SpeedPillButton(
    speed: Float,
    onSetSpeed: (Float) -> Unit,
) {
    val nextSpeed = when {
        speed < 0.9f -> 1.0f
        speed < 1.15f -> 1.25f
        else -> 0.75f
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SlateContainer,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onSetSpeed(nextSpeed) }
            .minimumInteractiveComponentSize()
            .testTag("speed_toggle_button"),
    ) {
        Text(
            text = "${speed}x",
            style = MonoTimecodeStyle.copy(fontSize = 12.sp),
            color = GlowGold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun PlayerActionStrip(
    hasLyrics: Boolean,
    onSearchLyrics: () -> Unit,
    onPasteLyrics: () -> Unit,
    onSyncStudio: () -> Unit,
    onDownloadLrc: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalButton(
            onClick = onSearchLyrics,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("player_search_lyrics_btn"),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Find", maxLines = 1)
        }
        OutlinedButton(
            onClick = onPasteLyrics,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("player_paste_lyrics_btn"),
        ) {
            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Paste", maxLines = 1)
        }
        OutlinedButton(
            onClick = onSyncStudio,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("player_open_sync_btn"),
        ) {
            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Sync", maxLines = 1)
        }
        Button(
            onClick = onDownloadLrc,
            enabled = hasLyrics,
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioAmber,
                contentColor = OnAmberInk,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("player_download_lrc_btn"),
        ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(".LRC", maxLines = 1)
        }
    }
}

@Composable
private fun LyricsViewport(
    lines: List<LrcLine>,
    activeIndex: Int,
    sourceLabel: String,
    isAutoFetching: Boolean,
    onSeekToLine: (Long) -> Unit,
    onSearchLyrics: () -> Unit,
    onSearchGoogle: () -> Unit,
    onPasteLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && activeIndex < lines.size) {
            val target = (activeIndex - 2).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lyrics,
                        contentDescription = null,
                        tint = StudioAmber,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Synced Lyrics",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkWhite,
                    )
                }
                if (sourceLabel.isNotBlank()) {
                    Text(
                        text = sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = GlowGold,
                    )
                }
            }

            if (isAutoFetching) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = StudioAmber, modifier = Modifier.size(28.dp))
                        Text(
                            text = "Checking LRCLIB for matching lyrics...",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                    }
                }
            } else if (lines.isEmpty()) {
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
                        Text(
                            text = "No lyrics attached to this song",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkWhite,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Search LRCLIB for ready-made .lrc lyrics, look them up on Google, or paste plain text to sync manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onSearchLyrics,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioAmber,
                                    contentColor = OnAmberInk,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Search Lyrics")
                            }
                            OutlinedButton(
                                onClick = onSearchGoogle,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Google")
                            }
                        }
                        OutlinedButton(
                            onClick = onPasteLyrics,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Paste Plain Lyrics")
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(lines, key = { idx, item -> "${item.id}_$idx" }) { index, line ->
                        val isActive = index == activeIndex
                        val textColor by animateColorAsState(
                            targetValue = if (isActive) GlowGold else if (index < activeIndex) InkMuted else InkSecondary,
                            animationSpec = spring(),
                            label = "lyric_color",
                        )
                        val bgColor by animateColorAsState(
                            targetValue = if (isActive) DeepAmberContainer.copy(alpha = 0.55f) else CharcoalSurface,
                            animationSpec = spring(),
                            label = "lyric_bg",
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgColor)
                                .clickable(enabled = line.timestampMs != null) {
                                    line.timestampMs?.let(onSeekToLine)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (line.timestampMs != null) {
                                Text(
                                    text = LrcCodec.formatTimestamp(line.timestampMs),
                                    style = MonoTimecodeStyle.copy(fontSize = 11.sp),
                                    color = if (isActive) StudioAmber else InkMuted,
                                )
                            }
                            Text(
                                text = line.text,
                                style = if (isActive) {
                                    MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    )
                                } else {
                                    MaterialTheme.typography.bodyLarge
                                },
                                color = textColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoTrackSelectedState(
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.LibraryMusic,
                contentDescription = null,
                tint = StudioAmber,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = "Select a track to play and sync lyrics",
                style = MaterialTheme.typography.titleMedium,
                color = InkWhite,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onOpenLibrary,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioAmber,
                    contentColor = OnAmberInk,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Browse Music Library")
            }
        }
    }
}
