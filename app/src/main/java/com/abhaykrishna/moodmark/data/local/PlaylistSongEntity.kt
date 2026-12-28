package com.abhaykrishna.moodmark.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "playlist_songs",
    indices = [Index(value = ["playlistId", "songId"], unique = true)]
)
data class PlaylistSongEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val playlistId: Long,
    val songId: Long,
    val songTitle: String,
    val artist: String,
    val albumId: Long,
    val songUri: String,
    val duration: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0
)
