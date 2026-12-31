package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.GitHubTtsEngine
import com.example.data.model.VoiceOwnerType
import com.example.tts.VoiceSampleRecorder
import com.example.ui.theme.LocalReaderColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCloneConsentSheet(
    defaultEngine: GitHubTtsEngine,
    onImportAudioUri: suspend (Uri, String) -> Result<Pair<File, Long>>,
    onDismiss: () -> Unit,
    onSaveConsentedVoice: (
        name: String,
        languageTag: String,
        ownerType: VoiceOwnerType,
        ownerName: String,
        audioFile: File,
        transcript: String,
        engine: GitHubTtsEngine,
        consentNote: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val readerColors = LocalReaderColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val recorder = remember(context) { VoiceSampleRecorder(context) }

    var voiceName by remember { mutableStateOf("") }
    var ownerType by remember { mutableStateOf(VoiceOwnerType.SELF) }
    var ownerName by remember { mutableStateOf("") }
    var languageTag by remember { mutableStateOf("es-ES") }
    var selectedEngine by remember {
        mutableStateOf(
            if (defaultEngine.supportsCloning) defaultEngine else GitHubTtsEngine.CHATTERBOX
        )
    }
    var transcript by remember { mutableStateOf("") }
    var consentNote by remember { mutableStateOf("") }

    var consentOwnership by remember { mutableStateOf(false) }
    var consentNoImpersonation by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var sampleFile by remember { mutableStateOf<File?>(null) }
    var sampleLabel by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.release()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording && recordSeconds < 35) {
                delay(1_000L)
                recordSeconds++
            }
            if (isRecording) {
                val file = recorder.stopRecording()
                isRecording = false
                if (file != null) {
                    sampleFile = file
                    sampleLabel = "Grabación (${recordSeconds}s)"
                }
            }
        }
    }

    val startMicRecording: () -> Unit = {
        localError = null
        recorder.startRecording()
            .onSuccess {
                isRecording = true
                sampleFile = null
                sampleLabel = ""
            }
            .onFailure {
                isRecording = false
                localError = "No se pudo iniciar el micrófono. Verifica que no esté en uso."
            }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startMicRecording()
        } else {
            localError = "Permiso de micrófono denegado. Puedes importar un archivo de audio existente."
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localError = null
            if (isRecording) {
                recorder.stopRecording()
                isRecording = false
            }
            scope.launch {
                val ext = queryAudioExtension(context, uri)
                onImportAudioUri(uri, ext)
                    .onSuccess { (file, durationMs) ->
                        sampleFile = file
                        val secs = (durationMs / 1000L).coerceAtLeast(0L)
                        sampleLabel = if (secs > 0L) "Audio importado (${secs}s)" else "Audio importado"
                    }
                    .onFailure { err ->
                        localError = err.message ?: "No se pudo importar el audio."
                    }
            }
        }
    }

    val canSave = voiceName.isNotBlank() &&
        ownerName.isNotBlank() &&
        sampleFile != null &&
        !isRecording &&
        consentOwnership &&
        consentNoImpersonation

    ModalBottomSheet(
        onDismissRequest = {
            recorder.release()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Clonar voz con permiso",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "Solo registra voces propias o autorizadas expresamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = {
                    recorder.release()
                    onDismiss()
                }) {
                    Text("Cerrar")
                }
            }

            OutlinedTextField(
                value = voiceName,
                onValueChange = { voiceName = it },
                label = { Text("Nombre de la voz") },
                placeholder = { Text("Ej. Mi voz narrativa") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clone_voice_name_input"),
            )

            Text("Titular de la voz", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VoiceOwnerType.entries.forEach { type ->
                    FilterChip(
                        selected = ownerType == type,
                        onClick = { ownerType = type },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("clone_owner_${type.name.lowercase()}"),
                    )
                }
            }

            OutlinedTextField(
                value = ownerName,
                onValueChange = { ownerName = it },
                label = {
                    Text(
                        if (ownerType == VoiceOwnerType.SELF) "Tu nombre completo"
                        else "Nombre de quien autoriza la voz"
                    )
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clone_owner_name_input"),
            )

            Text("Idioma principal", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("es-ES" to "ES España", "es-MX" to "ES México", "es-AR" to "ES Argentina", "en-US" to "EN Inglés").forEach { (tag, label) ->
                    FilterChip(
                        selected = languageTag == tag,
                        onClick = { languageTag = tag },
                        label = { Text(label) },
                    )
                }
            }

            Text("Motor GitHub compatible", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GitHubTtsEngine.entries.filter { it.supportsCloning }.forEach { engine ->
                    FilterChip(
                        selected = selectedEngine == engine,
                        onClick = { selectedEngine = engine },
                        label = { Text(engine.displayName) },
                    )
                }
            }

            // Audio reference capture card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, readerColors.hairlineBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Muestra de referencia (6–30 s recomendados)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Graba en un lugar silencioso con voz clara o importa un clip .wav, .mp3 o .m4a.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val recordColor by animateColorAsState(
                        targetValue = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        label = "rec_color",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (isRecording) {
                                    val saved = recorder.stopRecording()
                                    isRecording = false
                                    if (saved != null) {
                                        sampleFile = saved
                                        sampleLabel = "Grabación (${recordSeconds}s)"
                                    } else {
                                        localError = "La grabación fue muy corta. Intenta grabar al menos 3 segundos."
                                    }
                                } else {
                                    val hasPermission = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPermission) {
                                        startMicRecording()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = recordColor,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("clone_record_button"),
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRecording) "Detener (${recordSeconds}s)" else "Grabar")
                        }

                        OutlinedButton(
                            onClick = {
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("clone_import_audio_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Importar")
                        }
                    }

                    sampleFile?.let { file ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = sampleLabel.ifBlank { "Audio listo" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Surface(
                                    onClick = {
                                        if (isPreviewPlaying) {
                                            recorder.stopPlayback()
                                            isPreviewPlaying = false
                                        } else {
                                            isPreviewPlaying = true
                                            recorder.playSample(
                                                file = file,
                                                onFinished = { isPreviewPlaying = false },
                                                onError = { msg ->
                                                    isPreviewPlaying = false
                                                    localError = msg
                                                },
                                            )
                                        }
                                    },
                                    color = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                    shape = CircleShape,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPreviewPlaying) "Detener muestra" else "Escuchar muestra",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (localError != null) {
                        Text(
                            text = localError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = transcript,
                onValueChange = { transcript = it },
                label = { Text("Transcripción de la muestra (opcional)") },
                placeholder = { Text("Mejora la precisión en F5-TTS y Fish Speech") },
                minLines = 2,
                maxLines = 4,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )

            // Mandatory Consent Verification Card
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Declaración obligatoria de permiso",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    ConsentCheckRow(
                        checked = consentOwnership,
                        onCheckedChange = { consentOwnership = it },
                        text = "Confirmo que soy el titular de esta voz o cuento con permiso explícito y verificable del titular para clonarla.",
                        tag = "clone_consent_ownership",
                    )

                    ConsentCheckRow(
                        checked = consentNoImpersonation,
                        onCheckedChange = { consentNoImpersonation = it },
                        text = "Me comprometo a no usar esta voz para suplantación de identidad, fraude o engaño.",
                        tag = "clone_consent_ethics",
                    )

                    OutlinedTextField(
                        value = consentNote,
                        onValueChange = { consentNote = it },
                        label = { Text("Referencia del permiso (opcional)") },
                        placeholder = { Text("Ej. Autorización verbal / acuerdo escrito") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    val audio = sampleFile ?: return@Button
                    recorder.release()
                    onSaveConsentedVoice(
                        voiceName,
                        languageTag,
                        ownerType,
                        ownerName,
                        audio,
                        transcript,
                        selectedEngine,
                        consentNote,
                    )
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("clone_save_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Registrar voz autorizada")
            }
        }
    }
}

@Composable
private fun ConsentCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    text: String,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
            .testTag(tag),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

private fun queryAudioExtension(context: android.content.Context, uri: Uri): String {
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
    val fromName = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
    if (fromName.isNotBlank() && fromName.length <= 5) return fromName
    val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
    return when {
        mime.contains("wav") -> "wav"
        mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
        mime.contains("ogg") -> "ogg"
        else -> "m4a"
    }
}
