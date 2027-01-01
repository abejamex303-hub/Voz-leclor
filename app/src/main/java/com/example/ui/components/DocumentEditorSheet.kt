package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ReaderDocument
import com.example.tts.TextSegmenter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentEditorSheet(
    editingDocument: ReaderDocument?,
    speechRate: Float,
    onReadClipboard: () -> String,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, startReading: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingDocument?.id) { mutableStateOf(editingDocument?.title.orEmpty()) }
    var content by remember(editingDocument?.id) { mutableStateOf(editingDocument?.content.orEmpty()) }

    val wordCount = remember(content) { TextSegmenter.countWords(content) }
    val estimatedSeconds = remember(wordCount, speechRate) {
        val wpm = (158f * speechRate.coerceIn(0.5f, 2.5f)).coerceAtLeast(60f)
        ((wordCount / wpm) * 60f).toInt()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                Text(
                    text = if (editingDocument == null) "Nuevo texto" else "Editar lectura",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("editor_cancel_button"),
                ) {
                    Text("Cerrar")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título (opcional)") },
                placeholder = { Text("Se genera automáticamente si lo dejas vacío") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = {
                        val pasted = onReadClipboard().trim()
                        if (pasted.isNotEmpty()) {
                            content = if (content.isBlank()) pasted else "$content\n\n$pasted"
                        }
                    },
                    modifier = Modifier.testTag("editor_paste_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Pegar")
                }

                if (content.isNotEmpty()) {
                    TextButton(
                        onClick = { content = "" },
                        modifier = Modifier.testTag("editor_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Clear,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Limpiar")
                    }
                }

                Spacer(Modifier.weight(1f))

                Text(
                    text = if (wordCount > 0) {
                        "$wordCount pal · ${TextSegmenter.formatDuration(estimatedSeconds)}"
                    } else {
                        "0 pal"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Texto para escuchar") },
                placeholder = { Text("Escribe o pega aquí un artículo, cuento, apunte o capítulo…") },
                minLines = 6,
                maxLines = 12,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_content_input"),
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = { onSave(title, content, false) },
                    enabled = content.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("editor_save_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Guardar")
                }

                Button(
                    onClick = { onSave(title, content, true) },
                    enabled = content.isNotBlank(),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(50.dp)
                        .testTag("editor_save_listen_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Leer ahora")
                }
            }
        }
    }
}
