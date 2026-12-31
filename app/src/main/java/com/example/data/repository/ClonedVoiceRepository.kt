package com.example.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.data.local.ClonedVoiceDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.ClonedVoiceProfile
import com.example.data.model.GitHubTtsEngine
import com.example.data.model.VoiceOwnerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class ClonedVoiceRepository(
    private val context: Context,
    private val dao: ClonedVoiceDao,
) {
    private val voicesDir: File
        get() = File(context.filesDir, "cloned_voices").apply { if (!exists()) mkdirs() }

    fun observeVoices(): Flow<List<ClonedVoiceProfile>> {
        return dao.observeAllVoices().map { list -> list.map { it.toDomain() } }
    }

    suspend fun getVoiceById(id: Long): ClonedVoiceProfile? = dao.getVoiceById(id)?.toDomain()

    suspend fun copyAudioUriToTempFile(uri: Uri, hintExt: String = "m4a"): Result<Pair<File, Long>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeExt = hintExt.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "wav" }
                val dest = File(voicesDir, "import_${System.currentTimeMillis()}.$safeExt")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: error("No se pudo leer el archivo de audio seleccionado.")
                if (!dest.exists() || dest.length() < 128L) {
                    dest.delete()
                    error("El archivo de audio parece vacío o dañado.")
                }
                val duration = readDurationMs(dest)
                dest to duration
            }
        }

    suspend fun saveConsentedVoice(
        name: String,
        languageTag: String,
        ownerType: VoiceOwnerType,
        ownerName: String,
        sourceAudioFile: File,
        referenceTranscript: String,
        preferredEngine: GitHubTtsEngine,
        consentNote: String,
    ): Result<ClonedVoiceProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = name.trim().ifBlank { error("Ingresa un nombre para la voz.") }
            val cleanOwner = ownerName.trim().ifBlank { error("Indica el nombre del titular de la voz.") }
            if (!sourceAudioFile.exists() || sourceAudioFile.length() == 0L) {
                error("No se encontró la muestra de audio de referencia.")
            }

            val ext = sourceAudioFile.extension.ifBlank { "m4a" }
            val permanentFile = File(voicesDir, "voice_${System.currentTimeMillis()}.$ext")
            sourceAudioFile.copyTo(permanentFile, overwrite = true)

            val durationMs = readDurationMs(permanentFile)
            val grantedAt = System.currentTimeMillis()
            val consentHash = computeConsentHash(
                voiceName = cleanName,
                ownerName = cleanOwner,
                ownerType = ownerType,
                grantedAt = grantedAt,
                audioFile = permanentFile,
            )

            val profile = ClonedVoiceProfile(
                name = cleanName,
                languageTag = languageTag.trim().ifBlank { "es-ES" },
                ownerType = ownerType,
                ownerName = cleanOwner,
                audioFilePath = permanentFile.absolutePath,
                durationMs = durationMs,
                referenceTranscript = referenceTranscript.trim(),
                preferredEngine = preferredEngine,
                consentNote = consentNote.trim(),
                consentGrantedAt = grantedAt,
                consentHash = consentHash,
            )
            val newId = dao.insertVoice(profile.toEntity())
            profile.copy(id = newId)
        }
    }

    suspend fun revokeAndDeleteVoice(profile: ClonedVoiceProfile) = withContext(Dispatchers.IO) {
        dao.deleteVoiceById(profile.id)
        runCatching {
            val file = File(profile.audioFilePath)
            if (file.exists()) file.delete()
        }
    }

    private fun readDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun computeConsentHash(
        voiceName: String,
        ownerName: String,
        ownerType: VoiceOwnerType,
        grantedAt: Long,
        audioFile: File,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("$voiceName|$ownerName|${ownerType.name}|$grantedAt|${audioFile.length()}".toByteArray())
        audioFile.inputStream().use { input ->
            val buf = ByteArray(4096)
            val read = input.read(buf)
            if (read > 0) digest.update(buf, 0, read)
        }
        return digest.digest().take(6).joinToString("") { "%02X".format(it) }
    }
}
