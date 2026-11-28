package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LrcExporter
import com.example.data.LyricsRepository
import com.example.data.MediaScannerService
import com.example.data.SavedLrcFile
import com.example.data.local.AppDatabase
import com.example.data.remote.LrcLibApi
import com.example.lrc.LrcCodec
import com.example.lrc.SyncEngine
import com.example.model.AudioTrack
import com.example.model.LrcLine
import com.example.model.LrcMetadata
import com.example.model.LrcSearchCandidate
import com.example.model.LyricSyncStatus
import com.example.player.AudioPlaybackController
import com.example.player.PlaybackState
import com.example.player.WaveformSnapshot
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.UUID

enum class LibraryFilter(val label: String) {
    ALL("All"),
    SYNCED("Synced LRC"),
    NEEDS_SYNC("Plain Text"),
    NO_LYRICS("No Lyrics"),
}

enum class SyncEditorMode(val label: String) {
    TAP_TO_SYNC("Tap-to-Sync"),
    FINE_TUNE("Fine-Tune & Edit"),
}

sealed interface StudioUiEvent {
    data class Snackbar(val message: String) : StudioUiEvent
    data class OpenBrowser(val url: String) : StudioUiEvent
    data class ShareText(val title: String, val content: String) : StudioUiEvent
}

data class StudioUiState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val tracks: List<AudioTrack> = emptyList(),
    val searchQuery: String = "",
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val playback: PlaybackState = PlaybackState(),
    val lines: List<LrcLine> = emptyList(),
    val activeLineIndex: Int = -1,
    val lyricsSourceLabel: String = "",
    val syncEditorMode: SyncEditorMode = SyncEditorMode.TAP_TO_SYNC,
    val syncCursorIndex: Int = 0,
    val isSearchingLyrics: Boolean = false,
    val lyricsSearchError: String? = null,
    val lyricsSearchResults: List<LrcSearchCandidate> = emptyList(),
    val searchTrackInput: String = "",
    val searchArtistInput: String = "",
    val isAutoFetchingLyrics: Boolean = false,
    val savedInternalLrcFiles: List<SavedLrcFile> = emptyList(),
    val waveform: WaveformSnapshot = WaveformSnapshot(),
    val isKaraokeStageExpanded: Boolean = false,
) {
    val filteredTracks: List<AudioTrack>
        get() {
            val q = searchQuery.trim().lowercase()
            return tracks.filter { track ->
                val matchesQuery = q.isEmpty() ||
                    track.title.lowercase().contains(q) ||
                    track.artist.lowercase().contains(q) ||
                    track.album.lowercase().contains(q)
                val matchesFilter = when (libraryFilter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.SYNCED -> track.syncStatus == LyricSyncStatus.SYNCED
                    LibraryFilter.NEEDS_SYNC -> track.syncStatus == LyricSyncStatus.PLAIN
                    LibraryFilter.NO_LYRICS -> track.syncStatus == LyricSyncStatus.NONE
                }
                matchesQuery && matchesFilter
            }
        }

    val timedLineCount: Int
        get() = lines.count { it.timestampMs != null }

    val hasAnyLyrics: Boolean
        get() = lines.isNotEmpty()
}

class StudioPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val repository = LyricsRepository(
        dao = database.trackLyricsDao(),
        api = LrcLibApi.create(),
    )

    private val scannedTracksFlow = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val internalState = MutableStateFlow(StudioUiState())

    private val _events = MutableSharedFlow<StudioUiEvent>()
    val events: SharedFlow<StudioUiEvent> = _events.asSharedFlow()

    private val syncEngine = SyncEngine(scope = viewModelScope)

    private val playbackController = AudioPlaybackController(
        context = appContext,
        scope = viewModelScope,
        syncEngine = syncEngine,
        onTrackChanged = { track -> onActiveTrackChanged(track) },
    )

    private val livePlaybackFlow = combine(
        playbackController.state,
        syncEngine.clockState,
        playbackController.waveformState,
    ) { playback, clock, waveform ->
        playback.copy(
            positionMs = clock.positionMs,
            durationMs = clock.durationMs.takeIf { it > 0L } ?: playback.durationMs,
            isPlaying = clock.isPlaying,
            playbackSpeed = clock.playbackSpeed,
        ) to waveform
    }

    val uiState: StateFlow<StudioUiState> = combine(
        internalState,
        livePlaybackFlow,
        scannedTracksFlow,
        repository.pickedTracksFlow,
        repository.savedLyricsMapFlow,
    ) { state, (playback, waveform), scanned, picked, savedLyricsMap ->
        val mergedMap = LinkedHashMap<String, AudioTrack>()
        for (track in picked) {
            mergedMap[track.contentUri] = track
        }
        for (track in scanned) {
            mergedMap[track.contentUri] = track
        }

        val enrichedTracks = mergedMap.values.map { track ->
            val saved = savedLyricsMap[track.contentUri]
            val status = when {
                saved == null -> LyricSyncStatus.NONE
                saved.hasTimestamps -> LyricSyncStatus.SYNCED
                saved.rawContent.isNotBlank() -> LyricSyncStatus.PLAIN
                else -> LyricSyncStatus.NONE
            }
            track.copy(syncStatus = status)
        }

        playbackController.updateQueueMetadata(enrichedTracks)

        val currentUpdatedTrack = playback.currentTrack?.let { active ->
            enrichedTracks.firstOrNull { it.contentUri == active.contentUri } ?: active
        }
        val activeIndex = LrcCodec.findActiveLineIndex(state.lines, playback.positionMs)

        state.copy(
            tracks = enrichedTracks,
            playback = playback.copy(currentTrack = currentUpdatedTrack),
            activeLineIndex = activeIndex,
            waveform = waveform,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = StudioUiState(),
    )

    init {
        playbackController.connect()
        refreshInternalLrcFiles()
    }

    fun refreshInternalLrcFiles() {
        viewModelScope.launch {
            val files = LrcExporter.listInternalLrcFiles(appContext)
            internalState.update { it.copy(savedInternalLrcFiles = files) }
        }
    }

    fun onAudioPermissionResult(granted: Boolean) {
        internalState.update { it.copy(hasAudioPermission = granted) }
        if (granted) {
            refreshDeviceLibrary(triggerMediaIndex = false)
        }
    }

    fun refreshDeviceLibrary(triggerMediaIndex: Boolean = true) {
        viewModelScope.launch {
            internalState.update { it.copy(isScanning = true) }
            if (triggerMediaIndex) {
                MediaScannerService.indexPublicAudioDirectories(appContext)
            }
            val scanned = MediaScannerService.scanAllAudioFiles(appContext)
            scannedTracksFlow.value = scanned
            internalState.update { it.copy(isScanning = false, hasAudioPermission = true) }
        }
    }

    fun importPickedAudio(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val track = MediaScannerService.extractMetadataFromUri(appContext, uri)
            repository.savePickedTrack(track)
            val queue = listOf(track) + uiState.value.tracks.filterNot { it.contentUri == track.contentUri }
            playbackController.playTrack(track, queue)
            emitSnackbar("Loaded \"${track.title}\"")
        }
    }

    fun updateSearchQuery(query: String) {
        internalState.update { it.copy(searchQuery = query) }
    }

    fun updateLibraryFilter(filter: LibraryFilter) {
        internalState.update { it.copy(libraryFilter = filter) }
    }

    fun playTrack(track: AudioTrack) {
        val queue = uiState.value.filteredTracks.ifEmpty { uiState.value.tracks }
        playbackController.playTrack(track, queue)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun seekRelative(deltaMs: Long) = playbackController.seekRelative(deltaMs)

    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)

    fun toggleKaraokeMode() {
        val nextEnabled = !playbackController.state.value.isKaraokeMode
        playbackController.setKaraokeMode(nextEnabled)
        if (!nextEnabled) {
            internalState.update { it.copy(isKaraokeStageExpanded = false) }
        }
    }

    fun setVocalReductionStrength(strength: Float) = playbackController.setVocalReductionStrength(strength)

    fun setPitchSemitones(semitones: Int) = playbackController.setPitchSemitones(semitones)

    fun toggleKaraokeStage() {
        internalState.update { it.copy(isKaraokeStageExpanded = !it.isKaraokeStageExpanded) }
    }

    fun skipNext() = playbackController.skipNext()

    fun skipPrevious() = playbackController.skipPrevious()

    private fun onActiveTrackChanged(track: AudioTrack) {
        syncEngine.clearUndoHistory()
        internalState.update {
            it.copy(
                searchTrackInput = track.title,
                searchArtistInput = if (track.artist == "Unknown Artist") "" else track.artist,
                lyricsSearchResults = emptyList(),
                lyricsSearchError = null,
            )
        }
        viewModelScope.launch {
            val saved = repository.getSavedLyrics(track.contentUri)
            if (saved != null) {
                val (_, parsed) = LrcCodec.parseLrc(saved.rawContent)
                val firstUntimed = parsed.indexOfFirst { it.timestampMs == null }.let { idx ->
                    if (idx >= 0) idx else 0
                }
                internalState.update {
                    it.copy(
                        lines = parsed,
                        lyricsSourceLabel = saved.sourceLabel,
                        syncCursorIndex = firstUntimed,
                        isAutoFetchingLyrics = false,
                    )
                }
            } else {
                internalState.update {
                    it.copy(
                        lines = emptyList(),
                        lyricsSourceLabel = "",
                        syncCursorIndex = 0,
                        isAutoFetchingLyrics = true,
                    )
                }
                val autoResult = repository.fetchExactMatch(track).getOrNull()
                // Only apply if user hasn't switched track or pasted lyrics in the meantime
                val stillSameTrack = playbackController.state.value.currentTrack?.contentUri == track.contentUri
                if (stillSameTrack && internalState.value.lines.isEmpty() && autoResult != null) {
                    applyCandidateInternal(track, autoResult, silent = true)
                }
                internalState.update { it.copy(isAutoFetchingLyrics = false) }
            }
        }
    }

    fun updateSearchInputs(trackName: String, artistName: String) {
        internalState.update {
            it.copy(searchTrackInput = trackName, searchArtistInput = artistName)
        }
    }

    fun prepareSearchForActiveTrack() {
        val track = uiState.value.playback.currentTrack ?: return
        internalState.update {
            it.copy(
                searchTrackInput = track.title,
                searchArtistInput = if (track.artist == "Unknown Artist") "" else track.artist,
                lyricsSearchError = null,
            )
        }
        searchOnlineLyrics()
    }

    fun searchOnlineLyrics() {
        val trackInput = internalState.value.searchTrackInput.trim()
        val artistInput = internalState.value.searchArtistInput.trim()
        if (trackInput.isEmpty() && artistInput.isEmpty()) {
            internalState.update { it.copy(lyricsSearchError = "Enter a song title or artist name") }
            return
        }

        viewModelScope.launch {
            internalState.update { it.copy(isSearchingLyrics = true, lyricsSearchError = null) }
            val combinedQuery = listOf(trackInput, artistInput).filter { it.isNotEmpty() }.joinToString(" ")
            val result = repository.searchLrcLib(
                query = combinedQuery,
                trackName = trackInput,
                artistName = artistInput,
            )
            result.onSuccess { candidates ->
                internalState.update {
                    it.copy(
                        isSearchingLyrics = false,
                        lyricsSearchResults = candidates,
                        lyricsSearchError = if (candidates.isEmpty()) {
                            "No matches found on LRCLIB. Try Google Search or paste lyrics manually."
                        } else {
                            null
                        },
                    )
                }
            }.onFailure { err ->
                internalState.update {
                    it.copy(
                        isSearchingLyrics = false,
                        lyricsSearchError = err.localizedMessage ?: "Network error while searching LRCLIB",
                    )
                }
            }
        }
    }

    fun applyCandidate(candidate: LrcSearchCandidate, preferPlain: Boolean = false) {
        val track = uiState.value.playback.currentTrack ?: return
        viewModelScope.launch {
            applyCandidateInternal(track, candidate, preferPlain = preferPlain, silent = false)
        }
    }

    private suspend fun applyCandidateInternal(
        track: AudioTrack,
        candidate: LrcSearchCandidate,
        preferPlain: Boolean = false,
        silent: Boolean,
    ) {
        val raw = when {
            !preferPlain && !candidate.syncedLyrics.isNullOrBlank() -> candidate.syncedLyrics
            !candidate.plainLyrics.isNullOrBlank() -> candidate.plainLyrics
            !candidate.syncedLyrics.isNullOrBlank() -> candidate.syncedLyrics
            else -> return
        }
        val (_, parsed) = LrcCodec.parseLrc(raw)
        val isSynced = parsed.any { it.timestampMs != null }
        val sourceLabel = if (isSynced) "LRCLIB Synced" else "LRCLIB Plain"

        internalState.update {
            it.copy(
                lines = parsed,
                lyricsSourceLabel = sourceLabel,
                syncCursorIndex = 0,
            )
        }
        repository.saveTrackLyrics(track, parsed, sourceLabel)
        if (!silent) {
            val msg = if (isSynced) {
                "Loaded synced LRC (${parsed.size} lines)"
            } else {
                "Loaded plain lyrics (${parsed.size} lines) — ready to sync"
            }
            emitSnackbar(msg)
        }
    }

    fun openGoogleLyricsSearch() {
        val trackInput = internalState.value.searchTrackInput.ifBlank {
            uiState.value.playback.currentTrack?.title.orEmpty()
        }
        val artistInput = internalState.value.searchArtistInput.ifBlank {
            uiState.value.playback.currentTrack?.artist?.takeIf { it != "Unknown Artist" }.orEmpty()
        }
        val query = listOf(trackInput, artistInput, "lyrics")
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val encoded = URLEncoder.encode(query, "UTF-8")
        viewModelScope.launch {
            _events.emit(StudioUiEvent.OpenBrowser("https://www.google.com/search?q=$encoded"))
        }
    }

    fun applyManualLyricsText(rawText: String, keepExistingTimestamps: Boolean) {
        val track = uiState.value.playback.currentTrack ?: return
        val cleanedText = rawText.trim()
        if (cleanedText.isEmpty()) {
            viewModelScope.launch { emitSnackbar("Lyrics text is empty") }
            return
        }

        val parsed = if (keepExistingTimestamps) {
            LrcCodec.parseLrc(cleanedText).second
        } else {
            val (_, parsedWithTags) = LrcCodec.parseLrc(cleanedText)
            parsedWithTags.map { it.copy(id = UUID.randomUUID().toString(), timestampMs = null) }
        }

        val hasTimed = parsed.any { it.timestampMs != null }
        val source = if (hasTimed) "Imported LRC" else "Manual Lyrics"

        internalState.update {
            it.copy(
                lines = parsed,
                lyricsSourceLabel = source,
                syncCursorIndex = 0,
            )
        }
        viewModelScope.launch {
            repository.saveTrackLyrics(track, parsed, source)
            emitSnackbar("Applied ${parsed.size} lyric lines")
        }
    }

    fun setSyncEditorMode(mode: SyncEditorMode) {
        internalState.update { it.copy(syncEditorMode = mode) }
    }

    fun setSyncCursorIndex(index: Int) {
        val size = uiState.value.lines.size
        if (size == 0) return
        internalState.update { it.copy(syncCursorIndex = index.coerceIn(0, size - 1)) }
    }

    fun stampCurrentLine() {
        val track = uiState.value.playback.currentTrack ?: return
        val currentLines = internalState.value.lines
        val result = syncEngine.captureTapStamp(
            lines = currentLines,
            cursorIndex = internalState.value.syncCursorIndex,
        ) ?: return

        internalState.update {
            it.copy(
                lines = result.updatedLines,
                syncCursorIndex = result.nextCursorIndex,
                lyricsSourceLabel = "Studio Synced",
            )
        }
        viewModelScope.launch {
            repository.saveTrackLyrics(track, result.updatedLines, "Studio Synced")
        }
    }

    fun undoLastStamp() {
        val track = uiState.value.playback.currentTrack ?: return
        val currentLines = internalState.value.lines
        if (currentLines.isEmpty()) return

        val (restored, restoredCursor) = syncEngine.undoLastStamp(
            lines = currentLines,
            currentCursorIndex = internalState.value.syncCursorIndex,
        )
        internalState.update {
            it.copy(lines = restored, syncCursorIndex = restoredCursor)
        }
        viewModelScope.launch {
            repository.saveTrackLyrics(track, restored, "Studio Synced")
        }
    }

    fun nudgeLineTimestamp(lineId: String, deltaMs: Long) {
        val track = uiState.value.playback.currentTrack ?: return
        val maxDuration = uiState.value.playback.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val currentLines = internalState.value.lines

        val updated = currentLines.map { line ->
            if (line.id == lineId) {
                val base = line.timestampMs ?: syncEngine.currentPositionMs()
                val nextMs = (base + deltaMs).coerceIn(0L, maxDuration)
                line.copy(timestampMs = nextMs)
            } else {
                line
            }
        }
        persistLinesUpdate(track, updated)
    }

    fun stampSpecificLineNow(lineId: String) {
        val track = uiState.value.playback.currentTrack ?: return
        val exactMs = syncEngine.currentPositionMs()
        val updated = internalState.value.lines.map { line ->
            if (line.id == lineId) line.copy(timestampMs = exactMs) else line
        }
        persistLinesUpdate(track, updated)
    }

    fun shiftAllTimestamps(deltaMs: Long) {
        val track = uiState.value.playback.currentTrack ?: return
        val currentLines = internalState.value.lines
        if (currentLines.none { it.timestampMs != null }) return

        val maxDuration = uiState.value.playback.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val updated = currentLines.map { line ->
            val ts = line.timestampMs
            if (ts != null) {
                line.copy(timestampMs = (ts + deltaMs).coerceIn(0L, maxDuration))
            } else {
                line
            }
        }
        persistLinesUpdate(track, updated)
        val sign = if (deltaMs >= 0) "+" else ""
        viewModelScope.launch { emitSnackbar("Shifted all timestamps by ${sign}${deltaMs}ms") }
    }

    fun updateLineText(lineId: String, newText: String) {
        val track = uiState.value.playback.currentTrack ?: return
        val updated = internalState.value.lines.map { line ->
            if (line.id == lineId) line.copy(text = newText) else line
        }
        persistLinesUpdate(track, updated)
    }

    fun insertLineAfter(lineId: String, text: String = "New lyric line") {
        val track = uiState.value.playback.currentTrack ?: return
        val current = internalState.value.lines.toMutableList()
        val idx = current.indexOfFirst { it.id == lineId }
        val newLine = LrcLine(id = UUID.randomUUID().toString(), timestampMs = null, text = text)
        if (idx >= 0) {
            current.add(idx + 1, newLine)
        } else {
            current.add(newLine)
        }
        persistLinesUpdate(track, current)
    }

    fun deleteLine(lineId: String) {
        val track = uiState.value.playback.currentTrack ?: return
        val updated = internalState.value.lines.filterNot { it.id == lineId }
        val nextCursor = internalState.value.syncCursorIndex.coerceIn(0, (updated.size - 1).coerceAtLeast(0))
        internalState.update { it.copy(syncCursorIndex = nextCursor) }
        persistLinesUpdate(track, updated)
    }

    fun clearAllTimestamps() {
        val track = uiState.value.playback.currentTrack ?: return
        val updated = internalState.value.lines.map { it.copy(timestampMs = null) }
        internalState.update {
            it.copy(lines = updated, syncCursorIndex = 0, lyricsSourceLabel = "Manual Lyrics")
        }
        viewModelScope.launch {
            repository.saveTrackLyrics(track, updated, "Manual Lyrics")
            emitSnackbar("Cleared all timestamps — ready for fresh sync")
        }
    }

    fun clearTrackLyrics() {
        val track = uiState.value.playback.currentTrack ?: return
        internalState.update {
            it.copy(lines = emptyList(), lyricsSourceLabel = "", syncCursorIndex = 0)
        }
        viewModelScope.launch {
            repository.deleteTrackLyrics(track.contentUri)
            emitSnackbar("Removed lyrics for \"${track.title}\"")
        }
    }

    private fun persistLinesUpdate(track: AudioTrack, updated: List<LrcLine>) {
        val source = if (updated.any { it.timestampMs != null }) "Studio Synced" else "Manual Lyrics"
        internalState.update { it.copy(lines = updated, lyricsSourceLabel = source) }
        viewModelScope.launch {
            repository.saveTrackLyrics(track, updated, source)
        }
    }

    fun buildLrcDocumentText(): String {
        val track = uiState.value.playback.currentTrack ?: return ""
        val metadata = LrcMetadata(
            title = track.title,
            artist = track.artist,
            album = track.album,
            lengthMs = uiState.value.playback.durationMs.takeIf { it > 0L } ?: track.durationMs,
        )
        return LrcCodec.serializeLrc(metadata, internalState.value.lines)
    }

    fun suggestedLrcFileName(): String {
        val track = uiState.value.playback.currentTrack ?: return "lyrics.lrc"
        return LrcExporter.sanitizeFileName(track.title, track.artist)
    }

    fun saveLrcToInternalStorage() {
        val track = uiState.value.playback.currentTrack
        val lines = internalState.value.lines
        if (track == null || lines.isEmpty()) {
            viewModelScope.launch { emitSnackbar("Add or sync lyrics before saving .lrc") }
            return
        }
        val content = buildLrcDocumentText()
        val fileName = suggestedLrcFileName()
        viewModelScope.launch {
            LrcExporter.saveToInternalStorage(appContext, fileName, content)
                .onSuccess { saved ->
                    refreshInternalLrcFiles()
                    emitSnackbar("Saved ${saved.fileName} to internal storage")
                }
                .onFailure { err ->
                    emitSnackbar(err.localizedMessage ?: "Failed to save .lrc file")
                }
        }
    }

    fun deleteInternalLrcFile(fileName: String) {
        viewModelScope.launch {
            val deleted = LrcExporter.deleteInternalLrcFile(appContext, fileName)
            if (deleted) {
                refreshInternalLrcFiles()
                emitSnackbar("Deleted $fileName")
            }
        }
    }

    fun exportSavedFileToDownloads(savedFile: SavedLrcFile) {
        viewModelScope.launch {
            LrcExporter.saveToDownloads(appContext, savedFile.fileName, savedFile.content)
                .onSuccess { path -> emitSnackbar("Copied to $path") }
                .onFailure { err -> emitSnackbar(err.localizedMessage ?: "Failed to export to Downloads") }
        }
    }

    fun shareLrcContent(title: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            _events.emit(StudioUiEvent.ShareText(title, content))
        }
    }

    fun downloadLrcToDownloads() {
        val track = uiState.value.playback.currentTrack
        val lines = internalState.value.lines
        if (track == null || lines.isEmpty()) {
            viewModelScope.launch { emitSnackbar("Add or search lyrics before downloading .lrc") }
            return
        }
        val content = buildLrcDocumentText()
        val fileName = suggestedLrcFileName()
        viewModelScope.launch {
            LrcExporter.saveToDownloads(appContext, fileName, content)
                .onSuccess { savedPath ->
                    emitSnackbar("Saved .LRC to $savedPath")
                }
                .onFailure { err ->
                    emitSnackbar(err.localizedMessage ?: "Failed to save .lrc file")
                }
        }
    }

    fun exportLrcToPickedUri(uri: Uri) {
        val content = buildLrcDocumentText()
        if (content.isBlank()) return
        viewModelScope.launch {
            LrcExporter.writeToUri(appContext, uri, content)
                .onSuccess { emitSnackbar("Exported .LRC file successfully") }
                .onFailure { err -> emitSnackbar(err.localizedMessage ?: "Export failed") }
        }
    }

    fun shareLrc() {
        val track = uiState.value.playback.currentTrack ?: return
        val content = buildLrcDocumentText()
        if (content.isBlank()) return
        viewModelScope.launch {
            _events.emit(StudioUiEvent.ShareText("${track.title}.lrc", content))
        }
    }

    private suspend fun emitSnackbar(message: String) {
        _events.emit(StudioUiEvent.Snackbar(message))
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
