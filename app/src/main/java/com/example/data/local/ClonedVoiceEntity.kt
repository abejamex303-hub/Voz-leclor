package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ClonedVoiceProfile
import com.example.data.model.GitHubTtsEngine
import com.example.data.model.VoiceOwnerType

@Entity(tableName = "cloned_voices")
data class ClonedVoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val languageTag: String,
    val ownerType: String,
    val ownerName: String,
    val audioFilePath: String,
    val durationMs: Long,
    val referenceTranscript: String,
    val preferredEngine: String,
    val consentNote: String,
    val consentGrantedAt: Long,
    val consentHash: String,
)

fun ClonedVoiceEntity.toDomain(): ClonedVoiceProfile = ClonedVoiceProfile(
    id = id,
    name = name,
    languageTag = languageTag,
    ownerType = runCatching { VoiceOwnerType.valueOf(ownerType) }.getOrDefault(VoiceOwnerType.SELF),
    ownerName = ownerName,
    audioFilePath = audioFilePath,
    durationMs = durationMs,
    referenceTranscript = referenceTranscript,
    preferredEngine = runCatching { GitHubTtsEngine.valueOf(preferredEngine) }
        .getOrDefault(GitHubTtsEngine.CHATTERBOX),
    consentNote = consentNote,
    consentGrantedAt = consentGrantedAt,
    consentHash = consentHash,
)

fun ClonedVoiceProfile.toEntity(): ClonedVoiceEntity = ClonedVoiceEntity(
    id = id,
    name = name,
    languageTag = languageTag,
    ownerType = ownerType.name,
    ownerName = ownerName,
    audioFilePath = audioFilePath,
    durationMs = durationMs,
    referenceTranscript = referenceTranscript,
    preferredEngine = preferredEngine.name,
    consentNote = consentNote,
    consentGrantedAt = consentGrantedAt,
    consentHash = consentHash,
)
