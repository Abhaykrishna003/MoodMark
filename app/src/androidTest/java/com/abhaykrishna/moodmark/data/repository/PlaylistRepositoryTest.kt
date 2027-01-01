package com.abhaykrishna.moodmark.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abhaykrishna.moodmark.data.local.*
import com.abhaykrishna.moodmark.data.model.Song
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: MoodMarkDatabase
    private lateinit var repository: PlaylistRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MoodMarkDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PlaylistRepository(database.playlistDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testDeletingPlaylistDeletesAssociatedSongsAndPreservesOtherPlaylists() = runBlocking {
        val p1Id = database.playlistDao().insertPlaylist(PlaylistEntity(name = "Playlist 1"))
        val p2Id = database.playlistDao().insertPlaylist(PlaylistEntity(name = "Playlist 2"))

        database.playlistDao().addSongToPlaylist(
            PlaylistSongEntity(playlistId = p1Id, songId = 1L, songTitle = "Song 1", artist = "Artist 1", albumId = 10L, songUri = "uri:1", duration = 200L)
        )
        database.playlistDao().addSongToPlaylist(
            PlaylistSongEntity(playlistId = p1Id, songId = 2L, songTitle = "Song 2", artist = "Artist 2", albumId = 10L, songUri = "uri:2", duration = 200L)
        )
        database.playlistDao().addSongToPlaylist(
            PlaylistSongEntity(playlistId = p2Id, songId = 3L, songTitle = "Song 3", artist = "Artist 3", albumId = 10L, songUri = "uri:3", duration = 200L)
        )

        assertEquals(2, database.playlistDao().getSongCountForPlaylist(p1Id))
        assertEquals(1, database.playlistDao().getSongCountForPlaylist(p2Id))

        // Delete playlist 1
        repository.deletePlaylist(p1Id)

        // Verify playlist 1 songs are deleted, playlist 2 songs remain
        assertEquals(0, database.playlistDao().getSongCountForPlaylist(p1Id))
        assertEquals(1, database.playlistDao().getSongCountForPlaylist(p2Id))
        val playlists = database.playlistDao().getAllPlaylistsList()
        assertEquals(1, playlists.size)
        assertEquals("Playlist 2", playlists[0].name)
    }

    @Test
    fun testDeletingNonexistentPlaylistIsSafe() = runBlocking {
        repository.deletePlaylist(999L)
        assertTrue(database.playlistDao().getAllPlaylistsList().isEmpty())
    }

    @Test
    fun testDeletingEmptyPlaylistIsSafe() = runBlocking {
        val pId = database.playlistDao().insertPlaylist(PlaylistEntity(name = "Empty"))
        assertEquals(0, database.playlistDao().getSongCountForPlaylist(pId))

        repository.deletePlaylist(pId)
        assertTrue(database.playlistDao().getAllPlaylistsList().isEmpty())
    }

    @Test
    fun testTransactionRollbackOnFailure() = runBlocking {
        val pId = database.playlistDao().insertPlaylist(PlaylistEntity(name = "Rollback Test"))
        database.playlistDao().addSongToPlaylist(
            PlaylistSongEntity(playlistId = pId, songId = 1L, songTitle = "Song 1", artist = "Artist", albumId = 10L, songUri = "uri:1", duration = 200L)
        )

        assertEquals(1, database.playlistDao().getSongCountForPlaylist(pId))
        assertEquals(1, database.playlistDao().getAllPlaylistsList().size)

        try {
            database.withTransaction {
                database.playlistDao().deleteSongsForPlaylist(pId)
                database.playlistDao().deletePlaylistEntity(pId)
                throw RuntimeException("Simulated mid-transaction failure")
            }
        } catch (_: RuntimeException) {
            // Expected
        }

        // Verify transaction rolled back: playlist and associated songs remain intact
        assertEquals(1, database.playlistDao().getSongCountForPlaylist(pId))
        assertEquals(1, database.playlistDao().getAllPlaylistsList().size)
    }

    @Test
    fun testAddSongToExistingPlaylistSucceeds() = runBlocking {
        val pId = repository.createPlaylist("My Playlist")
        val song = Song(id = 1L, title = "Test Song", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:1"))
        repository.addSongToPlaylist(pId, song)
        assertEquals(1, database.playlistDao().getSongCountForPlaylist(pId))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testAddSongToNonexistentPlaylistThrowsException() = runBlocking {
        val song = Song(id = 1L, title = "Test Song", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:1"))
        repository.addSongToPlaylist(999L, song)
    }

    @Test
    fun testAddSongsToExistingPlaylistSucceeds() = runBlocking {
        val pId = repository.createPlaylist("Bulk Playlist")
        val songs = listOf(
            Song(id = 1L, title = "Song 1", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:1")),
            Song(id = 2L, title = "Song 2", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:2"))
        )
        repository.addSongsToPlaylist(pId, songs)
        assertEquals(2, database.playlistDao().getSongCountForPlaylist(pId))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testAddSongsToNonexistentPlaylistThrowsException() = runBlocking {
        val songs = listOf(
            Song(id = 1L, title = "Song 1", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:1"))
        )
        repository.addSongsToPlaylist(999L, songs)
    }

    @Test
    fun testDuplicateSongHandlingIgnored() = runBlocking {
        val pId = repository.createPlaylist("Duplicate Test")
        val song = Song(id = 1L, title = "Test Song", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:1"))
        repository.addSongToPlaylist(pId, song)
        repository.addSongToPlaylist(pId, song) // duplicate insertion (OnConflictStrategy.IGNORE)
        assertEquals(1, database.playlistDao().getSongCountForPlaylist(pId))
    }

    @Test
    fun testBulkInsertionTransactionRollbackOnFailure() = runBlocking {
        val pId = repository.createPlaylist("Bulk Rollback Test")
        val song1 = Song(id = 1L, title = "Song 1", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:1"))
        repository.addSongToPlaylist(pId, song1)

        val initialSongs = database.playlistDao().getAllPlaylistSongsList()
        assertEquals(1, initialSongs.size)
        assertEquals(1L, initialSongs[0].songId)
        assertEquals("Song 1", initialSongs[0].songTitle)

        // Create test-only SQLite trigger on playlist_songs that allows songId = 2 but aborts on songId = 3
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER test_playlist_songs_rollback_trigger BEFORE INSERT ON playlist_songs
            WHEN NEW.songId = 3
            BEGIN
                SELECT RAISE(ABORT, 'Test bulk trigger rollback on songId 3');
            END;
            """.trimIndent()
        )

        val newSongs = listOf(
            Song(id = 2L, title = "Song 2", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:2")),
            Song(id = 3L, title = "Song 3", artist = "Artist", albumId = 10L, duration = 200L, uri = Uri.parse("uri:3"))
        )

        var failed = false
        try {
            repository.addSongsToPlaylist(pId, newSongs)
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Bulk insertion transaction should have failed and rolled back", failed)

        // Verify transaction rolled back completely:
        // 1. Original song remains with original details
        val remainingSongs = database.playlistDao().getAllPlaylistSongsList()
        assertEquals(1, remainingSongs.size)
        assertEquals(1L, remainingSongs[0].songId)
        assertEquals("Song 1", remainingSongs[0].songTitle)

        // 2. Neither new song remains after failure
        assertTrue(remainingSongs.none { it.songId == 2L || it.songId == 3L })

        // 3. Playlist still exists
        val playlists = database.playlistDao().getAllPlaylistsList()
        assertEquals(1, playlists.size)
        assertEquals(pId, playlists[0].id)
    }
}
