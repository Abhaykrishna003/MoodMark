package com.abhaykrishna.moodmark.playback

import com.abhaykrishna.moodmark.data.model.Song
import kotlin.math.abs

data class TimeFitSong(
    val id: Long,
    val durationMillis: Long,
    val originalSong: Song? = null
)

object TimeFitQueueGenerator {

    data class Result(
        val songs: List<Song>,
        val totalDurationMillis: Long
    )

    data class InternalResult(
        val items: List<TimeFitSong>,
        val totalDurationMillis: Long
    )

    fun generateQueue(
        songs: List<Song>,
        requestedMinutes: Int,
        toleranceMinutes: Int = 2
    ): Result? {
        if (requestedMinutes !in 5..180 || toleranceMinutes < 0 || songs.isEmpty()) return null
        val timeFitSongs = songs.map { TimeFitSong(it.id, it.duration, it) }
        val internalResult = generateForItems(timeFitSongs, requestedMinutes, toleranceMinutes) ?: return null
        val mappedSongs = internalResult.items.mapNotNull { it.originalSong }
        if (mappedSongs.isEmpty()) return null
        return Result(mappedSongs, internalResult.totalDurationMillis)
    }

    fun generateForItems(
        allSongs: List<TimeFitSong>,
        requestedMinutes: Int,
        toleranceMinutes: Int = 2
    ): InternalResult? {
        if (requestedMinutes !in 5..180 || toleranceMinutes < 0 || allSongs.isEmpty()) return null

        val targetMillis = requestedMinutes * 60 * 1000L
        val toleranceMillis = toleranceMinutes * 60 * 1000L
        val minMillis = targetMillis - toleranceMillis
        val maxMillis = targetMillis + toleranceMillis

        if (maxMillis <= 0) return null

        val minTrackMillis = 30 * 1000L // 30 seconds minimum per track
        val maxTrackMillis = 10 * 60 * 1000L // 10 minutes maximum per track

        val validSongs = allSongs
            .filter { it.durationMillis in minTrackMillis..maxTrackMillis && it.durationMillis <= maxMillis }
            .distinctBy { it.id }
            .shuffled()

        if (validSongs.isEmpty()) return null

        // Cap pool size safely to 300 items to guarantee performance while supporting up to 180m target durations
        val cappedSongs = if (validSongs.size > 300) validSongs.take(300) else validSongs

        // Sort descending to optimize branch-and-bound pruning
        val sortedSongs = cappedSongs.sortedByDescending { it.durationMillis }

        // Precompute suffix sums for bounding
        val suffixSums = LongArray(sortedSongs.size + 1)
        for (i in sortedSongs.size - 1 downTo 0) {
            suffixSums[i] = suffixSums[i + 1] + sortedSongs[i].durationMillis
        }

        var bestSelection: List<TimeFitSong>? = null
        var bestDiff = Long.MAX_VALUE
        var exactMatchFound = false
        var dfsSteps = 0
        val maxDfsSteps = 300_000

        fun dfs(index: Int, currentSum: Long, currentSelection: MutableList<TimeFitSong>) {
            if (exactMatchFound) return
            dfsSteps++
            if (dfsSteps > maxDfsSteps) return

            if (currentSum in minMillis..maxMillis) {
                val diff = abs(currentSum - targetMillis)
                if (diff < bestDiff) {
                    bestDiff = diff
                    bestSelection = currentSelection.toList()
                    if (diff == 0L) {
                        exactMatchFound = true
                        return
                    }
                }
            }

            if (index >= sortedSongs.size) return
            if (currentSum > maxMillis) return
            if (currentSum + suffixSums[index] < minMillis && bestSelection == null) return

            val song = sortedSongs[index]

            // Try including song
            if (currentSum + song.durationMillis <= maxMillis) {
                currentSelection.add(song)
                dfs(index + 1, currentSum + song.durationMillis, currentSelection)
                currentSelection.removeAt(currentSelection.size - 1)
                if (exactMatchFound) return
            }

            // Try excluding song
            dfs(index + 1, currentSum, currentSelection)
        }

        dfs(0, 0L, mutableListOf())

        if (bestSelection != null) {
            val totalMillis = bestSelection.sumOf { it.durationMillis }
            if (totalMillis in minMillis..maxMillis) {
                return InternalResult(bestSelection, totalMillis)
            }
        }

        return null
    }
}
