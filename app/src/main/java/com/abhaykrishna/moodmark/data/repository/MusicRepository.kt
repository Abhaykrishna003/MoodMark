package com.abhaykrishna.moodmark.data.repository

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Log

import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.theme.ThemePreferences

class MusicRepository {

    fun getAllSongs(context: Context): List<Song> {

        val songs = mutableListOf<Song>()
        val themePrefs = ThemePreferences.getInstance(context)

        val collection =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(
                    MediaStore.VOLUME_EXTERNAL
                )
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

        // Required MediaStore columns
        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }

        val projection = projectionList.toTypedArray()

        // Newest songs first by default
        val sortOrder =
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        val cursor = context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            sortOrder
        )

        Log.d(
            "MoodMark",
            "Total indexed audio: ${cursor?.count}"
        )

        cursor?.use {

            val idColumn = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media._ID
            )

            val titleColumn = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.TITLE
            )

            val artistColumn = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.ARTIST
            )

            val albumColumn = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.ALBUM
            )

            val albumIdColumn = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.ALBUM_ID
            )

            val durationColumn = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.DURATION
            )

            val dateAddedColumn = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.DATE_ADDED
            )

            val isMusicColumn = it.getColumnIndex(
                MediaStore.Audio.Media.IS_MUSIC
            )

            val displayNameColumn = it.getColumnIndex(
                MediaStore.Audio.Media.DISPLAY_NAME
            )

            val mimeTypeColumn = it.getColumnIndex(
                MediaStore.Audio.Media.MIME_TYPE
            )

            val dataColumn = it.getColumnIndex(
                MediaStore.Audio.Media.DATA
            )

            val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                it.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                -1
            }

            while (it.moveToNext()) {

                val id = it.getLong(idColumn)

                val title = it.getString(titleColumn)
                    ?: "Unknown Title"

                val artist = it.getString(artistColumn)
                    ?: "Unknown Artist"

                val album = it.getString(albumColumn)
                    ?: "Unknown Album"

                val albumId = it.getLong(albumIdColumn)

                val duration = it.getLong(durationColumn)

                val dateAdded = it.getLong(dateAddedColumn)

                val isMusicFlag = if (isMusicColumn != -1) {
                    it.getInt(isMusicColumn) == 1
                } else {
                    true
                }

                val displayName = if (displayNameColumn != -1) it.getString(displayNameColumn) ?: "" else ""
                val mimeType = if (mimeTypeColumn != -1) it.getString(mimeTypeColumn) ?: "" else ""
                val dataPath = if (dataColumn != -1) it.getString(dataColumn) ?: "" else ""
                val relativePath = if (relativePathColumn != -1) it.getString(relativePathColumn) ?: "" else ""

                // Temporary diagnostic logging for WhatsApp / voice recordings as requested
                if (displayName.contains("WA00", ignoreCase = true) || displayName.startsWith("AUD-", ignoreCase = true) || displayName.startsWith("PTT-", ignoreCase = true)) {
                    Log.d("MoodMarkDiagnostic", "WhatsApp/Voice Recording Diagnostic -> DisplayName: '$displayName', Title: '$title', MIME: '$mimeType', IS_MUSIC: $isMusicFlag, Path: '$relativePath'")
                }

                val manualOverride = themePrefs.getSongMusicOverride(id)

                val isMusic = MusicClassifier.isGenuineMusic(
                    title = title,
                    artist = artist,
                    album = album,
                    displayName = displayName,
                    mimeType = mimeType,
                    relativePath = relativePath,
                    dataUriPath = dataPath,
                    isMusicFlag = isMusicFlag,
                    duration = duration,
                    manualOverride = manualOverride
                )

                val contentUri = ContentUris.withAppendedId(
                    collection,
                    id
                )

                val song = Song(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = albumId,
                    duration = duration,
                    uri = contentUri,
                    dateAdded = dateAdded,
                    isMusic = isMusic
                )

                songs.add(song)
            }
        }

        Log.d(
            "MoodMark",
            "Total songs loaded: ${songs.size}"
        )

        return songs
    }
}
