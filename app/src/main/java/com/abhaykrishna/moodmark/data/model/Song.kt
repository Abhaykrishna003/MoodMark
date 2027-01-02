package com.abhaykrishna.moodmark.data.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String = "Unknown Album",
    val albumId: Long = 0L,
    val duration: Long,
    val uri: Uri,
    val dateAdded: Long = 0L,
    val isMusic: Boolean = true,
    val customArtworkUri: Uri? = null
) {
    val albumArtUri: Uri
        get() = customArtworkUri ?: Uri.parse("content://media/external/audio/albumart/$albumId")
}
