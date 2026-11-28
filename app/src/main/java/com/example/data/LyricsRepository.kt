package com.example.data

import com.example.data.local.PickedTrackEntity
import com.example.data.local.TrackLyricsDao
import com.example.data.local.TrackLyricsEntity
import com.example.data.remote.LrcLibApi
import com.example.data.remote.LrcLibTrackDto
import com.example.lrc.LrcCodec
import com.example.model.AudioTrack
import com.example.model.LrcLine
import com.example.model.LrcMetadata
import com.example.model.LrcSearchCandidate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

class LyricsRepository(
    private val dao: TrackLyricsDao,
    private val api: LrcLibApi,
) {
    val savedLyricsMapFlow: Flow<Map<String, TrackLyricsEntity>> =
        dao.observeAllLyrics().map { list -> list.associateBy { it.trackKey } }

    val pickedTracksFlow: Flow<List<AudioTrack>> =
        dao.observePickedTracks().map { list ->
            list.map { entity ->
                AudioTrack(
                    id = entity.contentUri,
                    contentUri = entity.contentUri,
                    title = entity.title,
                    artist = entity.artist,
                    album = entity.album,
                    durationMs = entity.durationMs,
                    albumArtUri = null,
                    isPickedFile = true,
                )
            }
        }

    suspend fun savePickedTrack(track: AudioTrack) {
        dao.upsertPickedTrack(
            PickedTrackEntity(
                contentUri = track.contentUri,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                addedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun getSavedLyrics(trackKey: String): TrackLyricsEntity? {
        return dao.getLyricsByKey(trackKey)
    }

    suspend fun saveTrackLyrics(
        track: AudioTrack,
        lines: List<LrcLine>,
        sourceLabel: String,
    ) {
        val hasTimed = lines.any { it.timestampMs != null }
        val metadata = LrcMetadata(
            title = track.title,
            artist = track.artist,
            album = track.album,
            lengthMs = track.durationMs,
        )
        val raw = LrcCodec.serializeLrc(metadata, lines)
        dao.upsertLyrics(
            TrackLyricsEntity(
                trackKey = track.contentUri,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                rawContent = raw,
                hasTimestamps = hasTimed,
                sourceLabel = sourceLabel,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteTrackLyrics(trackKey: String) {
        dao.deleteLyrics(trackKey)
    }

    suspend fun searchLrcLib(
        query: String,
        trackName: String,
        artistName: String,
    ): Result<List<LrcSearchCandidate>> {
        return runCatching {
            val trimmedQuery = query.trim()
            val trimmedTrack = trackName.trim()
            val trimmedArtist = artistName.trim()

            val results = if (trimmedQuery.isNotEmpty()) {
                api.searchLyrics(query = trimmedQuery)
            } else {
                api.searchLyrics(
                    trackName = trimmedTrack.ifEmpty { null },
                    artistName = trimmedArtist.ifEmpty { null },
                )
            }

            results
                .filter { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() }
                .map { it.toCandidate() }
                .sortedByDescending { it.hasSynced }
        }
    }

    suspend fun fetchExactMatch(track: AudioTrack): Result<LrcSearchCandidate?> {
        return runCatching {
            if (track.artist == "Unknown Artist" || track.title.isBlank()) {
                return@runCatching null
            }
            val durationSec = if (track.durationMs > 0L) (track.durationMs / 1000.0).roundToInt() else null
            val response = api.getExactLyrics(
                trackName = track.title,
                artistName = track.artist,
                albumName = track.album.takeIf { it.isNotBlank() && it != "Single / Unknown Album" && it != "Local Audio File" },
                durationSeconds = durationSec,
            )
            if (response.isSuccessful) {
                response.body()?.toCandidate()
            } else {
                null
            }
        }
    }

    private fun LrcLibTrackDto.toCandidate(): LrcSearchCandidate {
        return LrcSearchCandidate(
            id = id,
            trackName = trackName.orEmpty().ifBlank { "Unknown Track" },
            artistName = artistName.orEmpty().ifBlank { "Unknown Artist" },
            albumName = albumName.orEmpty(),
            durationSeconds = duration?.roundToInt() ?: 0,
            instrumental = instrumental == true,
            plainLyrics = plainLyrics,
            syncedLyrics = syncedLyrics,
        )
    }
}
