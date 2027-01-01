package com.example.data.model

import androidx.compose.runtime.Immutable

enum class AppDestination {
    LIBRARY,
    READER,
    SETTINGS,
}

enum class LibraryFilter(val label: String) {
    ALL("Todos"),
    IN_PROGRESS("En progreso"),
    FAVORITES("Favoritos"),
    COMPLETED("Terminados"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Papel"),
    DARK("Noche"),
}

enum class ReaderFontStyle(val label: String) {
    SERIF("Editorial"),
    SANS("Moderna"),
}

enum class SleepTimerOption(val label: String, val durationMinutes: Int?) {
    OFF("Apagado", null),
    MIN_5("5 min", 5),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_DOC("Fin del texto", -1),
}

enum class TtsInitState {
    INITIALIZING,
    READY,
    UNAVAILABLE,
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val title: String) : ExportState
    data class Success(val message: String) : ExportState
    data class Error(val message: String) : ExportState
}

@Immutable
data class SentenceItem(
    val index: Int,
    val paragraphIndex: Int,
    val text: String,
    val wordCount: Int,
    val isParagraphEnd: Boolean,
)

@Immutable
data class ReaderDocument(
    val id: Long = 0,
    val title: String,
    val content: String,
    val sourceLabel: String = "Manual",
    val wordCount: Int = 0,
    val sentenceCount: Int = 0,
    val currentSentenceIndex: Int = 0,
    val isFavorite: Boolean = false,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastReadAt: Long = System.currentTimeMillis(),
) {
    val progressFraction: Float
        get() = when {
            isCompleted -> 1f
            sentenceCount <= 0 -> 0f
            else -> (currentSentenceIndex.toFloat() / sentenceCount.toFloat()).coerceIn(0f, 1f)
        }

    fun estimatedTotalSeconds(speechRate: Float): Int {
        val wpm = (158f * speechRate.coerceIn(0.5f, 2.5f)).coerceAtLeast(60f)
        return ((wordCount / wpm) * 60f).toInt().coerceAtLeast(if (wordCount > 0) 5 else 0)
    }

    fun estimatedRemainingSeconds(speechRate: Float): Int {
        val total = estimatedTotalSeconds(speechRate)
        if (isCompleted) return 0
        return (total * (1f - progressFraction)).toInt().coerceAtLeast(0)
    }
}

@Immutable
data class VoiceInfo(
    val name: String,
    val displayName: String,
    val languageTag: String,
    val languageDisplayName: String,
    val countryDisplayName: String,
    val isSpanish: Boolean,
    val isNetworkRequired: Boolean,
    val quality: Int,
)

@Immutable
data class UserPreferences(
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val selectedVoiceName: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontStyle: ReaderFontStyle = ReaderFontStyle.SERIF,
    val fontSizeSp: Float = 20f,
    val keepScreenOn: Boolean = true,
    val autoPlayNext: Boolean = false,
    val voiceEngineMode: VoiceEngineMode = VoiceEngineMode.LOCAL_TTS,
    val githubEngine: GitHubTtsEngine = GitHubTtsEngine.CHATTERBOX,
    val remoteServerUrl: String = "",
    val remoteApiToken: String = "",
    val remoteVoiceId: String = "",
    val activeClonedVoiceId: Long? = null,
)
