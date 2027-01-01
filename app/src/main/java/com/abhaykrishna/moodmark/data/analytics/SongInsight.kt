package com.abhaykrishna.moodmark.data.analytics

data class SongInsight(
    val songId: Long,
    val title: String,
    val artist: String,
    val playCount: Int,
    val totalListeningTimeMs: Long
)
