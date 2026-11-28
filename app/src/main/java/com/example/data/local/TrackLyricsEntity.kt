package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "track_lyrics")
data class TrackLyricsEntity(
    @PrimaryKey val trackKey: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val rawContent: String,
    val hasTimestamps: Boolean,
    val sourceLabel: String,
    val updatedAt: Long,
)

@Entity(tableName = "picked_tracks")
data class PickedTrackEntity(
    @PrimaryKey val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val addedAt: Long,
)
