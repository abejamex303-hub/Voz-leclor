package com.example.ui

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppDestination
import com.example.data.model.ThemeMode
import com.example.ui.components.DocumentEditorSheet
import com.example.ui.components.VoiceCloneConsentSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LectorVozTheme
import kotlinx.coroutines.launch

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val navItems = listOf(
    NavItem(
        destination = AppDestination.LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.LibraryBooks,
        unselectedIcon = Icons.Outlined.LibraryBooks,
        tag = "nav_library",
    ),
    NavItem(
        destination = AppDestination.READER,
        labelRes = R.string.nav_reader,
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories,
        tag = "nav_reader",
    ),
    NavItem(
        destination = AppDestination.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.RecordVoiceOver,
        unselectedIcon = Icons.Outlined.RecordVoiceOver,
        tag = "nav_settings",
    ),
)

@Composable
fun LectorVozApp(viewModel: LectorViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val isDark = when (uiState.preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Keep screen awake only when actively speaking in Reader and option enabled
    DisposableEffect(uiState.isSpeaking, uiState.destination, uiState.preferences.keepScreenOn) {
        val window = (context as? Activity)?.window
        val keepAwake = uiState.preferences.keepScreenOn &&
            uiState.isSpeaking &&
            uiState.destination == AppDestination.READER
        if (keepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            viewModel.importDocumentFromUri(uri, name)
        }
    }

    val createWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportActiveDocumentToWav(uri)
        }
    }

    val readClipboard: () -> String = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }

    LectorVozTheme(darkTheme = isDark) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            val contentSlot: @Composable (Modifier) -> Unit = { contentModifier ->
                Crossfade(
                    targetState = uiState.destination,
                    label = "main_destination",
                    modifier = contentModifier,
                ) { dest ->
                    when (dest) {
                        AppDestination.LIBRARY -> LibraryScreen(
                            uiState = uiState,
                            isDarkTheme = isDark,
                            onToggleDarkMode = { viewModel.toggleQuickDarkMode(isDark) },
                            onSearchChanged = viewModel::updateSearchQuery,
                            onSelectFilter = viewModel::selectFilter,
                            onOpenDocument = viewModel::openDocument,
                            onTogglePlayActive = viewModel::togglePlayPause,
                            onPasteAndListen = {
                                val text = readClipboard()
                                if (text.isBlank()) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tu portapapeles está vacío. Copia un texto primero.")
                                    }
                                } else {
                                    viewModel.saveQuickPastedText(text, sourceLabel = "Portapapeles", autoPlay = true)
                                }
                            },
                            onImportFile = {
                                openDocLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/epub+zip",
                                        "text/plain",
                                        "text/markdown",
                                        "text/csv",
                                        "application/msword",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            onCreateNew = viewModel::openNewEditor,
                            onLoadSample = viewModel::loadSampleDocument,
                            onEditDocument = viewModel::openEditEditor,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDeleteDocument = viewModel::deleteDocument,
                        )

                        AppDestination.READER -> ReaderScreen(
                            uiState = uiState,
                            onBackToLibrary = { viewModel.navigateTo(AppDestination.LIBRARY) },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipPrevious = viewModel::skipPrevious,
                            onSkipNext = viewModel::skipNext,
                            onStopReset = viewModel::stopPlayback,
                            onJumpToSentence = { viewModel.jumpToSentence(it, autoPlay = true) },
                            onSpeedChanged = viewModel::setSpeechRate,
                            onPitchChanged = viewModel::setSpeechPitch,
                            onFontStyleChanged = viewModel::setFontStyle,
                            onFontSizeChanged = viewModel::setFontSizeSp,
                            onSelectSleepTimer = viewModel::setSleepTimer,
                            onExportWavRequested = { doc ->
                                val safeName = doc.title
                                    .replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]+"), "_")
                                    .trim('_')
                                    .take(40)
                                    .ifBlank { "lectorvoz_audio" }
                                createWavLauncher.launch("$safeName.wav")
                            },
                            onEditDocument = viewModel::openEditEditor,
                            onOpenVoices = { viewModel.navigateTo(AppDestination.SETTINGS) },
                            onCreateNew = viewModel::openNewEditor,
                            onLoadSample = viewModel::loadSampleDocument,
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            onBackToLibrary = { viewModel.navigateTo(AppDestination.LIBRARY) },
                            onSelectSubTab = viewModel::selectVoicesSubTab,
                            onSpeedChanged = viewModel::setSpeechRate,
                            onPitchChanged = viewModel::setSpeechPitch,
                            onSelectVoice = viewModel::selectVoice,
                            onPreviewVoice = viewModel::previewVoice,
                            onVoiceLanguageFilter = viewModel::setVoiceLanguageFilter,
                            onThemeModeChanged = viewModel::setThemeMode,
                            onFontStyleChanged = viewModel::setFontStyle,
                            onFontSizeChanged = viewModel::setFontSizeSp,
                            onKeepScreenOnChanged = viewModel::setKeepScreenOn,
                            onAutoPlayNextChanged = viewModel::setAutoPlayNext,
                            onEngineModeChanged = viewModel::setVoiceEngineMode,
                            onSaveGitHubConfig = viewModel::saveGitHubConfig,
                            onTestGitHubConnection = viewModel::testGitHubConnection,
                            onOpenCloneSheet = viewModel::openCloneSheet,
                            onPlayClonedSample = viewModel::togglePlayClonedSample,
                            onUseClonedVoice = viewModel::useClonedVoice,
                            onDeleteClonedVoice = viewModel::deleteClonedVoice,
                        )
                    }
                }
            }

            if (useRail) {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (uiState.destination == AppDestination.LIBRARY) {
                            FloatingActionButton(
                                onClick = viewModel::openNewEditor,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_new_document"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.action_new_text),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Spacer(Modifier.weight(0.5f))
                            navItems.forEach { item ->
                                val selected = uiState.destination == item.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.tag),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            contentSlot(Modifier.fillMaxSize())
                        }
                    }
                }
            } else {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (uiState.destination == AppDestination.LIBRARY) {
                            FloatingActionButton(
                                onClick = viewModel::openNewEditor,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_new_document"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.action_new_text),
                                )
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            navItems.forEach { item ->
                                val selected = uiState.destination == item.destination
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.tag),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    contentSlot(
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            }

            if (uiState.isEditorVisible) {
                DocumentEditorSheet(
                    editingDocument = uiState.editingDocument,
                    speechRate = uiState.preferences.speechRate,
                    onReadClipboard = readClipboard,
                    onDismiss = viewModel::dismissEditor,
                    onSave = viewModel::saveEditorDocument,
                )
            }

            if (uiState.isCloneSheetVisible) {
                VoiceCloneConsentSheet(
                    defaultEngine = uiState.preferences.githubEngine,
                    onImportAudioUri = { uri, ext -> viewModel.importAudioSample(uri, ext) },
                    onDismiss = viewModel::dismissCloneSheet,
                    onSaveConsentedVoice = viewModel::saveConsentedClonedVoice,
                )
            }
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
