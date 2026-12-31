package com.example.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.SentenceItem
import com.example.data.model.TtsInitState
import com.example.data.model.VoiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

data class TtsPlaybackSnapshot(
    val initState: TtsInitState = TtsInitState.INITIALIZING,
    val isSpeaking: Boolean = false,
    val currentSentenceIndex: Int = 0,
    val wordRangeStart: Int = -1,
    val wordRangeEnd: Int = -1,
    val availableVoices: List<VoiceInfo> = emptyList(),
    val activeVoiceName: String? = null,
    val statusError: String? = null,
)

class TtsController(
    context: Context,
    private val onSentenceChanged: (Int) -> Unit,
    private val onDocumentFinished: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var tts: TextToSpeech? = null
    private var voicesByName: Map<String, Voice> = emptyMap()

    private var currentSentences: List<SentenceItem> = emptyList()
    private var currentRate: Float = 1.0f
    private var currentPitch: Float = 1.0f
    private var preferredVoiceName: String? = null

    private val sessionToken = AtomicInteger(0)
    private var isReleased = false

    private val _state = MutableStateFlow(TtsPlaybackSnapshot())
    val state: StateFlow<TtsPlaybackSnapshot> = _state.asStateFlow()

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            else -> Unit
        }
    }

    private var audioFocusRequest: AudioFocusRequest? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (isReleased) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                setupEngine()
            } else {
                _state.value = _state.value.copy(
                    initState = TtsInitState.UNAVAILABLE,
                    statusError = "No se encontró un motor de síntesis de voz disponible en este dispositivo.",
                )
            }
        }
    }

    private fun setupEngine() {
        val engine = tts ?: return
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setSpeechRate(currentRate)
        engine.setPitch(currentPitch)

        val spanishFallback = Locale.forLanguageTag("es-ES")
        val langResult = engine.isLanguageAvailable(Locale.getDefault())
        if (langResult >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = Locale.getDefault()
        } else if (engine.isLanguageAvailable(spanishFallback) >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = spanishFallback
        }

        val discovered = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        voicesByName = discovered.associateBy { it.name }

        val uiVoices = discovered
            .filter { it.locale != null && it.locale.language.isNotBlank() }
            .map { voice ->
                val locale = voice.locale
                val isSpanish = locale.language.equals("es", ignoreCase = true)
                VoiceInfo(
                    name = voice.name,
                    displayName = formatVoiceName(voice),
                    languageTag = locale.toLanguageTag(),
                    languageDisplayName = locale.getDisplayLanguage(Locale.forLanguageTag("es"))
                        .replaceFirstChar { it.titlecase(Locale.forLanguageTag("es")) },
                    countryDisplayName = locale.getDisplayCountry(Locale.forLanguageTag("es")),
                    isSpanish = isSpanish,
                    isNetworkRequired = voice.isNetworkConnectionRequired,
                    quality = voice.quality,
                )
            }
            .sortedWith(
                compareByDescending<VoiceInfo> { it.isSpanish }
                    .thenBy { it.isNetworkRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.languageDisplayName }
                    .thenBy { it.displayName }
            )

        val activeName = applyPreferredVoiceOrDefault(preferredVoiceName)

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val (token, index) = parseDocUtteranceId(utteranceId) ?: return
                if (token != sessionToken.get()) return
                _state.value = _state.value.copy(
                    isSpeaking = true,
                    currentSentenceIndex = index,
                    wordRangeStart = -1,
                    wordRangeEnd = -1,
                    statusError = null,
                )
                onSentenceChanged(index)
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                val (token, index) = parseDocUtteranceId(utteranceId) ?: return
                if (token != sessionToken.get()) return
                _state.value = _state.value.copy(
                    currentSentenceIndex = index,
                    wordRangeStart = start,
                    wordRangeEnd = end,
                )
            }

            override fun onDone(utteranceId: String?) {
                val (token, index) = parseDocUtteranceId(utteranceId) ?: return
                if (token != sessionToken.get()) return
                if (index >= currentSentences.lastIndex) {
                    abandonAudioFocus()
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        currentSentenceIndex = index,
                        wordRangeStart = -1,
                        wordRangeEnd = -1,
                    )
                    onDocumentFinished()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleUtteranceError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleUtteranceError(utteranceId)
            }
        })

        _state.value = _state.value.copy(
            initState = TtsInitState.READY,
            availableVoices = uiVoices,
            activeVoiceName = activeName,
            statusError = null,
        )
    }

    private fun handleUtteranceError(utteranceId: String?) {
        if (utteranceId?.startsWith("preview_") == true) return
        val (token, _) = parseDocUtteranceId(utteranceId) ?: return
        if (token != sessionToken.get()) return
        abandonAudioFocus()
        _state.value = _state.value.copy(
            isSpeaking = false,
            wordRangeStart = -1,
            wordRangeEnd = -1,
            statusError = "Error al reproducir con la voz seleccionada. Prueba otra voz en Ajustes.",
        )
    }

    private fun formatVoiceName(voice: Voice): String {
        val locale = voice.locale
        val country = locale.getDisplayCountry(Locale.forLanguageTag("es")).ifBlank { locale.country }
        val baseLang = locale.getDisplayLanguage(Locale.forLanguageTag("es"))
            .replaceFirstChar { it.titlecase(Locale.forLanguageTag("es")) }
        val suffix = voice.name
            .substringAfterLast('-')
            .substringAfterLast('#')
            .take(8)
            .uppercase(Locale.ROOT)
        val kind = if (voice.isNetworkConnectionRequired) "Red" else "Local"
        return if (country.isNotBlank()) "$baseLang ($country) · $kind $suffix" else "$baseLang · $kind $suffix"
    }

    private fun applyPreferredVoiceOrDefault(voiceName: String?): String? {
        val engine = tts ?: return null
        if (!voiceName.isNullOrBlank()) {
            val matched = voicesByName[voiceName]
            if (matched != null) {
                runCatching { engine.voice = matched }
                return matched.name
            }
        }
        val bestSpanish = voicesByName.values
            .filter { it.locale?.language.equals("es", ignoreCase = true) }
            .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality })
            .firstOrNull()
        if (bestSpanish != null) {
            runCatching { engine.voice = bestSpanish }
            return bestSpanish.name
        }
        return runCatching { engine.voice?.name }.getOrNull()
    }

    fun applySettings(rate: Float, pitch: Float, voiceName: String?) {
        val wasSpeaking = _state.value.isSpeaking
        val resumeIndex = _state.value.currentSentenceIndex
        val rateChanged = kotlin.math.abs(currentRate - rate) > 0.001f
        val pitchChanged = kotlin.math.abs(currentPitch - pitch) > 0.001f
        val voiceChanged = preferredVoiceName != voiceName

        currentRate = rate.coerceIn(0.5f, 2.5f)
        currentPitch = pitch.coerceIn(0.6f, 1.5f)
        preferredVoiceName = voiceName

        val engine = tts ?: return
        if (_state.value.initState == TtsInitState.READY) {
            engine.setSpeechRate(currentRate)
            engine.setPitch(currentPitch)
            if (voiceChanged) {
                val applied = applyPreferredVoiceOrDefault(voiceName)
                _state.value = _state.value.copy(activeVoiceName = applied)
            }
            if (wasSpeaking && (rateChanged || pitchChanged || voiceChanged)) {
                playFrom(resumeIndex)
            }
        }
    }

    fun loadDocumentSentences(sentences: List<SentenceItem>, startIndex: Int) {
        val safeIndex = startIndex.coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
        currentSentences = sentences
        _state.value = _state.value.copy(
            currentSentenceIndex = safeIndex,
            wordRangeStart = -1,
            wordRangeEnd = -1,
        )
    }

    fun playFrom(startIndex: Int) {
        val engine = tts ?: return
        if (_state.value.initState != TtsInitState.READY) {
            _state.value = _state.value.copy(
                statusError = "El motor de voz aún se está preparando o no está disponible."
            )
            return
        }
        if (currentSentences.isEmpty()) return

        val clampedStart = startIndex.coerceIn(0, currentSentences.lastIndex)
        requestAudioFocus()
        val token = sessionToken.incrementAndGet()

        engine.setSpeechRate(currentRate)
        engine.setPitch(currentPitch)

        val stopResult = engine.stop()
        if (stopResult == TextToSpeech.ERROR) {
            _state.value = _state.value.copy(statusError = "No se pudo iniciar la lectura.")
            return
        }

        _state.value = _state.value.copy(
            isSpeaking = true,
            currentSentenceIndex = clampedStart,
            wordRangeStart = -1,
            wordRangeEnd = -1,
            statusError = null,
        )

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtLeast(1000)

        for (i in clampedStart until currentSentences.size) {
            val rawSentence = currentSentences[i].text
            val safeText = if (rawSentence.length > maxLen) rawSentence.take(maxLen) else rawSentence
            val queueMode = if (i == clampedStart) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(safeText, queueMode, params, "lv_${token}_$i")
        }
    }

    fun pause() {
        sessionToken.incrementAndGet()
        tts?.stop()
        abandonAudioFocus()
        _state.value = _state.value.copy(
            isSpeaking = false,
            wordRangeStart = -1,
            wordRangeEnd = -1,
        )
    }

    fun stopAndReset() {
        sessionToken.incrementAndGet()
        tts?.stop()
        abandonAudioFocus()
        _state.value = _state.value.copy(
            isSpeaking = false,
            currentSentenceIndex = 0,
            wordRangeStart = -1,
            wordRangeEnd = -1,
        )
    }

    fun speakPreview(text: String) {
        val engine = tts ?: return
        if (_state.value.initState != TtsInitState.READY) return
        sessionToken.incrementAndGet()
        requestAudioFocus()
        engine.setSpeechRate(currentRate)
        engine.setPitch(currentPitch)
        _state.value = _state.value.copy(isSpeaking = false, wordRangeStart = -1, wordRangeEnd = -1)
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "preview_${System.currentTimeMillis()}")
    }

    suspend fun exportToWav(text: String, destinationUri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        val engine = tts ?: return@withContext Result.failure(IllegalStateException("TTS no inicializado"))
        if (_state.value.initState != TtsInitState.READY) {
            return@withContext Result.failure(IllegalStateException("El motor de voz no está listo"))
        }

        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No hay texto para exportar"))
        }

        pause()

        val maxChunkLen = (TextToSpeech.getMaxSpeechInputLength() - 100).coerceIn(500, 3500)
        val chunks = splitIntoExportChunks(cleaned, maxChunkLen)
        val tempFiles = mutableListOf<File>()

        try {
            val exportToken = System.currentTimeMillis()
            chunks.forEachIndexed { idx, chunk ->
                val outFile = File(appContext.cacheDir, "lectorvoz_chunk_${exportToken}_$idx.wav")
                val ok = synthesizeSingleFile(engine, chunk, outFile, "export_${exportToken}_$idx")
                if (!ok || !outFile.exists() || outFile.length() == 0L) {
                    return@withContext Result.failure(IllegalStateException("No se pudo generar el archivo de audio"))
                }
                tempFiles += outFile
            }

            var bytesWritten = 0L
            val outputStream = appContext.contentResolver.openOutputStream(destinationUri)
                ?: return@withContext Result.failure(IllegalStateException("No se pudo abrir la ubicación elegida"))

            outputStream.use { dest ->
                if (tempFiles.size == 1) {
                    tempFiles.first().inputStream().use { src ->
                        bytesWritten = src.copyTo(dest)
                    }
                } else {
                    val combined = File(appContext.cacheDir, "lectorvoz_full_$exportToken.wav")
                    try {
                        combineWavFiles(tempFiles, combined)
                        combined.inputStream().use { src ->
                            bytesWritten = src.copyTo(dest)
                        }
                    } finally {
                        combined.delete()
                    }
                }
            }

            Result.success(bytesWritten)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFiles.forEach { it.delete() }
        }
    }

    private suspend fun synthesizeSingleFile(
        engine: TextToSpeech,
        chunk: String,
        targetFile: File,
        utteranceId: String,
    ): Boolean = suspendCancellableCoroutine { cont ->
        val listener = object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) {
                if (id == utteranceId && cont.isActive) {
                    restoreListener()
                    cont.resume(true)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId && cont.isActive) {
                    restoreListener()
                    cont.resume(false)
                }
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId && cont.isActive) {
                    restoreListener()
                    cont.resume(false)
                }
            }
        }
        engine.setOnUtteranceProgressListener(listener)
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        val result = engine.synthesizeToFile(chunk, params, targetFile, utteranceId)
        if (result == TextToSpeech.ERROR && cont.isActive) {
            restoreListener()
            cont.resume(false)
        }
        cont.invokeOnCancellation {
            restoreListener()
        }
    }

    private fun restoreListener() {
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val (token, index) = parseDocUtteranceId(utteranceId) ?: return
                if (token != sessionToken.get()) return
                _state.value = _state.value.copy(
                    isSpeaking = true,
                    currentSentenceIndex = index,
                    wordRangeStart = -1,
                    wordRangeEnd = -1,
                    statusError = null,
                )
                onSentenceChanged(index)
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                val (token, index) = parseDocUtteranceId(utteranceId) ?: return
                if (token != sessionToken.get()) return
                _state.value = _state.value.copy(
                    currentSentenceIndex = index,
                    wordRangeStart = start,
                    wordRangeEnd = end,
                )
            }

            override fun onDone(utteranceId: String?) {
                val (token, index) = parseDocUtteranceId(utteranceId) ?: return
                if (token != sessionToken.get()) return
                if (index >= currentSentences.lastIndex) {
                    abandonAudioFocus()
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        currentSentenceIndex = index,
                        wordRangeStart = -1,
                        wordRangeEnd = -1,
                    )
                    onDocumentFinished()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleUtteranceError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleUtteranceError(utteranceId)
            }
        })
    }

    private fun splitIntoExportChunks(text: String, maxChunkLen: Int): List<String> {
        val sentences = TextSegmenter.segment(text).map { it.text }
        if (sentences.isEmpty()) return listOf(text.take(maxChunkLen))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in sentences) {
            if (current.isNotEmpty() && current.length + sentence.length + 1 > maxChunkLen) {
                chunks += current.toString()
                current.clear()
            }
            if (sentence.length > maxChunkLen) {
                chunks += sentence.chunked(maxChunkLen)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(sentence)
            }
        }
        if (current.isNotEmpty()) chunks += current.toString()
        return chunks
    }

    private fun combineWavFiles(files: List<File>, output: File) {
        val headerSize = 44
        val firstBytes = files.first().readBytes()
        if (firstBytes.size <= headerSize) return

        val header = firstBytes.copyOfRange(0, headerSize)
        var totalDataSize = 0
        val payloadChunks = mutableListOf<ByteArray>()
        files.forEach { file ->
            val bytes = file.readBytes()
            if (bytes.size > headerSize) {
                val pcm = bytes.copyOfRange(headerSize, bytes.size)
                payloadChunks += pcm
                totalDataSize += pcm.size
            }
        }

        val riffChunkSize = totalDataSize + 36
        writeLittleEndianInt(header, 4, riffChunkSize)
        writeLittleEndianInt(header, 40, totalDataSize)

        FileOutputStream(output).use { out ->
            out.write(header)
            payloadChunks.forEach { out.write(it) }
        }
    }

    private fun writeLittleEndianInt(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value shr 8) and 0xFF).toByte()
        target[offset + 2] = ((value shr 16) and 0xFF).toByte()
        target[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun parseDocUtteranceId(utteranceId: String?): Pair<Int, Int>? {
        if (utteranceId == null || !utteranceId.startsWith("lv_")) return null
        val parts = utteranceId.split('_')
        if (parts.size != 3) return null
        val token = parts[1].toIntOrNull() ?: return null
        val index = parts[2].toIntOrNull() ?: return null
        return token to index
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
                .also { audioFocusRequest = it }
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusListener)
        }
    }

    fun release() {
        isReleased = true
        sessionToken.incrementAndGet()
        abandonAudioFocus()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
