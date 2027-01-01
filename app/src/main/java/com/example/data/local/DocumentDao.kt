package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY lastReadAt DESC, createdAt DESC")
    fun observeAllDocuments(): Flow<List<LectorDocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getDocumentById(id: Long): LectorDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: LectorDocumentEntity): Long

    @Update
    suspend fun updateDocument(document: LectorDocumentEntity)

    @Query(
        "UPDATE documents SET currentSentenceIndex = :sentenceIndex, " +
            "isCompleted = :isCompleted, lastReadAt = :lastReadAt WHERE id = :id"
    )
    suspend fun updateProgress(
        id: Long,
        sentenceIndex: Int,
        isCompleted: Boolean,
        lastReadAt: Long,
    )

    @Query("UPDATE documents SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocumentById(id: Long)
}
