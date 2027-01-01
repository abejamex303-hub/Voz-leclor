package com.example.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.LectorDatabase
import com.example.data.model.AppDestination
import com.example.data.model.ClonedVoiceProfile
import com.example.data.model.ConnectionTestState
import com.example.data.model.ExportState
import com.example.data.model.GitHubTtsEngine
import com.example.data.model.LibraryFilter
import com.example.data.model.ReaderDocument
import com.example.data.model.ReaderFontStyle
import com.example.data.model.SentenceItem
import com.example.data.model.SleepTimerOption
import com.example.data.model.ThemeMode
import com.example.data.model.TtsInitState
import com.example.data.model.UserPreferences
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceInfo
import com.example.data.model.VoiceOwnerType
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ClonedVoiceRepository
import com.example.data.repository.DocumentRepository
import com.example.tts.RemoteTtsClient
import com.example.tts.TextSegmenter
import com.example.tts.TtsController
import com.example.tts.VoiceSampleRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader

enum class VoicesSubTab(val label: String) {
    DEVICE("Dispositivo"),
    GITHUB("GitHub IA"),
    CLONING("Clonación"),
}

data class LectorUiState(
    val destination: AppDestination = AppDestination.LIBRARY,
    val voicesSubTab: VoicesSubTab = VoicesSubTab.DEVICE,
    val documents: List<ReaderDocument> = emptyList(),
    val filteredDocuments: List<ReaderDocument> = emptyList(),
    val searchQuery: String = "",
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
    val activeDocument: ReaderDocument? = null,
    val activeSentences: List<SentenceItem> = emptyList(),
    val currentSentenceIndex: Int = 0,
    val wordRangeStart: Int = -1,
    val wordRangeEnd: Int = -1,
    val isSpeaking: Boolean = false,
    val isSynthesizingRemote: Boolean = false,
    val ttsInitState: TtsInitState = TtsInitState.INITIALIZING,
    val availableVoices: List<VoiceInfo> = emptyList(),
    val activeVoiceName: String? = null,
    val ttsError: String? = null,
    val preferences: UserPreferences = UserPreferences(),
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingSeconds: Int? = null,
    val exportState: ExportState = ExportState.Idle,
    val isEditorVisible: Boolean = false,
    val editingDocument: ReaderDocument? = null,
    val voiceLanguageFilter: String = "ES",
    val clonedVoices: List<ClonedVoiceProfile> = emptyList(),
    val isCloneSheetVisible: Boolean = false,
    val connectionTestState: ConnectionTestState = ConnectionTestState.Idle,
    val playingSampleVoiceId: Long? = null,
) {
    val resumeCandidate: ReaderDocument?
        get() = documents.firstOrNull { !it.isCompleted && it.sentenceCount > 0 } ?: documents.firstOrNull()

    val activeClonedVoice: ClonedVoiceProfile?
        get() = preferences.activeClonedVoiceId?.let { id -> clonedVoices.find { it.id == id } }

    val activeEngineChipLabel: String
        get() = if (preferences.voiceEngineMode == VoiceEngineMode.REMOTE_GITHUB) {
            val cloned = activeClonedVoice
            if (cloned != null) "${preferences.githubEngine.displayName} · ${cloned.name}"
            else preferences.githubEngine.displayName
        } else {
            "Voces"
        }

    val currentWordProgressSeconds: Int
        get() {
            val doc = activeDocument ?: return 0
            val wpm = (158f * preferences.speechRate.coerceIn(0.5f, 2.5f)).coerceAtLeast(60f)
            val wordsBefore = activeSentences
                .take(currentSentenceIndex.coerceAtMost(activeSentences.size))
                .sumOf { it.wordCount }
            return ((wordsBefore / wpm) * 60f).toInt().coerceAtMost(doc.estimatedTotalSeconds(preferences.speechRate))
        }
}

class LectorViewModel(application: Application) : AndroidViewModel(application) {

    private val database = LectorDatabase.getInstance(application)
    private val repository = DocumentRepository(database.documentDao())
    private val clonedVoiceRepository = ClonedVoiceRepository(application, database.clonedVoiceDao())
    private val prefsRepository = UserPreferencesRepository(application)
    private val remoteTtsClient = RemoteTtsClient()
    private val sampleRecorder = VoiceSampleRecorder(application)

    private val _destination = MutableStateFlow(AppDestination.LIBRARY)
    private val _voicesSubTab = MutableStateFlow(VoicesSubTab.DEVICE)
    private val _searchQuery = MutableStateFlow("")
    private val _activeFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _activeDocument = MutableStateFlow<ReaderDocument?>(null)
    private val _activeSentences = MutableStateFlow<List<SentenceItem>>(emptyList())
    private val _sleepTimerOption = MutableStateFlow(SleepTimerOption.OFF)
    private val _sleepRemainingSeconds = MutableStateFlow<Int?>(null)
    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    private val _isEditorVisible = MutableStateFlow(false)
    private val _editingDocument = MutableStateFlow<ReaderDocument?>(null)
    private val _voiceLanguageFilter = MutableStateFlow("ES")

    private val _isCloneSheetVisible = MutableStateFlow(false)
    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    private val _playingSampleVoiceId = MutableStateFlow<Long?>(null)

    private val _remoteSpeaking = MutableStateFlow(false)
    private val _remoteSynthesizing = MutableStateFlow(false)
    private val _remoteSentenceIndex = MutableStateFlow(0)
    private val _remoteError = MutableStateFlow<String?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var sleepTimerJob: Job? = null
    private var remotePlaybackJob: Job? = null
    private var remoteMediaPlayer: MediaPlayer? = null

    private val ttsController = TtsController(
        context = application,
        onSentenceChanged = { sentenceIdx ->
            updateDocProgress(sentenceIdx, isCompleted = false)
        },
        onDocumentFinished = {
            handleDocumentFinished()
        },
    )

    private val documentsFlow = repository.observeDocuments()
    private val clonedVoicesFlow = clonedVoiceRepository.observeVoices()
    private val preferencesFlow = prefsRepository.preferencesFlow

    private val coreBundle = combine(
        _destination,
        documentsFlow,
        _searchQuery,
        _activeFilter,
        _activeDocument,
    ) { dest, docs, query, filter, activeDoc ->
        CoreBundle(dest, docs, query, filter, activeDoc)
    }

    private val readerBundle = combine(
        _activeSentences,
        ttsController.state,
        preferencesFlow,
        _sleepTimerOption,
        _sleepRemainingSeconds,
    ) { sentences, ttsSnap, prefs, timerOpt, remaining ->
        ReaderBundle(sentences, ttsSnap, prefs, timerOpt, remaining)
    }

    private val remotePlaybackBundle = combine(
        _remoteSpeaking,
        _remoteSynthesizing,
        _remoteSentenceIndex,
        _remoteError,
    ) { speaking, synth, idx, err ->
        RemotePlaybackBundle(speaking, synth, idx, err)
    }

    private val overlayBundle = combine(
        _exportState,
        _isEditorVisible,
        _editingDocument,
        _voiceLanguageFilter,
        _voicesSubTab,
    ) { export, editorVisible, editingDoc, voiceFilter, subTab ->
        OverlayBundle(export, editorVisible, editingDoc, voiceFilter, subTab)
    }

    private val cloningBundle = combine(
        clonedVoicesFlow,
        _isCloneSheetVisible,
        _connectionTestState,
        _playingSampleVoiceId,
    ) { voices, sheetVisible, connState, playingSampleId ->
        CloningBundle(voices, sheetVisible, connState, playingSampleId)
    }

    val uiState: StateFlow<LectorUiState> = combine(
        coreBundle,
        readerBundle,
        remotePlaybackBundle,
        overlayBundle,
        cloningBundle,
    ) { core, reader, remote, overlay, cloning ->
        val filtered = filterDocuments(core.documents, core.searchQuery, core.activeFilter)
        val syncedActive = core.activeDocument?.let { active ->
            core.documents.find { it.id == active.id } ?: active
        }
        val usingRemote = reader.preferences.voiceEngineMode == VoiceEngineMode.REMOTE_GITHUB
        val effectiveSpeaking = if (usingRemote) remote.isSpeaking else reader.ttsState.isSpeaking
        val effectiveSentence = if (usingRemote) remote.sentenceIndex else reader.ttsState.currentSentenceIndex
        val effectiveError = if (usingRemote) remote.error else reader.ttsState.statusError

        LectorUiState(
            destination = core.destination,
            voicesSubTab = overlay.voicesSubTab,
            documents = core.documents,
            filteredDocuments = filtered,
            searchQuery = core.searchQuery,
            activeFilter = core.activeFilter,
            activeDocument = syncedActive,
            activeSentences = reader.sentences,
            currentSentenceIndex = effectiveSentence,
            wordRangeStart = if (usingRemote) -1 else reader.ttsState.wordRangeStart,
            wordRangeEnd = if (usingRemote) -1 else reader.ttsState.wordRangeEnd,
            isSpeaking = effectiveSpeaking,
            isSynthesizingRemote = usingRemote && remote.isSynthesizing,
            ttsInitState = reader.ttsState.initState,
            availableVoices = reader.ttsState.availableVoices,
            activeVoiceName = reader.ttsState.activeVoiceName,
            ttsError = effectiveError,
            preferences = reader.preferences,
            sleepTimerOption = reader.sleepOption,
            sleepRemainingSeconds = reader.sleepRemainingSeconds,
            exportState = overlay.exportState,
            isEditorVisible = overlay.isEditorVisible,
            editingDocument = overlay.editingDocument,
            voiceLanguageFilter = overlay.voiceLanguageFilter,
            clonedVoices = cloning.clonedVoices,
            isCloneSheetVisible = cloning.isCloneSheetVisible,
            connectionTestState = cloning.connectionTestState,
            playingSampleVoiceId = cloning.playingSampleVoiceId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LectorUiState(),
    )

    init {
        viewModelScope.launch {
            preferencesFlow.collect { prefs ->
                ttsController.applySettings(
                    rate = prefs.speechRate,
                    pitch = prefs.speechPitch,
                    voiceName = prefs.selectedVoiceName,
                )
            }
        }
        viewModelScope.launch {
            var initialized = false
            ttsController.state.collect { snap ->
                if (!initialized && snap.initState == TtsInitState.READY) {
                    initialized = true
                    val currentPrefs = uiState.value.preferences
                    ttsController.applySettings(
                        rate = currentPrefs.speechRate,
                        pitch = currentPrefs.speechPitch,
                        voiceName = currentPrefs.selectedVoiceName,
                    )
                    val hasSpanish = snap.availableVoices.any { it.isSpanish }
                    if (!hasSpanish && _voiceLanguageFilter.value == "ES") {
                        _voiceLanguageFilter.value = "ALL"
                    }
                }
            }
        }
    }

    private fun updateDocProgress(sentenceIdx: Int, isCompleted: Boolean) {
        val doc = _activeDocument.value ?: return
        val updated = doc.copy(
            currentSentenceIndex = sentenceIdx,
            isCompleted = isCompleted,
            lastReadAt = System.currentTimeMillis(),
        )
        _activeDocument.value = updated
        viewModelScope.launch {
            repository.updateProgress(doc.id, sentenceIdx, isCompleted = isCompleted)
        }
    }

    private fun filterDocuments(
        docs: List<ReaderDocument>,
        query: String,
        filter: LibraryFilter,
    ): List<ReaderDocument> {
        val byFilter = when (filter) {
            LibraryFilter.ALL -> docs
            LibraryFilter.IN_PROGRESS -> docs.filter { !it.isCompleted && it.currentSentenceIndex > 0 }
            LibraryFilter.FAVORITES -> docs.filter { it.isFavorite }
            LibraryFilter.COMPLETED -> docs.filter { it.isCompleted }
        }
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return byFilter
        return byFilter.filter {
            it.title.lowercase().contains(trimmed) ||
                it.content.lowercase().contains(trimmed) ||
                it.sourceLabel.lowercase().contains(trimmed)
        }
    }

    fun navigateTo(destination: AppDestination) {
        _destination.value = destination
    }

    fun selectVoicesSubTab(tab: VoicesSubTab) {
        _voicesSubTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: LibraryFilter) {
        _activeFilter.value = filter
    }

    fun setVoiceLanguageFilter(code: String) {
        _voiceLanguageFilter.value = code
    }

    fun openNewEditor() {
        _editingDocument.value = null
        _isEditorVisible.value = true
    }

    fun openEditEditor(document: ReaderDocument) {
        _editingDocument.value = document
        _isEditorVisible.value = true
    }

    fun dismissEditor() {
        _isEditorVisible.value = false
        _editingDocument.value = null
    }

    fun saveEditorDocument(title: String, content: String, startReading: Boolean) {
        if (content.isBlank()) {
            _messages.tryEmit("Escribe o pega algún texto antes de guardar.")
            return
        }
        val existing = _editingDocument.value
        _isEditorVisible.value = false
        _editingDocument.value = null

        viewModelScope.launch {
            val saved = if (existing == null) {
                repository.saveNewDocument(title, content, sourceLabel = "Nota")
            } else {
                repository.updateDocument(existing, title, content)
            }
            if (startReading) {
                openDocument(saved, autoPlay = true)
            } else if (_activeDocument.value?.id == saved.id) {
                openDocument(saved, autoPlay = false)
                _messages.tryEmit("Documento actualizado.")
            } else {
                _messages.tryEmit("Guardado en tu biblioteca.")
            }
        }
    }

    fun saveQuickPastedText(text: String, sourceLabel: String = "Portapapeles", autoPlay: Boolean = true) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            _messages.tryEmit("El portapapeles no contiene texto.")
            return
        }
        viewModelScope.launch {
            val saved = repository.saveNewDocument(
                title = TextSegmenter.deriveTitle(cleaned),
                content = cleaned,
                sourceLabel = sourceLabel,
            )
            openDocument(saved, autoPlay = autoPlay)
        }
    }

    fun loadSampleDocument() {
        val app = getApplication<Application>()
        val title = app.getString(R.string.sample_doc_title)
        val body = app.getString(R.string.sample_doc_body)
        viewModelScope.launch {
            val saved = repository.saveNewDocument(title, body, sourceLabel = "Ejemplo")
            openDocument(saved, autoPlay = true)
        }
    }

    fun importDocumentFromUri(uri: Uri, displayName: String?) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val context = getApplication<Application>()
                    val resolver = context.contentResolver
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: error("No se pudo abrir el archivo.")
                    val rawText = runCatching { String(bytes, Charsets.UTF_8) }.getOrNull().orEmpty()
                    val lowerName = displayName?.lowercase().orEmpty()

                    if (lowerName.endsWith(".pdf") || lowerName.endsWith(".epub") || rawText.take(100).contains("%PDF") || rawText.contains("PK\u0003\u0004")) {
                        val sb = StringBuilder()
                        var currentWord = StringBuilder()
                        for (b in bytes) {
                            val ch = b.toInt().toChar()
                            if (ch in ' '..'~' || ch == '\n' || ch == '\r' || ch == '\t' || ch in 'á'..'ÿ') {
                                currentWord.append(ch)
                            } else {
                                if (currentWord.length >= 4) {
                                    sb.append(currentWord.toString().trim()).append(" ")
                                }
                                currentWord = StringBuilder()
                            }
                        }
                        if (currentWord.length >= 4) {
                            sb.append(currentWord.toString().trim())
                        }
                        val extracted = sb.toString().replace(Regex("\\s+"), " ").trim()
                        if (extracted.isNotBlank()) extracted else rawText
                    } else {
                        rawText.ifEmpty {
                            bytes.decodeToString()
                        }
                    }
                }
            }
            readResult.onSuccess { text ->
                val cleaned = text.trim()
                if (cleaned.isEmpty()) {
                    _messages.tryEmit("El archivo está vacío o no se pudo extraer texto.")
                    return@onSuccess
                }
                val cleanTitle = displayName
                    ?.substringBeforeLast('.')
                    ?.replace('_', ' ')
                    ?.trim()
                    .orEmpty()
                val ext = displayName?.substringAfterLast('.', "")?.uppercase().orEmpty()
                val source = if (ext.isNotBlank()) "Drive ($ext)" else "Google Drive"
                val saved = repository.saveNewDocument(
                    title = cleanTitle.ifEmpty { TextSegmenter.deriveTitle(cleaned) },
                    content = cleaned,
                    sourceLabel = source,
                )
                openDocument(saved, autoPlay = true)
                _messages.tryEmit("Importado desde Drive: ${saved.title}")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "No se pudo leer el archivo seleccionado de Google Drive.")
            }
        }
    }

    fun openDocument(document: ReaderDocument, autoPlay: Boolean = false) {
        val sentences = TextSegmenter.segment(document.content)
        val startIndex = if (document.isCompleted) 0 else document.currentSentenceIndex
            .coerceIn(0, (sentences.size - 1).coerceAtLeast(0))

        pauseAllPlayback()
        _activeDocument.value = document.copy(currentSentenceIndex = startIndex)
        _activeSentences.value = sentences
        _remoteSentenceIndex.value = startIndex
        _remoteError.value = null
        ttsController.loadDocumentSentences(sentences, startIndex)
        _destination.value = AppDestination.READER

        if (autoPlay && sentences.isNotEmpty()) {
            playFromActiveEngine(startIndex)
        }
    }

    private fun isRemoteMode(): Boolean =
        uiState.value.preferences.voiceEngineMode == VoiceEngineMode.REMOTE_GITHUB

    private fun playFromActiveEngine(startIndex: Int) {
        if (isRemoteMode()) {
            ttsController.pause()
            playRemoteFrom(startIndex)
        } else {
            stopRemotePlayback()
            ttsController.playFrom(startIndex)
        }
    }

    private fun pauseAllPlayback() {
        ttsController.pause()
        stopRemotePlayback()
    }

    fun togglePlayPause() {
        val doc = _activeDocument.value ?: return
        val sentences = _activeSentences.value
        if (sentences.isEmpty()) return

        if (isRemoteMode()) {
            if (_remoteSpeaking.value || _remoteSynthesizing.value) {
                stopRemotePlayback()
            } else {
                val startIndex = if (doc.isCompleted && _remoteSentenceIndex.value >= sentences.lastIndex) {
                    0
                } else {
                    _remoteSentenceIndex.value.coerceIn(0, sentences.lastIndex)
                }
                playRemoteFrom(startIndex)
            }
        } else {
            val state = ttsController.state.value
            if (state.isSpeaking) {
                ttsController.pause()
                return
            }
            val startIndex = if (doc.isCompleted && state.currentSentenceIndex >= sentences.lastIndex) {
                0
            } else {
                state.currentSentenceIndex.coerceIn(0, sentences.lastIndex)
            }
            ttsController.playFrom(startIndex)
        }
    }

    private fun playRemoteFrom(startIndex: Int) {
        val sentences = _activeSentences.value
        if (sentences.isEmpty()) return
        val prefs = uiState.value.preferences
        val cloned = uiState.value.activeClonedVoice
        val clampedStart = startIndex.coerceIn(0, sentences.lastIndex)

        stopRemotePlayback()
        _remoteError.value = null
        _remoteSentenceIndex.value = clampedStart
        _remoteSpeaking.value = true

        remotePlaybackJob = viewModelScope.launch {
            for (idx in clampedStart until sentences.size) {
                _remoteSentenceIndex.value = idx
                updateDocProgress(idx, isCompleted = false)
                _remoteSynthesizing.value = true

                val result = remoteTtsClient.synthesizeSentence(
                    engine = prefs.githubEngine,
                    rawBaseUrl = prefs.remoteServerUrl,
                    apiToken = prefs.remoteApiToken,
                    remoteVoiceId = prefs.remoteVoiceId,
                    text = sentences[idx].text,
                    speechRate = prefs.speechRate,
                    clonedVoice = cloned,
                )

                _remoteSynthesizing.value = false

                val audio = result.getOrElse { err ->
                    val msg = err.message ?: "No se pudo conectar al servidor GitHub TTS."
                    _remoteError.value = msg
                    _remoteSpeaking.value = false
                    _messages.tryEmit(msg)
                    return@launch
                }

                val tempFile = File(
                    getApplication<Application>().cacheDir,
                    "remote_tts_${System.currentTimeMillis()}.${audio.extension}"
                )
                try {
                    withContext(Dispatchers.IO) { tempFile.writeBytes(audio.bytes) }
                    val playedOk = playAudioFileSuspend(tempFile)
                    if (!playedOk) {
                        _remoteSpeaking.value = false
                        _remoteError.value = "Error reproduciendo audio devuelto por ${prefs.githubEngine.displayName}."
                        return@launch
                    }
                } finally {
                    tempFile.delete()
                }
            }

            _remoteSpeaking.value = false
            handleDocumentFinished()
        }
    }

    private suspend fun playAudioFileSuspend(file: File): Boolean = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    releaseRemotePlayer()
                    if (cont.isActive) cont.resumeWith(Result.success(true))
                }
                setOnErrorListener { _, _, _ ->
                    releaseRemotePlayer()
                    if (cont.isActive) cont.resumeWith(Result.success(false))
                    true
                }
                prepare()
                start()
            }
            remoteMediaPlayer = mp
            cont.invokeOnCancellation {
                releaseRemotePlayer()
            }
        } catch (_: Exception) {
            releaseRemotePlayer()
            if (cont.isActive) cont.resumeWith(Result.success(false))
        }
    }

    private fun releaseRemotePlayer() {
        val player = remoteMediaPlayer ?: return
        remoteMediaPlayer = null
        runCatching { if (player.isPlaying) player.stop() }
        runCatching { player.reset() }
        runCatching { player.release() }
    }

    private fun stopRemotePlayback() {
        remotePlaybackJob?.cancel()
        remotePlaybackJob = null
        releaseRemotePlayer()
        _remoteSpeaking.value = false
        _remoteSynthesizing.value = false
    }

    fun jumpToSentence(index: Int, autoPlay: Boolean = true) {
        val sentences = _activeSentences.value
        if (sentences.isEmpty()) return
        val clamped = index.coerceIn(0, sentences.lastIndex)
        updateDocProgress(clamped, isCompleted = false)
        if (isRemoteMode()) {
            _remoteSentenceIndex.value = clamped
            if (autoPlay || _remoteSpeaking.value) {
                playRemoteFrom(clamped)
            }
        } else {
            if (autoPlay || ttsController.state.value.isSpeaking) {
                ttsController.playFrom(clamped)
            } else {
                ttsController.loadDocumentSentences(sentences, clamped)
            }
        }
    }

    fun skipPrevious() {
        val current = uiState.value.currentSentenceIndex
        jumpToSentence(current - 1, autoPlay = uiState.value.isSpeaking)
    }

    fun skipNext() {
        val current = uiState.value.currentSentenceIndex
        jumpToSentence(current + 1, autoPlay = uiState.value.isSpeaking)
    }

    fun stopPlayback() {
        val doc = _activeDocument.value
        stopRemotePlayback()
        ttsController.stopAndReset()
        _remoteSentenceIndex.value = 0
        if (doc != null) {
            updateDocProgress(0, isCompleted = false)
        }
    }

    private fun handleDocumentFinished() {
        val doc = _activeDocument.value ?: return
        updateDocProgress((doc.sentenceCount - 1).coerceAtLeast(0), isCompleted = true)

        if (_sleepTimerOption.value == SleepTimerOption.END_OF_DOC) {
            setSleepTimer(SleepTimerOption.OFF)
            _messages.tryEmit("Temporizador completado al final del texto.")
            return
        }

        if (uiState.value.preferences.autoPlayNext) {
            val docs = uiState.value.documents
            val currentIdx = docs.indexOfFirst { it.id == doc.id }
            val nextDoc = if (currentIdx >= 0 && currentIdx + 1 < docs.size) docs[currentIdx + 1] else null
            if (nextDoc != null) {
                openDocument(nextDoc, autoPlay = true)
                _messages.tryEmit("Siguiente: ${nextDoc.title}")
            }
        }
    }

    fun toggleFavorite(document: ReaderDocument) {
        viewModelScope.launch {
            repository.toggleFavorite(document.id, !document.isFavorite)
        }
    }

    fun deleteDocument(document: ReaderDocument) {
        if (_activeDocument.value?.id == document.id) {
            pauseAllPlayback()
            _activeDocument.value = null
            _activeSentences.value = emptyList()
        }
        viewModelScope.launch {
            repository.deleteDocument(document.id)
            _messages.tryEmit("Documento eliminado.")
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { prefsRepository.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { prefsRepository.setSpeechPitch(pitch) }
    }

    fun selectVoice(voiceName: String?) {
        viewModelScope.launch {
            prefsRepository.setSelectedVoice(voiceName)
            prefsRepository.setVoiceEngineMode(VoiceEngineMode.LOCAL_TTS)
            prefsRepository.setActiveClonedVoiceId(null)
        }
    }

    fun previewVoice(voiceName: String? = null) {
        stopRemotePlayback()
        val sample = getApplication<Application>().getString(R.string.tts_sample_phrase)
        if (voiceName != null) {
            viewModelScope.launch {
                prefsRepository.setSelectedVoice(voiceName)
                prefsRepository.setVoiceEngineMode(VoiceEngineMode.LOCAL_TTS)
                val prefs = uiState.value.preferences
                ttsController.applySettings(prefs.speechRate, prefs.speechPitch, voiceName)
                ttsController.speakPreview(sample)
            }
        } else {
            ttsController.speakPreview(sample)
        }
    }

    fun setVoiceEngineMode(mode: VoiceEngineMode) {
        pauseAllPlayback()
        _remoteError.value = null
        viewModelScope.launch {
            prefsRepository.setVoiceEngineMode(mode)
            if (mode == VoiceEngineMode.LOCAL_TTS) {
                _messages.tryEmit("Motor cambiado a TTS Local del dispositivo.")
            } else {
                _messages.tryEmit("Motor cambiado a ${uiState.value.preferences.githubEngine.displayName} (GitHub IA).")
            }
        }
    }

    fun saveGitHubConfig(
        engine: GitHubTtsEngine,
        serverUrl: String,
        apiToken: String,
        voiceId: String,
    ) {
        viewModelScope.launch {
            prefsRepository.setGitHubEngineConfig(engine, serverUrl, apiToken, voiceId)
        }
    }

    fun testGitHubConnection(engine: GitHubTtsEngine, serverUrl: String, apiToken: String) {
        _connectionTestState.value = ConnectionTestState.Testing
        viewModelScope.launch {
            val result = remoteTtsClient.testConnection(engine, serverUrl, apiToken)
            result.onSuccess { msg ->
                _connectionTestState.value = ConnectionTestState.Success(msg)
            }.onFailure { err ->
                _connectionTestState.value = ConnectionTestState.Error(
                    err.message ?: "No se pudo conectar al servidor."
                )
            }
        }
    }

    fun openCloneSheet() {
        _isCloneSheetVisible.value = true
    }

    fun dismissCloneSheet() {
        _isCloneSheetVisible.value = false
    }

    suspend fun importAudioSample(uri: Uri, hintExt: String): Result<Pair<File, Long>> {
        return clonedVoiceRepository.copyAudioUriToTempFile(uri, hintExt)
    }

    fun saveConsentedClonedVoice(
        name: String,
        languageTag: String,
        ownerType: VoiceOwnerType,
        ownerName: String,
        audioFile: File,
        transcript: String,
        engine: GitHubTtsEngine,
        consentNote: String,
    ) {
        _isCloneSheetVisible.value = false
        viewModelScope.launch {
            val result = clonedVoiceRepository.saveConsentedVoice(
                name = name,
                languageTag = languageTag,
                ownerType = ownerType,
                ownerName = ownerName,
                sourceAudioFile = audioFile,
                referenceTranscript = transcript,
                preferredEngine = engine,
                consentNote = consentNote,
            )
            result.onSuccess { saved ->
                prefsRepository.setActiveClonedVoiceId(saved.id)
                prefsRepository.setVoiceEngineMode(VoiceEngineMode.REMOTE_GITHUB)
                prefsRepository.setGitHubEngineConfig(
                    engine = engine,
                    serverUrl = uiState.value.preferences.remoteServerUrl,
                    apiToken = uiState.value.preferences.remoteApiToken,
                    voiceId = uiState.value.preferences.remoteVoiceId,
                )
                _messages.tryEmit("Voz autorizada guardada: ${saved.name} (Huella ${saved.consentHash}).")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "No se pudo guardar la voz clonada.")
            }
        }
    }

    fun useClonedVoice(profile: ClonedVoiceProfile) {
        pauseAllPlayback()
        viewModelScope.launch {
            prefsRepository.setActiveClonedVoiceId(profile.id)
            prefsRepository.setVoiceEngineMode(VoiceEngineMode.REMOTE_GITHUB)
            prefsRepository.setGitHubEngineConfig(
                engine = profile.preferredEngine,
                serverUrl = uiState.value.preferences.remoteServerUrl,
                apiToken = uiState.value.preferences.remoteApiToken,
                voiceId = uiState.value.preferences.remoteVoiceId,
            )
            val missingServer = uiState.value.preferences.remoteServerUrl.isBlank()
            if (missingServer) {
                _voicesSubTab.value = VoicesSubTab.GITHUB
                _messages.tryEmit("Voz «${profile.name}» seleccionada. Configura la URL de ${profile.preferredEngine.displayName}.")
            } else {
                _messages.tryEmit("Voz activa: ${profile.name} (${profile.preferredEngine.displayName}).")
            }
        }
    }

    fun togglePlayClonedSample(profile: ClonedVoiceProfile) {
        if (_playingSampleVoiceId.value == profile.id) {
            sampleRecorder.stopPlayback()
            _playingSampleVoiceId.value = null
            return
        }
        pauseAllPlayback()
        _playingSampleVoiceId.value = profile.id
        sampleRecorder.playSample(
            file = File(profile.audioFilePath),
            onFinished = { _playingSampleVoiceId.value = null },
            onError = { msg ->
                _playingSampleVoiceId.value = null
                _messages.tryEmit(msg)
            },
        )
    }

    fun deleteClonedVoice(profile: ClonedVoiceProfile) {
        if (_playingSampleVoiceId.value == profile.id) {
            sampleRecorder.stopPlayback()
            _playingSampleVoiceId.value = null
        }
        viewModelScope.launch {
            if (uiState.value.preferences.activeClonedVoiceId == profile.id) {
                prefsRepository.setActiveClonedVoiceId(null)
            }
            clonedVoiceRepository.revokeAndDeleteVoice(profile)
            _messages.tryEmit("Permiso revocado y voz eliminada.")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepository.setThemeMode(mode) }
    }

    fun toggleQuickDarkMode(currentlyDark: Boolean) {
        val target = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(target)
    }

    fun setFontStyle(style: ReaderFontStyle) {
        viewModelScope.launch { prefsRepository.setFontStyle(style) }
    }

    fun setFontSizeSp(sizeSp: Float) {
        viewModelScope.launch { prefsRepository.setFontSizeSp(sizeSp) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setKeepScreenOn(enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setAutoPlayNext(enabled) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        _sleepTimerOption.value = option
        val minutes = option.durationMinutes
        if (minutes == null || minutes < 0) {
            _sleepRemainingSeconds.value = null
            if (option == SleepTimerOption.END_OF_DOC) {
                _messages.tryEmit("Se pausará al terminar este documento.")
            }
            return
        }

        _sleepRemainingSeconds.value = minutes * 60
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes * 60
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _sleepRemainingSeconds.value = remaining
            }
            pauseAllPlayback()
            _sleepTimerOption.value = SleepTimerOption.OFF
            _sleepRemainingSeconds.value = null
            _messages.tryEmit("Temporizador finalizado. Lectura pausada.")
        }
        _messages.tryEmit("Temporizador activado: ${option.label}.")
    }

    fun exportActiveDocumentToWav(destinationUri: Uri) {
        val doc = _activeDocument.value ?: return
        _exportState.value = ExportState.Exporting(doc.title)
        viewModelScope.launch {
            val result = if (isRemoteMode()) {
                val prefs = uiState.value.preferences
                remoteTtsClient.synthesizeSentence(
                    engine = prefs.githubEngine,
                    rawBaseUrl = prefs.remoteServerUrl,
                    apiToken = prefs.remoteApiToken,
                    remoteVoiceId = prefs.remoteVoiceId,
                    text = doc.content,
                    speechRate = prefs.speechRate,
                    clonedVoice = uiState.value.activeClonedVoice,
                ).mapCatching { audio ->
                    withContext(Dispatchers.IO) {
                        val out = getApplication<Application>().contentResolver.openOutputStream(destinationUri)
                            ?: error("No se pudo abrir la ubicación elegida.")
                        out.use { it.write(audio.bytes) }
                        audio.bytes.size.toLong()
                    }
                }
            } else {
                ttsController.exportToWav(doc.content, destinationUri)
            }

            result.onSuccess { bytes ->
                val kb = (bytes / 1024L).coerceAtLeast(1L)
                _exportState.value = ExportState.Success("Audio guardado ($kb KB)")
                _messages.tryEmit("Audio exportado correctamente ($kb KB).")
            }.onFailure { err ->
                val msg = err.message ?: "Error al exportar el audio."
                _exportState.value = ExportState.Error(msg)
                _messages.tryEmit(msg)
            }
        }
    }

    fun clearExportState() {
        _exportState.value = ExportState.Idle
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        stopRemotePlayback()
        sampleRecorder.release()
        ttsController.release()
        super.onCleared()
    }

    private data class CoreBundle(
        val destination: AppDestination,
        val documents: List<ReaderDocument>,
        val searchQuery: String,
        val activeFilter: LibraryFilter,
        val activeDocument: ReaderDocument?,
    )

    private data class ReaderBundle(
        val sentences: List<SentenceItem>,
        val ttsState: com.example.tts.TtsPlaybackSnapshot,
        val preferences: UserPreferences,
        val sleepOption: SleepTimerOption,
        val sleepRemainingSeconds: Int?,
    )

    private data class RemotePlaybackBundle(
        val isSpeaking: Boolean,
        val isSynthesizing: Boolean,
        val sentenceIndex: Int,
        val error: String?,
    )

    private data class OverlayBundle(
        val exportState: ExportState,
        val isEditorVisible: Boolean,
        val editingDocument: ReaderDocument?,
        val voiceLanguageFilter: String,
        val voicesSubTab: VoicesSubTab,
    )

    private data class CloningBundle(
        val clonedVoices: List<ClonedVoiceProfile>,
        val isCloneSheetVisible: Boolean,
        val connectionTestState: ConnectionTestState,
        val playingSampleVoiceId: Long?,
    )
}
