package com.example.data.repository

import com.example.data.local.DocumentDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.ReaderDocument
import com.example.tts.TextSegmenter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DocumentRepository(private val documentDao: DocumentDao) {

    fun observeDocuments(): Flow<List<ReaderDocument>> {
        return documentDao.observeAllDocuments().map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun getDocumentById(id: Long): ReaderDocument? {
        return documentDao.getDocumentById(id)?.toDomain()
    }

    suspend fun saveNewDocument(
        title: String,
        content: String,
        sourceLabel: String,
    ): ReaderDocument {
        val normalizedContent = content.replace("\r\n", "\n").trim()
        val finalTitle = title.trim().ifEmpty { TextSegmenter.deriveTitle(normalizedContent) }
        val sentences = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { TextSegmenter.segment(normalizedContent) }
        val wordCount = TextSegmenter.countWords(normalizedContent)
        val now = System.currentTimeMillis()
        val doc = ReaderDocument(
            title = finalTitle,
            content = normalizedContent,
            sourceLabel = sourceLabel,
            wordCount = wordCount,
            sentenceCount = sentences.size,
            currentSentenceIndex = 0,
            isFavorite = false,
            isCompleted = false,
            createdAt = now,
            lastReadAt = now,
        )
        val id = documentDao.insertDocument(doc.toEntity())
        return doc.copy(id = id)
    }

    suspend fun updateDocument(
        existing: ReaderDocument,
        newTitle: String,
        newContent: String,
    ): ReaderDocument {
        val normalizedContent = newContent.replace("\r\n", "\n").trim()
        val finalTitle = newTitle.trim().ifEmpty { TextSegmenter.deriveTitle(normalizedContent) }
        val sentences = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { TextSegmenter.segment(normalizedContent) }
        val wordCount = TextSegmenter.countWords(normalizedContent)
        val safeIndex = existing.currentSentenceIndex.coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
        val updated = existing.copy(
            title = finalTitle,
            content = normalizedContent,
            wordCount = wordCount,
            sentenceCount = sentences.size,
            currentSentenceIndex = safeIndex,
            isCompleted = if (normalizedContent != existing.content) false else existing.isCompleted,
            lastReadAt = System.currentTimeMillis(),
        )
        documentDao.updateDocument(updated.toEntity())
        return updated
    }

    suspend fun updateProgress(id: Long, sentenceIndex: Int, isCompleted: Boolean) {
        if (id <= 0L) return
        documentDao.updateProgress(
            id = id,
            sentenceIndex = sentenceIndex.coerceAtLeast(0),
            isCompleted = isCompleted,
            lastReadAt = System.currentTimeMillis(),
        )
    }

    suspend fun toggleFavorite(id: Long, isFavorite: Boolean) {
        if (id <= 0L) return
        documentDao.updateFavorite(id, isFavorite)
    }

    suspend fun deleteDocument(id: Long) {
        if (id <= 0L) return
        documentDao.deleteDocumentById(id)
    }
}
