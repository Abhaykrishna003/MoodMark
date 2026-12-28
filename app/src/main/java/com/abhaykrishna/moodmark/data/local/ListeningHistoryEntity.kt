package com.abhaykrishna.moodmark.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "listening_history",
    indices = [
        Index(value = ["songId"]),
        Index(value = ["playedAt"])
    ]
)
data class ListeningHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val songId: Long,
    val songTitle: String,
    val artist: String,
    val albumId: Long,
    val songUri: String,
    val duration: Long,
    val playedAt: Long, // Original start timestamp of the listening session
    val actualPlayTimeMs: Long,
    val completedPlay: Boolean
)
