package com.example.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ExportState
import com.example.data.model.ReaderDocument
import com.example.data.model.ReaderFontStyle
import com.example.data.model.SentenceItem
import com.example.data.model.SleepTimerOption
import com.example.tts.TextSegmenter
import com.example.ui.LectorUiState
import com.example.ui.components.VoiceWaveformCanvas
import com.example.ui.theme.LocalReaderColors
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    uiState: LectorUiState,
    onBackToLibrary: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onStopReset: () -> Unit,
    onJumpToSentence: (Int) -> Unit,
    onSpeedChanged: (Float) -> Unit,
    onPitchChanged: (Float) -> Unit,
    onFontStyleChanged: (ReaderFontStyle) -> Unit,
    onFontSizeChanged: (Float) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onExportWavRequested: (ReaderDocument) -> Unit,
    onEditDocument: (ReaderDocument) -> Unit,
    onOpenVoices: () -> Unit,
    onCreateNew: () -> Unit,
    onLoadSample: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBackToLibrary() }

    val document = uiState.activeDocument
    var showTimerSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showTextControls by remember { mutableStateOf(false) }

    val readerColors = LocalReaderColors.current
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.currentSentenceIndex, document?.id, uiState.isSpeaking) {
        if (document != null && uiState.activeSentences.isNotEmpty()) {
            val targetIdx = uiState.currentSentenceIndex
                .coerceIn(0, uiState.activeSentences.lastIndex)
            // +1 offset for the header item inside LazyColumn
            val itemIndex = targetIdx + 1
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == itemIndex }
            if (!visible || uiState.isSpeaking) {
                listState.animateScrollToItem(
                    index = (itemIndex - 1).coerceAtLeast(0),
                    scrollOffset = 0,
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (document == null) {
            EmptyReaderState(
                onBackToLibrary = onBackToLibrary,
                onCreateNew = onCreateNew,
                onLoadSample = onLoadSample,
            )
            return@Box
        }

        val readingFont = if (uiState.preferences.fontStyle == ReaderFontStyle.SERIF) {
            NewsreaderFontFamily
        } else {
            PlusJakartaSansFontFamily
        }
        val fontSize = uiState.preferences.fontSizeSp.sp
        val lineHeight = (uiState.preferences.fontSizeSp * 1.62f).sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBackToLibrary,
                    modifier = Modifier.testTag("reader_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver a Biblioteca",
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = document.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${uiState.currentSentenceIndex + 1} / ${uiState.activeSentences.size.coerceAtLeast(1)} oraciones · ${TextSegmenter.formatDuration(document.estimatedRemainingSeconds(uiState.preferences.speechRate))} rest.",
                        style = MaterialTheme.typography.labelSmall,
                        color = readerColors.inkMuted,
                        maxLines = 1,
                    )
                }

                IconButton(
                    onClick = { showTextControls = !showTextControls },
                    modifier = Modifier.testTag("reader_text_style_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextIncrease,
                        contentDescription = "Ajustes de texto",
                        tint = if (showTextControls) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }

                IconButton(
                    onClick = { onEditDocument(document) },
                    modifier = Modifier.testTag("reader_edit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Editar texto",
                    )
                }
            }

            if (showTextControls) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, readerColors.hairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReaderFontStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = uiState.preferences.fontStyle == style,
                                    onClick = { onFontStyleChanged(style) },
                                    label = { Text(style.label) },
                                    modifier = Modifier.testTag("reader_font_${style.name.lowercase()}"),
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onFontSizeChanged(uiState.preferences.fontSizeSp - 2f) },
                                modifier = Modifier.testTag("reader_font_smaller"),
                            ) {
                                Icon(Icons.Rounded.TextDecrease, contentDescription = "Reducir texto")
                            }
                            Text(
                                text = "${uiState.preferences.fontSizeSp.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            IconButton(
                                onClick = { onFontSizeChanged(uiState.preferences.fontSizeSp + 2f) },
                                modifier = Modifier.testTag("reader_font_larger"),
                            ) {
                                Icon(Icons.Rounded.TextIncrease, contentDescription = "Aumentar texto")
                            }
                        }
                    }
                }
            }

            if (uiState.ttsError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = uiState.ttsError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Reading Canvas
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "doc_heading") {
                    Column(
                        modifier = Modifier.padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = document.sourceLabel.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = readingFont),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${document.wordCount} palabras · Toca cualquier oración para escuchar desde ahí",
                            style = MaterialTheme.typography.bodySmall,
                            color = readerColors.inkMuted,
                        )
                    }
                }

                items(
                    items = uiState.activeSentences,
                    key = { "${document.id}_${it.index}" },
                ) { sentence ->
                    val isCurrent = sentence.index == uiState.currentSentenceIndex
                    SentenceRow(
                        sentence = sentence,
                        isCurrent = isCurrent,
                        isSpeaking = isCurrent && uiState.isSpeaking,
                        wordStart = if (isCurrent) uiState.wordRangeStart else -1,
                        wordEnd = if (isCurrent) uiState.wordRangeEnd else -1,
                        fontFamily = readingFont,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        onClick = { onJumpToSentence(sentence.index) },
                    )
                }
            }

            // Docked Studio Player Deck
            PlayerControlDeck(
                uiState = uiState,
                document = document,
                onTogglePlayPause = onTogglePlayPause,
                onSkipPrevious = onSkipPrevious,
                onSkipNext = onSkipNext,
                onStopReset = onStopReset,
                onScrubSentence = { idx -> onJumpToSentence(idx) },
                onOpenAudioSheet = { showAudioSheet = true },
                onOpenTimerSheet = { showTimerSheet = true },
                onOpenVoices = onOpenVoices,
                onExportWav = { onExportWavRequested(document) },
            )
        }
    }

    if (showTimerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTimerSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Temporizador de apagado",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = uiState.sleepRemainingSeconds?.let {
                        "Se pausará en ${TextSegmenter.formatClock(it)}"
                    } ?: if (uiState.sleepTimerOption == SleepTimerOption.END_OF_DOC) {
                        "Se pausará al terminar este documento."
                    } else {
                        "Programa una pausa automática para escuchar tranquilo."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SleepTimerOption.entries.forEach { option ->
                        val selected = uiState.sleepTimerOption == option
                        Surface(
                            onClick = {
                                onSelectSleepTimer(option)
                                showTimerSheet = false
                            },
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("timer_opt_${option.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (selected) {
                                    Text(
                                        text = "Activo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAudioSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val presets = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        ModalBottomSheet(
            onDismissRequest = { showAudioSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Velocidad y tono",
                    style = MaterialTheme.typography.headlineMedium,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Velocidad", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = String.format(Locale.ROOT, "%.2fx", uiState.preferences.speechRate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = uiState.preferences.speechRate,
                    onValueChange = onSpeedChanged,
                    valueRange = 0.5f..2.5f,
                    modifier = Modifier.testTag("reader_speed_slider"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { preset ->
                        val isSelected = kotlin.math.abs(uiState.preferences.speechRate - preset) < 0.04f
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSpeedChanged(preset) },
                            label = { Text("${preset}x") },
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Tono de voz", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = String.format(Locale.ROOT, "%.2fx", uiState.preferences.speechPitch),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = uiState.preferences.speechPitch,
                    onValueChange = onPitchChanged,
                    valueRange = 0.6f..1.5f,
                    modifier = Modifier.testTag("reader_pitch_slider"),
                )
            }
        }
    }
}

@Composable
private fun SentenceRow(
    sentence: SentenceItem,
    isCurrent: Boolean,
    isSpeaking: Boolean,
    wordStart: Int,
    wordEnd: Int,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    fontSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    onClick: () -> Unit,
) {
    val readerColors = LocalReaderColors.current
    val annotated = remember(
        sentence.text,
        isCurrent,
        isSpeaking,
        wordStart,
        wordEnd,
        readerColors,
    ) {
        buildAnnotatedString {
            append(sentence.text)
            if (isCurrent && isSpeaking && wordStart in 0 until sentence.text.length && wordEnd > wordStart) {
                val safeEnd = wordEnd.coerceAtMost(sentence.text.length)
                addStyle(
                    style = SpanStyle(
                        background = readerColors.highlightWord,
                        color = readerColors.onHighlightWord,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    start = wordStart,
                    end = safeEnd,
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (sentence.isParagraphEnd) 12.dp else 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isCurrent) readerColors.highlightSentence else androidx.compose.ui.graphics.Color.Transparent
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = annotated,
                fontFamily = fontFamily,
                fontSize = fontSize,
                lineHeight = lineHeight,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.84f)
                },
            )
        }
    }
}

@Composable
private fun PlayerControlDeck(
    uiState: LectorUiState,
    document: ReaderDocument,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onStopReset: () -> Unit,
    onScrubSentence: (Int) -> Unit,
    onOpenAudioSheet: () -> Unit,
    onOpenTimerSheet: () -> Unit,
    onOpenVoices: () -> Unit,
    onExportWav: () -> Unit,
) {
    val readerColors = LocalReaderColors.current
    val totalSentences = uiState.activeSentences.size.coerceAtLeast(1)
    val maxIdx = (totalSentences - 1).coerceAtLeast(0)
    val isExporting = uiState.exportState is ExportState.Exporting

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(1.dp, readerColors.hairlineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VoiceWaveformCanvas(
                    isActive = uiState.isSpeaking,
                    speedFactor = uiState.preferences.speechRate,
                    activeColor = MaterialTheme.colorScheme.primary,
                    inactiveColor = readerColors.inkMuted,
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp),
                    barCount = 24,
                )
                Text(
                    text = TextSegmenter.formatClock(uiState.currentWordProgressSeconds) +
                        " / " + TextSegmenter.formatClock(document.estimatedTotalSeconds(uiState.preferences.speechRate)),
                    style = MaterialTheme.typography.labelSmall,
                    color = readerColors.inkMuted,
                )
            }

            if (totalSentences > 1) {
                Slider(
                    value = uiState.currentSentenceIndex.coerceIn(0, maxIdx).toFloat(),
                    onValueChange = { onScrubSentence(it.toInt()) },
                    valueRange = 0f..maxIdx.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reader_progress_slider"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(
                    onClick = onStopReset,
                    modifier = Modifier.testTag("player_stop_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StopCircle,
                        contentDescription = stringResource(R.string.stop),
                        tint = readerColors.inkMuted,
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    enabled = uiState.currentSentenceIndex > 0,
                    modifier = Modifier.testTag("player_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.previous_sentence),
                        modifier = Modifier.size(30.dp),
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(62.dp)
                        .testTag("player_play_pause_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (uiState.isSynthesizingRemote) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(26.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (uiState.isSpeaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (uiState.isSpeaking) {
                                    stringResource(R.string.pause)
                                } else {
                                    stringResource(R.string.play)
                                },
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    enabled = uiState.currentSentenceIndex < maxIdx,
                    modifier = Modifier.testTag("player_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.next_sentence),
                        modifier = Modifier.size(30.dp),
                    )
                }

                IconButton(
                    onClick = onExportWav,
                    enabled = !isExporting,
                    modifier = Modifier.testTag("player_export_button"),
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = stringResource(R.string.export_wav),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Surface(
                    onClick = onOpenAudioSheet,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, readerColors.hairlineBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("player_speed_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = String.format(Locale.ROOT, "%.2fx", uiState.preferences.speechRate),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                Surface(
                    onClick = onOpenTimerSheet,
                    color = if (uiState.sleepTimerOption != SleepTimerOption.OFF) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, readerColors.hairlineBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("player_timer_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = uiState.sleepRemainingSeconds?.let {
                                TextSegmenter.formatClock(it)
                            } ?: if (uiState.sleepTimerOption == SleepTimerOption.END_OF_DOC) {
                                "Fin"
                            } else {
                                "Timer"
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                Surface(
                    onClick = onOpenVoices,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, readerColors.hairlineBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("player_voice_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RecordVoiceOver,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = uiState.activeEngineChipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyReaderState(
    onBackToLibrary: () -> Unit,
    onCreateNew: () -> Unit,
    onLoadSample: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.reader_empty_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.reader_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onLoadSample,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text(stringResource(R.string.action_load_sample))
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onCreateNew,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("Crear nuevo texto")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onBackToLibrary,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("Ir a Biblioteca")
        }
    }
}
