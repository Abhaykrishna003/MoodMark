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
            MomentEntity(songId = 1L, songTitle = "Song 1", artist = "Artist 1", albumId = 10L, songUri = "uri:1", position = 5000L, createdAt = 1000L, note = "Memorable moment", relinkedUri = "content://relinked/1", moodTag = "Lifts Me")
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
        assertEquals("Lifts Me", moments[0].moodTag)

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
        assertEquals("", moments[0].moodTag)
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
        assertEquals("", moments[0].moodTag)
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
        val overflowJson = "{\"formatVersion\": 1, \"moments\": [{\"id\": 99999999999999999999999999999, \"songId\": 200, \"songTitle\": \"Moment\", \"artist\": \"Artist\", \"albumId\": 2, \"songUri\": \"uri:200\", \"position\": 2000, \"createdAt\": 1000}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(overflowJson)
        var uri = Uri.fromFile(tempFile)
        var result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)

        val underflowJson = "{\"formatVersion\": 1, \"moments\": [{\"id\": -99999999999999999999999999999, \"songId\": 200, \"songTitle\": \"Moment\", \"artist\": \"Artist\", \"albumId\": 2, \"songUri\": \"uri:200\", \"position\": 2000, \"createdAt\": 1000}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(underflowJson)
        uri = Uri.fromFile(tempFile)
        result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)
    }

    @Test
    fun testTransactionRollbackOnTriggerFailure() = runBlocking {
        val origMoment = MomentEntity(id = 10L, songId = 100L, songTitle = "Original Moment", artist = "Artist", albumId = 1L, songUri = "uri:100", position = 1000L, createdAt = 1000L, note = "Original Note", relinkedUri = "content://relinked/orig", moodTag = "Lifts Me")
        val origFavorite = FavoriteEntity(songId = 100L, songTitle = "Original Fav", artist = "Artist", albumId = 1L, songUri = "uri:100", addedAt = 1000L)
        val origPlaylist = PlaylistEntity(id = 10L, name = "Original Playlist", createdAt = 1000L)
        val origPlaylistSong = PlaylistSongEntity(id = 10L, playlistId = 10L, songId = 100L, songTitle = "Original Song", artist = "Artist", albumId = 1L, songUri = "uri:100", duration = 200000L, addedAt = 1000L)
        val origHistory = ListeningHistoryEntity(id = 10L, songId = 100L, songTitle = "Original History", artist = "Artist", albumId = 1L, songUri = "uri:100", duration = 200000L, playedAt = 1000L, actualPlayTimeMs = 150000L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFavorite)
        database.playlistDao().insertPlaylist(origPlaylist)
        database.playlistDao().addSongToPlaylist(origPlaylistSong)
        database.historyDao().insertHistory(origHistory)

        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER test_rollback_trigger BEFORE INSERT ON moments
            BEGIN
                SELECT RAISE(ABORT, 'Test trigger rollback');
            END;
            """.trimIndent()
        )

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
                    put("moodTag", "Calms Me")
                })
            })
        }

        tempFile.writeText(backupJson.toString())
        val uri = Uri.fromFile(tempFile)

        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)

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

    @Test
    fun testImportValidMoodTagLiftsMe() = runBlocking {
        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"moodTag\": \"Lifts Me\"}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isSuccess)
        assertEquals("Lifts Me", database.momentDao().getAllMomentsList()[0].moodTag)
    }

    @Test
    fun testImportValidMoodTagCalmsMe() = runBlocking {
        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"moodTag\": \"Calms Me\"}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isSuccess)
        assertEquals("Calms Me", database.momentDao().getAllMomentsList()[0].moodTag)
    }

    @Test
    fun testImportEmptyMoodTag() = runBlocking {
        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"moodTag\": \"\"}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isSuccess)
        assertEquals("", database.momentDao().getAllMomentsList()[0].moodTag)
    }

    @Test
    fun testImportMissingMoodTagDefaultsToEmpty() = runBlocking {
        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\"}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isSuccess)
        assertEquals("", database.momentDao().getAllMomentsList()[0].moodTag)
    }

    @Test
    fun testImportJsonNullMoodTagDefaultsToEmpty() = runBlocking {
        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 1, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"moodTag\": null}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isSuccess)
        assertEquals("", database.momentDao().getAllMomentsList()[0].moodTag)
    }

    @Test
    fun testImportInvalidStringMoodTagRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "", moodTag = "")
        database.momentDao().insertMoment(origMoment)
        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 2, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"moodTag\": \"Excited\"}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }

    @Test
    fun testImportNonStringMoodTagRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "", moodTag = "")
        database.momentDao().insertMoment(origMoment)
        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = "{\"formatVersion\": 1, \"appVersion\": \"1.0\", \"createdAt\": 1000, \"moments\": [{\"id\": 2, \"songId\": 10, \"songTitle\": \"Song\", \"artist\": \"Artist\", \"albumId\": 5, \"songUri\": \"uri:10\", \"position\": 1000, \"createdAt\": 1000, \"note\": \"\", \"moodTag\": 12345}], \"favorites\": [], \"playlists\": [], \"playlistSongs\": [], \"listeningHistory\": []}"
        tempFile.writeText(json)
        val uri = Uri.fromFile(tempFile)
        val result = backupRepository.importBackup(context, uri)
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }

    @Test
    fun testImportDuplicateMomentIdRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "")
        val origFav = FavoriteEntity(songId = 100L, songTitle = "F1", artist = "A", albumId = 1L, songUri = "uri:1", addedAt = 1000L)
        val origPl = PlaylistEntity(id = 1L, name = "P1", createdAt = 1000L)
        val origPlSong = PlaylistSongEntity(id = 1L, playlistId = 1L, songId = 100L, songTitle = "S1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, addedAt = 1000L)
        val origHist = ListeningHistoryEntity(id = 1L, songId = 100L, songTitle = "H1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, playedAt = 1000L, actualPlayTimeMs = 100L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFav)
        database.playlistDao().insertPlaylist(origPl)
        database.playlistDao().addSongToPlaylist(origPlSong)
        database.historyDao().insertHistory(origHist)

        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = JSONObject().apply {
            put("formatVersion", 1)
            put("appVersion", "1.0")
            put("createdAt", System.currentTimeMillis())
            put("moments", JSONArray().apply {
                put(JSONObject().apply { put("id", 99L); put("songId", 1L); put("songTitle", "Mom 1"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:1"); put("position", 100L); put("createdAt", 100L); put("note", "") })
                put(JSONObject().apply { put("id", 99L); put("songId", 2L); put("songTitle", "Mom 2"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:2"); put("position", 100L); put("createdAt", 100L); put("note", "") })
            })
            put("favorites", JSONArray())
            put("playlists", JSONArray())
            put("playlistSongs", JSONArray())
            put("listeningHistory", JSONArray())
        }
        tempFile.writeText(json.toString())
        val result = backupRepository.importBackup(context, Uri.fromFile(tempFile))
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }

    @Test
    fun testImportDuplicateFavoriteSongIdRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "")
        val origFav = FavoriteEntity(songId = 100L, songTitle = "F1", artist = "A", albumId = 1L, songUri = "uri:1", addedAt = 1000L)
        val origPl = PlaylistEntity(id = 1L, name = "P1", createdAt = 1000L)
        val origPlSong = PlaylistSongEntity(id = 1L, playlistId = 1L, songId = 100L, songTitle = "S1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, addedAt = 1000L)
        val origHist = ListeningHistoryEntity(id = 1L, songId = 100L, songTitle = "H1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, playedAt = 1000L, actualPlayTimeMs = 100L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFav)
        database.playlistDao().insertPlaylist(origPl)
        database.playlistDao().addSongToPlaylist(origPlSong)
        database.historyDao().insertHistory(origHist)

        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = JSONObject().apply {
            put("formatVersion", 1)
            put("appVersion", "1.0")
            put("createdAt", System.currentTimeMillis())
            put("moments", JSONArray())
            put("favorites", JSONArray().apply {
                put(JSONObject().apply { put("songId", 99L); put("songTitle", "Fav 1"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:1"); put("addedAt", 100L) })
                put(JSONObject().apply { put("songId", 99L); put("songTitle", "Fav 2"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:2"); put("addedAt", 100L) })
            })
            put("playlists", JSONArray())
            put("playlistSongs", JSONArray())
            put("listeningHistory", JSONArray())
        }
        tempFile.writeText(json.toString())
        val result = backupRepository.importBackup(context, Uri.fromFile(tempFile))
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }

    @Test
    fun testImportDuplicatePlaylistIdRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "")
        val origFav = FavoriteEntity(songId = 100L, songTitle = "F1", artist = "A", albumId = 1L, songUri = "uri:1", addedAt = 1000L)
        val origPl = PlaylistEntity(id = 1L, name = "P1", createdAt = 1000L)
        val origPlSong = PlaylistSongEntity(id = 1L, playlistId = 1L, songId = 100L, songTitle = "S1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, addedAt = 1000L)
        val origHist = ListeningHistoryEntity(id = 1L, songId = 100L, songTitle = "H1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, playedAt = 1000L, actualPlayTimeMs = 100L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFav)
        database.playlistDao().insertPlaylist(origPl)
        database.playlistDao().addSongToPlaylist(origPlSong)
        database.historyDao().insertHistory(origHist)

        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = JSONObject().apply {
            put("formatVersion", 1)
            put("appVersion", "1.0")
            put("createdAt", System.currentTimeMillis())
            put("moments", JSONArray())
            put("favorites", JSONArray())
            put("playlists", JSONArray().apply {
                put(JSONObject().apply { put("id", 50L); put("name", "Pl 1"); put("createdAt", 100L) })
                put(JSONObject().apply { put("id", 50L); put("name", "Pl 2"); put("createdAt", 100L) })
            })
            put("playlistSongs", JSONArray())
            put("listeningHistory", JSONArray())
        }
        tempFile.writeText(json.toString())
        val result = backupRepository.importBackup(context, Uri.fromFile(tempFile))
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }

    @Test
    fun testImportDuplicatePlaylistSongIdRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "")
        val origFav = FavoriteEntity(songId = 100L, songTitle = "F1", artist = "A", albumId = 1L, songUri = "uri:1", addedAt = 1000L)
        val origPl = PlaylistEntity(id = 1L, name = "P1", createdAt = 1000L)
        val origPlSong = PlaylistSongEntity(id = 1L, playlistId = 1L, songId = 100L, songTitle = "S1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, addedAt = 1000L)
        val origHist = ListeningHistoryEntity(id = 1L, songId = 100L, songTitle = "H1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, playedAt = 1000L, actualPlayTimeMs = 100L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFav)
        database.playlistDao().insertPlaylist(origPl)
        database.playlistDao().addSongToPlaylist(origPlSong)
        database.historyDao().insertHistory(origHist)

        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = JSONObject().apply {
            put("formatVersion", 1)
            put("appVersion", "1.0")
            put("createdAt", System.currentTimeMillis())
            put("moments", JSONArray())
            put("favorites", JSONArray())
            put("playlists", JSONArray().apply {
                put(JSONObject().apply { put("id", 1L); put("name", "Pl 1"); put("createdAt", 100L) })
            })
            put("playlistSongs", JSONArray().apply {
                put(JSONObject().apply { put("id", 77L); put("playlistId", 1L); put("songId", 10L); put("songTitle", "S1"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:1"); put("duration", 100L); put("addedAt", 100L); put("sortOrder", 0) })
                put(JSONObject().apply { put("id", 77L); put("playlistId", 1L); put("songId", 11L); put("songTitle", "S2"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:2"); put("duration", 100L); put("addedAt", 100L); put("sortOrder", 1) })
            })
            put("listeningHistory", JSONArray())
        }
        tempFile.writeText(json.toString())
        val result = backupRepository.importBackup(context, Uri.fromFile(tempFile))
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }

    @Test
    fun testImportDuplicatePlaylistSongPairRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "")
        val origFav = FavoriteEntity(songId = 100L, songTitle = "F1", artist = "A", albumId = 1L, songUri = "uri:1", addedAt = 1000L)
        val origPl = PlaylistEntity(id = 1L, name = "P1", createdAt = 1000L)
        val origPlSong = PlaylistSongEntity(id = 1L, playlistId = 1L, songId = 100L, songTitle = "S1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, addedAt = 1000L)
        val origHist = ListeningHistoryEntity(id = 1L, songId = 100L, songTitle = "H1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, playedAt = 1000L, actualPlayTimeMs = 100L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFav)
        database.playlistDao().insertPlaylist(origPl)
        database.playlistDao().addSongToPlaylist(origPlSong)
        database.historyDao().insertHistory(origHist)

        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = JSONObject().apply {
            put("formatVersion", 1)
            put("appVersion", "1.0")
            put("createdAt", System.currentTimeMillis())
            put("moments", JSONArray())
            put("favorites", JSONArray())
            put("playlists", JSONArray().apply {
                put(JSONObject().apply { put("id", 1L); put("name", "Pl 1"); put("createdAt", 100L) })
            })
            put("playlistSongs", JSONArray().apply {
                put(JSONObject().apply { put("id", 77L); put("playlistId", 1L); put("songId", 10L); put("songTitle", "S1"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:1"); put("duration", 100L); put("addedAt", 100L); put("sortOrder", 0) })
                put(JSONObject().apply { put("id", 78L); put("playlistId", 1L); put("songId", 10L); put("songTitle", "S1 dup"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:1"); put("duration", 100L); put("addedAt", 100L); put("sortOrder", 1) })
            })
            put("listeningHistory", JSONArray())
        }
        tempFile.writeText(json.toString())
        val result = backupRepository.importBackup(context, Uri.fromFile(tempFile))
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }

    @Test
    fun testImportDuplicateListeningHistoryIdRejected() = runBlocking {
        val origMoment = MomentEntity(id = 1L, songId = 100L, songTitle = "M1", artist = "A", albumId = 1L, songUri = "uri:1", position = 1000L, createdAt = 1000L, note = "")
        val origFav = FavoriteEntity(songId = 100L, songTitle = "F1", artist = "A", albumId = 1L, songUri = "uri:1", addedAt = 1000L)
        val origPl = PlaylistEntity(id = 1L, name = "P1", createdAt = 1000L)
        val origPlSong = PlaylistSongEntity(id = 1L, playlistId = 1L, songId = 100L, songTitle = "S1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, addedAt = 100L)
        val origHist = ListeningHistoryEntity(id = 1L, songId = 100L, songTitle = "H1", artist = "A", albumId = 1L, songUri = "uri:1", duration = 100L, playedAt = 1000L, actualPlayTimeMs = 100L, completedPlay = true)

        database.momentDao().insertMoment(origMoment)
        database.favoriteDao().addFavorite(origFav)
        database.playlistDao().insertPlaylist(origPl)
        database.playlistDao().addSongToPlaylist(origPlSong)
        database.historyDao().insertHistory(origHist)

        val origMomentsList = database.momentDao().getAllMomentsList()
        val origFavoritesList = database.favoriteDao().getAllFavoritesList()
        val origPlaylistsList = database.playlistDao().getAllPlaylistsList()
        val origPlaylistSongsList = database.playlistDao().getAllPlaylistSongsList()
        val origHistoryList = database.historyDao().getAllHistoryList()

        val json = JSONObject().apply {
            put("formatVersion", 1)
            put("appVersion", "1.0")
            put("createdAt", System.currentTimeMillis())
            put("moments", JSONArray())
            put("favorites", JSONArray())
            put("playlists", JSONArray())
            put("playlistSongs", JSONArray())
            put("listeningHistory", JSONArray().apply {
                put(JSONObject().apply { put("id", 88L); put("songId", 1L); put("songTitle", "H1"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:1"); put("duration", 100L); put("playedAt", 100L); put("actualPlayTimeMs", 100L); put("completedPlay", true) })
                put(JSONObject().apply { put("id", 88L); put("songId", 2L); put("songTitle", "H2"); put("artist", "Art"); put("albumId", 1L); put("songUri", "uri:2"); put("duration", 100L); put("playedAt", 100L); put("actualPlayTimeMs", 100L); put("completedPlay", true) })
            })
        }
        tempFile.writeText(json.toString())
        val result = backupRepository.importBackup(context, Uri.fromFile(tempFile))
        assertTrue(result.isFailure)

        assertEquals(origMomentsList, database.momentDao().getAllMomentsList())
        assertEquals(origFavoritesList, database.favoriteDao().getAllFavoritesList())
        assertEquals(origPlaylistsList, database.playlistDao().getAllPlaylistsList())
        assertEquals(origPlaylistSongsList, database.playlistDao().getAllPlaylistSongsList())
        assertEquals(origHistoryList, database.historyDao().getAllHistoryList())
    }
}
