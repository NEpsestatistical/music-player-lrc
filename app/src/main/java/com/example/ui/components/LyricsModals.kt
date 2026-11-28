package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SavedLrcFile
import com.example.lrc.LrcCodec
import com.example.model.LrcSearchCandidate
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
import com.example.ui.theme.StudioAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSearchSheet(
    trackQuery: String,
    artistQuery: String,
    isSearching: Boolean,
    errorMessage: String?,
    results: List<LrcSearchCandidate>,
    onQueryChanged: (track: String, artist: String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchGoogle: () -> Unit,
    onOpenPasteLyrics: () -> Unit,
    onApplyCandidate: (LrcSearchCandidate, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CharcoalSurface,
        contentColor = InkWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Search Song Lyrics",
                style = MaterialTheme.typography.headlineSmall,
                color = InkWhite,
            )
            Text(
                text = "Searches LRCLIB for time-synced .lrc and plain lyrics, or jump to Google to copy lyrics manually.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = trackQuery,
                    onValueChange = { onQueryChanged(it, artistQuery) },
                    label = { Text("Song Title") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_track_input"),
                )
                OutlinedTextField(
                    value = artistQuery,
                    onValueChange = { onQueryChanged(trackQuery, it) },
                    label = { Text("Artist") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_artist_input"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSearchSubmit,
                    enabled = !isSearching,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioAmber,
                        contentColor = OnAmberInk,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("lyrics_search_submit"),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Search LRCLIB")
                }

                OutlinedButton(
                    onClick = onSearchGoogle,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("google_search_button"),
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Google")
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenPasteLyrics()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_paste_dialog_button"),
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paste")
                }
            }

            if (isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = StudioAmber)
                }
            } else if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GraphiteElevated,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkWhite,
                        )
                        Text(
                            text = "Tip: Tap Google to search the web, copy the lyrics, then tap Paste to time them yourself.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(results, key = { it.id }) { candidate ->
                        CandidateCard(
                            candidate = candidate,
                            onUseSynced = {
                                onApplyCandidate(candidate, false)
                                onDismiss()
                            },
                            onUsePlain = {
                                onApplyCandidate(candidate, true)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateCard(
    candidate: LrcSearchCandidate,
    onUseSynced: () -> Unit,
    onUsePlain: () -> Unit,
) {
    val snippetSource = candidate.syncedLyrics ?: candidate.plainLyrics.orEmpty()
    val preview = remember(snippetSource) {
        snippetSource.lines()
            .map { it.replace(Regex("""\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]"""), "").trim() }
            .filter { it.isNotBlank() && !it.startsWith("[") }
            .take(2)
            .joinToString(" / ")
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = candidate.trackName,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(candidate.artistName)
                            if (candidate.albumName.isNotBlank()) {
                                append(" • ")
                                append(candidate.albumName)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (candidate.durationSeconds > 0) {
                    Text(
                        text = LrcCodec.formatDuration(candidate.durationSeconds * 1000L),
                        style = MonoTimecodeStyle.copy(fontSize = 12.sp),
                        color = InkMuted,
                    )
                }
            }

            if (preview.isNotBlank()) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (candidate.hasSynced) MintContainer else DeepAmberContainer,
                ) {
                    Text(
                        text = if (candidate.hasSynced) "SYNCED LRC" else "PLAIN LYRICS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (candidate.hasSynced) MintSynced else GlowGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (candidate.hasPlain && candidate.hasSynced) {
                    TextButton(onClick = onUsePlain) {
                        Text("Use Plain")
                    }
                }
                FilledTonalButton(
                    onClick = if (candidate.hasSynced) onUseSynced else onUsePlain,
                ) {
                    Text(if (candidate.hasSynced) "Apply LRC" else "Load & Sync")
                }
            }
        }
    }
}

@Composable
fun PasteLyricsDialog(
    initialText: String,
    onConfirm: (rawText: String, keepTimestamps: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    var keepTimestamps by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = InkWhite,
        textContentColor = InkWhite,
        title = { Text("Paste or Edit Lyrics") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Paste plain song lyrics or an existing .lrc file. Each line becomes a syncable cue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Paste lyrics here...\nLine 1\nLine 2") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .testTag("paste_lyrics_textfield"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Keep [mm:ss.xx] timestamps if present",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkWhite,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = keepTimestamps,
                        onCheckedChange = { keepTimestamps = it },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(text, keepTimestamps)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioAmber,
                    contentColor = OnAmberInk,
                ),
                modifier = Modifier.testTag("confirm_paste_lyrics"),
            ) {
                Text("Apply Lyrics")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun LrcPreviewDialog(
    fileName: String,
    lrcContent: String,
    onSaveToInternal: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onSaveAs: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = InkWhite,
        textContentColor = InkWhite,
        title = {
            Column {
                Text("LRC File Preview")
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = GlowGold,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 250.dp),
                ) {
                    Text(
                        text = lrcContent.ifBlank { "No lyrics available yet." },
                        style = MonoTimecodeStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
                        color = InkWhite,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(lrcContent)) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onSaveToDownloads()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Downloads")
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveAs()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save As")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveToInternal()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioAmber,
                    contentColor = OnAmberInk,
                ),
                modifier = Modifier.testTag("dialog_save_internal"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Internal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedLrcFilesSheet(
    files: List<SavedLrcFile>,
    onExportToDownloads: (SavedLrcFile) -> Unit,
    onShareFile: (SavedLrcFile) -> Unit,
    onDeleteFile: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inspectingFile by remember { mutableStateOf<SavedLrcFile?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CharcoalSurface,
        contentColor = InkWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Saved .LRC Files (Internal Storage)",
                style = MaterialTheme.typography.headlineSmall,
                color = InkWhite,
            )
            Text(
                text = "Stored privately in app internal storage. Preview, share, or copy any file to Downloads.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )

            if (files.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GraphiteElevated,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No .lrc files saved in internal storage yet. Tap Save .LRC after syncing a track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(files, key = { it.fileName }) { file ->
                        val lineCount = remember(file.content) {
                            file.content.lines().count { it.isNotBlank() && !it.startsWith("[ti:") && !it.startsWith("[ar:") && !it.startsWith("[al:") && !it.startsWith("[length:") && !it.startsWith("[re:") }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = GraphiteElevated,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = StudioAmber,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$lineCount lyric lines • ${file.sizeBytes} bytes",
                                            style = MonoTimecodeStyle.copy(fontSize = 11.sp),
                                            color = InkMuted,
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteFile(file.fileName) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete ${file.fileName}",
                                            tint = CoralError,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { inspectingFile = file },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Inspect")
                                    }
                                    OutlinedButton(
                                        onClick = { onShareFile(file) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Share")
                                    }
                                    FilledTonalButton(
                                        onClick = { onExportToDownloads(file) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Downloads")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { inspectingFile = null },
            containerColor = CharcoalSurface,
            titleContentColor = InkWhite,
            textContentColor = InkWhite,
            title = { Text(file.fileName) },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 280.dp),
                ) {
                    Text(
                        text = file.content,
                        style = MonoTimecodeStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
                        color = InkWhite,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingFile = null }) {
                    Text("Close")
                }
            },
        )
    }
}
