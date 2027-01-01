package com.example.tts

import com.example.data.model.SentenceItem
import java.util.Locale

object TextSegmenter {
    private val whitespaceRegex = Regex("[ \\t\\x0B\\f\\r]+")
    private val wordRegex = Regex("[\\p{L}\\p{N}]+(?:['’\\-][\\p{L}\\p{N}]+)*")
    private val abbreviations = setOf(
        "sr.", "sra.", "srta.", "dr.", "dra.", "ing.", "lic.", "prof.", "pág.", "págs.",
        "etc.", "ej.", "p.ej.", "núm.", "no.", "vol.", "cap.", "art.", "fig.", "aprox.",
        "mr.", "mrs.", "ms.", "st.", "vs.", "e.g.", "i.e.", "u.s.", "a.m.", "p.m.",
    )

    fun countWords(text: String): Int = wordRegex.findAll(text).count()

    fun segment(rawText: String): List<SentenceItem> {
        val cleaned = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (cleaned.isEmpty()) return emptyList()

        val paragraphs = cleaned
            .split(Regex("\n+"))
            .map { it.replace(whitespaceRegex, " ").trim() }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<SentenceItem>()
        var sentenceIndex = 0

        paragraphs.forEachIndexed { paragraphIndex, paragraph ->
            val sentences = splitParagraphIntoSentences(paragraph)
            sentences.forEachIndexed { localIdx, sentenceText ->
                val trimmed = sentenceText.trim()
                if (trimmed.isNotEmpty()) {
                    result += SentenceItem(
                        index = sentenceIndex++,
                        paragraphIndex = paragraphIndex,
                        text = trimmed,
                        wordCount = countWords(trimmed),
                        isParagraphEnd = localIdx == sentences.lastIndex,
                    )
                }
            }
        }
        return result
    }

    private fun splitParagraphIntoSentences(paragraph: String): List<String> {
        if (paragraph.length <= 220 && !paragraph.any { it == '.' || it == '!' || it == '?' }) {
            return listOf(paragraph)
        }

        val sentences = mutableListOf<String>()
        val buffer = StringBuilder()

        var i = 0
        while (i < paragraph.length) {
            val ch = paragraph[i]
            buffer.append(ch)

            val isTerminator = ch == '.' || ch == '!' || ch == '?' || ch == '…'
            if (isTerminator) {
                // Consume trailing closing quotes, parentheses, or repeated punctuation
                while (i + 1 < paragraph.length) {
                    val next = paragraph[i + 1]
                    if (next == '.' || next == '!' || next == '?' || next == '"' ||
                        next == '”' || next == '»' || next == ')' || next == ']'
                    ) {
                        buffer.append(next)
                        i++
                    } else {
                        break
                    }
                }

                val atEnd = i + 1 >= paragraph.length
                val followedBySpace = !atEnd && paragraph[i + 1].isWhitespace()
                val nextNonSpace = if (followedBySpace) {
                    var j = i + 1
                    while (j < paragraph.length && paragraph[j].isWhitespace()) j++
                    paragraph.getOrNull(j)
                } else {
                    null
                }

                val currentToken = buffer.toString()
                    .trimEnd()
                    .substringAfterLast(' ')
                    .lowercase(Locale.ROOT)
                    .trimStart('"', '“', '«', '(', '¿', '¡')

                val isAbbreviation = ch == '.' && currentToken in abbreviations
                val isInitial = ch == '.' && currentToken.length == 2 && currentToken[0].isLetter()
                val shouldSplit = atEnd || (
                    followedBySpace &&
                        !isAbbreviation &&
                        !isInitial &&
                        (nextNonSpace == null ||
                            nextNonSpace.isUpperCase() ||
                            nextNonSpace == '¿' ||
                            nextNonSpace == '¡' ||
                            nextNonSpace == '—' ||
                            nextNonSpace == '-' ||
                            nextNonSpace == '"' ||
                            nextNonSpace == '“' ||
                            nextNonSpace == '«' ||
                            nextNonSpace.isDigit())
                    )

                if (shouldSplit) {
                    val piece = buffer.toString().trim()
                    if (piece.isNotEmpty()) {
                        sentences += piece
                    }
                    buffer.clear()
                }
            }
            i++
        }

        val tail = buffer.toString().trim()
        if (tail.isNotEmpty()) {
            sentences += tail
        }
        return if (sentences.isEmpty()) listOf(paragraph) else sentences
    }

    fun formatDuration(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 && seconds >= 15 -> "$minutes min"
            minutes > 0 -> "$minutes min"
            else -> "$seconds s"
        }
    }

    fun formatClock(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }

    fun deriveTitle(content: String, fallback: String = "Lectura sin título"): String {
        val firstLine = content.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() } ?: return fallback
        return if (firstLine.length <= 54) firstLine else firstLine.take(51).trimEnd() + "…"
    }
}
