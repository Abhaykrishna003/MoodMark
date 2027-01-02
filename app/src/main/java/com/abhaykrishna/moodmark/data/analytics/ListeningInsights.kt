package com.abhaykrishna.moodmark.data.analytics

data class ListeningInsights(
    val totalListeningTimeMs: Long,
    val recordedSessions: Int,
    val uniqueSongs: Int,
    val topSongs: List<SongInsight>,
    val mostListenedSongs: List<SongInsight>,
    val topArtists: List<ArtistInsight>,
    val dailyActivity: List<DailyListeningActivity>,
    val moodInsights: List<MoodInsight>
)
