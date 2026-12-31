package com.example.tts

import android.util.Base64
import com.example.data.model.ClonedVoiceProfile
import com.example.data.model.GitHubTtsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class SynthesizedAudio(
    val bytes: ByteArray,
    val extension: String,
    val mimeType: String,
)

class RemoteTtsClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun validateBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        require(trimmed.isNotEmpty()) {
            "Configura la URL de tu servidor GitHub TTS en la pestaña GitHub IA."
        }
        val parsed = trimmed.toHttpUrlOrNull()
        require(parsed != null && (parsed.scheme == "http" || parsed.scheme == "https")) {
            "URL no válida. Usa http:// o https:// (ej. http://192.168.1.50:8004)."
        }
        return trimmed
    }

    suspend fun testConnection(
        engine: GitHubTtsEngine,
        rawBaseUrl: String,
        apiToken: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateBaseUrl(rawBaseUrl)
            val probePaths = listOf("/health", "/v1/models", "/speakers", "/")
            val startedAt = System.currentTimeMillis()
            var lastStatus = 0
            for (path in probePaths) {
                val requestBuilder = Request.Builder()
                    .url("$baseUrl$path")
                    .get()
                if (apiToken.isNotBlank()) {
                    requestBuilder.addHeader("Authorization", "Bearer ${apiToken.trim()}")
                }
                val response = client.newCall(requestBuilder.build()).execute()
                response.use { res ->
                    lastStatus = res.code
                    if (res.isSuccessful || res.code == 405) {
                        val ms = System.currentTimeMillis() - startedAt
                        return@runCatching "Conectado a ${engine.displayName} (HTTP ${res.code} · ${ms} ms)"
                    }
                    if (res.code == 401 || res.code == 403) {
                        error("Servidor encontrado pero requiere API Token válido (HTTP ${res.code}).")
                    }
                }
            }
            error("El servidor respondió HTTP $lastStatus. Verifica la URL y que el modelo esté encendido.")
        }
    }

    suspend fun synthesizeSentence(
        engine: GitHubTtsEngine,
        rawBaseUrl: String,
        apiToken: String,
        remoteVoiceId: String,
        text: String,
        speechRate: Float,
        clonedVoice: ClonedVoiceProfile?,
    ): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = validateBaseUrl(rawBaseUrl)
            val cleanText = text.trim()
            require(cleanText.isNotEmpty()) { "Texto vacío para sintetizar." }

            val endpoint = "$baseUrl${engine.defaultPath}"
            val payload = buildPayload(
                engine = engine,
                text = cleanText,
                remoteVoiceId = remoteVoiceId.trim(),
                speechRate = speechRate,
                clonedVoice = clonedVoice,
            )

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .addHeader("Accept", "audio/wav, audio/mpeg, application/octet-stream")

            if (apiToken.isNotBlank()) {
                requestBuilder.addHeader("Authorization", "Bearer ${apiToken.trim()}")
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string()?.take(180).orEmpty()
                    val detail = if (errBody.isNotBlank()) ": $errBody" else ""
                    error("Error HTTP ${response.code} en ${engine.displayName}$detail")
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val bytes = response.body?.bytes() ?: error("Respuesta de audio vacía.")
                if (bytes.size < 64) {
                    error("El servidor devolvió un audio vacío o no válido.")
                }
                val isMp3 = contentType.contains("mpeg") || contentType.contains("mp3")
                SynthesizedAudio(
                    bytes = bytes,
                    extension = if (isMp3) "mp3" else "wav",
                    mimeType = if (isMp3) "audio/mpeg" else "audio/wav",
                )
            }
        }
    }

    private fun buildPayload(
        engine: GitHubTtsEngine,
        text: String,
        remoteVoiceId: String,
        speechRate: Float,
        clonedVoice: ClonedVoiceProfile?,
    ): JSONObject {
        val voiceLabel = remoteVoiceId.ifBlank { clonedVoice?.name ?: "default" }
        val languageCode = clonedVoice?.languageTag?.substringBefore('-')?.lowercase() ?: "es"
        val refAudioBase64 = clonedVoice?.let { encodeAudioBase64(it.audioFilePath) }

        return when (engine) {
            GitHubTtsEngine.CHATTERBOX -> JSONObject().apply {
                put("model", "chatterbox-tts")
                put("input", text)
                put("voice", voiceLabel)
                put("speed", speechRate.toDouble())
                put("response_format", "wav")
                if (!refAudioBase64.isNullOrEmpty()) {
                    put("reference_audio_base64", refAudioBase64)
                    put("consent_verified", true)
                    put("consent_hash", clonedVoice?.consentHash.orEmpty())
                }
            }

            GitHubTtsEngine.FISH_SPEECH -> JSONObject().apply {
                put("text", text)
                put("format", "wav")
                put("streaming", false)
                if (remoteVoiceId.isNotBlank()) {
                    put("reference_id", remoteVoiceId)
                }
                if (!refAudioBase64.isNullOrEmpty()) {
                    val refs = JSONArray().apply {
                        put(JSONObject().apply {
                            put("audio", refAudioBase64)
                            put("text", clonedVoice?.referenceTranscript.orEmpty())
                        })
                    }
                    put("references", refs)
                }
            }

            GitHubTtsEngine.F5_TTS -> JSONObject().apply {
                put("model", "f5-tts")
                put("input", text)
                put("voice", voiceLabel)
                put("speed", speechRate.toDouble())
                put("response_format", "wav")
                if (!refAudioBase64.isNullOrEmpty()) {
                    put("reference_audio_base64", refAudioBase64)
                    put("reference_text", clonedVoice?.referenceTranscript.orEmpty())
                }
            }

            GitHubTtsEngine.XTTS_V2 -> JSONObject().apply {
                put("text", text)
                put("language", languageCode)
                put("speaker_wav", voiceLabel)
                put("speed", speechRate.toDouble())
                if (!refAudioBase64.isNullOrEmpty()) {
                    put("speaker_wav_base64", refAudioBase64)
                }
            }

            GitHubTtsEngine.KOKORO -> JSONObject().apply {
                put("model", "kokoro")
                put("input", text)
                put("voice", remoteVoiceId.ifBlank { "ef_dora" })
                put("speed", speechRate.toDouble())
                put("response_format", "wav")
            }
        }
    }

    private fun encodeAudioBase64(path: String): String? {
        val file = File(path)
        if (!file.exists() || file.length() == 0L || file.length() > 4_000_000L) return null
        return runCatching {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }
}
