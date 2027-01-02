package com.abhaykrishna.moodmark.data.analytics

data class DailyListeningActivity(
    val date: String,
    val timestamp: Long,
    val listeningTimeMs: Long,
    val sessionCount: Int
)
