package com.abhaykrishna.moodmark.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "moments")
data class MomentEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val songId: Long,
    val songTitle: String,
    val artist: String,
    val albumId: Long,
    val songUri: String,

    // Timestamp in milliseconds
    val position: Long,

    // When this moment was bookmarked
    val createdAt: Long = System.currentTimeMillis(),

    // Personal memory note associated with this moment
    val note: String = "",

    // Optional replacement audio URI when original file is moved/missing/renamed
    val relinkedUri: String? = null,

    // Persistent session mood tag (e.g. "Lifts Me", "Calms Me")
    val moodTag: String = ""
)
