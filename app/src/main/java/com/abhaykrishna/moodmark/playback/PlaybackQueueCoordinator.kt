package com.abhaykrishna.moodmark.playback

import android.content.Context
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.theme.ThemePreferences

class PlaybackQueueCoordinator {

    private val isBlockedCheck: (Long) -> Boolean
    private val musicOnlyGetter: () -> Boolean
    private val songMusicOverrideGetter: (Long) -> Boolean?

    // Production constructor using Context and ThemePreferences
    constructor(context: Context) {
        val themePrefs = ThemePreferences.getInstance(context)
        this.isBlockedCheck = { songId -> themePrefs.isSongBlocked(songId) }
        this.musicOnlyGetter = { themePrefs.isMusicOnly }
        this.songMusicOverrideGetter = { songId -> themePrefs.getSongMusicOverride(songId) }
    }

    // Test constructor / dependency injection constructor for testing actual implementation without mocking Context
    constructor(
        isBlocked: (Long) -> Boolean,
        musicOnly: () -> Boolean,
        songMusicOverride: (Long) -> Boolean?
    ) {
        this.isBlockedCheck = isBlocked
        this.musicOnlyGetter = musicOnly
        this.songMusicOverrideGetter = songMusicOverride
    }

    fun isSongEligible(songId: Long, songIsMusic: Boolean): Boolean {
        if (isBlockedCheck(songId)) return false
        val musicOnly = musicOnlyGetter()
        if (musicOnly) {
            val override = songMusicOverrideGetter(songId)
            val isM = override ?: songIsMusic
            return isM
        }
        return true
    }

    fun isSongEligible(song: Song): Boolean {
        return isSongEligible(song.id, song.isMusic)
    }

    fun filterEligibleSongs(songs: List<Song>): List<Song> {
        return songs.filter { isSongEligible(it) }
    }
}
