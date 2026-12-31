package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ClonedVoiceProfile
import com.example.data.model.GitHubTtsEngine
import com.example.data.model.ReaderFontStyle
import com.example.data.model.ThemeMode
import com.example.data.model.TtsInitState
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceInfo
import com.example.ui.LectorUiState
import com.example.ui.VoicesSubTab
import com.example.ui.theme.LocalReaderColors
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: LectorUiState,
    onBackToLibrary: () -> Unit,
    onSelectSubTab: (VoicesSubTab) -> Unit,
    onSpeedChanged: (Float) -> Unit,
    onPitchChanged: (Float) -> Unit,
    onSelectVoice: (String?) -> Unit,
    onPreviewVoice: (String?) -> Unit,
    onVoiceLanguageFilter: (String) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onFontStyleChanged: (ReaderFontStyle) -> Unit,
    onFontSizeChanged: (Float) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onAutoPlayNextChanged: (Boolean) -> Unit,
    onEngineModeChanged: (VoiceEngineMode) -> Unit,
    onSaveGitHubConfig: (GitHubTtsEngine, String, String, String) -> Unit,
    onTestGitHubConnection: (GitHubTtsEngine, String, String) -> Unit,
    onOpenCloneSheet: () -> Unit,
    onPlayClonedSample: (ClonedVoiceProfile) -> Unit,
    onUseClonedVoice: (ClonedVoiceProfile) -> Unit,
    onDeleteClonedVoice: (ClonedVoiceProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBackToLibrary() }

    val context = LocalContext.current
    val readerColors = LocalReaderColors.current
    val prefs = uiState.preferences

    val filteredVoices = remember(uiState.availableVoices, uiState.voiceLanguageFilter) {
        when (uiState.voiceLanguageFilter) {
            "ES" -> uiState.availableVoices.filter { it.isSpanish }
            "LOCAL" -> uiState.availableVoices.filter { !it.isNetworkRequired }
            else -> uiState.availableVoices
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Voces y estudio",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Voces locales, motores GitHub tipo ElevenLabs y clonación con permiso",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        VoicesSubTab.entries.forEachIndexed { index, tab ->
                            SegmentedButton(
                                selected = uiState.voicesSubTab == tab,
                                onClick = { onSelectSubTab(tab) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = VoicesSubTab.entries.size,
                                ),
                                modifier = Modifier.testTag("voices_tab_${tab.name.lowercase()}"),
                            ) {
                                Text(tab.label, maxLines = 1)
                            }
                        }
                    }
                }
            }

            when (uiState.voicesSubTab) {
                VoicesSubTab.GITHUB -> {
                    item(key = "github_config") {
                        GitHubEngineConfigCard(
                            uiState = uiState,
                            onEngineModeChanged = onEngineModeChanged,
                            onSaveConfig = onSaveGitHubConfig,
                            onTestConnection = onTestGitHubConnection,
                        )
                    }

                    item(key = "github_catalog_title") {
                        Text(
                            text = "Repositorios de GitHub compatibles",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    items(
                        items = GitHubTtsEngine.entries,
                        key = { it.name },
                    ) { engine ->
                        GitHubEngineRepoCard(
                            engine = engine,
                            isSelected = prefs.githubEngine == engine,
                            onSelect = {
                                onSaveGitHubConfig(
                                    engine,
                                    prefs.remoteServerUrl,
                                    prefs.remoteApiToken,
                                    prefs.remoteVoiceId,
                                )
                            },
                        )
                    }
                }

                VoicesSubTab.CLONING -> {
                    item(key = "clone_header") {
                        ClonedVoicesHeaderCard(
                            voiceCount = uiState.clonedVoices.size,
                            onStartClone = onOpenCloneSheet,
                        )
                    }

                    if (uiState.clonedVoices.isEmpty()) {
                        item(key = "clone_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Aún no hay voces clonadas",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "Pulsa «Clonar nueva voz con permiso» para grabar o importar una muestra autorizada y registrarla con su huella de consentimiento.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = uiState.clonedVoices,
                            key = { "cloned_${it.id}" },
                        ) { profile ->
                            ClonedVoiceProfileCard(
                                profile = profile,
                                isActive = prefs.voiceEngineMode == VoiceEngineMode.REMOTE_GITHUB &&
                                    prefs.activeClonedVoiceId == profile.id,
                                isPlayingSample = uiState.playingSampleVoiceId == profile.id,
                                onPlaySample = { onPlayClonedSample(profile) },
                                onUseVoice = { onUseClonedVoice(profile) },
                                onDelete = { onDeleteClonedVoice(profile) },
                            )
                        }
                    }
                }

                VoicesSubTab.DEVICE -> {
                    item(key = "speed_pitch") {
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
                                    text = stringResource(R.string.settings_playback_title),
                                    style = MaterialTheme.typography.titleLarge,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Velocidad", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = String.format(Locale.ROOT, "%.2fx", prefs.speechRate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = prefs.speechRate,
                                    onValueChange = onSpeedChanged,
                                    valueRange = 0.5f..2.5f,
                                    modifier = Modifier.testTag("settings_speed_slider"),
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { preset ->
                                        val selected = kotlin.math.abs(prefs.speechRate - preset) < 0.04f
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSpeedChanged(preset) },
                                            label = { Text("${preset}x") },
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Tono", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = String.format(Locale.ROOT, "%.2fx", prefs.speechPitch),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = prefs.speechPitch,
                                    onValueChange = onPitchChanged,
                                    valueRange = 0.6f..1.5f,
                                    modifier = Modifier.testTag("settings_pitch_slider"),
                                )

                                Button(
                                    onClick = { onPreviewVoice(null) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_test_voice_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.test_voice))
                                }
                            }
                        }
                    }

                    item(key = "appearance") {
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
                                    text = stringResource(R.string.settings_reading_title),
                                    style = MaterialTheme.typography.titleLarge,
                                )

                                Text("Tema visual", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ThemeMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = prefs.themeMode == mode,
                                            onClick = { onThemeModeChanged(mode) },
                                            label = { Text(mode.label) },
                                            modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
                                        )
                                    }
                                }

                                Text("Tipografía del lector", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ReaderFontStyle.entries.forEach { style ->
                                        FilterChip(
                                            selected = prefs.fontStyle == style,
                                            onClick = { onFontStyleChanged(style) },
                                            label = { Text(style.label) },
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Tamaño de letra", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${prefs.fontSizeSp.toInt()} sp",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = prefs.fontSizeSp,
                                    onValueChange = onFontSizeChanged,
                                    valueRange = 15f..30f,
                                    steps = 14,
                                )

                                SwitchSettingRow(
                                    title = "Mantener pantalla encendida",
                                    subtitle = "Evita que se bloquee mientras sigues el texto",
                                    checked = prefs.keepScreenOn,
                                    onCheckedChange = onKeepScreenOnChanged,
                                )

                                SwitchSettingRow(
                                    title = "Reproducir siguiente lectura",
                                    subtitle = "Continúa con el siguiente documento al terminar",
                                    checked = prefs.autoPlayNext,
                                    onCheckedChange = onAutoPlayNextChanged,
                                )
                            }
                        }
                    }

                    item(key = "voices_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_voices_title),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "${uiState.availableVoices.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = readerColors.inkMuted,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "ES" to "Español",
                                    "LOCAL" to "Sin conexión",
                                    "ALL" to "Todas",
                                ).forEach { (code, label) ->
                                    FilterChip(
                                        selected = uiState.voiceLanguageFilter == code,
                                        onClick = { onVoiceLanguageFilter(code) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("voice_filter_${code.lowercase()}"),
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_system_tts_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.settings_system_tts))
                            }
                        }
                    }

                    if (uiState.ttsInitState == TtsInitState.INITIALIZING) {
                        item(key = "voices_loading") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Cargando voces disponibles en el dispositivo…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    } else if (filteredVoices.isEmpty()) {
                        item(key = "voices_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "No hay voces en esta categoría",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "Pulsa «Todas» o descarga voces en español desde los ajustes de TTS del sistema.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = filteredVoices.take(40),
                            key = { it.name },
                        ) { voice ->
                            val isSelected = prefs.voiceEngineMode == VoiceEngineMode.LOCAL_TTS &&
                                (prefs.selectedVoiceName ?: uiState.activeVoiceName) == voice.name
                            VoiceRow(
                                voice = voice,
                                isSelected = isSelected,
                                onSelect = { onSelectVoice(voice.name) },
                                onPreview = { onPreviewVoice(voice.name) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun VoiceRow(
    voice: VoiceInfo,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
) {
    val readerColors = LocalReaderColors.current
    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else readerColors.hairlineBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isSelected) {
                        Icons.Rounded.CheckCircle
                    } else if (voice.isNetworkRequired) {
                        Icons.Outlined.CloudQueue
                    } else {
                        Icons.Outlined.OfflinePin
                    },
                    contentDescription = null,
                    tint = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = voice.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${voice.languageTag} · ${if (voice.isNetworkRequired) "Requiere conexión" else "Disponible sin conexión"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onPreview) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Probar esta voz",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
