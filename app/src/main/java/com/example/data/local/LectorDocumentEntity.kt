package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ReaderDocument

@Entity(tableName = "documents")
data class LectorDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val sourceLabel: String,
    val wordCount: Int,
    val sentenceCount: Int,
    val currentSentenceIndex: Int,
    val isFavorite: Boolean,
    val isCompleted: Boolean,
    val createdAt: Long,
    val lastReadAt: Long,
)

fun LectorDocumentEntity.toDomain(): ReaderDocument = ReaderDocument(
    id = id,
    title = title,
    content = content,
    sourceLabel = sourceLabel,
    wordCount = wordCount,
    sentenceCount = sentenceCount,
    currentSentenceIndex = currentSentenceIndex,
    isFavorite = isFavorite,
    isCompleted = isCompleted,
    createdAt = createdAt,
    lastReadAt = lastReadAt,
)

fun ReaderDocument.toEntity(): LectorDocumentEntity = LectorDocumentEntity(
    id = id,
    title = title,
    content = content,
    sourceLabel = sourceLabel,
    wordCount = wordCount,
    sentenceCount = sentenceCount,
    currentSentenceIndex = currentSentenceIndex,
    isFavorite = isFavorite,
    isCompleted = isCompleted,
    createdAt = createdAt,
    lastReadAt = lastReadAt,
)
