package com.abhaykrishna.moodmark.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(playlists: List<PlaylistEntity>)

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun getAllPlaylistsList(): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    suspend fun getPlaylistById(playlistId: Long): PlaylistEntity?

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAt DESC")
    fun getSongsForPlaylist(playlistId: Long): Flow<List<PlaylistSongEntity>>

    @Query("SELECT * FROM playlist_songs ORDER BY sortOrder ASC, addedAt DESC")
    suspend fun getAllPlaylistSongsList(): List<PlaylistSongEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylist(song: PlaylistSongEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSongs(songs: List<PlaylistSongEntity>)

    @Transaction
    suspend fun addSongToPlaylistAtomic(playlistId: Long, entry: PlaylistSongEntity): Long {
        val playlist = getPlaylistById(playlistId) ?: throw IllegalArgumentException("Playlist with id $playlistId does not exist.")
        val maxOrder = getMaxSortOrder(playlist.id) ?: -1
        val updatedEntry = entry.copy(playlistId = playlist.id, sortOrder = maxOrder + 1)
        return addSongToPlaylist(updatedEntry)
    }

    @Transaction
    suspend fun addSongsToPlaylistAtomic(playlistId: Long, entries: List<PlaylistSongEntity>) {
        val playlist = getPlaylistById(playlistId) ?: throw IllegalArgumentException("Playlist with id $playlistId does not exist.")
        var maxOrder = getMaxSortOrder(playlist.id) ?: -1
        val updatedEntries = entries.map { entry ->
            maxOrder++
            entry.copy(playlistId = playlist.id, sortOrder = maxOrder)
        }
        insertPlaylistSongs(updatedEntries)
    }

    @Query("SELECT MAX(sortOrder) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: Long): Int?

    @Query("UPDATE playlist_songs SET sortOrder = :sortOrder WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun updateSongOrder(playlistId: Long, songId: Long, sortOrder: Int)

    @Transaction
    suspend fun updateSongOrders(playlistId: Long, songOrders: List<Pair<Long, Int>>) {
        for ((songId, order) in songOrders) {
            updateSongOrder(playlistId, songId, order)
        }
    }

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun deleteSongsForPlaylist(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistEntity(playlistId: Long)

    @Transaction
    suspend fun deletePlaylist(playlistId: Long) {
        deleteSongsForPlaylist(playlistId)
        deletePlaylistEntity(playlistId)
    }

    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()

    @Query("DELETE FROM playlist_songs")
    suspend fun deleteAllPlaylistSongs()

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun updatePlaylistName(playlistId: Long, newName: String)

    @Query("SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getSongCountForPlaylist(playlistId: Long): Int
}
