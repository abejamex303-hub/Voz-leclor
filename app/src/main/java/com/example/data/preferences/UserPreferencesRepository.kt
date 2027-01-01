package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.GitHubTtsEngine
import com.example.data.model.ReaderFontStyle
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.data.model.VoiceEngineMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lectorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lectorvoz_preferences"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val SELECTED_VOICE = stringPreferencesKey("selected_voice")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val VOICE_ENGINE_MODE = stringPreferencesKey("voice_engine_mode")
        val GITHUB_ENGINE = stringPreferencesKey("github_engine")
        val REMOTE_SERVER_URL = stringPreferencesKey("remote_server_url")
        val REMOTE_API_TOKEN = stringPreferencesKey("remote_api_token")
        val REMOTE_VOICE_ID = stringPreferencesKey("remote_voice_id")
        val ACTIVE_CLONED_VOICE_ID = longPreferencesKey("active_cloned_voice_id")
    }

    val preferencesFlow: Flow<UserPreferences> = context.lectorDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.SYSTEM

        val fontStyle = prefs[Keys.FONT_STYLE]?.let { raw ->
            runCatching { ReaderFontStyle.valueOf(raw) }.getOrNull()
        } ?: ReaderFontStyle.SERIF

        val engineMode = prefs[Keys.VOICE_ENGINE_MODE]?.let { raw ->
            runCatching { VoiceEngineMode.valueOf(raw) }.getOrNull()
        } ?: VoiceEngineMode.LOCAL_TTS

        val githubEngine = prefs[Keys.GITHUB_ENGINE]?.let { raw ->
            runCatching { GitHubTtsEngine.valueOf(raw) }.getOrNull()
        } ?: GitHubTtsEngine.CHATTERBOX

        val clonedId = prefs[Keys.ACTIVE_CLONED_VOICE_ID]?.takeIf { it > 0L }

        UserPreferences(
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 2.5f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.0f).coerceIn(0.6f, 1.5f),
            selectedVoiceName = prefs[Keys.SELECTED_VOICE]?.takeIf { it.isNotBlank() },
            themeMode = theme,
            fontStyle = fontStyle,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 20f).coerceIn(15f, 30f),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: false,
            voiceEngineMode = engineMode,
            githubEngine = githubEngine,
            remoteServerUrl = prefs[Keys.REMOTE_SERVER_URL].orEmpty(),
            remoteApiToken = prefs[Keys.REMOTE_API_TOKEN].orEmpty(),
            remoteVoiceId = prefs[Keys.REMOTE_VOICE_ID].orEmpty(),
            activeClonedVoiceId = clonedId,
        )
    }

    suspend fun setSpeechRate(rate: Float) {
        context.lectorDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.5f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.lectorDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setSelectedVoice(voiceName: String?) {
        context.lectorDataStore.edit {
            if (voiceName.isNullOrBlank()) it.remove(Keys.SELECTED_VOICE)
            else it[Keys.SELECTED_VOICE] = voiceName
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.lectorDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontStyle(style: ReaderFontStyle) {
        context.lectorDataStore.edit { it[Keys.FONT_STYLE] = style.name }
    }

    suspend fun setFontSizeSp(sizeSp: Float) {
        context.lectorDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(15f, 30f) }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.lectorDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.lectorDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setVoiceEngineMode(mode: VoiceEngineMode) {
        context.lectorDataStore.edit { it[Keys.VOICE_ENGINE_MODE] = mode.name }
    }

    suspend fun setGitHubEngineConfig(
        engine: GitHubTtsEngine,
        serverUrl: String,
        apiToken: String,
        voiceId: String,
    ) {
        context.lectorDataStore.edit {
            it[Keys.GITHUB_ENGINE] = engine.name
            it[Keys.REMOTE_SERVER_URL] = serverUrl.trim()
            it[Keys.REMOTE_API_TOKEN] = apiToken.trim()
            it[Keys.REMOTE_VOICE_ID] = voiceId.trim()
        }
    }

    suspend fun setActiveClonedVoiceId(voiceId: Long?) {
        context.lectorDataStore.edit {
            if (voiceId == null || voiceId <= 0L) it.remove(Keys.ACTIVE_CLONED_VOICE_ID)
            else it[Keys.ACTIVE_CLONED_VOICE_ID] = voiceId
        }
    }
}
