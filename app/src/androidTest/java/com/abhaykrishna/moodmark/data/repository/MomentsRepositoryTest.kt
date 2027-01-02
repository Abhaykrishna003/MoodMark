package com.abhaykrishna.moodmark.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abhaykrishna.moodmark.data.local.MoodMarkDatabase
import com.abhaykrishna.moodmark.data.local.MomentEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MomentsRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: MoodMarkDatabase
    private lateinit var repository: MomentsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MoodMarkDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MomentsRepository(database.momentDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testSaveEditClearAndEmptyNote() = runBlocking {
        val moment = MomentEntity(
            songId = 10L,
            songTitle = "Test Song",
            artist = "Test Artist",
            albumId = 100L,
            songUri = "content://media/10",
            position = 15000L,
            note = ""
        )
        database.momentDao().insertMoment(moment)
        val savedMoments = repository.getAllMoments().first()
        assertEquals(1, savedMoments.size)
        val saved = savedMoments[0]
        assertEquals("", saved.note)

        // 1. Save / Edit a note
        repository.updateMomentNote(saved, "Reminds me of summer days.")
        var updatedMoments = repository.getAllMoments().first()
        assertEquals("Reminds me of summer days.", updatedMoments[0].note)

        // 2. Edit existing note
        repository.updateMomentNote(updatedMoments[0], "Updated memory note.")
        updatedMoments = repository.getAllMoments().first()
        assertEquals("Updated memory note.", updatedMoments[0].note)

        // 3. Save an empty note
        repository.updateMomentNote(updatedMoments[0], "")
        updatedMoments = repository.getAllMoments().first()
        assertEquals("", updatedMoments[0].note)

        // 4. Clear a note
        repository.updateMomentNote(updatedMoments[0], "Note to clear")
        repository.updateMomentNote(updatedMoments[0], "")
        updatedMoments = repository.getAllMoments().first()
        assertEquals("", updatedMoments[0].note)
        // Verify moment itself is not deleted
        assertEquals(1, updatedMoments.size)
    }

    @Test
    fun testUpdateAndClearRelinkedUri() = runBlocking {
        val moment = MomentEntity(
            songId = 20L,
            songTitle = "Relink Song",
            artist = "Relink Artist",
            albumId = 200L,
            songUri = "content://media/20",
            position = 10000L,
            createdAt = 5000L,
            note = "Important Note",
            relinkedUri = null
        )
        database.momentDao().insertMoment(moment)
        var savedMoments = repository.getAllMoments().first()
        assertEquals(1, savedMoments.size)
        val saved = savedMoments[0]

        // 1. Confirm relinkedUri is null initially and all original fields & note are preserved
        assertNull(saved.relinkedUri)
        assertEquals(saved.id, saved.id)
        assertEquals(20L, saved.songId)
        assertEquals("Relink Song", saved.songTitle)
        assertEquals("Relink Artist", saved.artist)
        assertEquals(200L, saved.albumId)
        assertEquals("content://media/20", saved.songUri)
        assertEquals(10000L, saved.position)
        assertEquals(5000L, saved.createdAt)
        assertEquals("Important Note", saved.note)

        // 2. Update relinkedUri and verify persistence and preservation of every original field
        repository.updateMomentRelink(saved, "content://com.android.providers.media.documents/document/audio%3A456")
        savedMoments = repository.getAllMoments().first()
        val relinked = savedMoments[0]
        assertEquals("content://com.android.providers.media.documents/document/audio%3A456", relinked.relinkedUri)
        assertEquals(saved.id, relinked.id)
        assertEquals(20L, relinked.songId)
        assertEquals("Relink Song", relinked.songTitle)
        assertEquals("Relink Artist", relinked.artist)
        assertEquals(200L, relinked.albumId)
        assertEquals("content://media/20", relinked.songUri)
        assertEquals(10000L, relinked.position)
        assertEquals(5000L, relinked.createdAt)
        assertEquals("Important Note", relinked.note)

        // 3. Clear relinkedUri and verify it becomes null and every original field & note remains unchanged
        repository.updateMomentRelink(relinked, null)
        savedMoments = repository.getAllMoments().first()
        val cleared = savedMoments[0]
        assertNull(cleared.relinkedUri)
        assertEquals(saved.id, cleared.id)
        assertEquals(20L, cleared.songId)
        assertEquals("Relink Song", cleared.songTitle)
        assertEquals("Relink Artist", cleared.artist)
        assertEquals(200L, cleared.albumId)
        assertEquals("content://media/20", cleared.songUri)
        assertEquals(10000L, cleared.position)
        assertEquals(5000L, cleared.createdAt)
        assertEquals("Important Note", cleared.note)
    }

    @Test
    fun testUpdateAndClearMoodTag() = runBlocking {
        val moment = MomentEntity(
            songId = 30L,
            songTitle = "Mood Song",
            artist = "Artist",
            albumId = 300L,
            songUri = "content://media/30",
            position = 2000L,
            createdAt = 1000L,
            note = "Test Note",
            relinkedUri = "content://relinked/30",
            moodTag = ""
        )
        database.momentDao().insertMoment(moment)
        var savedMoments = repository.getAllMoments().first()
        val saved = savedMoments[0]

        assertEquals("", saved.moodTag)
        assertEquals("Test Note", saved.note)
        assertEquals("content://relinked/30", saved.relinkedUri)

        // 1. Update moodTag and verify preservation of note and relinkedUri
        repository.updateMomentMood(saved, "Lifts Me")
        savedMoments = repository.getAllMoments().first()
        val updated = savedMoments[0]
        assertEquals("Lifts Me", updated.moodTag)
        assertEquals("Test Note", updated.note)
        assertEquals("content://relinked/30", updated.relinkedUri)

        // 2. Clear moodTag (set to "") and verify
        repository.updateMomentMood(updated, "")
        savedMoments = repository.getAllMoments().first()
        val cleared = savedMoments[0]
        assertEquals("", cleared.moodTag)
        assertEquals("Test Note", cleared.note)
        assertEquals("content://relinked/30", cleared.relinkedUri)
    }
}
