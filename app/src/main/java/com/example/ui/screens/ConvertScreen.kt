package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.PapyrionUserSettings
import com.example.data.model.ChipModifier
import com.example.data.model.DefaultPreviewMode
import com.example.data.model.ExportNamingOption
import com.example.data.model.InputSourceKind
import com.example.data.model.NoteInputPage
import com.example.data.model.NoteMetadataParser
import com.example.ui.components.PapyrionMarkdownView
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.papyrionCalmSpring
import com.example.ui.theme.papyrionExpressiveSpring
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPapyrionHaptics
import com.example.ui.theme.rememberReducedMotion
import com.example.ui.viewmodel.ConversionState
import com.example.ui.viewmodel.ConverterUiState
import com.example.ui.viewmodel.PapyrionViewModel
import com.example.util.MediaInputLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConvertScreen(
    uiState: ConverterUiState,
    settings: PapyrionUserSettings,
    onImportPhotos: (List<Uri>) -> Unit = {},
    onInspectPdf: (Uri) -> Unit = {},
    onImportPdfRange: (Uri, Int, Int) -> Unit = { _, _, _ -> },
    onDismissPdfSelection: () -> Unit = {},
    onImportCameraCapture: (Uri) -> Unit = {},
    onRemovePage: (String) -> Unit,
    onMovePage: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onUpdateExtraText: (String) -> Unit,
    onToggleChip: (ChipModifier) -> Unit,
    onConvert: () -> Unit,
    onCancelConversion: () -> Unit,
    onClearInputs: () -> Unit,
    onSaveNote: (title: String, subject: String, tags: List<String>) -> Unit,
    onAppendBatchToCombined: (clearForNextBatch: Boolean) -> Unit = {},
    onRemoveCombinedPart: (String) -> Unit = {},
    onClearCombinedParts: () -> Unit = {},
    onSaveCombinedNote: (title: String, subject: String, tags: List<String>) -> Unit = { _, _, _ -> },
    onDismissBanner: () -> Unit,
    hasPersonalApiKey: Boolean = false,
    onOpenAiEngine: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val textToolbar = LocalTextToolbar.current
    val haptics = rememberPapyrionHaptics()
    val reducedMotion = rememberReducedMotion()

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var showRawMarkdown by remember(settings.defaultPreviewMode) {
        mutableStateOf(settings.defaultPreviewMode == DefaultPreviewMode.RAW)
    }
    DisposableEffect(showRawMarkdown) {
        onDispose {
            if (textToolbar.status == TextToolbarStatus.Shown) {
                textToolbar.hide()
            }
        }
    }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var showSaveCombinedDialog by rememberSaveable { mutableStateOf(false) }
    var showCombinedPreview by rememberSaveable { mutableStateOf(false) }
    var isPreviewExpanded by rememberSaveable { mutableStateOf(true) }
    var previewPageId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSharePayload by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingExportMarkdown by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = PapyrionViewModel.MAX_PAGES_PER_BATCH
        )
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPhotos(uris)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectPdf(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            onImportCameraCapture(uri)
        }
    }

    fun launchCameraCapture() {
        val file = MediaInputLoader.createCameraCaptureFile(context)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(context, "Camera permission is required to scan pages.", Toast.LENGTH_SHORT).show()
        }
    }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val contentToWrite = pendingExportMarkdown
        pendingExportMarkdown = null
        if (uri != null && contentToWrite != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(contentToWrite.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Exported Markdown file.", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val isConverting = uiState.conversionState is ConversionState.Connecting ||
        uiState.conversionState is ConversionState.Streaming

    var wasConverting by remember { mutableStateOf(false) }
    var lastErrorMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uiState.conversionState) {
        val state = uiState.conversionState
        if (wasConverting && state is ConversionState.Completed) {
            haptics.confirm()
        }
        if (state is ConversionState.Error) {
            if (lastErrorMessage != state.message) {
                haptics.reject()
                lastErrorMessage = state.message
            }
        } else {
            lastErrorMessage = null
        }
        wasConverting = isConverting
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Status Banner
            AnimatedVisibility(
                visible = uiState.statusBanner != null,
                enter = expandVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
            ) {
                val bannerText = uiState.statusBanner.orEmpty()
                val isTruncated = bannerText.contains("truncated", ignoreCase = true)
                val isSaved = bannerText.contains("Saved", ignoreCase = true)
                Surface(
                    color = if (isTruncated) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val bannerFg = if (isTruncated) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isTruncated -> Icons.Outlined.WarningAmber
                                isSaved -> Icons.Outlined.CheckCircle
                                else -> Icons.Outlined.Info
                            },
                            contentDescription = null,
                            tint = bannerFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = bannerFg,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss message",
                                tint = bannerFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Input Source Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .animateContentSize(animationSpec = papyrionCalmSpring(reducedMotion)),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Source Pages & Notes",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    uiState.pages.isEmpty() ->
                                        "Handwriting, textbooks, circuits, or PDFs (up to ${PapyrionViewModel.MAX_PAGES_PER_BATCH} pages/batch)"
                                    uiState.pages.size > 1 ->
                                        "${uiState.pages.size}/${PapyrionViewModel.MAX_PAGES_PER_BATCH} pages • Tap to preview • Hold & drag to reorder"
                                    else ->
                                        "1/${PapyrionViewModel.MAX_PAGES_PER_BATCH} page • Tap image to preview"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (uiState.pages.isNotEmpty() || uiState.extraText.isNotBlank()) {
                            IconButton(
                                onClick = onClearInputs,
                                modifier = Modifier.testTag("clear_inputs_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ClearAll,
                                    contentDescription = "Clear all inputs",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 3 Capture Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CaptureSourceButton(
                            icon = Icons.Outlined.PhotoLibrary,
                            label = "Photos",
                            onClick = {
                                haptics.tap()
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_photos_button")
                        )
                        CaptureSourceButton(
                            icon = Icons.Outlined.CameraAlt,
                            label = "Camera",
                            onClick = {
                                haptics.tap()
                                val hasCam = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasCam) {
                                    launchCameraCapture()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("camera_scan_button")
                        )
                        CaptureSourceButton(
                            icon = Icons.Outlined.PictureAsPdf,
                            label = "PDF",
                            onClick = {
                                haptics.tap()
                                pdfPickerLauncher.launch(arrayOf("application/pdf"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_pdf_button")
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.isLoadingMedia,
                        enter = expandVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeIn(),
                        exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Preparing page images...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Attached pages strip (tap to preview, long-press & drag to reorder)
                    AnimatedVisibility(
                        visible = uiState.pages.isNotEmpty(),
                        enter = expandVertically(animationSpec = papyrionExpressiveSpring(reducedMotion)) + fadeIn(),
                        exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
                    ) {
                        val pageListState = rememberLazyListState()
                        val density = LocalDensity.current
                        var draggingPageId by remember { mutableStateOf<String?>(null) }
                        var draggingOffsetX by remember { mutableFloatStateOf(0f) }
                        val latestPages by rememberUpdatedState(uiState.pages)
                        val latestOnMovePage by rememberUpdatedState(onMovePage)

                        fun trySwapDuringDrag(pageId: String) {
                            val currentIndex = latestPages.indexOfFirst { it.id == pageId }
                            if (currentIndex < 0) return
                            val visible = pageListState.layoutInfo.visibleItemsInfo
                            val currentItem = visible.firstOrNull { it.key == pageId } ?: return
                            if (currentItem.index != currentIndex) return
                            val draggedCenter = currentItem.offset + draggingOffsetX + currentItem.size / 2f

                            val nextItem = visible.firstOrNull { it.index == currentIndex + 1 }
                            if (nextItem != null && draggedCenter > nextItem.offset + nextItem.size * 0.48f) {
                                draggingOffsetX += (currentItem.offset - nextItem.offset)
                                haptics.tick()
                                latestOnMovePage(currentIndex, nextItem.index)
                                return
                            }

                            val prevItem = visible.firstOrNull { it.index == currentIndex - 1 }
                            if (prevItem != null && draggedCenter < prevItem.offset + prevItem.size * 0.52f) {
                                draggingOffsetX += (currentItem.offset - prevItem.offset)
                                haptics.tick()
                                latestOnMovePage(currentIndex, prevItem.index)
                            }
                        }

                        LaunchedEffect(draggingPageId) {
                            val activeId = draggingPageId ?: return@LaunchedEffect
                            val edgeThresholdPx = with(density) { 44.dp.toPx() }
                            while (draggingPageId == activeId) {
                                val layoutInfo = pageListState.layoutInfo
                                val activeItem = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId }
                                if (activeItem != null) {
                                    val visualStart = activeItem.offset + draggingOffsetX
                                    val visualEnd = visualStart + activeItem.size
                                    val step = when {
                                        visualEnd > layoutInfo.viewportEndOffset - edgeThresholdPx &&
                                            pageListState.canScrollForward -> 14f
                                        visualStart < layoutInfo.viewportStartOffset + edgeThresholdPx &&
                                            pageListState.canScrollBackward -> -14f
                                        else -> 0f
                                    }
                                    if (step != 0f) {
                                        val consumed = pageListState.scrollBy(step)
                                        if (consumed != 0f) {
                                            draggingOffsetX += consumed
                                            trySwapDuringDrag(activeId)
                                        }
                                    }
                                }
                                delay(16L)
                            }
                        }

                        LazyRow(
                            state = pageListState,
                            userScrollEnabled = draggingPageId == null,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            itemsIndexed(uiState.pages, key = { _, page -> page.id }) { idx, page ->
                                val isDragging = draggingPageId == page.id
                                val isDimmed = draggingPageId != null && !isDragging
                                PageThumbnailCard(
                                    index = idx + 1,
                                    page = page,
                                    isDragging = isDragging,
                                    isDimmed = isDimmed,
                                    dragOffsetX = if (isDragging) draggingOffsetX else 0f,
                                    reducedMotion = reducedMotion,
                                    onPreview = {
                                        if (draggingPageId == null) {
                                            haptics.tap()
                                            previewPageId = page.id
                                        }
                                    },
                                    onRemove = {
                                        haptics.tick()
                                        onRemovePage(page.id)
                                    },
                                    dragModifier = Modifier.pointerInput(page.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                if (latestPages.size > 1) {
                                                    haptics.longPress()
                                                    draggingPageId = page.id
                                                    draggingOffsetX = 0f
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                if (draggingPageId == page.id) {
                                                    change.consume()
                                                    draggingOffsetX += dragAmount.x
                                                    trySwapDuringDrag(page.id)
                                                }
                                            },
                                            onDragEnd = {
                                                if (draggingPageId == page.id) {
                                                    draggingPageId = null
                                                    draggingOffsetX = 0f
                                                }
                                            },
                                            onDragCancel = {
                                                if (draggingPageId == page.id) {
                                                    draggingPageId = null
                                                    draggingOffsetX = 0f
                                                }
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .zIndex(if (isDragging) 2f else 0f)
                                        .animateItem(
                                            fadeInSpec = papyrionExpressiveSpring(reducedMotion),
                                            placementSpec = if (isDragging || reducedMotion) {
                                                null
                                            } else {
                                                papyrionExpressiveSpring(false)
                                            },
                                            fadeOutSpec = if (reducedMotion) snap() else tween(150)
                                        )
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    OutlinedTextField(
                        value = uiState.extraText,
                        onValueChange = onUpdateExtraText,
                        label = { Text("Raw notes or context (optional)") },
                        placeholder = {
                            Text("Paste rough notes, specify course code (e.g. PHY 204), or describe unreadable symbols...")
                        },
                        minLines = 2,
                        maxLines = 5,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extra_notes_input")
                    )
                }
            }

            // Active Chip Modifiers Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .animateContentSize(animationSpec = papyrionCalmSpring(reducedMotion)),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Precision Chip Modifiers",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tune formatting, math notation, and compression",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChipModifier.entries.forEach { chip ->
                            val selected = chip in uiState.activeChips
                            val chipCorner by animateDpAsState(
                                targetValue = if (selected) 20.dp else 10.dp,
                                animationSpec = papyrionExpressiveSpring(reducedMotion),
                                label = "chip_corner_${chip.name}"
                            )
                            val chipContainerColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                animationSpec = papyrionCalmSpring(reducedMotion),
                                label = "chip_bg_${chip.name}"
                            )
                            val popScale = remember { Animatable(1f) }
                            var isFirstComposition by remember { mutableStateOf(true) }
                            LaunchedEffect(selected) {
                                if (isFirstComposition) {
                                    isFirstComposition = false
                                } else if (!reducedMotion) {
                                    popScale.snapTo(1.045f)
                                    popScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.tick()
                                    onToggleChip(chip)
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = chip.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(chipCorner),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = chipContainerColor,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                    containerColor = chipContainerColor,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = popScale.value
                                        scaleY = popScale.value
                                    }
                                    .pressScale(0.96f)
                                    .testTag("chip_${chip.name.lowercase()}")
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = uiState.activeChips.isNotEmpty(),
                        enter = expandVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeIn(),
                        exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
                    ) {
                        Text(
                            text = uiState.activeChips.joinToString(" • ") { it.shortDescription },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Convert CTA
            val ctaCorner by animateDpAsState(
                targetValue = if (isConverting) 16.dp else 28.dp,
                animationSpec = papyrionExpressiveSpring(reducedMotion),
                label = "convert_cta_corner"
            )
            val ctaHorizontalInset by animateDpAsState(
                targetValue = if (isConverting) 10.dp else 0.dp,
                animationSpec = papyrionCalmSpring(reducedMotion),
                label = "convert_cta_inset"
            )
            val ctaElevation by animateDpAsState(
                targetValue = if (isConverting) 1.dp else 4.dp,
                animationSpec = papyrionCalmSpring(reducedMotion),
                label = "convert_cta_elevation"
            )
            val ctaContainerColor by animateColorAsState(
                targetValue = if (isConverting) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                animationSpec = papyrionCalmSpring(reducedMotion),
                label = "convert_cta_color"
            )
            val pulseScale = if (isConverting && !reducedMotion) {
                val infiniteTransition = rememberInfiniteTransition(label = "convert_cta_pulse")
                val animatedPulse by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.022f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 760),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "convert_cta_pulse_value"
                )
                animatedPulse
            } else {
                1f
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ctaHorizontalInset.coerceAtLeast(0.dp)),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        haptics.tap()
                        if (isConverting) onCancelConversion() else onConvert()
                    },
                    shape = RoundedCornerShape(ctaCorner.coerceAtLeast(0.dp)),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = ctaElevation,
                        pressedElevation = 1.dp
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ctaContainerColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .pressScale(0.96f)
                        .testTag("convert_button")
                ) {
                    AnimatedContent(
                        targetState = isConverting,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(160)) + scaleIn(initialScale = 0.8f)) togetherWith
                                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                            }
                        },
                        label = "convert_cta_icon"
                    ) { converting ->
                        Icon(
                            imageVector = if (converting) Icons.Outlined.StopCircle else Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            uiState.conversionState is ConversionState.Connecting ->
                                "Analyzing pages... (Tap to cancel)"
                            isConverting ->
                                "Streaming Markdown... (Tap to stop)"
                            else ->
                                "Convert to Markdown"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isConverting) FontWeight.Medium else FontWeight.SemiBold
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.combinedParts.isNotEmpty(),
                enter = expandVertically(animationSpec = papyrionExpressiveSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
            ) {
                val combinedMd = remember(uiState.combinedParts) { uiState.combinedMarkdown }
                val combinedTokens = ((combinedMd.length + 3) / 4).coerceAtLeast(1)
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("combined_document_card")
                ) {
                    Column(
                        modifier = Modifier
                            .padding(18.dp)
                            .animateContentSize(animationSpec = papyrionCalmSpring(reducedMotion)),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MergeType,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column {
                                    Text(
                                        text = "Combined File (${uiState.combinedParts.size} part${if (uiState.combinedParts.size == 1) "" else "s"})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (settings.showTokenStats) {
                                            "${uiState.combinedTotalPages} total pages • ~$combinedTokens tokens"
                                        } else {
                                            "${uiState.combinedTotalPages} total pages"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(onClick = onClearCombinedParts) {
                                Text("Clear All")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.combinedParts.forEachIndexed { idx, part ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                    ) {
                                        Text(
                                            text = "Part ${idx + 1} (${part.pageCount}p)",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        IconButton(onClick = { onRemoveCombinedPart(part.id) }) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove part ${idx + 1}",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showCombinedPreview = !showCombinedPreview }) {
                                Text(if (showCombinedPreview) "Hide Preview" else "Preview Merged File")
                            }
                        }

                        AnimatedVisibility(
                            visible = showCombinedPreview,
                            enter = expandVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeIn(),
                            exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(modifier = Modifier.padding(12.dp)) {
                                    PapyrionMarkdownView(
                                        markdown = combinedMd,
                                        fontScale = settings.fontScale,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    haptics.tap()
                                    showSaveCombinedDialog = true
                                },
                                enabled = !uiState.isSavingCombined && uiState.savedCombinedNoteId == null,
                                modifier = Modifier
                                    .pressScale(0.96f)
                                    .testTag("save_combined_note_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.savedCombinedNoteId != null) {
                                        Icons.Default.BookmarkAdded
                                    } else {
                                        Icons.Outlined.BookmarkAdd
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        uiState.isSavingCombined -> "Saving..."
                                        uiState.savedCombinedNoteId != null -> "Saved 1 Note"
                                        else -> "Save 1 Note"
                                    }
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    haptics.tap()
                                    copyToClipboard(context, combinedMd)
                                },
                                modifier = Modifier
                                    .pressScale(0.96f)
                                    .testTag("copy_combined_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy All")
                            }

                            OutlinedButton(
                                onClick = {
                                    haptics.tap()
                                    val parsed = NoteMetadataParser.parse(combinedMd)
                                    pendingExportMarkdown = combinedMd
                                    exportDocLauncher.launch(
                                        buildExportFilename("${parsed.title}_combined", settings.exportNaming)
                                    )
                                },
                                modifier = Modifier
                                    .pressScale(0.96f)
                                    .testTag("export_combined_md_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export 1 .md")
                            }

                            OutlinedButton(
                                onClick = {
                                    haptics.tap()
                                    val parsed = NoteMetadataParser.parse(combinedMd)
                                    pendingSharePayload = "${parsed.title}_combined" to combinedMd
                                },
                                modifier = Modifier
                                    .pressScale(0.96f)
                                    .testTag("share_combined_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }

            // Output Section
            AnimatedContent(
                targetState = uiState.conversionState,
                contentKey = { state ->
                    when (state) {
                        ConversionState.Idle -> 0
                        ConversionState.Connecting -> 1
                        is ConversionState.Streaming, is ConversionState.Completed -> 2
                        is ConversionState.Error -> 3
                    }
                },
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(tween(220)) + scaleIn(
                            initialScale = 0.97f,
                            animationSpec = papyrionExpressiveSpring(false)
                        )) togetherWith fadeOut(tween(150))
                    }
                },
                label = "conversion_state_content"
            ) { cs ->
                when (cs) {
                    ConversionState.Idle -> Unit
                ConversionState.Connecting -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Column {
                                Text(
                                    text = "Transcribing & structuring notes...",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Extracting formulas, margin callouts, and visual specifications.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                is ConversionState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conversion_error_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        cs.isOffline -> Icons.Outlined.WifiOff
                                        cs.isRateLimit -> Icons.Outlined.Speed
                                        else -> Icons.Outlined.WarningAmber
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = when {
                                        cs.isOffline -> "You're Offline"
                                        cs.suggestSwitchTier -> "Try Another AI Tier"
                                        cs.isRateLimit -> "Rate Limit Reached (429)"
                                        else -> "Conversion Error"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = cs.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tap()
                                        onConvert()
                                    },
                                    modifier = Modifier
                                        .pressScale(0.96f)
                                        .testTag("retry_conversion_button")
                                ) {
                                    Text("Try Again")
                                }
                                if (cs.suggestSwitchTier || cs.isRateLimit) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.tap()
                                            onOpenAiEngine()
                                        },
                                        modifier = Modifier
                                            .pressScale(0.96f)
                                            .testTag("error_open_ai_engine_button")
                                    ) {
                                        Text("Switch AI Tier")
                                    }
                                }
                            }
                        }
                    }
                }
                is ConversionState.Streaming, is ConversionState.Completed -> {
                    val markdown = when (cs) {
                        is ConversionState.Streaming -> cs.markdown
                        is ConversionState.Completed -> cs.markdown
                    }
                    val isComplete = cs is ConversionState.Completed
                    val tokenEstimate = ((markdown.length + 3) / 4).coerceAtLeast(1)
                    val chevronRotation by animateFloatAsState(
                        targetValue = if (isPreviewExpanded) 180f else 0f,
                        animationSpec = papyrionExpressiveSpring(reducedMotion),
                        label = "preview_collapse_chevron"
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(18.dp)
                                .animateContentSize(animationSpec = papyrionCalmSpring(reducedMotion)),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isComplete) "Converted Markdown" else "Live Transcription",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    val metaParts = buildList {
                                        if (settings.showTokenStats) {
                                            add("~$tokenEstimate tokens • ${markdown.lines().size} lines")
                                        }
                                        if (!isPreviewExpanded) {
                                            add("Preview minimized")
                                        }
                                    }
                                    if (metaParts.isNotEmpty()) {
                                        Text(
                                            text = metaParts.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        haptics.tick()
                                        isPreviewExpanded = !isPreviewExpanded
                                    },
                                    modifier = Modifier.testTag("toggle_preview_collapse_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = if (isPreviewExpanded) {
                                            "Minimize preview"
                                        } else {
                                            "Maximize preview"
                                        },
                                        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = isComplete,
                                enter = expandVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeIn(),
                                exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = {
                                                haptics.tap()
                                                showSaveDialog = true
                                            },
                                            enabled = !uiState.isSaving && uiState.savedNoteId == null,
                                            modifier = Modifier
                                                .pressScale(0.96f)
                                                .testTag("save_note_button")
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.savedNoteId != null) {
                                                    Icons.Default.BookmarkAdded
                                                } else {
                                                    Icons.Outlined.BookmarkAdd
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    uiState.isSaving -> "Saving..."
                                                    uiState.savedNoteId != null -> "Saved"
                                                    else -> "Save Note"
                                                }
                                            )
                                        }

                                        FilledTonalButton(
                                            onClick = {
                                                haptics.tap()
                                                copyToClipboard(context, markdown)
                                            },
                                            modifier = Modifier
                                                .pressScale(0.96f)
                                                .testTag("copy_markdown_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy")
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                haptics.tap()
                                                val parsed = NoteMetadataParser.parse(markdown)
                                                pendingExportMarkdown = markdown
                                                exportDocLauncher.launch(
                                                    buildExportFilename(parsed.title, settings.exportNaming)
                                                )
                                            },
                                            modifier = Modifier
                                                .pressScale(0.96f)
                                                .testTag("export_md_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Export .md")
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                haptics.tap()
                                                val parsed = NoteMetadataParser.parse(markdown)
                                                pendingSharePayload = parsed.title to markdown
                                            },
                                            modifier = Modifier
                                                .pressScale(0.96f)
                                                .testTag("share_markdown_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Share,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Share")
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                                    Text(
                                        text = "Multi-part PDF or big batch? Combine batches into one file:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        FilledTonalButton(
                                            onClick = {
                                                haptics.tap()
                                                onAppendBatchToCombined(true)
                                            },
                                            modifier = Modifier
                                                .pressScale(0.96f)
                                                .testTag("append_and_next_batch_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PlaylistAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add & Next Batch")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                haptics.tap()
                                                onAppendBatchToCombined(false)
                                            },
                                            modifier = Modifier
                                                .pressScale(0.96f)
                                                .testTag("append_to_combined_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LibraryAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add to Combined")
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = isPreviewExpanded,
                                enter = expandVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeIn(),
                                exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Preview",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val segColors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        SingleChoiceSegmentedButtonRow {
                                            SegmentedButton(
                                                selected = !showRawMarkdown,
                                                onClick = {
                                                    haptics.tick()
                                                    showRawMarkdown = false
                                                },
                                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                                colors = segColors,
                                                label = { Text("Rendered", style = MaterialTheme.typography.labelMedium) }
                                            )
                                            SegmentedButton(
                                                selected = showRawMarkdown,
                                                onClick = {
                                                    haptics.tick()
                                                    showRawMarkdown = true
                                                },
                                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                                colors = segColors,
                                                label = { Text("Raw .md", style = MaterialTheme.typography.labelMedium) }
                                            )
                                        }
                                    }

                                    if (showRawMarkdown) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            SelectionContainer {
                                                Box(
                                                    modifier = Modifier
                                                        .horizontalScroll(rememberScrollState())
                                                        .padding(12.dp)
                                                ) {
                                                    Text(
                                                        text = markdown,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = settings.fontScale.monoSizeSp.sp,
                                                        lineHeight = (settings.fontScale.monoSizeSp * 1.48f).sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        PapyrionMarkdownView(
                                            markdown = markdown,
                                            fontScale = settings.fontScale,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            if (!hasPersonalApiKey) {
                Surface(
                    onClick = onOpenAiEngine,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_ai_key_nudge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Using shared AI pool • Add your own free API key for dedicated speed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Add Key",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showSaveCombinedDialog && uiState.combinedParts.isNotEmpty()) {
        val parsed = remember(uiState.combinedMarkdown) {
            NoteMetadataParser.parse(uiState.combinedMarkdown)
        }
        SaveNoteMetadataDialog(
            initialTitle = parsed.title,
            initialSubject = parsed.subject,
            initialTags = parsed.tags.joinToString(", "),
            onDismiss = { showSaveCombinedDialog = false },
            onConfirm = { title, subject, tagsText ->
                haptics.confirm()
                val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                onSaveCombinedNote(title, subject, tags)
                showSaveCombinedDialog = false
            }
        )
    }

    if (showSaveDialog && uiState.conversionState is ConversionState.Completed) {
        val parsed = remember(uiState.conversionState.markdown) {
            NoteMetadataParser.parse(uiState.conversionState.markdown)
        }
        SaveNoteMetadataDialog(
            initialTitle = parsed.title,
            initialSubject = parsed.subject,
            initialTags = parsed.tags.joinToString(", "),
            onDismiss = { showSaveDialog = false },
            onConfirm = { title, subject, tagsText ->
                haptics.confirm()
                val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                onSaveNote(title, subject, tags)
                showSaveDialog = false
            }
        )
    }

    val pdfPending = uiState.pendingPdfSelection
    if (pdfPending != null) {
        PdfPageRangeDialog(
            totalPages = pdfPending.totalPages,
            maxSelectable = pdfPending.maxSelectable,
            onDismiss = onDismissPdfSelection,
            onConfirmRange = { start, end ->
                onImportPdfRange(Uri.parse(pdfPending.uriString), start, end)
            }
        )
    }

    val sharePayload = pendingSharePayload
    if (sharePayload != null) {
        ShareMarkdownChooserDialog(
            title = sharePayload.first,
            markdown = sharePayload.second,
            exportNaming = settings.exportNaming,
            onDismiss = { pendingSharePayload = null }
        )
    }

    val activePreviewId = previewPageId
    if (activePreviewId != null && uiState.pages.isNotEmpty()) {
        val initialIdx = uiState.pages.indexOfFirst { it.id == activePreviewId }
        if (initialIdx >= 0) {
            AttachedPagesPreviewDialog(
                pages = uiState.pages,
                initialIndex = initialIdx,
                reducedMotion = reducedMotion,
                onRemovePage = { id ->
                    haptics.reject()
                    onRemovePage(id)
                },
                onDismiss = { previewPageId = null }
            )
        } else {
            LaunchedEffect(uiState.pages) {
                previewPageId = null
            }
        }
    }
}

@Composable
private fun CaptureSourceButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
        modifier = modifier
            .height(50.dp)
            .pressScale(0.95f)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PageThumbnailCard(
    index: Int,
    page: NoteInputPage,
    isDragging: Boolean,
    isDimmed: Boolean,
    dragOffsetX: Float,
    reducedMotion: Boolean,
    onPreview: () -> Unit,
    onRemove: () -> Unit,
    dragModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val appearScale = remember { Animatable(if (reducedMotion) 1f else 0.9f) }
    LaunchedEffect(page.id) {
        if (!reducedMotion) {
            appearScale.animateTo(
                targetValue = 1f,
                animationSpec = papyrionExpressiveSpring(false)
            )
        }
    }
    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.07f else 1f,
        animationSpec = papyrionExpressiveSpring(reducedMotion),
        label = "page_drag_scale"
    )
    Box(
        modifier = modifier
            .width(104.dp)
            .height(132.dp)
            .graphicsLayer {
                translationX = dragOffsetX
                val combinedScale = appearScale.value * dragScale
                scaleX = combinedScale
                scaleY = combinedScale
                alpha = if (isDimmed) 0.72f else 1f
                shadowElevation = if (isDragging) 18f else 0f
            }
            .then(
                if (isDragging) {
                    Modifier.border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.medium
                    )
                } else {
                    Modifier
                }
            )
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(dragModifier)
            .clickable(onClick = onPreview)
            .testTag("page_thumbnail_$index")
    ) {
        Image(
            bitmap = page.bitmap.asImageBitmap(),
            contentDescription = "Page $index: ${page.label}. Tap to preview, hold and drag to reorder.",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
            shape = RoundedCornerShape(bottomEnd = 8.dp),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Text(
                text = "P$index",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
        // Keep IconButton unsized (>= 48dp touch target) while keeping visual badge compact
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .testTag("remove_page_$index")
        ) {
            Surface(
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove page $index",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(14.dp)
                )
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Text(
                text = page.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AttachedPagesPreviewDialog(
    pages: List<NoteInputPage>,
    initialIndex: Int,
    reducedMotion: Boolean,
    onRemovePage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberPapyrionHaptics()
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
        pageCount = { pages.size }
    )
    val zoomByPageId = remember { mutableStateMapOf<String, Float>() }

    LaunchedEffect(pages.size) {
        if (pages.isEmpty()) {
            onDismiss()
        } else if (pagerState.currentPage >= pages.size) {
            pagerState.scrollToPage((pages.size - 1).coerceAtLeast(0))
        }
    }

    val currentPage = pages.getOrNull(pagerState.currentPage) ?: return
    val currentScale = zoomByPageId[currentPage.id] ?: 1f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxSize()
                .testTag("page_preview_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top preview header bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("page_preview_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close page preview"
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Page ${pagerState.currentPage + 1} of ${pages.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sourceName = when (currentPage.sourceKind) {
                                InputSourceKind.PHOTO -> "Photo"
                                InputSourceKind.CAMERA -> "Camera Scan"
                                InputSourceKind.PDF_PAGE -> "PDF Page"
                            }
                            Text(
                                text = "${currentPage.label} • $sourceName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                val removeId = currentPage.id
                                zoomByPageId.remove(removeId)
                                onRemovePage(removeId)
                            },
                            modifier = Modifier.testTag("page_preview_remove_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove page ${pagerState.currentPage + 1}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Swipeable & zoomable page viewport
                HorizontalPager(
                    state = pagerState,
                    key = { index -> pages[index].id },
                    userScrollEnabled = currentScale <= 1.02f,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                ) { pageIndex ->
                    val page = pages[pageIndex]
                    var scale by remember(page.id) { mutableFloatStateOf(1f) }
                    var offset by remember(page.id) { mutableStateOf(Offset.Zero) }
                    LaunchedEffect(scale) {
                        zoomByPageId[page.id] = scale
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(page.id) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        haptics.tick()
                                        if (scale > 1.05f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.25f
                                        }
                                    }
                                )
                            }
                            .pointerInput(page.id) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val pointerCount = event.changes.count { it.pressed }
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (pointerCount >= 2 || scale > 1.02f) {
                                            val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                                            if (newScale <= 1.02f) {
                                                scale = 1f
                                                offset = Offset.Zero
                                            } else {
                                                val maxPanX = (size.width * (newScale - 1f)) / 2f
                                                val maxPanY = (size.height * (newScale - 1f)) / 2f
                                                scale = newScale
                                                offset = Offset(
                                                    x = (offset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                                                    y = (offset.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                                                )
                                            }
                                            event.changes.forEach {
                                                if (it.positionChanged()) it.consume()
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    ) {
                        Image(
                            bitmap = page.bitmap.asImageBitmap(),
                            contentDescription = "Full preview of page ${pageIndex + 1}: ${page.label}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        )
                    }
                }

                // Bottom navigation / zoom hint bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pages.size > 1) {
                            FilledTonalIconButton(
                                onClick = {
                                    val prev = pagerState.currentPage - 1
                                    if (prev >= 0) {
                                        haptics.tick()
                                        coroutineScope.launch {
                                            if (reducedMotion) {
                                                pagerState.scrollToPage(prev)
                                            } else {
                                                pagerState.animateScrollToPage(prev)
                                            }
                                        }
                                    }
                                },
                                enabled = pagerState.currentPage > 0,
                                modifier = Modifier.testTag("page_preview_prev_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                    contentDescription = "Previous page"
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(48.dp))
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (currentScale > 1.05f) {
                                    "${(currentScale * 100).toInt()}% • Double-tap to reset"
                                } else if (pages.size > 1) {
                                    "Swipe or double-tap to zoom"
                                } else {
                                    "Pinch or double-tap to zoom"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }

                        if (pages.size > 1) {
                            FilledTonalIconButton(
                                onClick = {
                                    val next = pagerState.currentPage + 1
                                    if (next < pages.size) {
                                        haptics.tick()
                                        coroutineScope.launch {
                                            if (reducedMotion) {
                                                pagerState.scrollToPage(next)
                                            } else {
                                                pagerState.animateScrollToPage(next)
                                            }
                                        }
                                    }
                                },
                                enabled = pagerState.currentPage < pages.lastIndex,
                                modifier = Modifier.testTag("page_preview_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Next page"
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(48.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveNoteMetadataDialog(
    initialTitle: String,
    initialSubject: String,
    initialTags: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, subject: String, tags: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var subject by remember { mutableStateOf(initialSubject) }
    var tags by remember { mutableStateOf(initialTags) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save to Library", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject / Course (optional)") },
                    placeholder = { Text("e.g. EEE 201, Linear Algebra") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags (comma-separated)") },
                    placeholder = { Text("circuits, laplace, midterm") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, subject, tags) },
                enabled = title.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfPageRangeDialog(
    totalPages: Int,
    maxSelectable: Int,
    onDismiss: () -> Unit,
    onConfirmRange: (startPage: Int, endPage: Int) -> Unit
) {
    var startInput by remember { mutableStateOf("1") }
    var endInput by remember { mutableStateOf(maxSelectable.coerceAtMost(totalPages).toString()) }

    val startNum = startInput.toIntOrNull()
    val endNum = endInput.toIntOrNull()
    val isValid = startNum != null &&
        endNum != null &&
        startNum >= 1 &&
        endNum <= totalPages &&
        endNum >= startNum &&
        (endNum - startNum + 1) <= maxSelectable

    val chunkRanges = remember(totalPages, maxSelectable) {
        val list = mutableListOf<IntRange>()
        var cursor = 1
        while (cursor <= totalPages && list.size < 6) {
            val chunkEnd = (cursor + maxSelectable - 1).coerceAtMost(totalPages)
            list.add(cursor..chunkEnd)
            cursor = chunkEnd + 1
        }
        list
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Select PDF Pages",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "This PDF has $totalPages pages. Choose up to $maxSelectable pages to convert in this batch (you can convert remaining pages right after).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chunkRanges.forEach { range ->
                        val selected = startNum == range.first && endNum == range.last
                        val labelText = if (totalPages <= maxSelectable && range.first == 1 && range.last == totalPages) {
                            "All 1–$totalPages"
                        } else {
                            "Pages ${range.first}–${range.last}"
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                startInput = range.first.toString()
                                endInput = range.last.toString()
                            },
                            label = { Text(labelText) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startInput,
                        onValueChange = { s ->
                            startInput = s.filter { it.isDigit() }.take(4)
                        },
                        label = { Text("From") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endInput,
                        onValueChange = { s ->
                            endInput = s.filter { it.isDigit() }.take(4)
                        },
                        label = { Text("To") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!isValid) {
                    Text(
                        text = "Enter a valid range between 1 and $totalPages (max $maxSelectable pages).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (startNum != null && endNum != null) {
                    val count = endNum - startNum + 1
                    Text(
                        text = "Selected $count page${if (count == 1) "" else "s"} ($startNum–$endNum) • max $maxSelectable per batch",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && startNum != null && endNum != null) {
                        onConfirmRange(startNum, endNum)
                    }
                },
                enabled = isValid
            ) {
                Text("Import Pages")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

internal fun buildExportFilename(title: String, naming: ExportNamingOption): String {
    val safeName = title.lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .ifBlank { "papyrion_note" }
    return when (naming) {
        ExportNamingOption.TITLE_SLUG -> "$safeName.md"
        ExportNamingOption.DATE_PREFIX -> {
            val datePrefix = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            "${datePrefix}_$safeName.md"
        }
    }
}

internal fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Papyrion Markdown", text))
    Toast.makeText(context, "Markdown copied to clipboard", Toast.LENGTH_SHORT).show()
}

internal fun shareMarkdownAsText(context: Context, title: String, markdown: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, markdown)
    }
    context.startActivity(Intent.createChooser(intent, "Share Markdown Text"))
}

internal fun shareMarkdownFile(
    context: Context,
    title: String,
    markdown: String,
    naming: ExportNamingOption
) {
    runCatching {
        val shareDir = File(context.cacheDir, "shared_notes").apply { mkdirs() }
        val filename = buildExportFilename(title, naming)
        val mdFile = File(shareDir, filename)
        mdFile.writeText(markdown, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", mdFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, filename)
            clipData = ClipData.newRawUri(filename, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share .md File"))
    }.onFailure { err ->
        Toast.makeText(
            context,
            err.localizedMessage ?: "Unable to share .md file.",
            Toast.LENGTH_SHORT
        ).show()
    }
}

@Composable
internal fun ShareMarkdownChooserDialog(
    title: String,
    markdown: String,
    exportNaming: ExportNamingOption,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val filename = remember(title, exportNaming) { buildExportFilename(title, exportNaming) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Share Markdown",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose how you want to share this note:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    onClick = {
                        onDismiss()
                        shareMarkdownFile(context, title, markdown, exportNaming)
                    },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_option_md_file")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share .md File",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Send $filename directly to AI apps or contacts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
                Surface(
                    onClick = {
                        onDismiss()
                        shareMarkdownAsText(context, title, markdown)
                    },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_option_text")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notes,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share as Text",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Send formatted Markdown text directly",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
