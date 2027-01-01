package com.example.data.model

import androidx.compose.runtime.Immutable

enum class VoiceEngineMode(val label: String) {
    LOCAL_TTS("TTS Local"),
    REMOTE_GITHUB("GitHub IA"),
}

enum class GitHubTtsEngine(
    val displayName: String,
    val repoSlug: String,
    val repoUrl: String,
    val licenseLabel: String,
    val supportsCloning: Boolean,
    val multilingual: Boolean,
    val defaultPath: String,
    val defaultPortHint: String,
    val summary: String,
    val endpointHint: String,
) {
    CHATTERBOX(
        displayName = "Chatterbox",
        repoSlug = "resemble-ai/chatterbox",
        repoUrl = "https://github.com/resemble-ai/chatterbox",
        licenseLabel = "MIT",
        supportsCloning = true,
        multilingual = true,
        defaultPath = "/v1/audio/speech",
        defaultPortHint = "http://192.168.1.50:8004",
        summary = "Alternativa líder de código abierto con licencia comercial MIT y prosodia muy natural estilo ElevenLabs.",
        endpointHint = "Compatible con API OpenAI (chatterbox-tts-api)",
    ),
    FISH_SPEECH(
        displayName = "Fish Speech",
        repoSlug = "fishaudio/fish-speech",
        repoUrl = "https://github.com/fishaudio/fish-speech",
        licenseLabel = "CC-BY-NC-SA",
        supportsCloning = true,
        multilingual = true,
        defaultPath = "/v1/tts",
        defaultPortHint = "http://192.168.1.50:8080",
        summary = "Modelo DualAR expresivo ideal para audiolibros, diálogos largos y clonación multilingüe.",
        endpointHint = "Usa POST /v1/tts con reference_id o audio de referencia",
    ),
    F5_TTS(
        displayName = "F5-TTS",
        repoSlug = "SWivid/F5-TTS",
        repoUrl = "https://github.com/SWivid/F5-TTS",
        licenseLabel = "CC-BY-NC-4.0",
        supportsCloning = true,
        multilingual = true,
        defaultPath = "/v1/audio/speech",
        defaultPortHint = "http://192.168.1.50:7860",
        summary = "Síntesis por flow-matching con pausas respiratorias fluidas y clonación zero-shot con audio corto.",
        endpointHint = "Usa servidor wrapper compatible /v1/audio/speech",
    ),
    XTTS_V2(
        displayName = "Coqui XTTS-v2",
        repoSlug = "coqui-ai/TTS",
        repoUrl = "https://github.com/coqui-ai/TTS",
        licenseLabel = "CPML (No com.)",
        supportsCloning = true,
        multilingual = true,
        defaultPath = "/tts_to_audio",
        defaultPortHint = "http://192.168.1.50:8020",
        summary = "Clonación multilingüe clásica con excelente soporte para español usando solo 6–15 s de referencia.",
        endpointHint = "Compatible con xtts-api-server (POST /tts_to_audio)",
    ),
    KOKORO(
        displayName = "Kokoro 82M",
        repoSlug = "hexgrad/kokoro",
        repoUrl = "https://github.com/hexgrad/kokoro",
        licenseLabel = "Apache 2.0",
        supportsCloning = false,
        multilingual = true,
        defaultPath = "/v1/audio/speech",
        defaultPortHint = "http://192.168.1.50:8880",
        summary = "Ultraligero y rapidísimo incluso en CPU; ideal para narración rápida con voces integradas.",
        endpointHint = "Compatible con Kokoro-FastAPI (POST /v1/audio/speech)",
    ),
}

enum class VoiceOwnerType(val label: String) {
    SELF("Mi propia voz"),
    OTHER_WITH_PERMISSION("Otra persona con permiso"),
}

@Immutable
data class ClonedVoiceProfile(
    val id: Long = 0,
    val name: String,
    val languageTag: String = "es-ES",
    val ownerType: VoiceOwnerType = VoiceOwnerType.SELF,
    val ownerName: String,
    val audioFilePath: String,
    val durationMs: Long = 0L,
    val referenceTranscript: String = "",
    val preferredEngine: GitHubTtsEngine = GitHubTtsEngine.CHATTERBOX,
    val consentNote: String = "",
    val consentGrantedAt: Long = System.currentTimeMillis(),
    val consentHash: String = "",
)

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val message: String) : ConnectionTestState
    data class Error(val message: String) : ConnectionTestState
}
