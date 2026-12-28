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

    fun checkQualification(): Boolean {
        if (duration <= 0) return false
        val thresholdMs = if (duration >= 30_000L) {
            30_000L
        } else {
            duration / 2
        }
        return actualPlayTimeMs >= thresholdMs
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
