package com.abhaykrishna.moodmark.playback

import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import java.util.UUID

class ListeningSession(
    val sessionId: String = UUID.randomUUID().toString(),
    val songId: Long,
    val songTitle: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val songUri: String,
    val duration: Long,
    val startTime: Long = System.currentTimeMillis() // Wall-clock epoch timestamp using System.currentTimeMillis()
) {
    var actualPlayTimeMs: Long = 0L
        private set

    var completedPlay: Boolean = false

    fun addPlaybackTime(deltaMs: Long) {
        if (deltaMs > 0) {
            actualPlayTimeMs += deltaMs
        }
    }

    // Existing analytics qualification rule: preserves previous 30-second rule (or half duration if short)
    fun checkQualification(): Boolean {
        if (duration <= 0) return false
        val thresholdMs = if (duration >= 30_000L) {
            30_000L
        } else {
            duration / 2
        }
        return actualPlayTimeMs >= thresholdMs
    }

    // Recently Played eligibility: 3 seconds threshold for instant history recording
    fun checkRecentlyPlayedEligibility(): Boolean {
        if (duration <= 0) return actualPlayTimeMs >= 3_000L
        val thresholdMs = if (duration >= 10_000L) {
            3_000L
        } else {
            duration / 2
        }
        return actualPlayTimeMs >= thresholdMs.coerceAtMost(3_000L)
    }

    fun toEntity(): ListeningHistoryEntity {
        return ListeningHistoryEntity(
            songId = songId,
            songTitle = songTitle,
            artist = artist,
            albumId = albumId,
            songUri = songUri,
            duration = duration,
            playedAt = startTime,
            actualPlayTimeMs = actualPlayTimeMs,
            completedPlay = completedPlay
        )
    }
}
