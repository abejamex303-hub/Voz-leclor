package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClonedVoiceProfile
import com.example.data.model.ConnectionTestState
import com.example.data.model.GitHubTtsEngine
import com.example.data.model.VoiceEngineMode
import com.example.ui.LectorUiState
import com.example.ui.theme.LocalReaderColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GitHubEngineConfigCard(
    uiState: LectorUiState,
    onEngineModeChanged: (VoiceEngineMode) -> Unit,
    onSaveConfig: (GitHubTtsEngine, String, String, String) -> Unit,
    onTestConnection: (GitHubTtsEngine, String, String) -> Unit,
) {
    val prefs = uiState.preferences
    val readerColors = LocalReaderColors.current

    var selectedEngine by remember(prefs.githubEngine) { mutableStateOf(prefs.githubEngine) }
    var serverUrl by remember(prefs.remoteServerUrl) { mutableStateOf(prefs.remoteServerUrl) }
    var apiToken by remember(prefs.remoteApiToken) { mutableStateOf(prefs.remoteApiToken) }
    var voiceId by remember(prefs.remoteVoiceId) { mutableStateOf(prefs.remoteVoiceId) }
    var showToken by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, readerColors.hairlineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Motor activo de lectura",
                style = MaterialTheme.typography.titleLarge,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VoiceEngineMode.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.voiceEngineMode == mode,
                        onClick = { onEngineModeChanged(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("engine_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Conecta un servidor propio o en la nube con modelos de GitHub (Chatterbox, Fish Speech, F5-TTS, XTTS-v2 o Kokoro). Sin servidor configurado, LectorVoz sigue funcionando con TTS Local sin conexión.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            Text(
                text = "Servidor ${selectedEngine.displayName}",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = selectedEngine.endpointHint,
                style = MaterialTheme.typography.bodySmall,
                color = readerColors.inkMuted,
            )

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text("URL del servidor") },
                placeholder = { Text(selectedEngine.defaultPortHint) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_server_url_input"),
            )

            OutlinedTextField(
                value = apiToken,
                onValueChange = { apiToken = it },
                label = { Text("API Token / Bearer (opcional)") },
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(
                            imageVector = if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showToken) "Ocultar token" else "Mostrar token",
                        )
                    }
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_api_token_input"),
            )

            OutlinedTextField(
                value = voiceId,
                onValueChange = { voiceId = it },
                label = { Text("ID de voz / modelo en servidor (opcional)") },
                placeholder = { Text("Ej. default, ef_dora, speaker_es") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveConfig(selectedEngine, serverUrl, apiToken, voiceId)
                        onTestConnection(selectedEngine, serverUrl, apiToken)
                    },
                    enabled = uiState.connectionTestState !is ConnectionTestState.Testing,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("github_test_connection_button"),
                ) {
                    if (uiState.connectionTestState is ConnectionTestState.Testing) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Probar")
                }

                Button(
                    onClick = {
                        onSaveConfig(selectedEngine, serverUrl, apiToken, voiceId)
                        onEngineModeChanged(VoiceEngineMode.REMOTE_GITHUB)
                    },
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("github_save_activate_button"),
                ) {
                    Text("Guardar y activar")
                }
            }

            when (val status = uiState.connectionTestState) {
                is ConnectionTestState.Success -> {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                is ConnectionTestState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
fun GitHubEngineRepoCard(
    engine: GitHubTtsEngine,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    val context = LocalContext.current
    val readerColors = LocalReaderColors.current

    Surface(
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else readerColors.hairlineBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = engine.displayName,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = engine.repoSlug,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Motor seleccionado",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BadgeChip(engine.licenseLabel)
                if (engine.supportsCloning) BadgeChip("Clonación")
                if (engine.multilingual) BadgeChip("Multilingüe")
            }

            Text(
                text = engine.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(engine.repoUrl)))
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Ver en GitHub")
                }

                TextButton(onClick = onSelect) {
                    Text(if (isSelected) "Seleccionado" else "Usar motor")
                }
            }
        }
    }
}

@Composable
fun ClonedVoicesHeaderCard(
    voiceCount: Int,
    onStartClone: () -> Unit,
) {
    val readerColors = LocalReaderColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, readerColors.hairlineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estudio de voces con permiso",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "$voiceCount ${if (voiceCount == 1) "voz registrada" else "voces registradas"} con verificación de consentimiento",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Las muestras se guardan localmente en tu teléfono y solo se envían al servidor GitHub que tú configures.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Button(
                onClick = onStartClone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("open_clone_voice_sheet_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Clonar nueva voz con permiso")
            }
        }
    }
}

@Composable
fun ClonedVoiceProfileCard(
    profile: ClonedVoiceProfile,
    isActive: Boolean,
    isPlayingSample: Boolean,
    onPlaySample: () -> Unit,
    onUseVoice: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val readerColors = LocalReaderColors.current
    val dateText = remember(profile.consentGrantedAt) {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("es")).format(Date(profile.consentGrantedAt))
    }

    Surface(
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else readerColors.hairlineBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cloned_voice_card_${profile.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${profile.ownerType.label} · ${profile.ownerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.testTag("delete_cloned_voice_${profile.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Revocar permiso y eliminar voz",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BadgeChip("Permiso OK")
                BadgeChip(profile.preferredEngine.displayName)
                BadgeChip(profile.languageTag)
            }

            Text(
                text = "Autorizada el $dateText · Huella ${profile.consentHash}",
                style = MaterialTheme.typography.labelSmall,
                color = readerColors.inkMuted,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onPlaySample,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(
                        imageVector = if (isPlayingSample) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPlayingSample) "Detener" else "Muestra")
                }

                Button(
                    onClick = onUseVoice,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp),
                ) {
                    Text(if (isActive) "Voz activa" else "Usar voz")
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Revocar permiso y eliminar") },
            text = {
                Text("Se eliminará la voz «${profile.name}» junto con su muestra de audio y registro de consentimiento.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun BadgeChip(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}
