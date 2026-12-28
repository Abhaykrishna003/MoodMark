package com.abhaykrishna.moodmark.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abhaykrishna.moodmark.data.local.*
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BackupRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: MoodMarkDatabase
    private lateinit var backupRepository: BackupRepository
    private lateinit var tempFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MoodMarkDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        backupRepository = BackupRepository(
            database = database,
            momentDao = database.momentDao(),
            favoriteDao = database.favoriteDao(),
            playlistDao = database.playlistDao(),
            historyDao = database.historyDao()
        )

        tempFile = File.createTempFile("backup_test", ".json")
        tempFile.deleteOnExit()
    }

    @After
    fun tearDown() {
        database.close()
        if (tempFile.exists()) tempFile.delete()
    }

    @Test
    fun testExportAndRestoreAllDataAndPreserveOrder() = runBlocking {
        val uri = Uri.fromFile(tempFile)

        // Seed data
        database.momentDao().insertMoment(
            MomentEntity(songId = 1L, songTitle = "Song 1", artist = "Artist 1", albumId = 10L, songUri = "uri:1", position = 5000L, createdAt = 1000L, note = "Memorable moment", relinkedUri = "content://relinked/1")
        )
        database.favoriteDao().addFavorite(
            FavoriteEntity(songId = 1L, songTitle = "Song 1", artist = "Artist 1", albumId = 10L, songUri = "uri:1", addedAt = 1000L)
        )
        val playlistId = database.playlistDao().insertPlaylist(PlaylistEntity(id = 1L, name = "My Playlist", createdAt = 1000L))
        database.playlistDao().addSongToPlaylist(
            PlaylistSongEntity(playlistId = playlistId, songId = 1L, songTitle = "Song 1", artist = "Artist 1", albumId = 10L, songUri = "uri:1", duration = 200000L, addedAt = 1000L)
        )
        database.historyDao().insertHistory(
            ListeningHistoryEntity(songId = 1L, songTitle = "Song 1", artist = "Artist 1", albumId = 10L, songUri = "uri:1", duration = 200000L, playedAt = 1000L, actualPlayTimeMs = 190000L, completedPlay = true)
        )

        // Export
        val exportResult = backupRepository.exportBackup(context, uri)
        assertTrue(exportResult.isSuccess)

        // Clear DB
        database.momentDao().deleteAllMoments()
        database.favoriteDao().removeAllFavorites()
        database.playlistDao().deleteAllPlaylistSongs()
        database.playlistDao().deleteAllPlaylists()
        database.historyDao().clearHistory()

        // Restore
        val importResult = backupRepository.importBackup(context, uri)
        assertTrue(importResult.isSuccess)

        // Verify restored data
        val moments = database.momentDao().getAllMomentsList()
        assertEquals(1, moments.size)
        assertEquals("Song 1", moments[0].songTitle)
        assertEquals("Memorable moment", moments[0].note)
        assertEquals("content://relinked/1", moments[0].relinkedUri)

        val favorites = database.favoriteDao().getAllFavoritesList()
        assertEquals(1, favorites.size)
        assertEquals(1L, favorites[0].songId)

        val playlists = database.playlistDao().getAllPlaylistsList()
        assertEquals(1, playlists.size)
        assertEquals("My Playlist", playlists[0].name)

        val playlistSongs = database.playlistDao().getAllPlaylistSongsList()
        assertEquals(1, playlistSongs.size)

        val history = database.historyDao().getAllHistoryList()
        assertEquals(1, history.size)
        assertTrue(history[0].completedPlay)
    }

    @Test
    fun testImportOlderBackupWithoutNoteField() = runBlocking {
        val oldBackupJson = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Old Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(oldBackupJson)
        val uri = Uri.fromFile(tempFile)

        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isSuccess)

        val moments = database.momentDao().getAllMomentsList()
        assertEquals(1, moments.size)
        assertEquals("", moments[0].note)
        assertNull(moments[0].relinkedUri)
    }

    @Test
    fun testExportAndImportMomentWithRelinkedUri() = runBlocking {
        val uri = Uri.fromFile(tempFile)
        database.momentDao().insertMoment(
            MomentEntity(id = 50L, songId = 500L, songTitle = "Relinked Song", artist = "Artist", albumId = 5L, songUri = "uri:500", position = 3000L, createdAt = 1000L, note = "Note", relinkedUri = "content://com.android.providers.media.documents/document/audio%3A123")
        )
        val exportResult = backupRepository.exportBackup(context, uri)
        assertTrue(exportResult.isSuccess)

        database.momentDao().deleteAllMoments()
        val importResult = backupRepository.importBackup(context, uri)
        assertTrue(importResult.isSuccess)

        val moments = database.momentDao().getAllMomentsList()
        assertEquals(1, moments.size)
        assertEquals("content://com.android.providers.media.documents/document/audio%3A123", moments[0].relinkedUri)
    }

    @Test
    fun testImportBackupWithJsonNullRelinkedUri() = runBlocking {
        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"relinkedUri\": null}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isSuccess)

        val moments = database.momentDao().getAllMomentsList()
        assertEquals(1, moments.size)
        assertNull(moments[0].relinkedUri)
    }

    @Test
    fun testImportMalformedRelinkedUriRejected() = runBlocking {
        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"relinkedUri\": 12345}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)
    }

    @Test
    fun testEmptyDatabaseBackup() = runBlocking {
        val uri = Uri.fromFile(tempFile)
        val exportResult = backupRepository.exportBackup(context, uri)
        assertTrue(exportResult.isSuccess)

        val importResult = backupRepository.importBackup(context, uri)
        assertTrue(importResult.isSuccess)

        assertTrue(database.momentDao().getAllMomentsList().isEmpty())
        assertTrue(database.favoriteDao().getAllFavoritesList().isEmpty())
        assertTrue(database.playlistDao().getAllPlaylistsList().isEmpty())
        assertTrue(database.historyDao().getAllHistoryList().isEmpty())
    }

    @Test
    fun testInvalidJsonRejection() = runBlocking {
        tempFile.writeText("Not a valid json string {missing closing")
        val uri = Uri.fromFile(tempFile)

        database.favoriteDao().addFavorite(
            FavoriteEntity(songId = 99L, songTitle = "Original", artist = "Artist", albumId = 1L, songUri = "uri:99")
        )

        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)

        val favs = database.favoriteDao().getAllFavoritesList()
        assertEquals(1, favs.size)
        assertEquals(99L, favs[0].songId)
    }

    @Test
    fun testUnsupportedVersionRejection() = runBlocking {
        tempFile.writeText("{\"formatVersion\": 99, \"moments\":[], \"favorites\":[], \"playlists\":[], \"playlistSongs\":[], \"listeningHistory\":[]}")
        val uri = Uri.fromFile(tempFile)

        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)
    }

    @Test
    fun testMissingFieldsRejection() = runBlocking {
        tempFile.writeText("{\"formatVersion\": 1, \"moments\":[]}")
        val uri = Uri.fromFile(tempFile)

        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)
    }

    @Test
    fun testFormatVersionStringBooleanIntOverflowAndFractionalRejected() = runBlocking {
        val invalidVersions = listOf("\"1\"", "true", "2147483648", "1.5")
        for (v in invalidVersions) {
            tempFile.writeText("{\"formatVersion\": $v, \"moments\":[], \"favorites\":[], \"playlists\":[], \"playlistSongs\":[], \"listeningHistory\":[]}")
            val uri = Uri.fromFile(tempFile)
            val result = backupRepository.importBackup(context, uri)
            assertTrue("Expected failure for formatVersion: $v", result.isFailure)
        }
    }

    @Test
    fun testDecimalFormIntegerRejected() = runBlocking {
        val backupJson = "{\"formatVersion\": 1, \"moments\": [{\"id\": 2.0, \"songId\": 200, \"songTitle\": \"Moment\", \"artist\": \"Artist\", \"albumId\": 2, \"songUri\": \"uri:200\", \"position\": 2000, \"createdAt\": 1000}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(backupJson)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)
    }

    @Test
    fun testLongOverflowAndUnderflowRejected() = runBlocking {
        // Long overflow using unquoted numeric token beyond Long.MAX_VALUE
        val overflowJson = "{\"formatVersion\": 1, \"moments\": [{\"id\": 99999999999999999999999999999, \"songId\": 200, \"songTitle\": \"Moment\", \"artist\": \"Artist\", \"albumId\": 2, \"songUri\": \"uri:200\", \"position\": 2000, \"createdAt\": 1000}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(overflowJson)
        var uri = Uri.fromFile(tempFile)
        var result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)

        // Long underflow using unquoted numeric token below Long.MIN_VALUE
        val underflowJson = "{\"formatVersion\": 1, \"moments\": [{\"id\": -99999999999999999999999999999, \"songId\": 200, \"songTitle\": \"Moment\", \"artist\": \"Artist\", \"albumId\": 2, \"songUri\": \"uri:200\", \"position\": 2000, \"createdAt\": 1000}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(underflowJson)
        uri = Uri.fromFile(tempFile)
        result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)
    }

    @Test
    fun testTransactionRollbackOnTriggerFailure() = runBlocking {
        // 1. Seed identifiable original records in ALL FIVE collections
        val origMoment = MomentEntity(id = 10L, songId = 100L, songTitle = "Original Moment", artist = "Artist", albumId = 1L, songUri = "uri:100", position = 1000L, createdAt = 1000L, note = "Original Note", relinkedUri = "content://relinked/orig")
        val origFavorite = FavoriteEntity(songId = 100L, songTitle = "Original Fav", artist = "Artist", albumId = 1L, songUri = "uri:100", addedAt = 1000L)
        val origPlaylist = PlaylistEntity(id = 10L, name = "Original Playlist", createdAt = 1000L)
        val origPlaylistSong = PlaylistSongEntity(id = 10L, playlistId = 10L, songId = 100L, songTitle = "Original Song", artist = "Artist", albumId = 1L, songUri = "uri:100", duration = 200000L, addedAt = 1000L)
        val origHistory = ListeningHistoryEntity(id = 10L, songId = 100L, songTitle = "Original History", artist = "Artist", albumId = 1L, songUri = "uri:100", duration = 200000L, playedAt = 1000L, actualPlayTimeMs = 150000L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFavorite)
        database.playlistDao().insertPlaylist(origPlaylist)
        database.playlistDao().addSongToPlaylist(origPlaylistSong)
        database.historyDao().insertHistory(origHistory)

        // 2. Create the test-only SQLite trigger on 'moments' that aborts insertion
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER test_rollback_trigger BEFORE INSERT ON moments
            BEGIN
                SELECT RAISE(ABORT, 'Test trigger rollback');
            END;
            """.trimIndent()
        )

        // 3. Prepare backup payload where playlists insert successfully BEFORE moments fail
        val backupJson = JSONObject().apply {
            put("formatVersion", 1)
            put("appVersion", "1.0")
            put("createdAt", System.currentTimeMillis())
            put("playlists", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", 20L)
                    put("name", "New Playlist")
                    put("createdAt", System.currentTimeMillis())
                })
            })
            put("playlistSongs", JSONArray())
            put("favorites", JSONArray())
            put("listeningHistory", JSONArray())
            put("moments", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", 20L)
                    put("songId", 200L)
                    put("songTitle", "New Moment")
                    put("artist", "New Artist")
                    put("albumId", 2L)
                    put("songUri", "uri:200")
                    put("position", 2000L)
                    put("createdAt", System.currentTimeMillis())
                    put("note", "New Note")
                    put("relinkedUri", "content://relinked/new")
                })
            })
        }

        tempFile.writeText(backupJson.toString())
        val uri = Uri.fromFile(tempFile)

        // 4. Import should fail and trigger atomic transaction rollback
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)

        // 5. Compare complete original entity records across all five collections before and after failed restore
        val moments = database.momentDao().getAllMomentsList()
        assertEquals(1, moments.size)
        assertEquals(origMoment, moments[0])

        val favorites = database.favoriteDao().getAllFavoritesList()
        assertEquals(1, favorites.size)
        assertEquals(origFavorite, favorites[0])

        val playlists = database.playlistDao().getAllPlaylistsList()
        assertEquals(1, playlists.size)
        assertEquals(origPlaylist, playlists[0])

        val playlistSongs = database.playlistDao().getAllPlaylistSongsList()
        assertEquals(1, playlistSongs.size)
        assertEquals(origPlaylistSong, playlistSongs[0])

        val history = database.historyDao().getAllHistoryList()
        assertEquals(1, history.size)
        assertEquals(origHistory, history[0])
    }
}
