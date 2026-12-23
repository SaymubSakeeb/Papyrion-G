package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.authStateFlow
import com.example.data.ai.PapyrionAiService
import com.example.data.firestore.NoteRepository
import com.example.data.local.LocalNoteRepository
import com.example.data.local.PapyrionDatabase
import com.example.data.local.PapyrionPreferences
import com.example.data.local.PapyrionUserSettings
import com.example.firebase.configureAppCheck
import com.example.ui.screens.ConvertScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NoteDetailScreen
import com.example.ui.screens.PapyrionAccountSheet
import com.example.ui.screens.PapyrionAiEngineSheet
import com.example.ui.screens.PapyrionSettingsSheet
import com.example.ui.theme.PapyrionTheme
import com.example.ui.theme.rememberPapyrionHaptics
import com.example.ui.theme.rememberReducedMotion
import com.example.ui.viewmodel.NotesLibraryUiState
import com.example.ui.viewmodel.PapyrionViewModel
import com.example.util.isDeviceOnline
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_CONVERT = "convert"
private const val ROUTE_LIBRARY = "library"
private const val ROUTE_NOTE_DETAIL = "note_detail/{noteId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        val prefs = PapyrionPreferences(applicationContext)
        val initialUserSettings = prefs.readStartupThemeSettings()

        enableEdgeToEdge()
        setContent {
            val rememberedPrefs = remember { prefs }
            val userSettings by rememberedPrefs.settingsFlow.collectAsStateWithLifecycle(
                initialValue = initialUserSettings
            )
            PapyrionTheme(
                themeMode = userSettings.themeMode,
                dynamicColor = userSettings.dynamicColor
            ) {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    // No mandatory login wall: land directly in Guest / Local Mode (user == null)
    // and optionally upgrade to Cloud Sync when signed in without wiping converter drafts.
    PapyrionMainShell(user = currentUser)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PapyrionMainShell(user: FirebaseUser?) {
    val context = LocalContext.current
    val haptic = rememberPapyrionHaptics()
    val reducedMotion = rememberReducedMotion()

    val viewModel: PapyrionViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val localDb = PapyrionDatabase.getInstance(app)
                val localRepo = LocalNoteRepository(localDb.localNoteDao())
                val prefs = PapyrionPreferences(app)
                val databaseId = app.getString(R.string.firestore_database_id)
                val cloudRepo = NoteRepository(FirebaseFirestore.getInstance(databaseId))
                PapyrionViewModel(
                    localNoteRepository = localRepo,
                    cloudNoteRepository = cloudRepo,
                    preferences = prefs,
                    aiService = PapyrionAiService(),
                    currentUserId = user?.uid,
                    firestoreDatabaseId = databaseId,
                    isOnline = { isDeviceOnline(app) },
                    appContext = app.applicationContext
                )
            }
        }
    )

    LaunchedEffect(user?.uid) {
        viewModel.setCurrentUserId(user?.uid)
    }

    val converterState by viewModel.converterState.collectAsStateWithLifecycle()
    val libraryState by viewModel.notesLibraryState.collectAsStateWithLifecycle()
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val personalTiers by viewModel.personalTiers.collectAsStateWithLifecycle()
    val builtInTiers by viewModel.builtInTiers.collectAsStateWithLifecycle()
    val activeTier by viewModel.activeTier.collectAsStateWithLifecycle()
    val isRefreshingModels by viewModel.isRefreshingModels.collectAsStateWithLifecycle()
    val engineMessage by viewModel.engineMessage.collectAsStateWithLifecycle()
    val searchQuery by viewModel.librarySearchQuery.collectAsStateWithLifecycle()
    val favoritesOnly by viewModel.libraryFavoritesOnly.collectAsStateWithLifecycle()
    val libraryMessage by viewModel.libraryMessage.collectAsStateWithLifecycle()
    val converterToast by viewModel.converterToast.collectAsStateWithLifecycle()

    LaunchedEffect(libraryMessage) {
        val msg = libraryMessage
        if (msg != null) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearLibraryMessage()
        }
    }

    LaunchedEffect(converterToast) {
        val msg = converterToast
        if (msg != null) {
            val duration = if (msg.startsWith("Failed") || msg.startsWith("Batch is full")) {
                Toast.LENGTH_LONG
            } else {
                Toast.LENGTH_SHORT
            }
            Toast.makeText(context, msg, duration).show()
            viewModel.clearConverterToast()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isDetailRoute = currentRoute?.startsWith("note_detail") == true

    var showAiEngineSheet by rememberSaveable { mutableStateOf(false) }
    var showAccountSheet by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    val allNotes = (libraryState as? NotesLibraryUiState.Success)?.notes.orEmpty()
    val localNoteCount = allNotes.count { it.isLocalOnly }
    val cloudNoteCount = allNotes.size - localNoteCount

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (!isDetailRoute) {
                    Column {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        text = "Papyrion",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    val storageLabel = if (user != null) "Cloud Sync" else "Local Storage"
                                    Text(
                                        text = "$storageLabel • ${activeTier.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        haptic.tick()
                                        showAiEngineSheet = true
                                    },
                                    modifier = Modifier.testTag("ai_engine_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Memory,
                                        contentDescription = "AI Engine"
                                    )
                                }
                                if (user == null) {
                                    TextButton(
                                        onClick = {
                                            haptic.tick()
                                            showAccountSheet = true
                                        },
                                        modifier = Modifier.testTag("header_sign_in_optional_button")
                                    ) {
                                        Text(
                                            text = "Sign in",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape,
                                        onClick = {
                                            haptic.tick()
                                            showAccountSheet = true
                                        },
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .testTag("header_account_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CloudDone,
                                                contentDescription = "Manage Google Account",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = (user.displayName?.split(" ")?.firstOrNull() ?: "Account"),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                }
            },
            bottomBar = {
                if (!useRail && !isDetailRoute) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_CONVERT && !showSettingsSheet,
                                onClick = {
                                    if (currentRoute != ROUTE_CONVERT) {
                                        haptic.tick()
                                    }
                                    showSettingsSheet = false
                                    navController.navigate(ROUTE_CONVERT) {
                                        popUpTo(ROUTE_CONVERT) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_CONVERT && !showSettingsSheet) {
                                            Icons.Filled.AutoFixHigh
                                        } else {
                                            Icons.Outlined.AutoFixHigh
                                        },
                                        contentDescription = "Convert"
                                    )
                                },
                                label = { Text("Convert") },
                                modifier = Modifier.testTag("nav_convert")
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_LIBRARY && !showSettingsSheet,
                                onClick = {
                                    if (currentRoute != ROUTE_LIBRARY) {
                                        haptic.tick()
                                    }
                                    showSettingsSheet = false
                                    navController.navigate(ROUTE_LIBRARY) {
                                        popUpTo(ROUTE_CONVERT) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_LIBRARY && !showSettingsSheet) {
                                            Icons.Filled.Book
                                        } else {
                                            Icons.Outlined.Book
                                        },
                                        contentDescription = "Library"
                                    )
                                },
                                label = { Text("Library") },
                                modifier = Modifier.testTag("nav_library")
                            )
                            NavigationBarItem(
                                selected = showSettingsSheet,
                                onClick = {
                                    haptic.tick()
                                    showSettingsSheet = true
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (showSettingsSheet) {
                                            Icons.Filled.Settings
                                        } else {
                                            Icons.Outlined.Settings
                                        },
                                        contentDescription = "App Settings"
                                    )
                                },
                                label = { Text("Settings") },
                                modifier = Modifier.testTag("settings_button")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isDetailRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_CONVERT && !showSettingsSheet,
                            onClick = {
                                haptic.tick()
                                showSettingsSheet = false
                                navController.navigate(ROUTE_CONVERT) {
                                    popUpTo(ROUTE_CONVERT) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_CONVERT && !showSettingsSheet) {
                                        Icons.Filled.AutoFixHigh
                                    } else {
                                        Icons.Outlined.AutoFixHigh
                                    },
                                    contentDescription = "Convert"
                                )
                            },
                            label = { Text("Convert") }
                        )
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_LIBRARY && !showSettingsSheet,
                            onClick = {
                                haptic.tick()
                                showSettingsSheet = false
                                navController.navigate(ROUTE_LIBRARY) {
                                    popUpTo(ROUTE_CONVERT) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_LIBRARY && !showSettingsSheet) {
                                        Icons.Filled.Book
                                    } else {
                                        Icons.Outlined.Book
                                    },
                                    contentDescription = "Library"
                                )
                            },
                            label = { Text("Library") }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        NavigationRailItem(
                            selected = showSettingsSheet,
                            onClick = {
                                haptic.tick()
                                showSettingsSheet = true
                            },
                            icon = {
                                Icon(
                                    imageVector = if (showSettingsSheet) {
                                        Icons.Filled.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = "App Settings"
                                )
                            },
                            label = { Text("Settings") },
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .testTag("settings_button")
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_CONVERT,
                    enterTransition = {
                        if (reducedMotion) EnterTransition.None else fadeIn(tween(180))
                    },
                    exitTransition = {
                        if (reducedMotion) ExitTransition.None else fadeOut(tween(140))
                    },
                    popEnterTransition = {
                        if (reducedMotion) EnterTransition.None else fadeIn(tween(180))
                    },
                    popExitTransition = {
                        if (reducedMotion) ExitTransition.None else fadeOut(tween(140))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_CONVERT) {
                        ConvertScreen(
                            uiState = converterState,
                            settings = userSettings,
                            onImportPhotos = viewModel::importPhotoUris,
                            onInspectPdf = viewModel::inspectPdfUri,
                            onImportPdfRange = viewModel::importPdfRange,
                            onDismissPdfSelection = viewModel::dismissPendingPdfSelection,
                            onImportCameraCapture = viewModel::importCameraCapture,
                            onRemovePage = viewModel::removePage,
                            onMovePage = viewModel::movePage,
                            onUpdateExtraText = viewModel::updateExtraText,
                            onToggleChip = viewModel::toggleChip,
                            onConvert = viewModel::convertToMarkdown,
                            onCancelConversion = viewModel::cancelConversion,
                            onClearInputs = viewModel::clearInputs,
                            onSaveNote = { title, subject, tags ->
                                viewModel.saveConvertedNote(
                                    titleOverride = title,
                                    subjectOverride = subject,
                                    tagsOverride = tags
                                )
                            },
                            onAppendBatchToCombined = viewModel::appendCurrentBatchToCombined,
                            onRemoveCombinedPart = viewModel::removeCombinedPart,
                            onClearCombinedParts = viewModel::clearCombinedParts,
                            onSaveCombinedNote = { title, subject, tags ->
                                viewModel.saveCombinedNote(
                                    titleOverride = title,
                                    subjectOverride = subject,
                                    tagsOverride = tags
                                )
                            },
                            onDismissBanner = viewModel::clearStatusBanner,
                            hasPersonalApiKey = userSettings.hasPersonalApiKeys,
                            onOpenAiEngine = { showAiEngineSheet = true }
                        )
                    }

                    composable(ROUTE_LIBRARY) {
                        LibraryScreen(
                            libraryState = libraryState,
                            searchQuery = searchQuery,
                            favoritesOnly = favoritesOnly,
                            showTokenStats = userSettings.showTokenStats,
                            exportNaming = userSettings.exportNaming,
                            onSearchChange = viewModel::updateSearchQuery,
                            onToggleFavorites = viewModel::toggleFavoritesFilter,
                            onToggleNoteFavorite = viewModel::toggleFavorite,
                            onOpenNote = { note ->
                                navController.navigate("note_detail/${note.id}")
                            },
                            onCombineSavedNotes = viewModel::combineSavedNotes,
                            onGoToConvert = {
                                navController.navigate(ROUTE_CONVERT) {
                                    popUpTo(ROUTE_CONVERT) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(
                        route = ROUTE_NOTE_DETAIL,
                        arguments = listOf(navArgument("noteId") { type = NavType.StringType })
                    ) { entry ->
                        val noteId = entry.arguments?.getString("noteId").orEmpty()
                        val notes = (libraryState as? NotesLibraryUiState.Success)?.notes.orEmpty()
                        val note = notes.firstOrNull { it.id == noteId }

                        if (note == null) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Note not found",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    TextButton(onClick = { navController.popBackStack() }) {
                                        Text("Back to Library")
                                    }
                                }
                            }
                        } else {
                            NoteDetailScreen(
                                note = note,
                                settings = userSettings,
                                onBack = { navController.popBackStack() },
                                onToggleFavorite = { viewModel.toggleFavorite(note) },
                                onUpdateNote = { title, subject, md, tags ->
                                    viewModel.updateSavedNote(
                                        note = note,
                                        newTitle = title,
                                        newSubject = subject,
                                        newNoteType = note.noteType,
                                        newMarkdown = md,
                                        newTags = tags
                                    )
                                },
                                onDeleteNote = {
                                    viewModel.deleteNote(note) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAiEngineSheet) {
        PapyrionAiEngineSheet(
            settings = userSettings,
            personalTiers = personalTiers,
            builtInTiers = builtInTiers,
            activeTier = activeTier,
            isRefreshingModels = isRefreshingModels,
            engineMessage = engineMessage,
            onSelectTier = viewModel::selectAiTier,
            onSwitchToSwiftTier = viewModel::switchToFastTier,
            onRefreshModels = { viewModel.refreshAvailableTiers(silent = false) },
            onAddPersonalApiKey = viewModel::addPersonalApiKey,
            onSelectPersonalApiKey = viewModel::selectPersonalApiKey,
            onRemovePersonalApiKey = viewModel::removePersonalApiKey,
            onClearAllPersonalApiKeys = viewModel::clearAllPersonalApiKeys,
            onClearEngineMessage = viewModel::clearEngineMessage,
            onDismiss = { showAiEngineSheet = false }
        )
    }

    if (showAccountSheet) {
        PapyrionAccountSheet(
            user = user,
            localNoteCount = localNoteCount,
            cloudNoteCount = cloudNoteCount,
            onSyncLocalNotes = viewModel::syncLocalNotesToCloud,
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showSettingsSheet) {
        PapyrionSettingsSheet(
            settings = userSettings,
            localNoteCount = localNoteCount,
            cloudNoteCount = cloudNoteCount,
            isSignedIn = user != null,
            onSelectThemeMode = viewModel::updateThemeMode,
            onToggleDynamicColor = viewModel::updateDynamicColor,
            onSelectFontScale = viewModel::updateFontScale,
            onSelectDefaultPreviewMode = viewModel::updateDefaultPreviewMode,
            onToggleAutoSave = viewModel::updateAutoSaveNotes,
            onToggleShowTokenStats = viewModel::updateShowTokenStats,
            onSelectImageQuality = viewModel::updateImageQuality,
            onSelectExportNaming = viewModel::updateExportNaming,
            onDismiss = { showSettingsSheet = false }
        )
    }
}
