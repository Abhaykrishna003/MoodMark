package com.abhaykrishna.moodmark.data.repository

import com.abhaykrishna.moodmark.data.local.FavoriteDao
import com.abhaykrishna.moodmark.data.local.FavoriteEntity
import com.abhaykrishna.moodmark.data.model.Song
import kotlinx.coroutines.flow.Flow

class FavoritesRepository(
    private val favoriteDao: FavoriteDao
) {

    // Observe all liked songs
    fun getAllFavorites(): Flow<List<FavoriteEntity>> {
        return favoriteDao.getAllFavorites()
    }

    // Check whether a song is liked
    suspend fun isFavorite(songId: Long): Boolean {
        return favoriteDao.isFavorite(songId)
    }

    // Add a song to Liked Songs
    suspend fun addFavorite(song: Song) {

        val favorite = FavoriteEntity(
            songId = song.id,
            songTitle = song.title,
            artist = song.artist,
            albumId = song.albumId,
            songUri = song.uri.toString()
        )

        favoriteDao.addFavorite(favorite)
    }

    // Remove a song from Liked Songs
    suspend fun removeFavorite(songId: Long) {
        favoriteDao.removeFavorite(songId)
    }

    // Toggle favourite status
    suspend fun toggleFavorite(song: Song) {

        if (favoriteDao.isFavorite(song.id)) {
            favoriteDao.removeFavorite(song.id)
        } else {
            addFavorite(song)
        }
    }
}