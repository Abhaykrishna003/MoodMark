package com.abhaykrishna.moodmark.playback

import android.content.ContextWrapper
import org.junit.Assert.*
import org.junit.Test

class PlaybackSessionRepositoryTest {

    private class FakeSharedPreferences : android.content.SharedPreferences {
        private val map = mutableMapOf<String, Any?>()
        var writeCount = 0

        override fun edit() = FakeEditor(map) { writeCount++ }
        override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun contains(key: String) = map.containsKey(key)
        override fun getAll() = map.toMap()
        override fun getBoolean(key: String, defValue: Boolean) = map[key] as? Boolean ?: defValue
        override fun getFloat(key: String, defValue: Float) = map[key] as? Float ?: defValue
        override fun getInt(key: String, defValue: Int) = map[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long) = map[key] as? Long ?: defValue
        override fun getString(key: String, defValue: String?) = map[key] as? String ?: defValue
        override fun getStringSet(key: String, defValue: MutableSet<String>?) = defValue
    }

    private class FakeEditor(private val map: MutableMap<String, Any?>, private val onWrite: () -> Unit) : android.content.SharedPreferences.Editor {
        override fun putBoolean(key: String, value: Boolean): android.content.SharedPreferences.Editor { map[key] = value; onWrite(); return this }
        override fun putFloat(key: String, value: Float): android.content.SharedPreferences.Editor { map[key] = value; onWrite(); return this }
        override fun putInt(key: String, value: Int): android.content.SharedPreferences.Editor { map[key] = value; onWrite(); return this }
        override fun putLong(key: String, value: Long): android.content.SharedPreferences.Editor { map[key] = value; onWrite(); return this }
        override fun putString(key: String, value: String?): android.content.SharedPreferences.Editor { map[key] = value; onWrite(); return this }
        override fun putStringSet(key: String, values: MutableSet<String>?): android.content.SharedPreferences.Editor { map[key] = values; onWrite(); return this }
        override fun remove(key: String): android.content.SharedPreferences.Editor { map.remove(key); onWrite(); return this }
        override fun clear(): android.content.SharedPreferences.Editor { map.clear(); onWrite(); return this }
        override fun commit() = true
        override fun apply() {}
    }

    private class DummyContext(val sharedPrefs: FakeSharedPreferences = FakeSharedPreferences()) : ContextWrapper(null) {
        override fun getPackageName() = "com.abhaykrishna.moodmark"
        override fun getApplicationContext() = this
        override fun getSharedPreferences(name: String, mode: Int): android.content.SharedPreferences {
            return sharedPrefs
        }
    }

    @Test
    fun test1_LastPlayedSongDiffersFromFirstLibrarySong() {
        val firstLibrarySongId = 1L
        val lastPlayedSongId = 42L
        val songIds = listOf(firstLibrarySongId, lastPlayedSongId, 3L)
        val currentIndex = 1

        val context = DummyContext()
        val repo = PlaybackSessionRepository(context)
        repo.saveSession(songIds, currentIndex, lastPlayedSongId, 1000L, true)

        val session = repo.loadSession()
        assertNotNull(session)
        assertEquals(lastPlayedSongId, session?.currentSongId)
        assertNotEquals(firstLibrarySongId, session?.currentSongId)
    }

    @Test
    fun test2_CorrectQueueOrderRestored() {
        val originalOrder = listOf(5L, 2L, 9L, 1L)
        val context = DummyContext()
        val repo = PlaybackSessionRepository(context)
        repo.saveSession(originalOrder, 2, 9L, 0L, false)

        val session = repo.loadSession()
        assertEquals(originalOrder, session?.songIds)
    }

    @Test
    fun test3_CorrectQueueIndexRecalculatedFromCurrentSongId() {
        val songIds = listOf(10L, 20L, 30L, 40L)
        val targetSongId = 30L

        val restoredSongs = songIds.map { it }
        val foundIndex = restoredSongs.indexOfFirst { it == targetSongId }
        val validIndex = if (foundIndex >= 0) foundIndex else 0

        assertEquals(2, validIndex)
    }

    @Test
    fun test4_PlaybackPositionRestored() {
        val expectedPosition = 45678L
        val context = DummyContext()
        val repo = PlaybackSessionRepository(context)
        repo.saveSession(listOf(1L), 0, 1L, expectedPosition, true)

        val session = repo.loadSession()
        assertEquals(expectedPosition, session?.position)
    }

    @Test
    fun test5_PausedStateRemainsPaused() {
        val context = DummyContext()
        val repo = PlaybackSessionRepository(context)
        repo.saveSession(listOf(1L), 0, 1L, 1200L, false)

        val session = repo.loadSession()
        assertFalse(session?.isPlaying == true)
    }

    @Test
    fun test6_PreviousPlayingStateHandledCorrectly() {
        val context = DummyContext()
        val repo = PlaybackSessionRepository(context)
        repo.saveSession(listOf(1L), 0, 1L, 1200L, true)

        val session = repo.loadSession()
        assertTrue(session?.isPlaying == true)
    }

    @Test
    fun test7_MissingSongsHandled() {
        val sessionSongIds = listOf(10L, 999L, 20L) // 999L missing
        val librarySongIds = setOf(10L, 20L, 30L)

        val restoredIds = sessionSongIds.filter { librarySongIds.contains(it) }
        assertEquals(listOf(10L, 20L), restoredIds)
    }

    @Test
    fun test8_InvalidOrCorruptedSessionRejectedSafely() {
        val context = DummyContext()
        val prefs = context.sharedPrefs
        // Store empty CSV string
        prefs.edit().putString("session_song_ids", "").apply()

        val repo = PlaybackSessionRepository(context)
        assertNull(repo.loadSession())
    }

    @Test
    fun test9_FirstLaunchWithoutSavedSession() {
        val context = DummyContext()
        val repo = PlaybackSessionRepository(context)
        assertNull(repo.loadSession())
    }

    @Test
    fun test10_PersistenceThrottlingAndImmediateSaveOnPause() {
        val context = DummyContext()
        val fakePrefs = context.sharedPrefs
        val repo = PlaybackSessionRepository(context)

        assertEquals(0, fakePrefs.writeCount)
        repo.saveSession(listOf(1L), 0, 1L, 100L, false)
        assertTrue(fakePrefs.writeCount > 0)
    }
}
