package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ConversionChunk
import com.example.data.ai.PapyrionAiCatalog
import com.example.data.ai.PapyrionAiService
import com.example.data.ai.PapyrionOfflineException
import com.example.data.ai.PapyrionRateLimitException
import com.example.data.ai.PapyrionResponseStoppedException
import com.example.data.ai.PapyrionTierFailedException
import com.example.data.firestore.NoteRepository
import com.example.data.local.LocalNoteRepository
import com.example.data.local.PapyrionPreferences
import com.example.data.local.PapyrionUserSettings
import com.example.data.model.ChipModifier
import com.example.data.model.CombinedBatchPart
import com.example.data.model.ConvertedNote
import com.example.data.model.DefaultPreviewMode
import com.example.data.model.ExportNamingOption
import com.example.data.model.FontScaleOption
import com.example.data.model.ImageQualityOption
import com.example.data.model.InputSourceKind
import com.example.data.model.NoteInputPage
import com.example.data.model.NoteMetadataParser
import com.example.data.model.PapyrionAiTier
import com.example.data.model.PersonalModelCandidate
import com.example.data.model.ThemeMode
import com.example.util.MediaInputLoader
import com.example.util.isOfflineThrowable
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "PapyrionVM"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface NotesLibraryUiState {
    data object Loading : NotesLibraryUiState
    data class Success(val notes: List<ConvertedNote>) : NotesLibraryUiState
    data class Error(val message: String) : NotesLibraryUiState
}

sealed interface ConversionState {
    data object Idle : ConversionState
    data object Connecting : ConversionState
    data class Streaming(val markdown: String) : ConversionState
    data class Completed(val markdown: String) : ConversionState
    data class Error(
        val message: String,
        val isRateLimit: Boolean = false,
        val isOffline: Boolean = false,
        val suggestSwitchTier: Boolean = false
    ) : ConversionState
}

data class PendingPdfSelection(
    val uriString: String,
    val totalPages: Int,
    val maxSelectable: Int
)

data class ConverterUiState(
    val pages: List<NoteInputPage> = emptyList(),
    val extraText: String = "",
    val activeChips: Set<ChipModifier> = setOf(
        ChipModifier.CLEAN_NOTES,
        ChipModifier.MATH_LATEX,
        ChipModifier.CIRCUIT_PHYSICS_SPEC,
        ChipModifier.TOKEN_LEAN,
        ChipModifier.FRONTMATTER_TAGS
    ),
    val conversionState: ConversionState = ConversionState.Idle,
    val isSaving: Boolean = false,
    val savedNoteId: String? = null,
    val statusBanner: String? = null,
    val combinedParts: List<CombinedBatchPart> = emptyList(),
    val isSavingCombined: Boolean = false,
    val savedCombinedNoteId: String? = null,
    val isLoadingMedia: Boolean = false,
    val pendingPdfSelection: PendingPdfSelection? = null
) {
    val combinedMarkdown: String
        get() = NoteMetadataParser.mergeMarkdownParts(combinedParts.map { it.markdownContent })

    val combinedTotalPages: Int
        get() = combinedParts.sumOf { it.pageCount }
}

class PapyrionViewModel(
    private val localNoteRepository: LocalNoteRepository,
    private val cloudNoteRepository: NoteRepository?,
    private val preferences: PapyrionPreferences,
    private val aiService: PapyrionAiService,
    currentUserId: String?,
    private val firestoreDatabaseId: String = "",
    private val isOnline: () -> Boolean = { true },
    private val appContext: Context? = null,
    private val draftDir: File? = appContext?.let { File(it.filesDir, "papyrion_draft") }
) : ViewModel() {

    private val _currentUserId = MutableStateFlow(currentUserId)

    private val isCloudSignedIn: Boolean
        get() = !_currentUserId.value.isNullOrBlank() && cloudNoteRepository != null

    fun setCurrentUserId(uid: String?) {
        if (_currentUserId.value != uid) {
            _currentUserId.value = uid
        }
    }

    val userSettings: StateFlow<PapyrionUserSettings> = preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PapyrionUserSettings()
        )

    val personalTiers: StateFlow<List<PapyrionAiTier>> = userSettings
        .map { settings ->
            if (!settings.hasPersonalApiKeys) {
                emptyList()
            } else {
                val cached = PapyrionAiCatalog.deserializePersonalCandidates(settings.cachedPersonalCandidatesJson)
                PapyrionAiCatalog.buildPersonalTiers(cached)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val builtInTiers: StateFlow<List<PapyrionAiTier>> = userSettings
        .map { settings ->
            val cached = PapyrionAiCatalog.deserializeTiers(settings.cachedDiscoveredTiersJson)
            PapyrionAiCatalog.mergeWithDefaults(cached)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PapyrionAiCatalog.defaultTiers
        )

    val activeTier: StateFlow<PapyrionAiTier> = combine(
        personalTiers,
        builtInTiers,
        userSettings
    ) { personal, builtIn, settings ->
        PapyrionAiCatalog.resolveTier(
            personalTiers = personal,
            builtInTiers = builtIn,
            selectedTierId = settings.selectedTierId,
            hasPersonalKeys = settings.hasPersonalApiKeys
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PapyrionAiCatalog.defaultTiers.first()
    )

    private val _isRefreshingModels = MutableStateFlow(false)
    val isRefreshingModels: StateFlow<Boolean> = _isRefreshingModels.asStateFlow()

    private val _engineMessage = MutableStateFlow<String?>(null)
    val engineMessage: StateFlow<String?> = _engineMessage.asStateFlow()

    val notesLibraryState: StateFlow<NotesLibraryUiState> = buildNotesFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = NotesLibraryUiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun buildNotesFlow() = _currentUserId.flatMapLatest { uid ->
        if (uid.isNullOrBlank() || cloudNoteRepository == null) {
            localNoteRepository.observeNotes()
                .map<List<ConvertedNote>, NotesLibraryUiState> { NotesLibraryUiState.Success(it) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(NotesLibraryUiState.Error(error.localizedMessage ?: "Failed to load local notes."))
                }
        } else {
            combine(
                cloudNoteRepository.observeNotes(uid),
                localNoteRepository.observeNotes()
            ) { cloudNotes, localNotes ->
                NotesLibraryUiState.Success(cloudNotes + localNotes) as NotesLibraryUiState
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing notes", rootError)
                emit(NotesLibraryUiState.Error(rootError.message ?: "Failed to load notes."))
            }
        }
    }

    private val _converterState = MutableStateFlow(ConverterUiState())
    val converterState: StateFlow<ConverterUiState> = _converterState.asStateFlow()

    private val _librarySearchQuery = MutableStateFlow("")
    val librarySearchQuery: StateFlow<String> = _librarySearchQuery.asStateFlow()

    private val _libraryFavoritesOnly = MutableStateFlow(false)
    val libraryFavoritesOnly: StateFlow<Boolean> = _libraryFavoritesOnly.asStateFlow()

    private val _libraryMessage = MutableStateFlow<String?>(null)
    val libraryMessage: StateFlow<String?> = _libraryMessage.asStateFlow()

    private val _converterToast = MutableStateFlow<String?>(null)
    val converterToast: StateFlow<String?> = _converterToast.asStateFlow()

    private var conversionJob: Job? = null
    private var mediaLoadJob: Job? = null
    private var activeMediaLoadCount = 0
    private val mediaCountLock = Any()

    private val draftMutex = Mutex()
    private val draftRestoreReady = CompletableDeferred<Unit>()
    private var persistDraftJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                restoreDraftFromDisk()
            } finally {
                draftRestoreReady.complete(Unit)
            }
        }
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                _converterState.update { it.copy(activeChips = settings.activeChips) }
            }
        }
        viewModelScope.launch {
            refreshAvailableTiers(silent = true)
        }
    }

    companion object {
        const val MAX_PAGES_PER_BATCH = 15
    }

    fun clearConverterToast() {
        _converterToast.value = null
    }

    private fun updateMediaLoadingCount(delta: Int) {
        val loading = synchronized(mediaCountLock) {
            activeMediaLoadCount = (activeMediaLoadCount + delta).coerceAtLeast(0)
            activeMediaLoadCount > 0
        }
        _converterState.update { it.copy(isLoadingMedia = loading) }
    }

    fun importPhotoUris(uris: List<Uri>) {
        val ctx = appContext ?: return
        if (uris.isEmpty()) return
        mediaLoadJob = viewModelScope.launch {
            draftRestoreReady.await()
            updateMediaLoadingCount(+1)
            try {
                val maxDimensionPx = preferences.settingsFlow.first().imageQuality.maxDimensionPx
                val baseIndex = _converterState.value.pages.size
                val loaded = mutableListOf<NoteInputPage>()
                uris.forEachIndexed { index, uri ->
                    MediaInputLoader.loadImagePage(
                        context = ctx,
                        uri = uri,
                        sourceKind = InputSourceKind.PHOTO,
                        indexHint = baseIndex + index + 1,
                        maxDimensionPx = maxDimensionPx
                    ).onSuccess { loaded.add(it) }
                }
                if (loaded.isNotEmpty()) {
                    addPages(loaded)
                } else {
                    _converterToast.value = "Could not load selected images."
                }
            } finally {
                updateMediaLoadingCount(-1)
            }
        }
    }

    fun inspectPdfUri(uri: Uri) {
        val ctx = appContext ?: return
        mediaLoadJob = viewModelScope.launch {
            draftRestoreReady.await()
            updateMediaLoadingCount(+1)
            try {
                val remainingSlots = (MAX_PAGES_PER_BATCH - _converterState.value.pages.size).coerceAtLeast(0)
                if (remainingSlots == 0) {
                    _converterToast.value = "Batch is full ($MAX_PAGES_PER_BATCH pages). Clear inputs first."
                    return@launch
                }
                MediaInputLoader.getPdfPageCount(ctx, uri).fold(
                    onSuccess = { totalPages ->
                        if (totalPages == 1) {
                            val maxDim = preferences.settingsFlow.first().imageQuality.maxDimensionPx
                            performImportPdfRange(ctx, uri, startPage = 1, endPage = 1, maxDimensionPx = maxDim)
                        } else {
                            _converterState.update {
                                it.copy(
                                    pendingPdfSelection = PendingPdfSelection(
                                        uriString = uri.toString(),
                                        totalPages = totalPages,
                                        maxSelectable = remainingSlots
                                    )
                                )
                            }
                        }
                    },
                    onFailure = { err ->
                        _converterToast.value = err.localizedMessage ?: "Failed to read PDF."
                    }
                )
            } finally {
                updateMediaLoadingCount(-1)
            }
        }
    }

    fun dismissPendingPdfSelection() {
        _converterState.update { it.copy(pendingPdfSelection = null) }
    }

    fun importPdfRange(uri: Uri, startPage: Int, endPage: Int) {
        val ctx = appContext ?: return
        _converterState.update { it.copy(pendingPdfSelection = null) }
        mediaLoadJob = viewModelScope.launch {
            draftRestoreReady.await()
            updateMediaLoadingCount(+1)
            try {
                val maxDim = preferences.settingsFlow.first().imageQuality.maxDimensionPx
                performImportPdfRange(ctx, uri, startPage, endPage, maxDim)
            } finally {
                updateMediaLoadingCount(-1)
            }
        }
    }

    private suspend fun performImportPdfRange(
        ctx: Context,
        uri: Uri,
        startPage: Int,
        endPage: Int,
        maxDimensionPx: Int
    ) {
        MediaInputLoader.loadPdfPages(
            context = ctx,
            uri = uri,
            startPage = startPage,
            endPage = endPage,
            maxDimensionPx = maxDimensionPx
        ).fold(
            onSuccess = { result ->
                addPages(result.pages)
                if (result.totalPdfPages > result.pages.size) {
                    _converterToast.value =
                        "Loaded pages ${result.startPage}–${result.endPage} of ${result.totalPdfPages}."
                }
            },
            onFailure = { err ->
                _converterToast.value = err.localizedMessage ?: "Failed to read PDF."
            }
        )
    }

    fun importCameraCapture(uri: Uri) {
        val ctx = appContext ?: return
        mediaLoadJob = viewModelScope.launch {
            draftRestoreReady.await()
            updateMediaLoadingCount(+1)
            try {
                val maxDim = preferences.settingsFlow.first().imageQuality.maxDimensionPx
                MediaInputLoader.loadImagePage(
                    context = ctx,
                    uri = uri,
                    sourceKind = InputSourceKind.CAMERA,
                    indexHint = _converterState.value.pages.size + 1,
                    maxDimensionPx = maxDim
                ).fold(
                    onSuccess = { page -> addPages(listOf(page)) },
                    onFailure = {
                        _converterToast.value = "Failed to process captured photo."
                    }
                )
            } finally {
                updateMediaLoadingCount(-1)
            }
        }
    }

    fun addPages(newPages: List<NoteInputPage>) {
        if (newPages.isEmpty()) return
        _converterState.update { state ->
            val combined = (state.pages + newPages).take(MAX_PAGES_PER_BATCH)
            state.copy(
                pages = combined,
                statusBanner = if (state.pages.size + newPages.size > MAX_PAGES_PER_BATCH) {
                    "Maximum $MAX_PAGES_PER_BATCH pages per conversion batch."
                } else null
            )
        }
        scheduleDraftPersist(immediate = true)
    }

    fun removePage(pageId: String) {
        _converterState.update { state ->
            state.copy(pages = state.pages.filterNot { it.id == pageId })
        }
        scheduleDraftPersist(immediate = true)
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        val current = _converterState.value.pages
        if (fromIndex == toIndex || fromIndex !in current.indices || toIndex !in current.indices) {
            return
        }
        val reordered = current.toMutableList().apply {
            val item = removeAt(fromIndex)
            add(toIndex, item)
        }
        _converterState.update { state ->
            state.copy(pages = reordered)
        }
        scheduleDraftPersist(immediate = true)
    }

    fun updateExtraText(text: String) {
        _converterState.update { it.copy(extraText = text) }
        scheduleDraftPersist(immediate = false)
    }

    fun toggleChip(chip: ChipModifier) {
        val current = _converterState.value.activeChips
        val updated = current.toMutableSet()
        if (chip in updated) {
            updated.remove(chip)
        } else {
            updated.add(chip)
            if (chip == ChipModifier.KEEP_ROUGH_WORK) {
                updated.remove(ChipModifier.CLEAN_NOTES)
            } else if (chip == ChipModifier.CLEAN_NOTES) {
                updated.remove(ChipModifier.KEEP_ROUGH_WORK)
            }
        }
        _converterState.update { it.copy(activeChips = updated) }
        viewModelScope.launch {
            preferences.setActiveChips(updated)
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferences.setDynamicColor(enabled) }
    }

    fun updateFontScale(scale: FontScaleOption) {
        viewModelScope.launch { preferences.setFontScale(scale) }
    }

    fun updateDefaultPreviewMode(mode: DefaultPreviewMode) {
        viewModelScope.launch { preferences.setDefaultPreviewMode(mode) }
    }

    fun updateAutoSaveNotes(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSaveNotes(enabled) }
    }

    fun updateShowTokenStats(enabled: Boolean) {
        viewModelScope.launch { preferences.setShowTokenStats(enabled) }
    }

    fun updateImageQuality(quality: ImageQualityOption) {
        viewModelScope.launch { preferences.setImageQuality(quality) }
    }

    fun updateExportNaming(naming: ExportNamingOption) {
        viewModelScope.launch { preferences.setExportNaming(naming) }
    }

    fun selectAiTier(tierId: String) {
        viewModelScope.launch {
            preferences.setSelectedTierId(tierId)
            preferences.clearCooldown()
        }
    }

    fun switchToFastTier() {
        val targetId = if (userSettings.value.hasPersonalApiKeys) {
            PapyrionAiCatalog.PERSONAL_TIER_1_ID
        } else {
            PapyrionAiCatalog.TIER_SWIFT_ID
        }
        selectAiTier(targetId)
        _engineMessage.value = if (userSettings.value.hasPersonalApiKeys) {
            "Switched to Personal Tier 1 for fastest throughput."
        } else {
            "Switched to Papyrion Swift for faster throughput."
        }
    }

    fun addPersonalApiKey(label: String, apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) {
            _engineMessage.value = "Enter a valid API key before saving."
            return
        }
        viewModelScope.launch {
            val wasFirstKey = !preferences.settingsFlow.first().hasPersonalApiKeys
            val currentTier = preferences.settingsFlow.first().selectedTierId
            val added = preferences.addPersonalApiKey(label, trimmed)
            if (wasFirstKey || !PapyrionAiCatalog.isPersonalTierId(currentTier)) {
                preferences.setSelectedTierId(PapyrionAiCatalog.matchingPersonalTierId(currentTier))
            }
            refreshAvailableTiers(silent = false, overrideMessage = "Saved '${added.label}' and activated Personal Tiers 1–3.")
        }
    }

    fun selectPersonalApiKey(keyId: String) {
        viewModelScope.launch {
            preferences.selectPersonalApiKey(keyId)
            val chosen = preferences.settingsFlow.first().activePersonalApiKey
            if (chosen != null) {
                _engineMessage.value = "Selected '${chosen.label}' as default API key for upcoming batches."
                refreshAvailableTiers(silent = true)
            }
        }
    }

    fun removePersonalApiKey(keyId: String) {
        viewModelScope.launch {
            preferences.removePersonalApiKey(keyId)
            val remaining = preferences.settingsFlow.first().personalApiKeys
            _engineMessage.value = if (remaining.isEmpty()) {
                "Removed API key. Switched back to Built-In AI."
            } else {
                "API key removed. ${remaining.size} backup key(s) remaining."
            }
        }
    }

    fun clearAllPersonalApiKeys() {
        viewModelScope.launch {
            preferences.clearAllPersonalApiKeys()
            val remoteTiers = if (firestoreDatabaseId.isNotBlank()) {
                PapyrionAiCatalog.fetchRemoteBuiltInCatalog(firestoreDatabaseId)
            } else {
                emptyList()
            }
            preferences.setCachedDiscoveredTiersJson(PapyrionAiCatalog.serializeTiers(remoteTiers))
            _engineMessage.value = "Cleared all Personal API Keys. Using Built-In AI."
        }
    }

    fun refreshAvailableTiers(silent: Boolean = false, overrideMessage: String? = null) {
        if (_isRefreshingModels.value) return
        viewModelScope.launch {
            _isRefreshingModels.value = true
            try {
                val settingsSnapshot = preferences.settingsFlow.first()
                val keys = settingsSnapshot.personalApiKeys
                if (keys.isNotEmpty()) {
                    val activeFirst = buildList {
                        settingsSnapshot.activePersonalApiKey?.let { add(it) }
                        keys.filter { it.id != settingsSnapshot.selectedPersonalKeyId }.forEach { add(it) }
                    }
                    val allDiscovered = LinkedHashMap<String, PersonalModelCandidate>()
                    var anySuccess = false
                    var lastErr: Throwable? = null

                    activeFirst.forEach { entry ->
                        PapyrionAiCatalog.discoverPersonalCandidates(entry.apiKey).fold(
                            onSuccess = { found ->
                                anySuccess = true
                                found.forEach { c ->
                                    allDiscovered.putIfAbsent(c.modelId.lowercase(), c)
                                }
                            },
                            onFailure = { err -> lastErr = err }
                        )
                    }

                    if (anySuccess) {
                        val list = allDiscovered.values.toList()
                        preferences.setCachedPersonalCandidatesJson(
                            PapyrionAiCatalog.serializePersonalCandidates(list)
                        )
                        if (!silent) {
                            _engineMessage.value = overrideMessage
                                ?: "Key verified • Personal Tiers 1, 2 & 3 are ready."
                        }
                    } else if (!silent) {
                        _engineMessage.value = lastErr?.localizedMessage
                            ?: "Could not verify Personal API Key."
                    }
                } else {
                    val remote = if (firestoreDatabaseId.isNotBlank()) {
                        PapyrionAiCatalog.fetchRemoteBuiltInCatalog(firestoreDatabaseId)
                    } else {
                        emptyList()
                    }
                    val merged = PapyrionAiCatalog.mergeWithDefaults(remote)
                    preferences.setCachedDiscoveredTiersJson(PapyrionAiCatalog.serializeTiers(merged))
                    if (!silent) {
                        _engineMessage.value = "Built-in AI catalog up to date (${merged.size} tiers available)."
                    }
                }
            } finally {
                _isRefreshingModels.value = false
            }
        }
    }

    fun clearEngineMessage() {
        _engineMessage.value = null
    }

    fun clearInputs() {
        conversionJob?.cancel()
        mediaLoadJob?.cancel()
        synchronized(mediaCountLock) { activeMediaLoadCount = 0 }
        _converterState.update {
            it.copy(
                pages = emptyList(),
                extraText = "",
                conversionState = ConversionState.Idle,
                savedNoteId = null,
                statusBanner = null,
                isLoadingMedia = false,
                pendingPdfSelection = null
            )
        }
        scheduleDraftPersist(immediate = true)
    }

    fun clearStatusBanner() {
        _converterState.update { it.copy(statusBanner = null) }
        scheduleDraftPersist(immediate = true)
    }

    fun clearLibraryMessage() {
        _libraryMessage.value = null
    }

    fun updateSearchQuery(query: String) {
        _librarySearchQuery.value = query
    }

    fun toggleFavoritesFilter() {
        _libraryFavoritesOnly.value = !_libraryFavoritesOnly.value
    }

    fun cancelConversion() {
        conversionJob?.cancel()
        conversionJob = null
        _converterState.update { state ->
            val fallbackState = when (val cs = state.conversionState) {
                is ConversionState.Streaming -> if (cs.markdown.isNotBlank()) {
                    ConversionState.Completed(cs.markdown)
                } else {
                    ConversionState.Idle
                }
                else -> ConversionState.Idle
            }
            state.copy(conversionState = fallbackState)
        }
        scheduleDraftPersist(immediate = true)
    }

    fun convertToMarkdown() {
        val snapshot = _converterState.value
        if (snapshot.pages.isEmpty() && snapshot.extraText.isBlank()) {
            _converterState.update {
                it.copy(statusBanner = "Add a page photo, PDF, or raw note text first.")
            }
            return
        }
        if (!isOnline()) {
            _converterState.update {
                it.copy(
                    conversionState = ConversionState.Error(
                        message = "You're Offline. Connect to Wi-Fi or mobile data and try again.",
                        isOffline = true
                    ),
                    statusBanner = null
                )
            }
            scheduleDraftPersist(immediate = true)
            return
        }

        conversionJob?.cancel()
        conversionJob = viewModelScope.launch {
            _converterState.update {
                it.copy(
                    conversionState = ConversionState.Connecting,
                    savedNoteId = null,
                    statusBanner = null
                )
            }
            scheduleDraftPersist(immediate = true)
            try {
                val settingsSnapshot = preferences.settingsFlow.first()
                val tier = activeTier.value
                val cachedCandidates = PapyrionAiCatalog.deserializePersonalCandidates(
                    settingsSnapshot.cachedPersonalCandidatesJson
                )
                aiService.convertNotesStream(
                    pages = snapshot.pages,
                    extraText = snapshot.extraText,
                    activeChips = snapshot.activeChips,
                    selectedTier = tier,
                    personalApiKeys = settingsSnapshot.personalApiKeys,
                    selectedPersonalKeyId = settingsSnapshot.selectedPersonalKeyId,
                    personalCandidates = cachedCandidates,
                    isOnline = isOnline
                ).collect { chunk ->
                    when (chunk) {
                        is ConversionChunk.Streaming -> {
                            _converterState.update {
                                it.copy(conversionState = ConversionState.Streaming(chunk.accumulatedMarkdown))
                            }
                            scheduleDraftPersist(immediate = false)
                        }
                        is ConversionChunk.Completed -> {
                            preferences.clearCooldown()
                            val truncationBanner = if (chunk.isTruncated) {
                                "Output truncated (${chunk.finishReason ?: "MAX_TOKENS"}). Convert fewer pages per batch or switch AI tiers if content is missing."
                            } else {
                                null
                            }
                            _converterState.update {
                                it.copy(
                                    conversionState = ConversionState.Completed(chunk.finalMarkdown),
                                    statusBanner = truncationBanner
                                )
                            }
                            scheduleDraftPersist(immediate = true)
                            if (settingsSnapshot.autoSaveNotes) {
                                saveConvertedNote()
                            }
                        }
                    }
                }
            } catch (e: PapyrionOfflineException) {
                Log.w(TAG, "Device is offline during conversion", e)
                _converterState.update {
                    it.copy(
                        conversionState = ConversionState.Error(
                            message = e.message ?: "You're Offline. Connect to Wi-Fi or mobile data and try again.",
                            isOffline = true
                        )
                    )
                }
                scheduleDraftPersist(immediate = true)
            } catch (e: PapyrionResponseStoppedException) {
                Log.w(TAG, "Response stopped early (${e.finishReason})", e)
                _converterState.update {
                    it.copy(
                        conversionState = ConversionState.Error(
                            message = e.message ?: "Generation stopped early (${e.finishReason}).",
                            isRateLimit = false,
                            isOffline = false,
                            suggestSwitchTier = !e.isSafetyOrPolicy
                        )
                    )
                }
                scheduleDraftPersist(immediate = true)
            } catch (e: PapyrionTierFailedException) {
                Log.w(TAG, "Tier failed across available engines/keys", e)
                _converterState.update {
                    it.copy(
                        conversionState = ConversionState.Error(
                            message = e.message ?: "${e.tierDisplayName} could not complete this request. Please switch to another tier and try again.",
                            isRateLimit = e.isRateLimit,
                            isOffline = false,
                            suggestSwitchTier = true
                        )
                    )
                }
                scheduleDraftPersist(immediate = true)
            } catch (e: PapyrionRateLimitException) {
                Log.w(TAG, "Rate limit (429) during conversion", e)
                val cooldownUntil = System.currentTimeMillis() + (e.retryAfterSeconds * 1000L)
                preferences.setCooldownUntil(cooldownUntil)
                _converterState.update {
                    it.copy(
                        conversionState = ConversionState.Error(
                            message = e.message ?: "Rate limit reached (429). Please switch to another tier or wait and try again.",
                            isRateLimit = true,
                            suggestSwitchTier = true
                        )
                    )
                }
                scheduleDraftPersist(immediate = true)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Note conversion timed out after fallback attempt", e)
                _converterState.update {
                    it.copy(
                        conversionState = ConversionState.Error(
                            message = "Conversion timed out. Please switch to another tier or use fewer pages at once.",
                            suggestSwitchTier = true
                        )
                    )
                }
                scheduleDraftPersist(immediate = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Note conversion failed", e)
                val offline = !isOnline() || (isOfflineThrowable(e) && !isOnline())
                val msg = e.localizedMessage ?: "Failed to convert notes."
                val is429 = !offline && (msg.contains("429") || msg.contains("quota", ignoreCase = true) ||
                    msg.contains("rate", ignoreCase = true))
                if (is429) {
                    preferences.setCooldownUntil(System.currentTimeMillis() + 60_000L)
                }
                _converterState.update {
                    it.copy(
                        conversionState = ConversionState.Error(
                            message = when {
                                offline -> "You're Offline. Connect to Wi-Fi or mobile data and try again."
                                is429 -> "Rate limit reached (429). Please switch to another tier and try again."
                                else -> "$msg Please switch to another tier if the issue persists."
                            },
                            isRateLimit = is429,
                            isOffline = offline,
                            suggestSwitchTier = !offline
                        )
                    )
                }
                scheduleDraftPersist(immediate = true)
            }
        }
    }

    fun saveConvertedNote(
        titleOverride: String? = null,
        subjectOverride: String? = null,
        tagsOverride: List<String>? = null
    ) {
        val snapshot = _converterState.value
        val markdown = when (val cs = snapshot.conversionState) {
            is ConversionState.Completed -> cs.markdown
            else -> return
        }
        if (snapshot.isSaving || snapshot.savedNoteId != null) return

        val parsed = NoteMetadataParser.parse(markdown)
        val finalTitle = (titleOverride?.takeIf { it.isNotBlank() } ?: parsed.title).take(160)
        val finalSubject = (subjectOverride ?: parsed.subject).take(80)
        val finalTags = (tagsOverride ?: parsed.tags).take(10)
        val sourceSummary = buildSourceSummary(snapshot.pages, snapshot.extraText)

        viewModelScope.launch {
            _converterState.update { it.copy(isSaving = true, statusBanner = null) }
            val result = if (isCloudSignedIn && cloudNoteRepository != null) {
                cloudNoteRepository.createNote(
                    title = finalTitle,
                    subject = finalSubject,
                    noteType = parsed.noteType,
                    markdownContent = markdown,
                    sourceSummary = sourceSummary,
                    pageCount = snapshot.pages.size.toLong(),
                    tokenEstimate = parsed.tokenEstimate,
                    tags = finalTags,
                    activeChips = snapshot.activeChips.map { it.label }
                )
            } else {
                localNoteRepository.createNote(
                    title = finalTitle,
                    subject = finalSubject,
                    noteType = parsed.noteType,
                    markdownContent = markdown,
                    sourceSummary = sourceSummary,
                    pageCount = snapshot.pages.size.toLong(),
                    tokenEstimate = parsed.tokenEstimate,
                    tags = finalTags,
                    activeChips = snapshot.activeChips.map { it.label }
                )
            }
            result.fold(
                onSuccess = { docId ->
                    val storageLabel = if (isCloudSignedIn) "Cloud Sync" else "Local Device Storage"
                    _converterState.update {
                        it.copy(
                            isSaving = false,
                            savedNoteId = docId,
                            statusBanner = "Saved to $storageLabel."
                        )
                    }
                    scheduleDraftPersist(immediate = true)
                },
                onFailure = { error ->
                    _converterState.update {
                        it.copy(
                            isSaving = false,
                            statusBanner = error.localizedMessage ?: "Could not save note."
                        )
                    }
                }
            )
        }
    }

    fun appendCurrentBatchToCombined(clearForNextBatch: Boolean) {
        val snapshot = _converterState.value
        val markdown = (snapshot.conversionState as? ConversionState.Completed)?.markdown?.trim()
        if (markdown.isNullOrBlank()) return

        val partPages = snapshot.pages.size.coerceAtLeast(1)
        val partIndex = snapshot.combinedParts.size + 1
        val label = buildSourceSummary(snapshot.pages, snapshot.extraText)
        val newPart = CombinedBatchPart(
            label = "Part $partIndex ($label)",
            pageCount = partPages,
            markdownContent = markdown,
            activeChips = snapshot.activeChips.map { it.label }
        )

        _converterState.update { state ->
            val updatedParts = state.combinedParts + newPart
            val totalPages = updatedParts.sumOf { it.pageCount }
            if (clearForNextBatch) {
                state.copy(
                    pages = emptyList(),
                    extraText = "",
                    conversionState = ConversionState.Idle,
                    savedNoteId = null,
                    combinedParts = updatedParts,
                    savedCombinedNoteId = null,
                    statusBanner = "Added Part ${updatedParts.size} (${totalPages}p total). Select your next pages."
                )
            } else {
                state.copy(
                    combinedParts = updatedParts,
                    savedCombinedNoteId = null,
                    statusBanner = "Added Part ${updatedParts.size} to Combined Document (${totalPages}p total)."
                )
            }
        }
        scheduleDraftPersist(immediate = true)
    }

    fun removeCombinedPart(partId: String) {
        _converterState.update { state ->
            state.copy(
                combinedParts = state.combinedParts.filterNot { it.id == partId },
                savedCombinedNoteId = null
            )
        }
        scheduleDraftPersist(immediate = true)
    }

    fun clearCombinedParts() {
        _converterState.update { state ->
            state.copy(
                combinedParts = emptyList(),
                isSavingCombined = false,
                savedCombinedNoteId = null
            )
        }
        scheduleDraftPersist(immediate = true)
    }

    fun saveCombinedNote(
        titleOverride: String? = null,
        subjectOverride: String? = null,
        tagsOverride: List<String>? = null
    ) {
        val snapshot = _converterState.value
        if (snapshot.combinedParts.isEmpty() || snapshot.isSavingCombined || snapshot.savedCombinedNoteId != null) return
        val mergedMarkdown = snapshot.combinedMarkdown
        if (mergedMarkdown.isBlank()) return

        val parsed = NoteMetadataParser.parse(mergedMarkdown)
        val finalTitle = (titleOverride?.takeIf { it.isNotBlank() } ?: parsed.title).take(160)
        val finalSubject = (subjectOverride ?: parsed.subject).take(80)
        val finalTags = (tagsOverride ?: parsed.tags).take(10)
        val totalPages = snapshot.combinedTotalPages.toLong().coerceAtLeast(1L)
        val chips = snapshot.combinedParts.flatMap { it.activeChips }.distinct().take(10)
        val sourceSummary = "${snapshot.combinedParts.size} combined batches ($totalPages pages)"

        viewModelScope.launch {
            _converterState.update { it.copy(isSavingCombined = true, statusBanner = null) }
            val result = if (isCloudSignedIn && cloudNoteRepository != null) {
                cloudNoteRepository.createNote(
                    title = finalTitle,
                    subject = finalSubject,
                    noteType = parsed.noteType,
                    markdownContent = mergedMarkdown,
                    sourceSummary = sourceSummary,
                    pageCount = totalPages,
                    tokenEstimate = parsed.tokenEstimate,
                    tags = finalTags,
                    activeChips = chips
                )
            } else {
                localNoteRepository.createNote(
                    title = finalTitle,
                    subject = finalSubject,
                    noteType = parsed.noteType,
                    markdownContent = mergedMarkdown,
                    sourceSummary = sourceSummary,
                    pageCount = totalPages,
                    tokenEstimate = parsed.tokenEstimate,
                    tags = finalTags,
                    activeChips = chips
                )
            }
            result.fold(
                onSuccess = { docId ->
                    val storageLabel = if (isCloudSignedIn) "Cloud Sync" else "Local Device Storage"
                    _converterState.update {
                        it.copy(
                            isSavingCombined = false,
                            savedCombinedNoteId = docId,
                            statusBanner = "Combined document saved to $storageLabel."
                        )
                    }
                    scheduleDraftPersist(immediate = true)
                },
                onFailure = { error ->
                    _converterState.update {
                        it.copy(
                            isSavingCombined = false,
                            statusBanner = error.localizedMessage ?: "Could not save combined document."
                        )
                    }
                }
            )
        }
    }

    fun combineSavedNotes(
        orderedNotes: List<ConvertedNote>,
        titleOverride: String? = null
    ) {
        if (orderedNotes.size < 2) return
        val mergedMarkdown = NoteMetadataParser.mergeMarkdownParts(orderedNotes.map { it.markdownContent })
        if (mergedMarkdown.isBlank()) return

        val parsed = NoteMetadataParser.parse(mergedMarkdown)
        val baseTitle = titleOverride?.takeIf { it.isNotBlank() }
            ?: "${orderedNotes.first().title} (Combined)"
        val finalTitle = baseTitle.take(160)
        val finalSubject = orderedNotes.firstNotNullOfOrNull { it.subject.takeIf { s -> s.isNotBlank() } }.orEmpty().take(80)
        val totalPages = orderedNotes.sumOf { it.pageCount.coerceAtLeast(1L) }
        val mergedTags = orderedNotes.flatMap { it.tags }.distinct().take(10)
        val mergedChips = orderedNotes.flatMap { it.activeChips }.distinct().take(10)
        val sourceSummary = "Merged ${orderedNotes.size} notes ($totalPages pages)"

        viewModelScope.launch {
            val result = if (isCloudSignedIn && cloudNoteRepository != null) {
                cloudNoteRepository.createNote(
                    title = finalTitle,
                    subject = finalSubject,
                    noteType = parsed.noteType,
                    markdownContent = mergedMarkdown,
                    sourceSummary = sourceSummary,
                    pageCount = totalPages,
                    tokenEstimate = parsed.tokenEstimate,
                    tags = mergedTags,
                    activeChips = mergedChips
                )
            } else {
                localNoteRepository.createNote(
                    title = finalTitle,
                    subject = finalSubject,
                    noteType = parsed.noteType,
                    markdownContent = mergedMarkdown,
                    sourceSummary = sourceSummary,
                    pageCount = totalPages,
                    tokenEstimate = parsed.tokenEstimate,
                    tags = mergedTags,
                    activeChips = mergedChips
                )
            }
            result.fold(
                onSuccess = {
                    _libraryMessage.value = "Merged ${orderedNotes.size} notes into 1 file."
                },
                onFailure = { error ->
                    _libraryMessage.value = error.localizedMessage ?: "Failed to merge notes."
                }
            )
        }
    }

    fun syncLocalNotesToCloud() {
        val cloudRepo = cloudNoteRepository ?: return
        if (_currentUserId.value.isNullOrBlank()) return
        viewModelScope.launch {
            val localNotes = localNoteRepository.observeNotes().first()
            if (localNotes.isEmpty()) {
                _libraryMessage.value = "All notes are already synced to Cloud."
                return@launch
            }
            var syncedCount = 0
            localNotes.forEach { note ->
                val created = cloudRepo.createNote(
                    title = note.title,
                    subject = note.subject,
                    noteType = note.noteType,
                    markdownContent = note.markdownContent,
                    sourceSummary = note.sourceSummary,
                    pageCount = note.pageCount,
                    tokenEstimate = note.tokenEstimate,
                    tags = note.tags,
                    activeChips = note.activeChips
                )
                if (created.isSuccess) {
                    localNoteRepository.deleteNote(note.id)
                    syncedCount++
                }
            }
            _libraryMessage.value = "Synced $syncedCount local note(s) to Cloud."
        }
    }

    fun updateSavedNote(
        note: ConvertedNote,
        newTitle: String,
        newSubject: String,
        newNoteType: String,
        newMarkdown: String,
        newTags: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        val parsed = NoteMetadataParser.parse(newMarkdown)
        viewModelScope.launch {
            val result = if (note.isLocalOnly || cloudNoteRepository == null) {
                localNoteRepository.updateNote(
                    noteId = note.id,
                    title = newTitle.ifBlank { parsed.title },
                    subject = newSubject,
                    noteType = newNoteType.ifBlank { note.noteType },
                    markdownContent = newMarkdown,
                    tags = newTags,
                    activeChips = note.activeChips,
                    tokenEstimate = parsed.tokenEstimate
                )
            } else {
                cloudNoteRepository.updateNote(
                    noteId = note.id,
                    title = newTitle.ifBlank { parsed.title },
                    subject = newSubject,
                    noteType = newNoteType.ifBlank { note.noteType },
                    markdownContent = newMarkdown,
                    tags = newTags,
                    activeChips = note.activeChips,
                    tokenEstimate = parsed.tokenEstimate
                )
            }
            result.fold(
                onSuccess = {
                    _libraryMessage.value = "Note updated."
                    onSuccess()
                },
                onFailure = { error ->
                    _libraryMessage.value = error.localizedMessage ?: "Failed to update note."
                }
            )
        }
    }

    fun toggleFavorite(note: ConvertedNote) {
        if (note.id.isBlank()) return
        viewModelScope.launch {
            val result = if (note.isLocalOnly || cloudNoteRepository == null) {
                localNoteRepository.toggleFavorite(note.id, !note.favorite)
            } else {
                cloudNoteRepository.toggleFavorite(note.id, !note.favorite)
            }
            result.onFailure { error ->
                _libraryMessage.value = error.localizedMessage ?: "Could not update favorite."
            }
        }
    }

    fun deleteNote(note: ConvertedNote, onDeleted: () -> Unit = {}) {
        if (note.id.isBlank()) return
        viewModelScope.launch {
            val result = if (note.isLocalOnly || cloudNoteRepository == null) {
                localNoteRepository.deleteNote(note.id)
            } else {
                cloudNoteRepository.deleteNote(note.id)
            }
            result.fold(
                onSuccess = {
                    _libraryMessage.value = "Note deleted."
                    onDeleted()
                },
                onFailure = { error ->
                    _libraryMessage.value = error.localizedMessage ?: "Could not delete note."
                }
            )
        }
    }

    private fun scheduleDraftPersist(immediate: Boolean = false) {
        if (draftDir == null) return
        if (immediate) {
            persistDraftJob?.cancel()
            persistDraftJob = viewModelScope.launch(Dispatchers.IO) {
                draftRestoreReady.await()
                writeDraftToDisk(_converterState.value)
            }
            return
        }
        if (persistDraftJob?.isActive == true) return
        persistDraftJob = viewModelScope.launch(Dispatchers.IO) {
            draftRestoreReady.await()
            delay(450L)
            writeDraftToDisk(_converterState.value)
        }
    }

    private suspend fun writeDraftToDisk(snapshot: ConverterUiState) {
        val rootDir = draftDir ?: return
        draftMutex.withLock {
            runCatching {
                val pagesDir = File(rootDir, "pages")
                val draftFile = File(rootDir, "draft_state.json")
                val hasContent = snapshot.pages.isNotEmpty() ||
                    snapshot.extraText.isNotBlank() ||
                    snapshot.conversionState != ConversionState.Idle ||
                    snapshot.combinedParts.isNotEmpty() ||
                    snapshot.savedNoteId != null ||
                    snapshot.savedCombinedNoteId != null ||
                    snapshot.statusBanner != null

                if (!hasContent) {
                    draftFile.delete()
                    pagesDir.listFiles()?.forEach { it.delete() }
                    return@runCatching
                }

                pagesDir.mkdirs()
                val activePageFiles = mutableSetOf<String>()
                val pagesJson = JSONArray()

                snapshot.pages.forEach { page ->
                    val fileName = "${page.id}.jpg"
                    val file = File(pagesDir, fileName)
                    activePageFiles.add(fileName)
                    if (!file.exists() || file.length() == 0L) {
                        val tmpFile = File(pagesDir, "$fileName.tmp")
                        FileOutputStream(tmpFile).use { out ->
                            page.bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                        }
                        if (!tmpFile.renameTo(file)) {
                            tmpFile.copyTo(file, overwrite = true)
                            tmpFile.delete()
                        }
                    }
                    pagesJson.put(
                        JSONObject().apply {
                            put("id", page.id)
                            put("label", page.label)
                            put("sourceKind", page.sourceKind.name)
                            put("fileName", fileName)
                        }
                    )
                }

                pagesDir.listFiles()?.forEach { f ->
                    if (f.name !in activePageFiles && !f.name.endsWith(".tmp")) {
                        f.delete()
                    }
                }

                val partsJson = JSONArray()
                snapshot.combinedParts.forEach { part ->
                    partsJson.put(
                        JSONObject().apply {
                            put("id", part.id)
                            put("label", part.label)
                            put("pageCount", part.pageCount)
                            put("markdownContent", part.markdownContent)
                            put("activeChips", JSONArray(part.activeChips))
                        }
                    )
                }

                val stateObj = JSONObject().apply {
                    put("extraText", snapshot.extraText)
                    put("savedNoteId", snapshot.savedNoteId ?: JSONObject.NULL)
                    put("statusBanner", snapshot.statusBanner ?: JSONObject.NULL)
                    put("savedCombinedNoteId", snapshot.savedCombinedNoteId ?: JSONObject.NULL)
                    when (val cs = snapshot.conversionState) {
                        ConversionState.Idle -> put("conversionKind", "IDLE")
                        ConversionState.Connecting -> put("conversionKind", "CONNECTING")
                        is ConversionState.Streaming -> {
                            put("conversionKind", "STREAMING")
                            put("conversionMarkdown", cs.markdown)
                        }
                        is ConversionState.Completed -> {
                            put("conversionKind", "COMPLETED")
                            put("conversionMarkdown", cs.markdown)
                        }
                        is ConversionState.Error -> {
                            put("conversionKind", "ERROR")
                            put("conversionErrorMessage", cs.message)
                            put("conversionIsRateLimit", cs.isRateLimit)
                            put("conversionIsOffline", cs.isOffline)
                            put("conversionSuggestSwitchTier", cs.suggestSwitchTier)
                        }
                    }
                    put("pages", pagesJson)
                    put("combinedParts", partsJson)
                }

                rootDir.mkdirs()
                val tmpDraftFile = File(rootDir, "draft_state.json.tmp")
                tmpDraftFile.writeText(stateObj.toString(), Charsets.UTF_8)
                if (!tmpDraftFile.renameTo(draftFile)) {
                    tmpDraftFile.copyTo(draftFile, overwrite = true)
                    tmpDraftFile.delete()
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed to persist converter draft", err)
            }
        }
    }

    private suspend fun restoreDraftFromDisk() {
        val rootDir = draftDir ?: return
        draftMutex.withLock {
            runCatching {
                val draftFile = File(rootDir, "draft_state.json")
                if (!draftFile.exists()) return@runCatching
                val raw = draftFile.readText(Charsets.UTF_8)
                if (raw.isBlank()) return@runCatching
                val obj = JSONObject(raw)

                val extraText = obj.optString("extraText", "")
                val savedNoteId = obj.optString("savedNoteId", "")
                    .takeIf { it.isNotBlank() && !obj.isNull("savedNoteId") }
                val savedCombinedNoteId = obj.optString("savedCombinedNoteId", "")
                    .takeIf { it.isNotBlank() && !obj.isNull("savedCombinedNoteId") }
                var restoredBanner = obj.optString("statusBanner", "")
                    .takeIf { it.isNotBlank() && !obj.isNull("statusBanner") }

                val pagesDir = File(rootDir, "pages")
                val restoredPages = buildList {
                    val pagesArr = obj.optJSONArray("pages") ?: JSONArray()
                    for (i in 0 until pagesArr.length()) {
                        val pObj = pagesArr.optJSONObject(i) ?: continue
                        val id = pObj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val label = pObj.optString("label").ifBlank { "Page #${i + 1}" }
                        val sourceKind = InputSourceKind.entries.firstOrNull {
                            it.name == pObj.optString("sourceKind")
                        } ?: InputSourceKind.PHOTO
                        val fileName = pObj.optString("fileName").takeIf { it.isNotBlank() } ?: "$id.jpg"
                        val imgFile = File(pagesDir, fileName)
                        if (!imgFile.exists()) continue
                        val decodeOpts = BitmapFactory.Options().apply {
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                        val bitmap = BitmapFactory.decodeFile(imgFile.absolutePath, decodeOpts) ?: continue
                        add(
                            NoteInputPage(
                                id = id,
                                label = label,
                                sourceKind = sourceKind,
                                bitmap = bitmap
                            )
                        )
                    }
                }

                val restoredParts = buildList {
                    val partsArr = obj.optJSONArray("combinedParts") ?: JSONArray()
                    for (i in 0 until partsArr.length()) {
                        val cObj = partsArr.optJSONObject(i) ?: continue
                        val id = cObj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val label = cObj.optString("label").ifBlank { "Part ${i + 1}" }
                        val pageCount = cObj.optInt("pageCount", 1).coerceAtLeast(1)
                        val md = cObj.optString("markdownContent", "")
                        if (md.isBlank()) continue
                        val chipsArr = cObj.optJSONArray("activeChips")
                        val chips = buildList {
                            if (chipsArr != null) {
                                for (j in 0 until chipsArr.length()) {
                                    val c = chipsArr.optString(j)
                                    if (c.isNotBlank()) add(c)
                                }
                            }
                        }
                        add(
                            CombinedBatchPart(
                                id = id,
                                label = label,
                                pageCount = pageCount,
                                markdownContent = md,
                                activeChips = chips
                            )
                        )
                    }
                }

                val convKind = obj.optString("conversionKind", "IDLE")
                val convMarkdown = obj.optString("conversionMarkdown", "")
                val restoredConversion: ConversionState = when (convKind) {
                    "COMPLETED" -> if (convMarkdown.isNotBlank()) {
                        ConversionState.Completed(convMarkdown)
                    } else {
                        ConversionState.Idle
                    }
                    "STREAMING" -> if (convMarkdown.isNotBlank()) {
                        if (restoredBanner == null) {
                            restoredBanner = "Restored partial conversion output after app restart."
                        }
                        ConversionState.Completed(convMarkdown)
                    } else {
                        if (restoredBanner == null && (restoredPages.isNotEmpty() || extraText.isNotBlank())) {
                            restoredBanner = "Previous conversion was interrupted. Tap Convert to try again."
                        }
                        ConversionState.Idle
                    }
                    "CONNECTING" -> {
                        if (restoredBanner == null && (restoredPages.isNotEmpty() || extraText.isNotBlank())) {
                            restoredBanner = "Previous conversion was interrupted. Tap Convert to try again."
                        }
                        ConversionState.Idle
                    }
                    "ERROR" -> ConversionState.Error(
                        message = obj.optString("conversionErrorMessage", "Conversion failed."),
                        isRateLimit = obj.optBoolean("conversionIsRateLimit", false),
                        isOffline = obj.optBoolean("conversionIsOffline", false),
                        suggestSwitchTier = obj.optBoolean("conversionSuggestSwitchTier", false)
                    )
                    else -> ConversionState.Idle
                }

                _converterState.update { current ->
                    current.copy(
                        pages = (restoredPages + current.pages).distinctBy { it.id }.take(MAX_PAGES_PER_BATCH),
                        extraText = current.extraText.ifBlank { extraText },
                        conversionState = if (current.conversionState == ConversionState.Idle) {
                            restoredConversion
                        } else {
                            current.conversionState
                        },
                        savedNoteId = current.savedNoteId ?: savedNoteId,
                        statusBanner = current.statusBanner ?: restoredBanner,
                        combinedParts = (restoredParts + current.combinedParts).distinctBy { it.id },
                        savedCombinedNoteId = current.savedCombinedNoteId ?: savedCombinedNoteId
                    )
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed to restore converter draft", err)
            }
        }
    }

    private fun buildSourceSummary(pages: List<NoteInputPage>, extraText: String): String {
        val parts = mutableListOf<String>()
        val pdfCount = pages.count { it.sourceKind == InputSourceKind.PDF_PAGE }
        val photoCount = pages.size - pdfCount
        if (photoCount > 0) parts.add("$photoCount page photo${if (photoCount > 1) "s" else ""}")
        if (pdfCount > 0) parts.add("$pdfCount PDF page${if (pdfCount > 1) "s" else ""}")
        if (extraText.isNotBlank()) parts.add("text context")
        return parts.joinToString(" + ").ifBlank { "Text input" }.take(500)
    }
}
