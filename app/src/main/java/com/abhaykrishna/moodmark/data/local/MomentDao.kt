package com.abhaykrishna.moodmark.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MomentDao {

    // Save a new Moment
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoment(moment: MomentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoments(moments: List<MomentEntity>)

    @Update
    suspend fun updateMoment(moment: MomentEntity)

    // Retrieve all Moments, newest first
    @Query("SELECT * FROM moments ORDER BY createdAt DESC")
    fun getAllMoments(): Flow<List<MomentEntity>>

    @Query("SELECT * FROM moments ORDER BY createdAt DESC")
    suspend fun getAllMomentsList(): List<MomentEntity>

    // Delete a selected Moment
    @Delete
    suspend fun deleteMoment(moment: MomentEntity)

    // Delete all saved Moments
    @Query("DELETE FROM moments")
    suspend fun deleteAllMoments()
}
