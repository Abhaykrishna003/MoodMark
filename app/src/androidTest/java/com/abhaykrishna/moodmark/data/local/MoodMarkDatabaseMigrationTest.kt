package com.abhaykrishna.moodmark.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MoodMarkDatabaseMigrationTest {

    @Test
    fun testMigration3To4() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration-test.db")
        if (dbFile.exists()) dbFile.delete()

        // Create v3 database
        val factory = FrameworkSQLiteOpenHelperFactory()
        val configV3 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS favorites (
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            addedAt INTEGER NOT NULL,
                            PRIMARY KEY(songId)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS moments (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            timestamp INTEGER NOT NULL,
                            note TEXT NOT NULL,
                            createdAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS playlists (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL,
                            createdAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS playlist_songs (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            playlistId INTEGER NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            duration INTEGER NOT NULL,
                            addedAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helperV3 = factory.create(configV3)
        val v3Db = helperV3.writableDatabase

        // Insert v3 test data
        v3Db.execSQL("INSERT INTO favorites (songId, songTitle, artist, albumId, songUri, addedAt) VALUES (1, 'Song A', 'Artist A', 10, 'uri:1', 100)")
        v3Db.execSQL("INSERT INTO moments (songId, songTitle, artist, albumId, songUri, timestamp, note, createdAt) VALUES (1, 'Song A', 'Artist A', 10, 'uri:1', 50, 'Note A', 100)")
        v3Db.execSQL("INSERT INTO playlists (id, name, createdAt) VALUES (1, 'Playlist A', 100)")
        v3Db.execSQL("INSERT INTO playlist_songs (id, playlistId, songId, songTitle, artist, albumId, songUri, duration, addedAt) VALUES (1, 1, 1, 'Song A', 'Artist A', 10, 'uri:1', 200, 100)")
        v3Db.close()

        // Migrate v3 to v4 using MoodMarkDatabase.MIGRATION_3_4
        val configV4 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    if (oldVersion == 3 && newVersion == 4) {
                        MoodMarkDatabase.MIGRATION_3_4.migrate(db)
                    }
                }
            })
            .build()

        val helperV4 = factory.create(configV4)
        val migratedDb = helperV4.writableDatabase

        // Verify existing tables and data remain intact
        val favCursor = migratedDb.query("SELECT * FROM favorites WHERE songId = 1")
        assertTrue(favCursor.moveToFirst())
        assertEquals("Song A", favCursor.getString(favCursor.getColumnIndexOrThrow("songTitle")))
        favCursor.close()

        val momentCursor = migratedDb.query("SELECT * FROM moments WHERE songId = 1")
        assertTrue(momentCursor.moveToFirst())
        assertEquals("Note A", momentCursor.getString(momentCursor.getColumnIndexOrThrow("note")))
        momentCursor.close()

        val playlistCursor = migratedDb.query("SELECT * FROM playlists WHERE id = 1")
        assertTrue(playlistCursor.moveToFirst())
        assertEquals("Playlist A", playlistCursor.getString(playlistCursor.getColumnIndexOrThrow("name")))
        playlistCursor.close()

        val playlistSongCursor = migratedDb.query("SELECT * FROM playlist_songs WHERE playlistId = 1")
        assertTrue(playlistSongCursor.moveToFirst())
        assertEquals("Song A", playlistSongCursor.getString(playlistSongCursor.getColumnIndexOrThrow("songTitle")))
        playlistSongCursor.close()

        // Verify listening_history table is created and operational
        migratedDb.execSQL("INSERT INTO listening_history (songId, songTitle, artist, albumId, songUri, duration, playedAt, actualPlayTimeMs, completedPlay) VALUES (1, 'Song A', 'Artist A', 10, 'uri:1', 200, 500, 180, 1)")
        val historyCursor = migratedDb.query("SELECT * FROM listening_history WHERE songId = 1")
        assertTrue(historyCursor.moveToFirst())
        assertEquals(180L, historyCursor.getLong(historyCursor.getColumnIndexOrThrow("actualPlayTimeMs")))
        historyCursor.close()

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun testMigration4To5() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration-4-5-test.db")
        if (dbFile.exists()) dbFile.delete()

        val factory = FrameworkSQLiteOpenHelperFactory()
        val configV4 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS playlist_songs (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            playlistId INTEGER NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            duration INTEGER NOT NULL,
                            addedAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helperV4 = factory.create(configV4)
        val v4Db = helperV4.writableDatabase
        v4Db.execSQL("INSERT INTO playlist_songs (id, playlistId, songId, songTitle, artist, albumId, songUri, duration, addedAt) VALUES (1, 1, 101, 'Song 1', 'Artist', 1, 'uri:1', 100, 1000)")
        v4Db.execSQL("INSERT INTO playlist_songs (id, playlistId, songId, songTitle, artist, albumId, songUri, duration, addedAt) VALUES (2, 1, 102, 'Song 2', 'Artist', 1, 'uri:2', 100, 2000)")
        v4Db.close()

        val configV5 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    if (oldVersion == 4 && newVersion == 5) {
                        MoodMarkDatabase.MIGRATION_4_5.migrate(db)
                    }
                }
            })
            .build()

        val helperV5 = factory.create(configV5)
        val migratedDb = helperV5.writableDatabase

        val cursor = migratedDb.query("SELECT sortOrder FROM playlist_songs WHERE songId = 101")
        assertTrue(cursor.moveToFirst())
        val sortOrder = cursor.getInt(0)
        assertTrue(sortOrder >= 0)
        cursor.close()

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun testMigration5To6() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration-5-6-test.db")
        if (dbFile.exists()) dbFile.delete()

        val factory = FrameworkSQLiteOpenHelperFactory()
        val configV5 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS moments (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            position INTEGER NOT NULL,
                            createdAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helperV5 = factory.create(configV5)
        val v5Db = helperV5.writableDatabase
        v5Db.execSQL("INSERT INTO moments (id, songId, songTitle, artist, albumId, songUri, position, createdAt) VALUES (1, 101, 'Moment 1', 'Artist', 1, 'uri:1', 5000, 1000)")
        v5Db.close()

        val configV6 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    if (oldVersion == 5 && newVersion == 6) {
                        MoodMarkDatabase.MIGRATION_5_6.migrate(db)
                    }
                }
            })
            .build()

        val helperV6 = factory.create(configV6)
        val migratedDb = helperV6.writableDatabase

        val cursor = migratedDb.query("SELECT note FROM moments WHERE songId = 101")
        assertTrue(cursor.moveToFirst())
        val note = cursor.getString(0)
        assertEquals("", note)
        cursor.close()

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun testMigration6To7() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration-6-7-test.db")
        if (dbFile.exists()) dbFile.delete()

        val factory = FrameworkSQLiteOpenHelperFactory()
        val configV6 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS moments (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            position INTEGER NOT NULL,
                            createdAt INTEGER NOT NULL,
                            note TEXT NOT NULL DEFAULT ''
                        )
                        """.trimIndent()
                    )
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helperV6 = factory.create(configV6)
        val v6Db = helperV6.writableDatabase
        v6Db.execSQL("INSERT INTO moments (id, songId, songTitle, artist, albumId, songUri, position, createdAt, note) VALUES (1, 101, 'Moment 1', 'Artist 1', 1, 'uri:1', 5000, 1000, 'Note 1')")
        v6Db.execSQL("INSERT INTO moments (id, songId, songTitle, artist, albumId, songUri, position, createdAt, note) VALUES (2, 102, 'Moment 2', 'Artist 2', 2, 'uri:2', 8000, 2000, 'Note 2')")
        v6Db.close()

        val configV7 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    if (oldVersion == 6 && newVersion == 7) {
                        MoodMarkDatabase.MIGRATION_6_7.migrate(db)
                    }
                }
            })
            .build()

        val helperV7 = factory.create(configV7)
        val migratedDb = helperV7.writableDatabase

        val cursor = migratedDb.query("SELECT * FROM moments ORDER BY id ASC")
        assertTrue(cursor.moveToFirst())
        assertEquals(1L, cursor.getLong(cursor.getColumnIndexOrThrow("id")))
        assertEquals(101L, cursor.getLong(cursor.getColumnIndexOrThrow("songId")))
        assertEquals("Moment 1", cursor.getString(cursor.getColumnIndexOrThrow("songTitle")))
        assertEquals("Artist 1", cursor.getString(cursor.getColumnIndexOrThrow("artist")))
        assertEquals(1L, cursor.getLong(cursor.getColumnIndexOrThrow("albumId")))
        assertEquals("uri:1", cursor.getString(cursor.getColumnIndexOrThrow("songUri")))
        assertEquals(5000L, cursor.getLong(cursor.getColumnIndexOrThrow("position")))
        assertEquals(1000L, cursor.getLong(cursor.getColumnIndexOrThrow("createdAt")))
        assertEquals("Note 1", cursor.getString(cursor.getColumnIndexOrThrow("note")))
        assertTrue(cursor.isNull(cursor.getColumnIndexOrThrow("relinkedUri")))

        assertTrue(cursor.moveToNext())
        assertEquals(2L, cursor.getLong(cursor.getColumnIndexOrThrow("id")))
        assertEquals(102L, cursor.getLong(cursor.getColumnIndexOrThrow("songId")))
        assertEquals("Moment 2", cursor.getString(cursor.getColumnIndexOrThrow("songTitle")))
        assertEquals("Artist 2", cursor.getString(cursor.getColumnIndexOrThrow("artist")))
        assertEquals(2L, cursor.getLong(cursor.getColumnIndexOrThrow("albumId")))
        assertEquals("uri:2", cursor.getString(cursor.getColumnIndexOrThrow("songUri")))
        assertEquals(8000L, cursor.getLong(cursor.getColumnIndexOrThrow("position")))
        assertEquals(2000L, cursor.getLong(cursor.getColumnIndexOrThrow("createdAt")))
        assertEquals("Note 2", cursor.getString(cursor.getColumnIndexOrThrow("note")))
        assertTrue(cursor.isNull(cursor.getColumnIndexOrThrow("relinkedUri")))
        cursor.close()

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun testRoomMigrationBuilder6To8() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "room-migration-6-8.db")
        if (dbFile.exists()) dbFile.delete()

        // Create v6 db with complete realistic schema matching all entities
        val factory = FrameworkSQLiteOpenHelperFactory()
        val configV6 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS favorites (
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            addedAt INTEGER NOT NULL,
                            PRIMARY KEY(songId)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS moments (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            position INTEGER NOT NULL,
                            createdAt INTEGER NOT NULL,
                            note TEXT NOT NULL DEFAULT ''
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS playlists (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL,
                            createdAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS playlist_songs (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            playlistId INTEGER NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            duration INTEGER NOT NULL,
                            addedAt INTEGER NOT NULL,
                            sortOrder INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE UNIQUE INDEX IF NOT EXISTS index_playlist_songs_playlistId_songId 
                        ON playlist_songs(playlistId, songId)
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS listening_history (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            duration INTEGER NOT NULL,
                            playedAt INTEGER NOT NULL,
                            actualPlayTimeMs INTEGER NOT NULL,
                            completedPlay INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS index_listening_history_playedAt 
                        ON listening_history(playedAt)
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS index_listening_history_songId 
                        ON listening_history(songId)
                        """.trimIndent()
                    )
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helperV6 = factory.create(configV6)
        val v6Db = helperV6.writableDatabase
        v6Db.execSQL("INSERT INTO favorites (songId, songTitle, artist, albumId, songUri, addedAt) VALUES (1, 'Fav 1', 'Artist 1', 10, 'uri:fav1', 100)")
        v6Db.execSQL("INSERT INTO moments (id, songId, songTitle, artist, albumId, songUri, position, createdAt, note) VALUES (1, 101, 'Moment 1', 'Artist 1', 1, 'uri:1', 5000, 1000, 'Note 1')")
        v6Db.execSQL("INSERT INTO moments (id, songId, songTitle, artist, albumId, songUri, position, createdAt, note) VALUES (2, 102, 'Moment 2', 'Artist 2', 2, 'uri:2', 8000, 2000, 'Note 2')")
        v6Db.execSQL("INSERT INTO playlists (id, name, createdAt) VALUES (1, 'Playlist 1', 1000)")
        v6Db.execSQL("INSERT INTO playlist_songs (id, playlistId, songId, songTitle, artist, albumId, songUri, duration, addedAt, sortOrder) VALUES (1, 1, 101, 'Song 1', 'Artist 1', 1, 'uri:1', 200, 1000, 0)")
        v6Db.execSQL("INSERT INTO listening_history (songId, songTitle, artist, albumId, songUri, duration, playedAt, actualPlayTimeMs, completedPlay) VALUES (101, 'Song 1', 'Artist 1', 1, 'uri:1', 200, 1500, 180, 1)")
        v6Db.close()

        // Open using Room.databaseBuilder with complete migration path (MIGRATION_6_7 and MIGRATION_7_8) registered
        val db = Room.databaseBuilder(context, MoodMarkDatabase::class.java, dbFile.absolutePath)
            .addMigrations(MoodMarkDatabase.MIGRATION_6_7, MoodMarkDatabase.MIGRATION_7_8)
            .allowMainThreadQueries()
            .build()

        // Validate complete schema and data integrity, including default moodTag and intact notes / relinkedUri
        val moments = runBlocking { db.momentDao().getAllMomentsList() }
        assertEquals(2, moments.size)

        val m2 = moments.find { it.id == 2L }!!
        assertEquals(102L, m2.songId)
        assertEquals("Moment 2", m2.songTitle)
        assertEquals("Artist 2", m2.artist)
        assertEquals(2L, m2.albumId)
        assertEquals("uri:2", m2.songUri)
        assertEquals(8000L, m2.position)
        assertEquals(2000L, m2.createdAt)
        assertEquals("Note 2", m2.note)
        assertNull(m2.relinkedUri)
        assertEquals("", m2.moodTag)

        val m1 = moments.find { it.id == 1L }!!
        assertEquals(101L, m1.songId)
        assertEquals("Moment 1", m1.songTitle)
        assertEquals("Artist 1", m1.artist)
        assertEquals(1L, m1.albumId)
        assertEquals("uri:1", m1.songUri)
        assertEquals(5000L, m1.position)
        assertEquals(1000L, m1.createdAt)
        assertEquals("Note 1", m1.note)
        assertNull(m1.relinkedUri)
        assertEquals("", m1.moodTag)

        val favorites = runBlocking { db.favoriteDao().getAllFavoritesList() }
        assertEquals(1, favorites.size)
        assertEquals(1L, favorites[0].songId)

        val playlists = runBlocking { db.playlistDao().getAllPlaylistsList() }
        assertEquals(1, playlists.size)
        assertEquals("Playlist 1", playlists[0].name)

        db.close()
        dbFile.delete()
    }

    @Test
    fun testMigration7To8() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration-7-8-test.db")
        if (dbFile.exists()) dbFile.delete()

        val factory = FrameworkSQLiteOpenHelperFactory()
        val configV7 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS moments (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            songId INTEGER NOT NULL,
                            songTitle TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            songUri TEXT NOT NULL,
                            position INTEGER NOT NULL,
                            createdAt INTEGER NOT NULL,
                            note TEXT NOT NULL DEFAULT '',
                            relinkedUri TEXT
                        )
                        """.trimIndent()
                    )
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helperV7 = factory.create(configV7)
        val v7Db = helperV7.writableDatabase
        v7Db.execSQL("INSERT INTO moments (id, songId, songTitle, artist, albumId, songUri, position, createdAt, note, relinkedUri) VALUES (1, 101, 'Moment 1', 'Artist 1', 1, 'uri:1', 5000, 1000, 'Note 1', 'content://relinked/1')")
        v7Db.close()

        val configV8 = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    if (oldVersion == 7 && newVersion == 8) {
                        MoodMarkDatabase.MIGRATION_7_8.migrate(db)
                    }
                }
            })
            .build()

        val helperV8 = factory.create(configV8)
        val migratedDb = helperV8.writableDatabase

        val cursor = migratedDb.query("SELECT * FROM moments WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals("Note 1", cursor.getString(cursor.getColumnIndexOrThrow("note")))
        assertEquals("content://relinked/1", cursor.getString(cursor.getColumnIndexOrThrow("relinkedUri")))
        assertEquals("", cursor.getString(cursor.getColumnIndexOrThrow("moodTag")))
        cursor.close()

        migratedDb.close()
        dbFile.delete()
    }
}
