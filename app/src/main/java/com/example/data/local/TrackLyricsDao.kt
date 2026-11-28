package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackLyricsDao {
    @Query("SELECT * FROM track_lyrics")
    fun observeAllLyrics(): Flow<List<TrackLyricsEntity>>

    @Query("SELECT * FROM track_lyrics WHERE trackKey = :trackKey LIMIT 1")
    suspend fun getLyricsByKey(trackKey: String): TrackLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: TrackLyricsEntity)

    @Query("DELETE FROM track_lyrics WHERE trackKey = :trackKey")
    suspend fun deleteLyrics(trackKey: String)

    @Query("SELECT * FROM picked_tracks ORDER BY addedAt DESC")
    fun observePickedTracks(): Flow<List<PickedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPickedTrack(entity: PickedTrackEntity)

    @Query("DELETE FROM picked_tracks WHERE contentUri = :contentUri")
    suspend fun deletePickedTrack(contentUri: String)
}
