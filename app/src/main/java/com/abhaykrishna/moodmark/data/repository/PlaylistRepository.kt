package com.abhaykrishna.moodmark.data.repository

import com.abhaykrishna.moodmark.data.local.PlaylistDao
import com.abhaykrishna.moodmark.data.local.PlaylistEntity
import com.abhaykrishna.moodmark.data.local.PlaylistSongEntity
import com.abhaykrishna.moodmark.data.model.Song
import kotlinx.coroutines.flow.Flow

class PlaylistRepository(
    private val playlistDao: PlaylistDao
) {
    fun getAllPlaylists(): Flow<List<PlaylistEntity>> = playlistDao.getAllPlaylists()

    fun getSongsForPlaylist(playlistId: Long): Flow<List<PlaylistSongEntity>> =
        playlistDao.getSongsForPlaylist(playlistId)

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.insertPlaylist(PlaylistEntity(name = name))
    }

    suspend fun addSongToPlaylist(playlistId: Long, song: Song) {
        val maxOrder = playlistDao.getMaxSortOrder(playlistId) ?: -1
        val entry = PlaylistSongEntity(
            playlistId = playlistId,
            songId = song.id,
            songTitle = song.title,
            artist = song.artist,
            albumId = song.albumId,
            songUri = song.uri.toString(),
            duration = song.duration,
            sortOrder = maxOrder + 1
        )
        playlistDao.addSongToPlaylist(entry)
    }

    suspend fun addSongsToPlaylist(playlistId: Long, songs: List<Song>) {
        var maxOrder = playlistDao.getMaxSortOrder(playlistId) ?: -1
        val entries = songs.map { song ->
            maxOrder++
            PlaylistSongEntity(
                playlistId = playlistId,
                songId = song.id,
                songTitle = song.title,
                artist = song.artist,
                albumId = song.albumId,
                songUri = song.uri.toString(),
                duration = song.duration,
                sortOrder = maxOrder
            )
        }
        playlistDao.insertPlaylistSongs(entries)
    }

    suspend fun updateSongOrder(playlistId: Long, songOrders: List<Pair<Long, Int>>) {
        playlistDao.updateSongOrders(playlistId, songOrders)
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun updatePlaylistName(playlistId: Long, newName: String) {
        playlistDao.updatePlaylistName(playlistId, newName)
    }
}
