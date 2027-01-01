package com.abhaykrishna.moodmark.playback

import android.content.Context
import android.content.SharedPreferences

data class PlaybackSession(
    val songIds: List<Long>,
    val currentIndex: Int,
    val currentSongId: Long,
    val position: Long,
    val isPlaying: Boolean
)

class PlaybackSessionRepository(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("moodmark_playback_session", Context.MODE_PRIVATE)

    private var lastSavedCsv: String? = null
    private var lastSavedIndex: Int = -1
    private var lastSavedSongId: Long = -1L
    private var lastSavedPosition: Long = -1L
    private var lastSavedIsPlaying: Boolean = false

    fun saveSession(songIds: List<Long>, currentIndex: Int, currentSongId: Long, position: Long, isPlaying: Boolean) {
        val idsCsv = songIds.joinToString(",")
        if (idsCsv == lastSavedCsv &&
            currentIndex == lastSavedIndex &&
            currentSongId == lastSavedSongId &&
            isPlaying == lastSavedIsPlaying &&
            kotlin.math.abs(position - lastSavedPosition) < 1000L) {
            return
        }

        lastSavedCsv = idsCsv
        lastSavedIndex = currentIndex
        lastSavedSongId = currentSongId
        lastSavedPosition = position
        lastSavedIsPlaying = isPlaying

        prefs.edit()
            .putString(KEY_SONG_IDS, idsCsv)
            .putInt(KEY_CURRENT_INDEX, currentIndex)
            .putLong(KEY_CURRENT_SONG_ID, currentSongId)
            .putLong(KEY_POSITION, position)
            .putBoolean(KEY_IS_PLAYING, isPlaying)
            .apply()
    }

    fun loadSession(): PlaybackSession? {
        val idsCsv = prefs.getString(KEY_SONG_IDS, null) ?: return null
        val songIds = if (idsCsv.isBlank()) emptyList() else idsCsv.split(",").mapNotNull { it.toLongOrNull() }
        if (songIds.isEmpty()) return null

        val currentIndex = prefs.getInt(KEY_CURRENT_INDEX, 0)
        val currentSongId = prefs.getLong(KEY_CURRENT_SONG_ID, -1L)
        val position = prefs.getLong(KEY_POSITION, 0L)
        val isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false)

        return PlaybackSession(
            songIds = songIds,
            currentIndex = currentIndex,
            currentSongId = currentSongId,
            position = position,
            isPlaying = isPlaying
        )
    }

    fun clearSession() {
        lastSavedCsv = null
        lastSavedIndex = -1
        lastSavedSongId = -1L
        lastSavedPosition = -1L
        lastSavedIsPlaying = false
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_SONG_IDS = "session_song_ids"
        private const val KEY_CURRENT_INDEX = "session_current_index"
        private const val KEY_CURRENT_SONG_ID = "session_current_song_id"
        private const val KEY_POSITION = "session_position"
        private const val KEY_IS_PLAYING = "session_is_playing"

        @Volatile
        private var INSTANCE: PlaybackSessionRepository? = null

        fun getInstance(context: Context): PlaybackSessionRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PlaybackSessionRepository(context).also { INSTANCE = it }
            }
        }
    }
}
