package com.abhaykrishna.moodmark.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(

    @PrimaryKey
    val songId: Long,

    val songTitle: String,
    val artist: String,
    val albumId: Long,
    val songUri: String,

    val addedAt: Long = System.currentTimeMillis()
)