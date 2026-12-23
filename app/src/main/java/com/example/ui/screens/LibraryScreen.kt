package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ConvertedNote
import com.example.data.model.ExportNamingOption
import com.example.data.model.NoteMetadataParser
import com.example.ui.theme.papyrionCalmSpring
import com.example.ui.theme.papyrionExpressiveSpring
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPapyrionHaptics
import com.example.ui.theme.rememberReducedMotion
import com.example.ui.viewmodel.NotesLibraryUiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    libraryState: NotesLibraryUiState,
    searchQuery: String,
    favoritesOnly: Boolean,
    showTokenStats: Boolean = true,
    exportNaming: ExportNamingOption = ExportNamingOption.TITLE_SLUG,
    onSearchChange: (String) -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleNoteFavorite: (ConvertedNote) -> Unit,
    onOpenNote: (ConvertedNote) -> Unit,
    onCombineSavedNotes: (orderedNotes: List<ConvertedNote>, title: String) -> Unit = { _, _ -> },
    onGoToConvert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberPapyrionHaptics()
    val reducedMotion = rememberReducedMotion()
    var isCombineMode by remember { mutableStateOf(false) }
    var selectedIdsInOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    var showMergeTitleDialog by remember { mutableStateOf(false) }
    var pendingExportMarkdown by remember { mutableStateOf<String?>(null) }

    val exportMergedLauncher = rememberLauncherForActivityResult(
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
                Toast.makeText(context, "Exported combined Markdown file.", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val allNotes = (libraryState as? NotesLibraryUiState.Success)?.notes.orEmpty()
    val selectedNotes = remember(allNotes, selectedIdsInOrder) {
        val byId = allNotes.associateBy { it.id }
        selectedIdsInOrder.mapNotNull { byId[it] }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search titles, subjects, tags...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_search_input")
                )
            }

            val starredCorner by animateDpAsState(
                targetValue = if (favoritesOnly) 20.dp else 10.dp,
                animationSpec = papyrionExpressiveSpring(reducedMotion),
                label = "starred_chip_corner"
            )
            val combineCorner by animateDpAsState(
                targetValue = if (isCombineMode) 20.dp else 10.dp,
                animationSpec = papyrionExpressiveSpring(reducedMotion),
                label = "combine_chip_corner"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = favoritesOnly,
                    onClick = {
                        haptic.tick()
                        onToggleFavorites()
                    },
                    shape = RoundedCornerShape(starredCorner),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = favoritesOnly,
                        borderColor = Color.Transparent,
                        selectedBorderColor = Color.Transparent
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = if (favoritesOnly) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Starred") },
                    modifier = Modifier
                        .pressScale(0.96f)
                        .testTag("filter_starred_chip")
                )
                if (allNotes.size >= 2) {
                    FilterChip(
                        selected = isCombineMode,
                        onClick = {
                            haptic.tick()
                            isCombineMode = !isCombineMode
                            if (!isCombineMode) {
                                selectedIdsInOrder = emptyList()
                            }
                        },
                        shape = RoundedCornerShape(combineCorner),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isCombineMode,
                            borderColor = Color.Transparent,
                            selectedBorderColor = Color.Transparent
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.MergeType,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (isCombineMode) "Done Selecting" else "Combine") },
                        modifier = Modifier
                            .pressScale(0.96f)
                            .testTag("library_combine_mode_chip")
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (libraryState is NotesLibraryUiState.Success) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "${libraryState.notes.size} note${if (libraryState.notes.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            AnimatedVisibility(
                visible = isCombineMode,
                enter = expandVertically(papyrionCalmSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(papyrionCalmSpring(reducedMotion)) + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tap saved notes in order (Part 1, Part 2, Part 3...) to combine them into 1 file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            when (libraryState) {
                NotesLibraryUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Loading your notes...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is NotesLibraryUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = "Error",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = libraryState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                is NotesLibraryUiState.Success -> {
                    val filtered = remember(libraryState.notes, searchQuery, favoritesOnly) {
                        val q = searchQuery.trim().lowercase()
                        libraryState.notes.filter { note ->
                            val matchesFav = !favoritesOnly || note.favorite
                            val matchesQuery = q.isEmpty() ||
                                note.title.lowercase().contains(q) ||
                                note.subject.lowercase().contains(q) ||
                                note.tags.any { it.lowercase().contains(q) } ||
                                note.markdownContent.lowercase().contains(q)
                            matchesFav && matchesQuery
                        }
                    }

                    if (libraryState.notes.isEmpty()) {
                        EmptyLibraryState(
                            onGoToConvert = onGoToConvert,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No notes match your filter",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Try a different search keyword or clear Starred.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 2.dp, bottom = if (isCombineMode) 136.dp else 28.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(filtered, key = { it.id }) { note ->
                                val orderIndex = selectedIdsInOrder.indexOf(note.id)
                                SavedNoteCard(
                                    note = note,
                                    showTokenStats = showTokenStats,
                                    isCombineMode = isCombineMode,
                                    selectionOrder = if (orderIndex >= 0) orderIndex + 1 else null,
                                    reducedMotion = reducedMotion,
                                    onClick = {
                                        haptic.tick()
                                        if (isCombineMode) {
                                            selectedIdsInOrder = if (note.id in selectedIdsInOrder) {
                                                selectedIdsInOrder.filterNot { it == note.id }
                                            } else {
                                                selectedIdsInOrder + note.id
                                            }
                                        } else {
                                            onOpenNote(note)
                                        }
                                    },
                                    onToggleFavorite = {
                                        haptic.tick()
                                        onToggleNoteFavorite(note)
                                    },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = papyrionExpressiveSpring(reducedMotion),
                                        placementSpec = papyrionExpressiveSpring(reducedMotion),
                                        fadeOutSpec = if (reducedMotion) snap() else tween(160)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isCombineMode && selectedNotes.isNotEmpty(),
            enter = slideInVertically(papyrionExpressiveSpring(reducedMotion)) { it } + fadeIn(),
            exit = slideOutVertically(papyrionCalmSpring(reducedMotion)) { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            val totalPages = selectedNotes.sumOf { it.pageCount.coerceAtLeast(1L) }
            val mergedMd = remember(selectedNotes) {
                NoteMetadataParser.mergeMarkdownParts(selectedNotes.map { it.markdownContent })
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                shape = MaterialTheme.shapes.extraLarge,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_merge_bar")
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .animateContentSize(papyrionCalmSpring(reducedMotion)),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedNotes.size} selected • ${totalPages}p total",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                haptic.tick()
                                selectedIdsInOrder = emptyList()
                            }
                        ) {
                            Text("Clear")
                        }
                    }
                    if (selectedNotes.size >= 2) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptic.tap()
                                    showMergeTitleDialog = true
                                },
                                modifier = Modifier
                                    .pressScale(0.96f)
                                    .testTag("library_save_merged_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save 1 Note")
                            }
                            FilledTonalButton(
                                onClick = {
                                    haptic.tap()
                                    val parsed = NoteMetadataParser.parse(mergedMd)
                                    pendingExportMarkdown = mergedMd
                                    exportMergedLauncher.launch(
                                        buildExportFilename("${parsed.title}_combined", exportNaming)
                                    )
                                },
                                modifier = Modifier
                                    .pressScale(0.96f)
                                    .testTag("library_export_merged_button")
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
                                    haptic.tap()
                                    copyToClipboard(context, mergedMd)
                                },
                                modifier = Modifier
                                    .pressScale(0.96f)
                                    .testTag("library_copy_merged_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy All")
                            }
                        }
                    } else {
                        Text(
                            text = "Select at least 1 more note to merge into a single file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showMergeTitleDialog && selectedNotes.size >= 2) {
        val defaultTitle = "${selectedNotes.first().title} (Combined)"
        var titleDraft by remember(selectedNotes) { mutableStateOf(defaultTitle.take(160)) }
        AlertDialog(
            onDismissRequest = { showMergeTitleDialog = false },
            title = { Text("Save Combined Note", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Merging ${selectedNotes.size} parts in selected order into 1 single document.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Combined Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.confirm()
                        onCombineSavedNotes(selectedNotes, titleDraft)
                        showMergeTitleDialog = false
                        isCombineMode = false
                        selectedIdsInOrder = emptyList()
                    },
                    enabled = titleDraft.isNotBlank()
                ) {
                    Text("Save 1 Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMergeTitleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedNoteCard(
    note: ConvertedNote,
    showTokenStats: Boolean,
    isCombineMode: Boolean,
    selectionOrder: Int?,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formatter = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val dateLabel = remember(note.updatedAt, note.createdAt) {
        val ts = note.updatedAt ?: note.createdAt
        if (ts != null) formatter.format(ts.toDate()) else "Just now"
    }
    val snippet = remember(note.markdownContent) {
        note.markdownContent
            .replace(Regex("""^---[\s\S]*?---\s*"""), "")
            .replace(Regex("""<details>[\s\S]*?</details>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""</?(?:details|summary)[^>]*>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[!(?:NOTE|TIP)]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[#*`>$]"""), "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "---" && it != "***" }
            .take(2)
            .joinToString(" ")
            .take(140)
    }

    val isSelectedForMerge = isCombineMode && selectionOrder != null
    val cardColor by animateColorAsState(
        targetValue = if (isSelectedForMerge) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = papyrionCalmSpring(reducedMotion),
        label = "note_card_color"
    )
    val cardCorner by animateDpAsState(
        targetValue = if (isSelectedForMerge) 24.dp else 18.dp,
        animationSpec = papyrionExpressiveSpring(reducedMotion),
        label = "note_card_corner"
    )
    val badgeColor by animateColorAsState(
        targetValue = if (selectionOrder != null) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = papyrionCalmSpring(reducedMotion),
        label = "note_badge_color"
    )
    val cardShape = RoundedCornerShape(cardCorner)

    Surface(
        color = cardColor,
        shape = cardShape,
        border = if (isSelectedForMerge) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .pressScale(0.97f)
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (note.subject.isNotBlank()) {
                            Surface(
                                color = if (isSelectedForMerge) {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    text = note.subject.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelectedForMerge) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelectedForMerge) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelectedForMerge) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isCombineMode) {
                    Surface(
                        color = badgeColor,
                        shape = CircleShape,
                        border = if (selectionOrder == null) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        } else {
                            null
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = selectionOrder?.toString() ?: "",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                } else {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (note.favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (note.favorite) "Remove from starred" else "Star note",
                            tint = if (note.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (snippet.isNotBlank()) {
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelectedForMerge) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(
                color = if (isSelectedForMerge) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                }
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = if (note.isLocalOnly) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = if (note.isLocalOnly) "Local" else "Cloud",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (note.isLocalOnly) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = if (showTokenStats) {
                            "~${note.tokenEstimate} tok • ${note.pageCount}p"
                        } else {
                            "${note.pageCount}p"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                note.tags.take(3).forEach { tag ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    onGoToConvert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberPapyrionHaptics()
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_library),
                contentDescription = "Empty study archive",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Your Markdown archive is empty",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Scan handwritten lecture pages, circuit schematics, or PDFs to build a searchable, token-lean study vault.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = {
                haptic.tap()
                onGoToConvert()
            },
            modifier = Modifier
                .pressScale(0.96f)
                .testTag("empty_library_convert_cta")
        ) {
            Icon(
                imageVector = Icons.Outlined.AddPhotoAlternate,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text("Convert Your First Page")
        }
    }
}
