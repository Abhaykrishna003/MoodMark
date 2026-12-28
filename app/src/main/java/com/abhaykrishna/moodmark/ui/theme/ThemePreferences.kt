package com.abhaykrishna.moodmark.ui.theme

import android.content.Context
import android.content.SharedPreferences

enum class MoodMarkThemePalette(val id: String, val title: String) {
    AURA_VIOLET("aura_violet", "Aura Violet"),
    OCEAN_BLUE("ocean_blue", "Ocean Blue"),
    FOREST_GREEN("forest_green", "Forest Green"),
    ROSE("rose", "Rose"),
    SUNSET("sunset", "Sunset");

    companion object {
        fun fromId(id: String?): MoodMarkThemePalette {
            return entries.find { it.id == id } ?: AURA_VIOLET
        }
    }
}

class ThemePreferences(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("moodmark_theme_prefs", Context.MODE_PRIVATE)

    var currentTheme: MoodMarkThemePalette
        get() = MoodMarkThemePalette.fromId(prefs.getString(KEY_THEME, MoodMarkThemePalette.AURA_VIOLET.id))
        set(value) {
            prefs.edit().putString(KEY_THEME, value.id).apply()
        }

    var isMusicOnly: Boolean
        get() = prefs.getBoolean(KEY_MUSIC_ONLY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MUSIC_ONLY, value).apply()
        }

    fun getSongMusicOverride(songId: Long): Boolean? {
        val key = "song_music_override_$songId"
        if (!prefs.contains(key)) return null
        return prefs.getBoolean(key, true)
    }

    fun setSongMusicOverride(songId: Long, isMusic: Boolean) {
        prefs.edit().putBoolean("song_music_override_$songId", isMusic).apply()
    }

    fun clearSongMusicOverride(songId: Long) {
        prefs.edit().remove("song_music_override_$songId").apply()
    }

    fun blockSongNotNow(songId: Long, currentTimeMillis: Long = System.currentTimeMillis()) {
        val expiry = currentTimeMillis + 24 * 60 * 60 * 1000L
        prefs.edit().putLong("song_not_now_expiry_$songId", expiry).apply()
    }

    fun blockSongNever(songId: Long) {
        prefs.edit().putBoolean("song_never_blocked_$songId", true).apply()
    }

    fun unblockSong(songId: Long) {
        prefs.edit()
            .remove("song_not_now_expiry_$songId")
            .remove("song_never_blocked_$songId")
            .apply()
    }

    fun isSongBlocked(songId: Long, currentTimeMillis: Long = System.currentTimeMillis()): Boolean {
        val neverBlocked = prefs.getBoolean("song_never_blocked_$songId", false)
        if (neverBlocked) return true

        val expiry = prefs.getLong("song_not_now_expiry_$songId", 0L)
        if (expiry > 0L) {
            if (currentTimeMillis < expiry) {
                return true
            } else {
                prefs.edit().remove("song_not_now_expiry_$songId").apply()
            }
        }
        return false
    }

    fun getBlockedSongIds(currentTimeMillis: Long = System.currentTimeMillis()): List<Long> {
        val allEntries = prefs.all
        val blockedIds = mutableSetOf<Long>()
        for ((key, _) in allEntries) {
            if (key.startsWith("song_never_blocked_")) {
                val idStr = key.removePrefix("song_never_blocked_")
                idStr.toLongOrNull()?.let { id ->
                    if (isSongBlocked(id, currentTimeMillis)) blockedIds.add(id)
                }
            } else if (key.startsWith("song_not_now_expiry_")) {
                val idStr = key.removePrefix("song_not_now_expiry_")
                idStr.toLongOrNull()?.let { id ->
                    if (isSongBlocked(id, currentTimeMillis)) blockedIds.add(id)
                }
            }
        }
        return blockedIds.toList()
    }

    companion object {
        private const val KEY_THEME = "selected_theme_palette"
        private const val KEY_MUSIC_ONLY = "is_music_only"

        @Volatile
        private var INSTANCE: ThemePreferences? = null

        fun getInstance(context: Context): ThemePreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ThemePreferences(context).also { INSTANCE = it }
            }
        }
    }
}
