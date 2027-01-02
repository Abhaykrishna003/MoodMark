package com.abhaykrishna.moodmark.data.repository

import com.abhaykrishna.moodmark.data.local.MomentDao
import com.abhaykrishna.moodmark.data.local.MomentEntity
import com.abhaykrishna.moodmark.data.model.Song
import kotlinx.coroutines.flow.Flow

class MomentsRepository(
    private val momentDao: MomentDao
) {

    // Observe all saved Moments
    fun getAllMoments(): Flow<List<MomentEntity>> {
        return momentDao.getAllMoments()
    }

    // Save the currently playing song and timestamp
    suspend fun saveMoment(song: Song, position: Long) {

        val moment = MomentEntity(
            songId = song.id,
            songTitle = song.title,
            artist = song.artist,
            albumId = song.albumId,
            songUri = song.uri.toString(),
            position = position
        )

        momentDao.insertMoment(moment)
    }

    // Update personal memory note for a moment
    suspend fun updateMomentNote(moment: MomentEntity, note: String) {
        val updated = moment.copy(note = note)
        momentDao.updateMoment(updated)
    }

    // Update replacement audio URI for a relinked moment
    suspend fun updateMomentRelink(moment: MomentEntity, relinkedUri: String?) {
        val updated = moment.copy(relinkedUri = relinkedUri)
        momentDao.updateMoment(updated)
    }

    // Update persistent mood tag for a moment
    suspend fun updateMomentMood(moment: MomentEntity, moodTag: String) {
        val updated = moment.copy(moodTag = moodTag)
        momentDao.updateMoment(updated)
    }

    // Delete a selected Moment
    suspend fun deleteMoment(moment: MomentEntity) {
        momentDao.deleteMoment(moment)
    }

    // Delete all Moments
    suspend fun deleteAllMoments() {
        momentDao.deleteAllMoments()
    }
}
