package com.example.model

enum class LyricSyncStatus {
    NONE,
    PLAIN,
    SYNCED,
}

data class AudioTrack(
    val id: String,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumArtUri: String? = null,
    val mimeType: String = "",
    val folderName: String = "",
    val isPickedFile: Boolean = false,
    val syncStatus: LyricSyncStatus = LyricSyncStatus.NONE,
)

data class LrcLine(
    val id: String,
    val timestampMs: Long?,
    val text: String,
)

data class LrcMetadata(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val lengthMs: Long = 0L,
    val offsetMs: Long = 0L,
)

data class LrcSearchCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSeconds: Int,
    val instrumental: Boolean,
    val plainLyrics: String?,
    val syncedLyrics: String?,
) {
    val hasSynced: Boolean get() = !syncedLyrics.isNullOrBlank()
    val hasPlain: Boolean get() = !plainLyrics.isNullOrBlank()
}
