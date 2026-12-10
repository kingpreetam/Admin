package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Unpublished
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.firebase.formatFileSize
import com.example.data.model.PdfPreviewRequest
import com.example.data.model.PublicationStatus
import com.example.data.model.SslcSubject
import com.example.data.model.TextbookChapter
import com.example.data.model.UploadProgressState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.PdfPickerCard
import com.example.ui.components.PublicationStatusBadge
import com.example.ui.components.SearchAndSubjectFilterBar
import com.example.ui.components.SubjectPill
import com.example.ui.components.UploadProgressCard

@Composable
fun ChaptersScreen(
    chapters: List<TextbookChapter>,
    uploadProgress: UploadProgressState,
    onDismissUploadProgress: () -> Unit,
    onImportVerifiedSyllabus: (SslcSubject?) -> Unit,
    onSaveChapter: (
        existing: TextbookChapter?,
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        part: String,
        description: String,
        mcqCount: Int,
        lbaCount: Int,
        pyqCount: Int,
        status: PublicationStatus,
        pickedNotesUri: Uri?,
        onDone: (Result<Unit>) -> Unit
    ) -> Unit,
    onMoveChapter: (TextbookChapter, List<TextbookChapter>, Boolean) -> Unit,
    onChangeStatus: (TextbookChapter, PublicationStatus) -> Unit,
    onDeleteChapter: (TextbookChapter) -> Unit,
    onPreviewPdf: (PdfPreviewRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<SslcSubject?>(SslcSubject.MATHEMATICS) }
    var editingChapter by remember { mutableStateOf<TextbookChapter?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingChapter by remember { mutableStateOf<TextbookChapter?>(null) }

    val subjectChapters = remember(chapters, selectedSubject) {
        if (selectedSubject == null) chapters
        else chapters.filter { it.subjectId == selectedSubject!!.id }.sortedBy { it.chapterNumber }
    }

    val filtered = remember(subjectChapters, searchQuery) {
        subjectChapters.filter { ch ->
            searchQuery.isBlank() ||
                ch.chapterName.contains(searchQuery, ignoreCase = true) ||
                ch.part.contains(searchQuery, ignoreCase = true) ||
                ch.subjectName.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingChapter = null; showEditor = true },
                modifier = Modifier.testTag("add_chapter_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Textbook Chapter")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("chapters_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Textbook Chapter Management", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Manage verified Karnataka SSLC 2026–27 (KTBS/KSEAB) chapters, reorder syllabus units, upload chapter notes PDFs, and assign MCQs/LBAs/PYQs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onImportVerifiedSyllabus(selectedSubject) },
                            modifier = Modifier.testTag("import_verified_syllabus_button")
                        ) {
                            Icon(Icons.Outlined.DownloadDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (selectedSubject != null) "Load Verified ${selectedSubject!!.displayName} Chapters"
                                else "Load All 6 Verified Subjects (114 Chapters)"
                            )
                        }
                    }
                }
            }

            item { UploadProgressCard(state = uploadProgress, onDismiss = onDismissUploadProgress) }

            item {
                SearchAndSubjectFilterBar(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    selectedSubject = selectedSubject,
                    onSubjectSelected = { selectedSubject = it },
                    searchPlaceholder = "Search chapters by name or section..."
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyVaultState(
                        title = "No Chapters Loaded Yet",
                        subtitle = "Load the official verified Karnataka SSLC 2026–27 textbook chapter list or add chapters manually.",
                        actionLabel = "Load Verified 2026–27 Syllabus",
                        onAction = { onImportVerifiedSyllabus(selectedSubject) }
                    )
                }
            } else {
                itemsIndexed(filtered, key = { _, ch -> ch.id }) { idx, ch ->
                    ChapterCard(
                        chapter = ch,
                        canMoveUp = selectedSubject != null && idx > 0 && searchQuery.isBlank(),
                        canMoveDown = selectedSubject != null && idx < filtered.lastIndex && searchQuery.isBlank(),
                        onMoveUp = { onMoveChapter(ch, subjectChapters, true) },
                        onMoveDown = { onMoveChapter(ch, subjectChapters, false) },
                        onEdit = { editingChapter = ch; showEditor = true },
                        onPreviewNotes = {
                            onPreviewPdf(
                                PdfPreviewRequest(
                                    title = "Ch ${ch.chapterNumber}: ${ch.chapterName}",
                                    fileName = ch.notesFileName ?: "chapter_${ch.chapterNumber}_notes.pdf",
                                    fileSizeBytes = ch.notesFileSizeBytes,
                                    pdfUrl = ch.notesPdfUrl,
                                    blobId = ch.notesBlobId
                                )
                            )
                        },
                        onChangeStatus = { onChangeStatus(ch, it) },
                        onDelete = { deletingChapter = ch }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        ChapterEditorDialog(
            existing = editingChapter,
            defaultSubject = selectedSubject ?: SslcSubject.MATHEMATICS,
            nextChapterNumber = (subjectChapters.maxOfOrNull { it.chapterNumber } ?: 0) + 1,
            isUploading = uploadProgress.active,
            onPreviewPdf = onPreviewPdf,
            onDismiss = { if (!uploadProgress.active) showEditor = false },
            onSave = { subj, num, name, part, desc, mcq, lba, pyq, status, uri ->
                onSaveChapter(editingChapter, subj, num, name, part, desc, mcq, lba, pyq, status, uri) { res ->
                    if (res.isSuccess) showEditor = false
                }
            }
        )
    }

    deletingChapter?.let { ch ->
        ConfirmDeleteDialog(
            title = "Remove Chapter ${ch.chapterNumber}?",
            message = "Remove \"${ch.chapterName}\" from ${ch.subjectName}?",
            onConfirm = {
                onDeleteChapter(ch)
                deletingChapter = null
            },
            onDismiss = { deletingChapter = null }
        )
    }
}

@Composable
private fun ChapterCard(
    chapter: TextbookChapter,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onPreviewNotes: () -> Unit,
    onChangeStatus: (PublicationStatus) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = "CH ${chapter.chapterNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    SubjectPill(subjectName = chapter.subjectName)
                    if (chapter.part.isNotBlank()) {
                        Text(
                            text = chapter.part,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                PublicationStatusBadge(status = chapter.statusEnum)
            }

            Text(chapter.chapterName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Text(
                text = "Assigned: ${chapter.assignedMcqCount} MCQs • ${chapter.assignedLbaCount} LBAs • ${chapter.assignedPyqCount} PYQs" +
                    if (chapter.hasNotesPdf) " • Notes PDF (${formatFileSize(chapter.notesFileSizeBytes)})" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (canMoveUp) {
                        IconButton(onClick = onMoveUp) {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move chapter up")
                        }
                    }
                    if (canMoveDown) {
                        IconButton(onClick = onMoveDown) {
                            Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move chapter down")
                        }
                    }
                    OutlinedButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit / Notes", style = MaterialTheme.typography.labelMedium)
                    }
                    if (chapter.hasNotesPdf) {
                        IconButton(onClick = onPreviewNotes) {
                            Icon(Icons.Outlined.Visibility, contentDescription = "Preview chapter notes PDF")
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val next = if (chapter.statusEnum == PublicationStatus.PUBLISHED) {
                                PublicationStatus.DRAFT
                            } else {
                                PublicationStatus.PUBLISHED
                            }
                            onChangeStatus(next)
                        }
                    ) {
                        Icon(
                            imageVector = if (chapter.statusEnum == PublicationStatus.PUBLISHED) Icons.Outlined.Unpublished else Icons.Outlined.Public,
                            contentDescription = "Toggle publish status"
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete chapter", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChapterEditorDialog(
    existing: TextbookChapter?,
    defaultSubject: SslcSubject,
    nextChapterNumber: Int,
    isUploading: Boolean,
    onPreviewPdf: (PdfPreviewRequest) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        part: String,
        description: String,
        mcqCount: Int,
        lbaCount: Int,
        pyqCount: Int,
        status: PublicationStatus,
        pickedNotesUri: Uri?
    ) -> Unit
) {
    var subject by remember { mutableStateOf(existing?.let { SslcSubject.fromNameOrId(it.subjectId) } ?: defaultSubject) }
    var chapterNumText by remember { mutableStateOf((existing?.chapterNumber ?: nextChapterNumber).toString()) }
    var chapterName by remember { mutableStateOf(existing?.chapterName.orEmpty()) }
    var part by remember { mutableStateOf(existing?.part.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var mcqCountText by remember { mutableStateOf((existing?.assignedMcqCount ?: 0).toString()) }
    var lbaCountText by remember { mutableStateOf((existing?.assignedLbaCount ?: 0).toString()) }
    var pyqCountText by remember { mutableStateOf((existing?.assignedPyqCount ?: 0).toString()) }
    var pickedNotesUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedNotesUri = uri
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (existing == null) "Add Textbook Chapter" else "Edit Chapter") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, enabled = !isUploading) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close chapter editor")
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Assign to Subject", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SslcSubject.entries) { subj ->
                        FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj.displayName) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = chapterNumText,
                        onValueChange = { chapterNumText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Ch #") },
                        modifier = Modifier.width(88.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = part,
                        onValueChange = { part = it },
                        label = { Text("Section / Part (e.g. Physics, History)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = chapterName,
                    onValueChange = { chapterName = it; error = null },
                    label = { Text("Official Chapter Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Syllabus Description / Learning Objectives") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                Text("Assign Question Bank Counts", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = mcqCountText,
                        onValueChange = { mcqCountText = it.filter(Char::isDigit).take(4) },
                        label = { Text("MCQs") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = lbaCountText,
                        onValueChange = { lbaCountText = it.filter(Char::isDigit).take(4) },
                        label = { Text("LBAs") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pyqCountText,
                        onValueChange = { pyqCountText = it.filter(Char::isDigit).take(4) },
                        label = { Text("PYQs") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                PdfPickerCard(
                    label = "Chapter Notes PDF (Optional)",
                    existingFileName = existing?.notesFileName,
                    existingFileSizeBytes = existing?.notesFileSizeBytes ?: 0L,
                    existingHasFile = existing?.hasNotesPdf == true,
                    pickedUri = pickedNotesUri,
                    onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                    onPreviewCurrent = {
                        onPreviewPdf(
                            PdfPreviewRequest(
                                title = chapterName.ifBlank { "Chapter Notes" },
                                fileName = existing?.notesFileName ?: "chapter_notes.pdf",
                                fileSizeBytes = existing?.notesFileSizeBytes ?: 0L,
                                localUriString = pickedNotesUri?.toString(),
                                pdfUrl = existing?.notesPdfUrl,
                                blobId = existing?.notesBlobId
                            )
                        )
                    }
                )

                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = !isUploading,
                        onClick = {
                            val num = chapterNumText.toIntOrNull() ?: 1
                            if (chapterName.isBlank()) { error = "Chapter name is required."; return@OutlinedButton }
                            onSave(subject, num, chapterName, part, description, mcqCountText.toIntOrNull() ?: 0, lbaCountText.toIntOrNull() ?: 0, pyqCountText.toIntOrNull() ?: 0, PublicationStatus.DRAFT, pickedNotesUri)
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("Save Draft") }

                    Button(
                        enabled = !isUploading,
                        onClick = {
                            val num = chapterNumText.toIntOrNull() ?: 1
                            if (chapterName.isBlank()) { error = "Chapter name is required."; return@Button }
                            onSave(subject, num, chapterName, part, description, mcqCountText.toIntOrNull() ?: 0, lbaCountText.toIntOrNull() ?: 0, pyqCountText.toIntOrNull() ?: 0, PublicationStatus.PUBLISHED, pickedNotesUri)
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text("Publish Chapter")
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
