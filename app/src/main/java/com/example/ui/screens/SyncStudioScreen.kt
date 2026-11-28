package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.lrc.SyncEngine
import com.example.model.LrcLine
import com.example.ui.StudioUiState
import com.example.ui.SyncEditorMode
import com.example.ui.components.LiveWaveformCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CoralError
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
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioAmber

@Composable
fun SyncStudioScreen(
    uiState: StudioUiState,
    onModeChange: (SyncEditorMode) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onStampLine: () -> Unit,
    onUndoStamp: () -> Unit,
    onSelectCursorIndex: (Int) -> Unit,
    onNudgeLine: (String, Long) -> Unit,
    onStampSpecificLine: (String) -> Unit,
    onShiftAll: (Long) -> Unit,
    onUpdateLineText: (String, String) -> Unit,
    onInsertLineAfter: (String) -> Unit,
    onDeleteLine: (String) -> Unit,
    onClearTimestamps: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPaste: () -> Unit,
    onSaveToInternal: () -> Unit,
    onOpenSavedFiles: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = uiState.playback.currentTrack
    var editingLine by remember { mutableStateOf<LrcLine?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CharcoalSurface, ObsidianBg))),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (track == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = StudioAmber,
                        modifier = Modifier.size(48.dp),
                    )
                    Text(
                        text = "Load a track to enter Sync Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkWhite,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenLibrary,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioAmber,
                                contentColor = OnAmberInk,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Choose Track")
                        }
                        if (uiState.savedInternalLrcFiles.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onOpenSavedFiles,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Saved (${uiState.savedInternalLrcFiles.size})")
                            }
                        }
                    }
                }
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${uiState.timedLineCount}/${uiState.lines.size} lines timed",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.timedLineCount == uiState.lines.size && uiState.lines.isNotEmpty()) {
                            MintSynced
                        } else {
                            GlowGold
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenSavedFiles,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_saved_files_btn"),
                    ) {
                        Text("Saved (${uiState.savedInternalLrcFiles.size})")
                    }
                    OutlinedButton(
                        onClick = onOpenSearch,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Find")
                    }
                    OutlinedButton(
                        onClick = onOpenPaste,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SyncEditorMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = uiState.syncEditorMode == mode,
                        onClick = { onModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = SyncEditorMode.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = DeepAmberContainer,
                            activeContentColor = GlowGold,
                            inactiveContainerColor = GraphiteElevated,
                            inactiveContentColor = InkMuted,
                        ),
                        modifier = Modifier.testTag("mode_${mode.name.lowercase()}"),
                    ) {
                        Text(mode.label)
                    }
                }
            }

            MasterClockTransport(
                positionMs = uiState.playback.positionMs,
                durationMs = uiState.playback.durationMs,
                isPlaying = uiState.playback.isPlaying,
                speed = uiState.playback.playbackSpeed,
                onTogglePlayPause = onTogglePlayPause,
                onRewind2s = { onSeekRelative(-2000L) },
                onForward5s = { onSeekRelative(5000L) },
                onToggleSpeed = {
                    val next = if (uiState.playback.playbackSpeed < 0.9f) 1.0f else 0.75f
                    onSetSpeed(next)
                },
            )

            LiveWaveformCard(
                waveform = uiState.waveform,
                isPlaying = uiState.playback.isPlaying,
            )

            if (uiState.lines.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GraphiteElevated,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "Paste or search lyrics first",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkWhite,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Once lyrics are loaded, use Tap-to-Sync to stamp timestamps live as the song plays.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenSearch,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioAmber,
                                    contentColor = OnAmberInk,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Search Lyrics")
                            }
                            OutlinedButton(
                                onClick = onOpenPaste,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Paste Lyrics")
                            }
                        }
                    }
                }
            } else if (uiState.syncEditorMode == SyncEditorMode.TAP_TO_SYNC) {
                TapToSyncWorkspace(
                    lines = uiState.lines,
                    cursorIndex = uiState.syncCursorIndex,
                    activePlaybackIndex = uiState.activeLineIndex,
                    onSelectCursor = onSelectCursorIndex,
                    onStamp = onStampLine,
                    onUndo = onUndoStamp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else {
                FineTuneWorkspace(
                    lines = uiState.lines,
                    activePlaybackIndex = uiState.activeLineIndex,
                    onShiftAll = onShiftAll,
                    onClearTimestamps = onClearTimestamps,
                    onSeekTo = onSeekTo,
                    onNudgeLine = onNudgeLine,
                    onStampSpecificLine = onStampSpecificLine,
                    onEditLine = { editingLine = it },
                    onInsertAfter = onInsertLineAfter,
                    onDeleteLine = onDeleteLine,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            ExportStudioBar(
                enabled = uiState.lines.isNotEmpty(),
                onSaveInternal = onSaveToInternal,
                onPreview = onOpenPreview,
            )
        }
    }

    editingLine?.let { target ->
        EditLineTextDialog(
            line = target,
            onConfirm = { newText ->
                onUpdateLineText(target.id, newText)
                editingLine = null
            },
            onDismiss = { editingLine = null },
        )
    }
}

@Composable
private fun MasterClockTransport(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    speed: Float,
    onTogglePlayPause: () -> Unit,
    onRewind2s: () -> Unit,
    onForward5s: () -> Unit,
    onToggleSpeed: () -> Unit,
) {
    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GraphiteElevated,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "SYNC ENGINE (MS)",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                    )
                    Text(
                        text = SyncEngine.formatPreciseMillisClock(positionMs),
                        style = MonoTimecodeStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                        color = GlowGold,
                        modifier = Modifier.testTag("sync_engine_millis_clock"),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleSpeed)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = "${speed}x",
                            style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                            color = InkWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                    IconButton(
                        onClick = onRewind2s,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = "Rewind 2 seconds", tint = InkWhite)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioAmber,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("studio_play_pause"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = OnAmberInk,
                            )
                        }
                    }
                    IconButton(
                        onClick = onForward5s,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Filled.Forward5, contentDescription = "Forward 5 seconds", tint = InkWhite)
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = StudioAmber,
                trackColor = SlateContainer,
            )
        }
    }
}

@Composable
private fun TapToSyncWorkspace(
    lines: List<LrcLine>,
    cursorIndex: Int,
    activePlaybackIndex: Int,
    onSelectCursor: (Int) -> Unit,
    onStamp: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val safeCursor = cursorIndex.coerceIn(0, lines.lastIndex)

    LaunchedEffect(safeCursor) {
        val target = (safeCursor - 1).coerceAtLeast(0)
        listState.animateScrollToItem(target)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(lines, key = { idx, item -> "${item.id}_$idx" }) { idx, line ->
                val isTarget = idx == safeCursor
                val isPlaybackHere = idx == activePlaybackIndex
                val bg = when {
                    isTarget -> DeepAmberContainer.copy(alpha = 0.72f)
                    isPlaybackHere -> MintContainer.copy(alpha = 0.45f)
                    else -> GraphiteElevated
                }
                val border = when {
                    isTarget -> StudioAmber
                    isPlaybackHere -> MintSynced
                    else -> HairlineBorder
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bg,
                    border = BorderStroke(if (isTarget) 1.5.dp else 1.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectCursor(idx) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (line.timestampMs != null) {
                                LrcCodec.formatTimestamp(line.timestampMs)
                            } else {
                                "[--:--.--]"
                            },
                            style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                            color = if (line.timestampMs != null) MintSynced else InkMuted,
                        )
                        Text(
                            text = line.text,
                            style = if (isTarget) {
                                MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                )
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = if (isTarget) GlowGold else InkWhite,
                            modifier = Modifier.weight(1f),
                        )
                        if (isTarget) {
                            Text(
                                text = "NEXT",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioAmber,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onUndo,
                modifier = Modifier
                    .height(60.dp)
                    .testTag("undo_stamp_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo last stamp")
                Spacer(Modifier.width(6.dp))
                Text("Undo")
            }
            Button(
                onClick = onStamp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioAmber,
                    contentColor = OnAmberInk,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
                    .testTag("stamp_line_button"),
            ) {
                Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "STAMP LINE (${safeCursor + 1}/${lines.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun FineTuneWorkspace(
    lines: List<LrcLine>,
    activePlaybackIndex: Int,
    onShiftAll: (Long) -> Unit,
    onClearTimestamps: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNudgeLine: (String, Long) -> Unit,
    onStampSpecificLine: (String) -> Unit,
    onEditLine: (LrcLine) -> Unit,
    onInsertAfter: (String) -> Unit,
    onDeleteLine: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = GraphiteElevated,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "ALL OFFSET",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OffsetChipButton("-500ms") { onShiftAll(-500L) }
                    OffsetChipButton("-100ms") { onShiftAll(-100L) }
                    OffsetChipButton("+100ms") { onShiftAll(100L) }
                    OffsetChipButton("+500ms") { onShiftAll(500L) }
                }
                IconButton(
                    onClick = onClearTimestamps,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ClearAll,
                        contentDescription = "Clear all timestamps",
                        tint = CoralError,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(lines, key = { idx, line -> "${line.id}_$idx" }) { idx, line ->
                val isPlayingHere = idx == activePlaybackIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isPlayingHere) DeepAmberContainer.copy(alpha = 0.5f) else GraphiteElevated,
                    border = BorderStroke(1.dp, if (isPlayingHere) StudioAmber else HairlineBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (line.timestampMs != null) MintContainer else SlateContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (line.timestampMs != null) {
                                            onSeekTo(line.timestampMs)
                                        } else {
                                            onStampSpecificLine(line.id)
                                        }
                                    }
                                    .minimumInteractiveComponentSize(),
                            ) {
                                Text(
                                    text = if (line.timestampMs != null) {
                                        LrcCodec.formatTimestamp(line.timestampMs)
                                    } else {
                                        "Set Now"
                                    },
                                    style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                                    color = if (line.timestampMs != null) MintSynced else GlowGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }

                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkWhite,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                NudgeButton(
                                    icon = Icons.Filled.Remove,
                                    label = "100ms",
                                    onClick = { onNudgeLine(line.id, -100L) },
                                )
                                NudgeButton(
                                    icon = Icons.Filled.Add,
                                    label = "100ms",
                                    onClick = { onNudgeLine(line.id, 100L) },
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onEditLine(line) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit line", tint = InkMuted)
                                }
                                IconButton(
                                    onClick = { onInsertAfter(line.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Add line below", tint = InkMuted)
                                }
                                IconButton(
                                    onClick = { onDeleteLine(line.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete line", tint = CoralError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OffsetChipButton(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
    ) {
        Text(
            text = label,
            style = MonoTimecodeStyle.copy(fontSize = 11.sp),
            color = GlowGold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun NudgeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateContainer,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(icon, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MonoTimecodeStyle.copy(fontSize = 11.sp),
                color = InkWhite,
            )
        }
    }
}

@Composable
private fun ExportStudioBar(
    enabled: Boolean,
    onSaveInternal: () -> Unit,
    onPreview: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilledTonalButton(
            onClick = onPreview,
            enabled = enabled,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("studio_preview_lrc_button"),
        ) {
            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Preview / Export")
        }
        Button(
            onClick = onSaveInternal,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioAmber,
                contentColor = OnAmberInk,
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("studio_save_internal_lrc_button"),
        ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save .LRC")
        }
    }
}

@Composable
private fun EditLineTextDialog(
    line: LrcLine,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(line.id) { mutableStateOf(line.text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = InkWhite,
        textContentColor = InkWhite,
        title = { Text("Edit Lyric Line") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioAmber,
                    contentColor = OnAmberInk,
                ),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
