package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PapyrionUserSettings
import com.example.data.model.ConvertedNote
import com.example.data.model.DefaultPreviewMode
import com.example.ui.components.PapyrionMarkdownView
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.papyrionCalmSpring
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPapyrionHaptics
import com.example.ui.theme.rememberReducedMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteDetailScreen(
    note: ConvertedNote,
    settings: PapyrionUserSettings,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onUpdateNote: (title: String, subject: String, markdown: String, tags: List<String>) -> Unit,
    onDeleteNote: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val textToolbar = LocalTextToolbar.current
    val haptic = rememberPapyrionHaptics()
    val reducedMotion = rememberReducedMotion()
    var showRaw by remember(settings.defaultPreviewMode) {
        mutableStateOf(settings.defaultPreviewMode == DefaultPreviewMode.RAW)
    }
    var isEditing by remember { mutableStateOf(false) }
    DisposableEffect(showRaw, isEditing) {
        onDispose {
            if (textToolbar.status == TextToolbarStatus.Shown) {
                textToolbar.hide()
            }
        }
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showShareChooser by remember { mutableStateOf(false) }

    var editTitle by remember(note.id, note.title) { mutableStateOf(note.title) }
    var editSubject by remember(note.id, note.subject) { mutableStateOf(note.subject) }
    var editTags by remember(note.id, note.tags) { mutableStateOf(note.tags.joinToString(", ")) }
    var editMarkdown by remember(note.id, note.markdownContent) { mutableStateOf(note.markdownContent) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(note.markdownContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Exported .md file.", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = if (isEditing) "Edit Note" else note.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (isEditing) isEditing = false else onBack()
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        if (isEditing) {
                            IconButton(
                                onClick = {
                                    haptic.confirm()
                                    val parsedTags = editTags.split(",")
                                        .map { it.trim() }
                                        .filter { it.isNotBlank() }
                                        .distinct()
                                        .take(10)
                                    onUpdateNote(editTitle, editSubject, editMarkdown, parsedTags)
                                    isEditing = false
                                },
                                enabled = editTitle.isNotBlank() && editMarkdown.isNotBlank(),
                                modifier = Modifier.testTag("save_edited_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Save edits"
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    haptic.tick()
                                    onToggleFavorite()
                                }
                            ) {
                                Icon(
                                    imageVector = if (note.favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Toggle favorite",
                                    tint = if (note.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.tick()
                                    isEditing = true
                                },
                                modifier = Modifier.testTag("edit_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit note"
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.tick()
                                    showDeleteConfirm = true
                                },
                                modifier = Modifier.testTag("delete_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete note",
                                    tint = MaterialTheme.colorScheme.error
                                )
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
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter)
                    .animateContentSize(papyrionCalmSpring(reducedMotion)),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (isEditing) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editSubject,
                        onValueChange = { editSubject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editTags,
                        onValueChange = { editTags = it },
                        label = { Text("Tags (comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editMarkdown,
                        onValueChange = { editMarkdown = it },
                        label = { Text("Markdown Content") },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = settings.fontScale.monoSizeSp.sp,
                            lineHeight = (settings.fontScale.monoSizeSp * 1.48f).sp
                        ),
                        minLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    // Metadata & tags section card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (note.subject.isNotBlank()) {
                                        Text(
                                            text = note.subject.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (settings.showTokenStats) {
                                            "~${note.tokenEstimate} tokens • ${note.sourceSummary}"
                                        } else {
                                            note.sourceSummary
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val segmentedColors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    SegmentedButton(
                                        selected = !showRaw,
                                        onClick = {
                                            haptic.tick()
                                            showRaw = false
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                        colors = segmentedColors,
                                        label = {
                                            Text(
                                                text = "Rendered",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                    SegmentedButton(
                                        selected = showRaw,
                                        onClick = {
                                            haptic.tick()
                                            showRaw = true
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                        colors = segmentedColors,
                                        label = {
                                            Text(
                                                text = "Raw .md",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }

                            if (note.activeChips.isNotEmpty() || note.tags.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    note.activeChips.forEach { chip ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                            shape = MaterialTheme.shapes.extraSmall
                                        ) {
                                            Text(
                                                text = chip,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    note.tags.forEach { tag ->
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
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Document content section card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (showRaw) {
                            SelectionContainer {
                                Box(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(18.dp)
                                ) {
                                    Text(
                                        text = note.markdownContent,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = settings.fontScale.monoSizeSp.sp,
                                        lineHeight = (settings.fontScale.monoSizeSp * 1.48f).sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        } else {
                            PapyrionMarkdownView(
                                markdown = note.markdownContent,
                                fontScale = settings.fontScale,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.tap()
                                copyToClipboard(context, note.markdownContent)
                            },
                            modifier = Modifier.pressScale(0.96f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Copy Markdown")
                        }
                        OutlinedButton(
                            onClick = {
                                haptic.tap()
                                exportDocLauncher.launch(
                                    buildExportFilename(note.title, settings.exportNaming)
                                )
                            },
                            modifier = Modifier.pressScale(0.96f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Export .md")
                        }
                        OutlinedButton(
                            onClick = {
                                haptic.tap()
                                showShareChooser = true
                            },
                            modifier = Modifier
                                .pressScale(0.96f)
                                .testTag("detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Share")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Note?") },
            text = { Text("Permanently remove \"${note.title}\" from your Papyrion library?") },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.reject()
                        showDeleteConfirm = false
                        onDeleteNote()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showShareChooser) {
        ShareMarkdownChooserDialog(
            title = note.title,
            markdown = note.markdownContent,
            exportNaming = settings.exportNaming,
            onDismiss = { showShareChooser = false }
        )
    }
}
