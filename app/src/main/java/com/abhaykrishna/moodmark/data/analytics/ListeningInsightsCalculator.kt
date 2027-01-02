package com.abhaykrishna.moodmark.data.analytics

import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import com.abhaykrishna.moodmark.data.local.MomentEntity
import java.text.SimpleDateFormat
import java.util.*

class ListeningInsightsCalculator(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val timeZone: TimeZone = TimeZone.getDefault()
) {

    private fun safeAdd(a: Long, b: Long): Long {
        return try {
            Math.addExact(a, b)
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }
    }

    private fun normalizeArtist(artist: String): String {
        return artist.trim().lowercase(Locale.ROOT)
    }

    fun calculateInsights(
        history: List<ListeningHistoryEntity>,
        moments: List<MomentEntity>,
        period: ListeningPeriod
    ): ListeningInsights {
        val now = timeProvider()
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfToday = calendar.timeInMillis
        calendar.add(Calendar.DAY_OF_YEAR, 1)
        val startOfTomorrow = calendar.timeInMillis

        val (startOfPeriod, endOfPeriod) = when (period) {
            ListeningPeriod.ALL_TIME -> 0L to (now + 1L)
            ListeningPeriod.LAST_7_DAYS -> {
                calendar.timeInMillis = startOfToday
                calendar.add(Calendar.DAY_OF_YEAR, -6)
                val start = calendar.timeInMillis
                start to startOfTomorrow
            }
            ListeningPeriod.LAST_30_DAYS -> {
                calendar.timeInMillis = startOfToday
                calendar.add(Calendar.DAY_OF_YEAR, -29)
                val start = calendar.timeInMillis
                start to startOfTomorrow
            }
            ListeningPeriod.LAST_6_MONTHS -> {
                calendar.timeInMillis = now
                calendar.add(Calendar.MONTH, -6)
                val start = calendar.timeInMillis
                start to now
            }
            ListeningPeriod.LAST_1_YEAR -> {
                calendar.timeInMillis = now
                calendar.add(Calendar.YEAR, -1)
                val start = calendar.timeInMillis
                start to now
            }
        }

        val filteredHistory = history.filter { it.playedAt in startOfPeriod until endOfPeriod && it.playedAt <= now }
        val filteredMoments = moments.filter { it.createdAt in startOfPeriod until endOfPeriod && it.createdAt <= now }

        var totalListeningTimeMs = 0L
        for (item in filteredHistory) {
            val playTime = item.actualPlayTimeMs.coerceAtLeast(0L)
            totalListeningTimeMs = safeAdd(totalListeningTimeMs, playTime)
        }
        val recordedSessions = filteredHistory.size
        val uniqueSongs = filteredHistory.map { it.songId }.toSet().size

        // Song statistics aggregation (group by songId)
        val songMap = mutableMapOf<Long, MutableSongStat>()
        for (item in filteredHistory) {
            val playTime = item.actualPlayTimeMs.coerceAtLeast(0L)
            val stat = songMap.getOrPut(item.songId) {
                MutableSongStat(
                    songId = item.songId,
                    title = item.songTitle.ifBlank { "Unknown Title" },
                    artist = item.artist.ifBlank { "Unknown Artist" },
                    playCount = 0,
                    totalTimeMs = 0L
                )
            }
            stat.playCount = safeAdd(stat.playCount.toLong(), 1L).toInt()
            stat.totalTimeMs = safeAdd(stat.totalTimeMs, playTime)
        }

        // topSongs: ranked by playCount descending, then totalTimeMs descending, then title/songId ascending
        val topSongs = songMap.values
            .sortedWith(
                compareByDescending<MutableSongStat> { it.playCount }
                    .thenByDescending { it.totalTimeMs }
                    .thenBy { it.title }
                    .thenBy { it.songId }
            )
            .take(10)
            .map {
                SongInsight(
                    songId = it.songId,
                    title = it.title,
                    artist = it.artist,
                    playCount = it.playCount,
                    totalListeningTimeMs = it.totalTimeMs
                )
            }

        // mostListenedSongs: ranked by totalListeningTimeMs descending, then playCount descending, then title/songId ascending
        val mostListenedSongs = songMap.values
            .sortedWith(
                compareByDescending<MutableSongStat> { it.totalTimeMs }
                    .thenByDescending { it.playCount }
                    .thenBy { it.title }
                    .thenBy { it.songId }
            )
            .take(10)
            .map {
                SongInsight(
                    songId = it.songId,
                    title = it.title,
                    artist = it.artist,
                    playCount = it.playCount,
                    totalListeningTimeMs = it.totalTimeMs
                )
            }

        // Top Artists (group by normalized artist using Locale.ROOT)
        val artistMap = mutableMapOf<String, MutableArtistStat>()
        for (item in filteredHistory) {
            val rawArtist = item.artist.ifBlank { "Unknown Artist" }
            val key = normalizeArtist(rawArtist)
            val playTime = item.actualPlayTimeMs.coerceAtLeast(0L)
            val stat = artistMap.getOrPut(key) {
                MutableArtistStat(
                    artist = rawArtist,
                    playCount = 0,
                    totalTimeMs = 0L
                )
            }
            stat.playCount = safeAdd(stat.playCount.toLong(), 1L).toInt()
            stat.totalTimeMs = safeAdd(stat.totalTimeMs, playTime)
        }

        val topArtists = artistMap.values
            .sortedWith(
                compareByDescending<MutableArtistStat> { it.playCount }
                    .thenByDescending { it.totalTimeMs }
                    .thenBy { it.artist }
            )
            .take(10)
            .map {
                ArtistInsight(
                    artist = it.artist,
                    playCount = it.playCount,
                    totalListeningTimeMs = it.totalTimeMs
                )
            }

        // Daily Activity
        val dailyMap = mutableMapOf<String, MutableDailyStat>()
        val dayCalendar = Calendar.getInstance(timeZone)
        val localDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            this.timeZone = this@ListeningInsightsCalculator.timeZone
        }

        for (item in filteredHistory) {
            dayCalendar.timeInMillis = item.playedAt
            dayCalendar.set(Calendar.HOUR_OF_DAY, 0)
            dayCalendar.set(Calendar.MINUTE, 0)
            dayCalendar.set(Calendar.SECOND, 0)
            dayCalendar.set(Calendar.MILLISECOND, 0)
            val dayStartMs = dayCalendar.timeInMillis
            val dateKey = localDateFormat.format(Date(dayStartMs))

            val playTime = item.actualPlayTimeMs.coerceAtLeast(0L)
            val stat = dailyMap.getOrPut(dateKey) {
                MutableDailyStat(
                    date = dateKey,
                    timestamp = dayStartMs,
                    listeningTimeMs = 0L,
                    sessionCount = 0
                )
            }
            stat.listeningTimeMs = safeAdd(stat.listeningTimeMs, playTime)
            stat.sessionCount = safeAdd(stat.sessionCount.toLong(), 1L).toInt()
        }

        val dailyActivity = dailyMap.values
            .sortedBy { it.timestamp }
            .map {
                DailyListeningActivity(
                    date = it.date,
                    timestamp = it.timestamp,
                    listeningTimeMs = it.listeningTimeMs,
                    sessionCount = it.sessionCount
                )
            }

        // Mood Insights (Recognized tags: "Lifts Me", "Calms Me")
        val recognizedMoods = setOf("Lifts Me", "Calms Me")
        val moodCounts = mutableMapOf<String, Int>().apply {
            recognizedMoods.forEach { put(it, 0) }
        }

        for (moment in filteredMoments) {
            val tag = moment.moodTag.trim()
            if (recognizedMoods.contains(tag)) {
                moodCounts[tag] = (moodCounts[tag] ?: 0) + 1
            }
        }

        val moodInsights = moodCounts.map { (tag, count) ->
            MoodInsight(moodTag = tag, momentCount = count)
        }

        return ListeningInsights(
            totalListeningTimeMs = totalListeningTimeMs,
            recordedSessions = recordedSessions,
            uniqueSongs = uniqueSongs,
            topSongs = topSongs,
            mostListenedSongs = mostListenedSongs,
            topArtists = topArtists,
            dailyActivity = dailyActivity,
            moodInsights = moodInsights
        )
    }

    private data class MutableSongStat(
        val songId: Long,
        val title: String,
        val artist: String,
        var playCount: Int,
        var totalTimeMs: Long
    )

    private data class MutableArtistStat(
        val artist: String,
        var playCount: Int,
        var totalTimeMs: Long
    )

    private data class MutableDailyStat(
        val date: String,
        val timestamp: Long,
        var listeningTimeMs: Long,
        var sessionCount: Int
    )
}
