package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClonedVoiceDao {
    @Query("SELECT * FROM cloned_voices ORDER BY consentGrantedAt DESC")
    fun observeAllVoices(): Flow<List<ClonedVoiceEntity>>

    @Query("SELECT * FROM cloned_voices WHERE id = :id LIMIT 1")
    suspend fun getVoiceById(id: Long): ClonedVoiceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoice(entity: ClonedVoiceEntity): Long

    @Query("DELETE FROM cloned_voices WHERE id = :id")
    suspend fun deleteVoiceById(id: Long)
}
