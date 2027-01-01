package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.LibraryFilter
import com.example.data.model.ReaderDocument
import com.example.tts.TextSegmenter
import com.example.ui.LectorUiState
import com.example.ui.theme.LocalReaderColors

@Composable
fun LibraryScreen(
    uiState: LectorUiState,
    isDarkTheme: Boolean,
    onToggleDarkMode: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onOpenDocument: (ReaderDocument, Boolean) -> Unit,
    onTogglePlayActive: () -> Unit,
    onPasteAndListen: () -> Unit,
    onImportFile: () -> Unit,
    onCreateNew: () -> Unit,
    onLoadSample: () -> Unit,
    onEditDocument: (ReaderDocument) -> Unit,
    onToggleFavorite: (ReaderDocument) -> Unit,
    onDeleteDocument: (ReaderDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<ReaderDocument?>(null) }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                LibraryHeader(
                    totalDocs = uiState.documents.size,
                    isDarkTheme = isDarkTheme,
                    onToggleDarkMode = onToggleDarkMode,
                )
            }

            item(key = "hero") {
                EditorialHeroCard(
                    onPasteAndListen = onPasteAndListen,
                    onImportFile = onImportFile,
                    onCreateNew = onCreateNew,
                )
            }

            val resumeDoc = uiState.resumeCandidate
            if (resumeDoc != null) {
                item(key = "resume") {
                    val isCurrentlyActive = uiState.activeDocument?.id == resumeDoc.id
                    ResumeListeningCard(
                        document = resumeDoc,
                        speechRate = uiState.preferences.speechRate,
                        isPlayingNow = isCurrentlyActive && uiState.isSpeaking,
                        onCardClick = { onOpenDocument(resumeDoc, false) },
                        onPlayToggle = {
                            if (isCurrentlyActive) {
                                onTogglePlayActive()
                            } else {
                                onOpenDocument(resumeDoc, true)
                            }
                        },
                    )
                }
            }

            if (uiState.documents.isNotEmpty()) {
                item(key = "search_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchChanged,
                            placeholder = { Text(stringResource(R.string.search_placeholder)) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchChanged("") },
                                        modifier = Modifier.testTag("search_clear_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Limpiar búsqueda",
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = LocalReaderColors.current.hairlineBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("library_search_input"),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LibraryFilter.entries.forEach { filter ->
                                val selected = uiState.activeFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectFilter(filter) },
                                    label = { Text(filter.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.documents.isEmpty()) {
                item(key = "empty_library") {
                    EmptyLibraryCard(
                        onLoadSample = onLoadSample,
                        onCreateNew = onCreateNew,
                    )
                }
            } else if (uiState.filteredDocuments.isEmpty()) {
                item(key = "no_matches") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "Sin coincidencias",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Prueba otra búsqueda o cambia el filtro activo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                item(key = "list_label") {
                    Text(
                        text = "Tu biblioteca (${uiState.filteredDocuments.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                items(
                    items = uiState.filteredDocuments,
                    key = { it.id },
                ) { doc ->
                    val isActive = uiState.activeDocument?.id == doc.id
                    AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
                        DocumentCard(
                            document = doc,
                            speechRate = uiState.preferences.speechRate,
                            isActive = isActive,
                            isPlaying = isActive && uiState.isSpeaking,
                            onOpen = { onOpenDocument(doc, false) },
                            onQuickPlay = {
                                if (isActive) onTogglePlayActive() else onOpenDocument(doc, true)
                            },
                            onToggleFavorite = { onToggleFavorite(doc) },
                            onEdit = { onEditDocument(doc) },
                            onDelete = { pendingDelete = doc },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Eliminar lectura") },
            text = { Text("¿Seguro que deseas eliminar «${doc.title}» de tu biblioteca?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteDocument(doc)
                    },
                    modifier = Modifier.testTag("confirm_delete_button"),
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun LibraryHeader(
    totalDocs: Int,
    isDarkTheme: Boolean,
    onToggleDarkMode: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (totalDocs == 0) {
                    "Lectura clara en voz alta"
                } else {
                    "$totalDocs ${if (totalDocs == 1) "lectura guardada" else "lecturas guardadas"}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = CircleShape,
            border = BorderStroke(1.dp, LocalReaderColors.current.hairlineBorder),
        ) {
            IconButton(
                onClick = onToggleDarkMode,
                modifier = Modifier.testTag("theme_toggle_button"),
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (isDarkTheme) "Cambiar a modo papel claro" else "Cambiar a modo noche",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun EditorialHeroCard(
    onPasteAndListen: () -> Unit,
    onImportFile: () -> Unit,
    onCreateNew: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_warm_1798740043830)
    } else {
        null
    }

    ElevatedCard(
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.2f),
        ) {
            AsyncImage(
                model = R.drawable.img_hero_warm_1798740043830,
                contentDescription = "Libro abierto con ondas de voz cálidas",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC1C1917),
                                Color(0x661C1917),
                                Color(0xE61C1917),
                            )
                        )
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = Color(0x55FF8A5B),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = stringResource(R.string.hero_kicker),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFEFE6),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.hero_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFFAF7F2),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onPasteAndListen,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD95B26),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("hero_paste_listen_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Pegar y leer",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Surface(
                        onClick = onImportFile,
                        color = Color(0xCC292524),
                        contentColor = Color(0xFFFAF7F2),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x55FAF7F2)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_import_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Importar",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Surface(
                        onClick = onCreateNew,
                        color = Color(0xCC292524),
                        contentColor = Color(0xFFFAF7F2),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x55FAF7F2)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hero_new_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_new_text),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeListeningCard(
    document: ReaderDocument,
    speechRate: Float,
    isPlayingNow: Boolean,
    onCardClick: () -> Unit,
    onPlayToggle: () -> Unit,
) {
    val remaining = document.estimatedRemainingSeconds(speechRate)
    val percent = (document.progressFraction * 100).toInt()

    Surface(
        onClick = onCardClick,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resume_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isPlayingNow) "REPRODUCIENDO AHORA" else "CONTINUAR ESCUCHANDO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                LinearProgressIndicator(
                    progress = { document.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                )
                Text(
                    text = if (document.isCompleted) {
                        "Terminado · Toca para escuchar de nuevo"
                    } else {
                        "$percent% completado · quedan ${TextSegmenter.formatDuration(remaining)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }

            Surface(
                onClick = onPlayToggle,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("resume_play_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlayingNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlayingNow) "Pausar" else "Reanudar",
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    onLoadSample: () -> Unit,
    onCreateNew: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_library_1798740031165)
    } else {
        null
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, LocalReaderColors.current.hairlineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_empty_library_1798740031165,
                contentDescription = "Ilustración de páginas transformándose en ondas de sonido",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(168.dp)
                    .clip(RoundedCornerShape(24.dp)),
            )

            Text(
                text = stringResource(R.string.empty_library_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = stringResource(R.string.empty_library_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onLoadSample,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("load_sample_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_load_sample))
            }

            OutlinedButton(
                onClick = onCreateNew,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_new_text_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Escribir o pegar texto")
            }
        }
    }
}

@Composable
private fun DocumentCard(
    document: ReaderDocument,
    speechRate: Float,
    isActive: Boolean,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onQuickPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val readerColors = LocalReaderColors.current
    val totalDuration = document.estimatedTotalSeconds(speechRate)
    val snippet = remember(document.content) {
        document.content.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
    }

    Surface(
        color = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else readerColors.hairlineBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("document_card_${document.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = document.sourceLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        if (document.isCompleted) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Terminado",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (isPlaying) {
                            Text(
                                text = "Escuchando",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Text(
                        text = document.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("doc_menu_${document.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Más opciones",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar texto") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (document.isFavorite) "Quitar favorito" else "Añadir a favoritos") },
                            leadingIcon = {
                                Icon(
                                    if (document.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Text(
                text = snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp),
            )

            if (document.currentSentenceIndex > 0 || document.isCompleted) {
                LinearProgressIndicator(
                    progress = { document.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = readerColors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = TextSegmenter.formatDuration(totalDuration),
                            style = MaterialTheme.typography.labelSmall,
                            color = readerColors.inkMuted,
                        )
                    }
                    Text(
                        text = "${document.wordCount} pal",
                        style = MaterialTheme.typography.labelSmall,
                        color = readerColors.inkMuted,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("doc_favorite_${document.id}"),
                    ) {
                        Icon(
                            imageVector = if (document.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (document.isFavorite) "Quitar de favoritos" else "Marcar favorito",
                            tint = if (document.isFavorite) MaterialTheme.colorScheme.primary else readerColors.inkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Surface(
                        onClick = onQuickPlay,
                        color = if (isPlaying) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (isPlaying) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("doc_play_${document.id}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Escuchar",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
