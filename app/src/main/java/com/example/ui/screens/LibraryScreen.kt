package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lrc.LrcCodec
import com.example.model.AudioTrack
import com.example.model.LyricSyncStatus
import com.example.ui.LibraryFilter
import com.example.ui.StudioUiState
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DeepAmberContainer
import com.example.ui.theme.GlowGold
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkWhite
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSynced
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmberInk
import com.example.ui.theme.SlateContainer
import com.example.ui.theme.StudioAmber

@Composable
fun LibraryScreen(
    uiState: StudioUiState,
    onRequestAudioPermission: () -> Unit,
    onRefreshScan: () -> Unit,
    onPickAudioFile: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelected: (LibraryFilter) -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTrackUri = uiState.playback.currentTrack?.contentUri
    val tracks = uiState.filteredTracks

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CharcoalSurface, ObsidianBg),
                )
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LyricSync Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkWhite,
                    )
                    Text(
                        text = "${uiState.tracks.size} tracks • ${uiState.tracks.count { it.syncStatus == LyricSyncStatus.SYNCED }} synced",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            if (uiState.hasAudioPermission) onRefreshScan() else onRequestAudioPermission()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_scan_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Scan device music",
                            tint = StudioAmber,
                        )
                    }
                    OutlinedButton(
                        onClick = onPickAudioFile,
                        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pick_audio_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = StudioAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pick File", color = InkWhite)
                    }
                }
            }

            if (uiState.isScanning) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = StudioAmber,
                    trackColor = SlateContainer,
                )
            }

            if (!uiState.hasAudioPermission) {
                Spacer(Modifier.height(12.dp))
                PermissionScanCard(
                    onGrantScan = onRequestAudioPermission,
                    onPickFile = onPickAudioFile,
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search songs, artists, albums...") },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = InkMuted)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = InkMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StudioAmber,
                    unfocusedBorderColor = HairlineBorder,
                    focusedContainerColor = GraphiteElevated,
                    unfocusedContainerColor = GraphiteElevated,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input"),
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryFilter.entries.forEach { filter ->
                    val selected = uiState.libraryFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterSelected(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepAmberContainer,
                            selectedLabelColor = GlowGold,
                            containerColor = GraphiteElevated,
                            labelColor = InkMuted,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = StudioAmber.copy(alpha = 0.7f),
                        ),
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            if (tracks.isEmpty()) {
                LibraryEmptyState(
                    hasAnyTracks = uiState.tracks.isNotEmpty(),
                    hasPermission = uiState.hasAudioPermission,
                    onScan = onRequestAudioPermission,
                    onPickFile = onPickAudioFile,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                ) {
                    items(tracks, key = { it.id }) { track ->
                        TrackListItem(
                            track = track,
                            isActive = track.contentUri == activeTrackUri,
                            isPlaying = track.contentUri == activeTrackUri && uiState.playback.isPlaying,
                            onClick = { onTrackClick(track) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionScanCard(
    onGrantScan: () -> Unit,
    onPickFile: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GraphiteElevated,
        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DeepAmberContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            tint = StudioAmber,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Locate Music on Device",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkWhite,
                    )
                    Text(
                        text = "Scan your audio folders automatically or pick individual files with zero permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onGrantScan,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioAmber,
                        contentColor = OnAmberInk,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("grant_audio_permission_button"),
                ) {
                    Text("Scan Music Library")
                }
                OutlinedButton(
                    onClick = onPickFile,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("permission_card_pick_file"),
                ) {
                    Text("Pick File")
                }
            }
        }
    }
}

@Composable
private fun TrackListItem(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (isActive) StudioAmber else HairlineBorder
    val containerColor = if (isActive) DeepAmberContainer.copy(alpha = 0.42f) else GraphiteElevated

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("track_item_${track.title.lowercase().replace(" ", "_").take(24)}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TrackArtwork(
                albumArtUri = track.albumArtUri,
                contentUri = track.contentUri,
                contentDescription = "Artwork for ${track.title}",
                size = 56.dp,
                cornerRadius = 12.dp,
                showAmbientGlow = isActive,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = if (isPlaying) "Currently playing" else "Selected track",
                            tint = StudioAmber,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActive) GlowGold else InkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = buildString {
                        append(track.artist)
                        if (track.folderName.isNotBlank()) {
                            append(" • ")
                            append(track.folderName)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SyncStatusBadge(track.syncStatus)
                    if (track.mimeType.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SlateContainer,
                        ) {
                            Text(
                                text = track.mimeType,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (track.durationMs > 0L) {
                        Text(
                            text = LrcCodec.formatDuration(track.durationMs),
                            style = MonoTimecodeStyle.copy(fontSize = 11.sp),
                            color = InkMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SyncStatusBadge(status: LyricSyncStatus) {
    val (label, bg, fg) = when (status) {
        LyricSyncStatus.SYNCED -> Triple("SYNCED LRC", MintContainer, MintSynced)
        LyricSyncStatus.PLAIN -> Triple("PLAIN LYRICS", DeepAmberContainer, GlowGold)
        LyricSyncStatus.NONE -> Triple("NO LYRICS", SlateContainer, InkMuted)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun LibraryEmptyState(
    hasAnyTracks: Boolean,
    hasPermission: Boolean,
    onScan: () -> Unit,
    onPickFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GraphiteElevated,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.AudioFile,
                        contentDescription = null,
                        tint = StudioAmber,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Text(
                text = if (hasAnyTracks) {
                    "No tracks match your filter"
                } else {
                    "No local audio files found yet"
                },
                style = MaterialTheme.typography.titleMedium,
                color = InkWhite,
            )
            Text(
                text = if (hasAnyTracks) {
                    "Try clearing the search query or switching to All tracks."
                } else {
                    "Pick any MP3, FLAC, M4A, or WAV file from storage, or rescan your music folders."
                },
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )
            if (!hasAnyTracks) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onPickFile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioAmber,
                            contentColor = OnAmberInk,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Pick Audio File")
                    }
                    if (!hasPermission) {
                        OutlinedButton(
                            onClick = onScan,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Grant Scan")
                        }
                    }
                }
            }
        }
    }
}
