package com.abhaykrishna.moodmark.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.abhaykrishna.moodmark.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.math.BigDecimal

class BackupRepository(
    private val database: MoodMarkDatabase,
    private val momentDao: MomentDao,
    private val favoriteDao: FavoriteDao,
    private val playlistDao: PlaylistDao,
    private val historyDao: HistoryDao
) {

    /**
     * Exports all database collections into a versioned JSON backup file via SAF.
     * Note: SAF providers and underlying system storage providers may occasionally leave
     * partial or empty files if the output stream is interrupted or closed abruptly by the OS/provider.
     */
    suspend fun exportBackup(context: Context, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val rootJson = database.withTransaction {
                val moments = momentDao.getAllMomentsList()
                val favorites = favoriteDao.getAllFavoritesList()
                val playlists = playlistDao.getAllPlaylistsList()
                val playlistSongs = playlistDao.getAllPlaylistSongsList()
                val history = historyDao.getAllHistoryList()

                JSONObject().apply {
                    put("formatVersion", 1)
                    put("appVersion", "1.0")
                    put("createdAt", System.currentTimeMillis())

                    put("moments", JSONArray().apply {
                        moments.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("songId", m.songId)
                                put("songTitle", m.songTitle)
                                put("artist", m.artist)
                                put("albumId", m.albumId)
                                put("songUri", m.songUri)
                                put("position", m.position)
                                put("createdAt", m.createdAt)
                                put("note", m.note)
                                put("relinkedUri", m.relinkedUri ?: JSONObject.NULL)
                                put("moodTag", m.moodTag)
                            })
                        }
                    })

                    put("favorites", JSONArray().apply {
                        favorites.forEach { f ->
                            put(JSONObject().apply {
                                put("songId", f.songId)
                                put("songTitle", f.songTitle)
                                put("artist", f.artist)
                                put("albumId", f.albumId)
                                put("songUri", f.songUri)
                                put("addedAt", f.addedAt)
                            })
                        }
                    })

                    put("playlists", JSONArray().apply {
                        playlists.forEach { p ->
                            put(JSONObject().apply {
                                put("id", p.id)
                                put("name", p.name)
                                put("createdAt", p.createdAt)
                            })
                        }
                    })

                    put("playlistSongs", JSONArray().apply {
                        playlistSongs.forEach { ps ->
                            put(JSONObject().apply {
                                put("id", ps.id)
                                put("playlistId", ps.playlistId)
                                put("songId", ps.songId)
                                put("songTitle", ps.songTitle)
                                put("artist", ps.artist)
                                put("albumId", ps.albumId)
                                put("songUri", ps.songUri)
                                put("duration", ps.duration)
                                put("addedAt", ps.addedAt)
                                put("sortOrder", ps.sortOrder)
                            })
                        }
                    })

                    put("listeningHistory", JSONArray().apply {
                        history.forEach { h ->
                            put(JSONObject().apply {
                                put("id", h.id)
                                put("songId", h.songId)
                                put("songTitle", h.songTitle)
                                put("artist", h.artist)
                                put("albumId", h.albumId)
                                put("songUri", h.songUri)
                                put("duration", h.duration)
                                put("playedAt", h.playedAt)
                                put("actualPlayTimeMs", h.actualPlayTimeMs)
                                put("completedPlay", h.completedPlay)
                            })
                        }
                    })
                }
            }

            val jsonString = rootJson.toString(2)

            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(jsonString)
                    writer.flush()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open output stream"))

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun validateInteger(obj: JSONObject, key: String): Long {
        if (!obj.has(key)) {
            throw IllegalArgumentException("Missing field '$key'")
        }
        val valueObj = obj.get(key)
        if (valueObj !is Number) {
            throw IllegalArgumentException("Field '$key' must be a JSON numeric value")
        }
        val strVal = valueObj.toString()
        if (strVal.contains('.') || strVal.contains('e', ignoreCase = true) || strVal.contains('E', ignoreCase = true)) {
            throw IllegalArgumentException("Field '$key' cannot be a fractional or decimal number ($strVal)")
        }
        val bigDecimal = try {
            BigDecimal(strVal)
        } catch (e: Exception) {
            throw IllegalArgumentException("Field '$key' is not a valid number: $strVal")
        }
        if (bigDecimal.scale() > 0 && bigDecimal.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) != 0) {
            throw IllegalArgumentException("Field '$key' must be a whole integer without fractional part: $strVal")
        }
        val longVal = try {
            bigDecimal.longValueExact()
        } catch (e: ArithmeticException) {
            throw IllegalArgumentException("Field '$key' value out of Long range (overflow/underflow): $strVal")
        }
        return longVal
    }

    private fun validateInt(obj: JSONObject, key: String): Int {
        val longVal = validateInteger(obj, key)
        if (longVal < Int.MIN_VALUE || longVal > Int.MAX_VALUE) {
            throw IllegalArgumentException("Field '$key' value out of Int range: $longVal")
        }
        return longVal.toInt()
    }

    private fun validateBoolean(obj: JSONObject, key: String): Boolean {
        if (!obj.has(key)) {
            throw IllegalArgumentException("Missing field '$key'")
        }
        val value = obj.get(key)
        if (value !is Boolean) {
            throw IllegalArgumentException("Field '$key' must be a boolean value")
        }
        return value
    }

    private fun validateString(obj: JSONObject, key: String): String {
        if (!obj.has(key)) {
            throw IllegalArgumentException("Missing field '$key'")
        }
        val value = obj.get(key)
        if (value !is String) {
            throw IllegalArgumentException("Field '$key' must be a string value")
        }
        return value
    }

    suspend fun importBackup(context: Context, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val jsonString = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open input stream"))

            val rootObj = try {
                JSONObject(jsonString)
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalArgumentException("Invalid JSON format: ${e.message}"))
            }

            if (!rootObj.has("formatVersion")) {
                return@withContext Result.failure(IllegalArgumentException("Missing formatVersion"))
            }
            val formatVersion = validateInt(rootObj, "formatVersion")
            if (formatVersion != 1) {
                return@withContext Result.failure(IllegalArgumentException("Unsupported backup format version: $formatVersion"))
            }

            val requiredKeys = listOf("moments", "favorites", "playlists", "playlistSongs", "listeningHistory")
            for (key in requiredKeys) {
                if (!rootObj.has(key) || rootObj.get(key) !is JSONArray) {
                    return@withContext Result.failure(IllegalArgumentException("Missing or invalid required backup field: $key"))
                }
            }

            // --- STRICT PRE-RESTORE TYPE & VALUE VALIDATION ---
            val momentsJson = rootObj.getJSONArray("moments")
            val favoritesJson = rootObj.getJSONArray("favorites")
            val playlistsJson = rootObj.getJSONArray("playlists")
            val playlistSongsJson = rootObj.getJSONArray("playlistSongs")
            val historyJson = rootObj.getJSONArray("listeningHistory")

            val momentsList = mutableListOf<MomentEntity>()
            val momentIds = mutableSetOf<Long>()
            for (i in 0 until momentsJson.length()) {
                val obj = momentsJson.getJSONObject(i)
                val id = validateInteger(obj, "id")
                val songId = validateInteger(obj, "songId")
                val albumId = validateInteger(obj, "albumId")
                val position = validateInteger(obj, "position")
                val createdAt = validateInteger(obj, "createdAt")
                val note = if (obj.has("note")) obj.getString("note") else ""

                val relinkedUri = if (obj.has("relinkedUri") && !obj.isNull("relinkedUri")) {
                    val rVal = obj.get("relinkedUri")
                    if (rVal !is String) {
                        return@withContext Result.failure(IllegalArgumentException("relinkedUri must be a string"))
                    }
                    rVal
                } else {
                    null
                }

                val moodTag = if (obj.has("moodTag") && !obj.isNull("moodTag")) {
                    val mVal = obj.get("moodTag")
                    if (mVal !is String) {
                        return@withContext Result.failure(IllegalArgumentException("moodTag must be a string"))
                    }
                    if (mVal != "" && mVal != "Lifts Me" && mVal != "Calms Me") {
                        return@withContext Result.failure(IllegalArgumentException("Invalid moodTag value: $mVal"))
                    }
                    mVal
                } else {
                    ""
                }

                val songTitle = validateString(obj, "songTitle")
                val artist = validateString(obj, "artist")
                val songUri = validateString(obj, "songUri")

                if (id <= 0) return@withContext Result.failure(IllegalArgumentException("Invalid moment primary key ID: $id"))
                if (!momentIds.add(id)) return@withContext Result.failure(IllegalArgumentException("Duplicate moment ID: $id"))
                if (songId <= 0 || albumId < 0 || position < 0 || createdAt <= 0 || songTitle.isBlank() || artist.isBlank() || songUri.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid values in moment record at index $i"))
                }
                momentsList.add(MomentEntity(id = id, songId = songId, songTitle = songTitle, artist = artist, albumId = albumId, songUri = songUri, position = position, createdAt = createdAt, note = note, relinkedUri = relinkedUri, moodTag = moodTag))
            }

            val favoritesList = mutableListOf<FavoriteEntity>()
            val favoriteSongIds = mutableSetOf<Long>()
            for (i in 0 until favoritesJson.length()) {
                val obj = favoritesJson.getJSONObject(i)
                val songId = validateInteger(obj, "songId")
                val albumId = validateInteger(obj, "albumId")
                val addedAt = validateInteger(obj, "addedAt")
                val songTitle = validateString(obj, "songTitle")
                val artist = validateString(obj, "artist")
                val songUri = validateString(obj, "songUri")

                if (songId <= 0) return@withContext Result.failure(IllegalArgumentException("Invalid favorite songId: $songId"))
                if (!favoriteSongIds.add(songId)) return@withContext Result.failure(IllegalArgumentException("Duplicate favorite songId: $songId"))
                if (albumId < 0 || addedAt <= 0 || songTitle.isBlank() || artist.isBlank() || songUri.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid values in favorite record at index $i"))
                }
                favoritesList.add(FavoriteEntity(songId = songId, songTitle = songTitle, artist = artist, albumId = albumId, songUri = songUri, addedAt = addedAt))
            }

            val playlistsList = mutableListOf<PlaylistEntity>()
            val playlistIds = mutableSetOf<Long>()
            for (i in 0 until playlistsJson.length()) {
                val obj = playlistsJson.getJSONObject(i)
                val id = validateInteger(obj, "id")
                val createdAt = validateInteger(obj, "createdAt")
                val name = validateString(obj, "name")

                if (id <= 0) return@withContext Result.failure(IllegalArgumentException("Invalid playlist ID: $id"))
                if (!playlistIds.add(id)) return@withContext Result.failure(IllegalArgumentException("Duplicate playlist ID: $id"))
                if (createdAt <= 0 || name.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid values in playlist record at index $i"))
                }
                playlistsList.add(PlaylistEntity(id = id, name = name, createdAt = createdAt))
            }

            val playlistSongsList = mutableListOf<PlaylistSongEntity>()
            val playlistSongIds = mutableSetOf<Long>()
            val playlistSongPairs = mutableSetOf<String>()
            for (i in 0 until playlistSongsJson.length()) {
                val obj = playlistSongsJson.getJSONObject(i)
                val id = validateInteger(obj, "id")
                val playlistId = validateInteger(obj, "playlistId")
                val songId = validateInteger(obj, "songId")
                val albumId = validateInteger(obj, "albumId")
                val duration = validateInteger(obj, "duration")
                val addedAt = validateInteger(obj, "addedAt")
                val sortOrder = if (obj.has("sortOrder")) validateInt(obj, "sortOrder") else 0
                val songTitle = validateString(obj, "songTitle")
                val artist = validateString(obj, "artist")
                val songUri = validateString(obj, "songUri")

                if (id <= 0) return@withContext Result.failure(IllegalArgumentException("Invalid playlistSong ID: $id"))
                if (!playlistSongIds.add(id)) return@withContext Result.failure(IllegalArgumentException("Duplicate playlistSong ID: $id"))
                if (playlistId <= 0 || songId <= 0 || albumId < 0 || duration < 0 || addedAt <= 0 || songTitle.isBlank() || artist.isBlank() || songUri.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid values in playlistSong record at index $i"))
                }

                if (!playlistIds.contains(playlistId)) {
                    return@withContext Result.failure(IllegalArgumentException("PlaylistSong references nonexistent playlistId: $playlistId"))
                }

                val pairKey = "$playlistId-$songId"
                if (!playlistSongPairs.add(pairKey)) {
                    return@withContext Result.failure(IllegalArgumentException("Duplicate playlistId/songId pair: $pairKey"))
                }

                playlistSongsList.add(PlaylistSongEntity(id = id, playlistId = playlistId, songId = songId, songTitle = songTitle, artist = artist, albumId = albumId, songUri = songUri, duration = duration, addedAt = addedAt, sortOrder = sortOrder))
            }

            val historyList = mutableListOf<ListeningHistoryEntity>()
            val historyIds = mutableSetOf<Long>()
            for (i in 0 until historyJson.length()) {
                val obj = historyJson.getJSONObject(i)
                val id = validateInteger(obj, "id")
                val songId = validateInteger(obj, "songId")
                val albumId = validateInteger(obj, "albumId")
                val duration = validateInteger(obj, "duration")
                val playedAt = validateInteger(obj, "playedAt")
                val actualPlayTimeMs = validateInteger(obj, "actualPlayTimeMs")
                val completedPlay = validateBoolean(obj, "completedPlay")
                val songTitle = validateString(obj, "songTitle")
                val artist = validateString(obj, "artist")
                val songUri = validateString(obj, "songUri")

                if (id <= 0) return@withContext Result.failure(IllegalArgumentException("Invalid history ID: $id"))
                if (!historyIds.add(id)) return@withContext Result.failure(IllegalArgumentException("Duplicate history ID: $id"))
                if (songId <= 0 || albumId < 0 || duration < 0 || playedAt <= 0 || actualPlayTimeMs < 0 || songTitle.isBlank() || artist.isBlank() || songUri.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid values in history record at index $i"))
                }

                historyList.add(ListeningHistoryEntity(id = id, songId = songId, songTitle = songTitle, artist = artist, albumId = albumId, songUri = songUri, duration = duration, playedAt = playedAt, actualPlayTimeMs = actualPlayTimeMs, completedPlay = completedPlay))
            }

            // Perform atomic restore in transaction
            database.withTransaction {
                momentDao.deleteAllMoments()
                favoriteDao.removeAllFavorites()
                playlistDao.deleteAllPlaylistSongs()
                playlistDao.deleteAllPlaylists()
                historyDao.clearHistory()

                if (playlistsList.isNotEmpty()) {
                    playlistDao.insertPlaylists(playlistsList)
                }
                if (playlistSongsList.isNotEmpty()) {
                    playlistDao.insertPlaylistSongs(playlistSongsList)
                }
                if (momentsList.isNotEmpty()) {
                    momentDao.insertMoments(momentsList)
                }
                if (favoritesList.isNotEmpty()) {
                    favoriteDao.insertFavorites(favoritesList)
                }
                if (historyList.isNotEmpty()) {
                    historyDao.insertAllHistory(historyList)
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
