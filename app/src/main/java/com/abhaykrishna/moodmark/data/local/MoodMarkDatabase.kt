package com.abhaykrishna.moodmark.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MomentEntity::class,
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        ListeningHistoryEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class MoodMarkDatabase : RoomDatabase() {

    abstract fun momentDao(): MomentDao

    abstract fun favoriteDao(): FavoriteDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun historyDao(): HistoryDao

    companion object {

        @Volatile
        private var INSTANCE: MoodMarkDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_playlist_songs_playlistId_songId 
                    ON playlist_songs(playlistId, songId)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                    CREATE INDEX IF NOT EXISTS index_listening_history_songId 
                    ON listening_history(songId)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_listening_history_playedAt 
                    ON listening_history(playedAt)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlist_songs ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE playlist_songs 
                    SET sortOrder = (
                        SELECT COUNT(*) FROM playlist_songs AS p2 
                        WHERE p2.playlistId = playlist_songs.playlistId 
                        AND (p2.addedAt > playlist_songs.addedAt OR (p2.addedAt = playlist_songs.addedAt AND p2.id >= playlist_songs.id))
                    ) - 1
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE moments ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE moments ADD COLUMN relinkedUri TEXT")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE moments ADD COLUMN moodTag TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): MoodMarkDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MoodMarkDatabase::class.java,
                    "moodmark_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}
