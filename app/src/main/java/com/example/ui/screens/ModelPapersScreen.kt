package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.firebase.formatFileSize
import com.example.data.model.ModelPaper
import com.example.data.model.PdfPreviewRequest
import com.example.data.model.PublicationStatus
import com.example.data.model.SslcSubject
import com.example.data.model.UploadProgressState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.PdfPickerCard
import com.example.ui.components.PublicationStatusBadge
import com.example.ui.components.SearchAndSubjectFilterBar
import com.example.ui.components.SubjectPill
import com.example.ui.components.UploadProgressCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusDraft
import com.example.ui.theme.StatusPublished

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelPapersScreen(
    papers: List<ModelPaper>,
    uploadProgress: UploadProgressState,
    onDismissUploadProgress: () -> Unit,
    onSavePaper: (
        existing: ModelPaper?,
        paperNumber: Int,
        subject: SslcSubject,
        title: String,
        academicYear: String,
        description: String,
        answerKeyNotes: String,
        status: PublicationStatus,
        pickedPdf: Uri?,
        pickedKey: Uri?,
        onDone: (Result<Unit>) -> Unit
    ) -> Unit,
    onChangeStatus: (ModelPaper, PublicationStatus) -> Unit,
    onDeletePaper: (ModelPaper) -> Unit,
    onPreviewPdf: (PdfPreviewRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<SslcSubject?>(null) }
    var selectedStatus by remember { mutableStateOf<PublicationStatus?>(null) }
    var editingPaper by remember { mutableStateOf<ModelPaper?>(null) }
    var preselectedSlot by remember { mutableIntStateOf(1) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingPaper by remember { mutableStateOf<ModelPaper?>(null) }

    val papersBySlot = remember(papers) { papers.associateBy { it.paperNumber } }

    val filteredPapers = remember(papers, searchQuery, selectedSubject, selectedStatus) {
        papers.filter { paper ->
            val matchQuery = searchQuery.isBlank() ||
                paper.title.contains(searchQuery, ignoreCase = true) ||
                paper.subject.contains(searchQuery, ignoreCase = true) ||
                "paper ${paper.paperNumber}".contains(searchQuery, ignoreCase = true)
            val matchSubject = selectedSubject == null || paper.subject == selectedSubject!!.displayName
            val matchStatus = selectedStatus == null || paper.statusEnum == selectedStatus
            matchQuery && matchSubject && matchStatus
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingPaper = null
                    preselectedSlot = (1..24).firstOrNull { it !in papersBySlot } ?: 1
                    showEditor = true
                },
                modifier = Modifier.testTag("add_model_paper_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Upload Model Question Paper")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("model_papers_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Model Question Papers (1–24)", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Tap any numbered slot (1–24) to upload, replace, preview, or publish its PDF and Answer Key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                UploadProgressCard(state = uploadProgress, onDismiss = onDismissUploadProgress)
            }

            // 1-24 Interactive Slot Matrix
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("24-Paper Slot Tracker", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${papers.count { it.hasPdf }} / 24 PDFs uploaded",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusPublished
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            for (slot in 1..24) {
                                val existing = papersBySlot[slot]
                                val bg = when {
                                    existing?.statusEnum == PublicationStatus.PUBLISHED -> StatusPublished.copy(alpha = 0.2f)
                                    existing != null -> StatusDraft.copy(alpha = 0.2f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                                val fg = when {
                                    existing?.statusEnum == PublicationStatus.PUBLISHED -> StatusPublished
                                    existing != null -> StatusDraft
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            editingPaper = existing
                                            preselectedSlot = slot
                                            showEditor = true
                                        }
                                        .testTag("model_slot_$slot"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = bg,
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.45f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "#$slot",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SearchAndSubjectFilterBar(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    selectedSubject = selectedSubject,
                    onSubjectSelected = { selectedSubject = it },
                    selectedStatus = selectedStatus,
                    onStatusSelected = { selectedStatus = it },
                    searchPlaceholder = "Search model papers 1–24..."
                )
            }

            if (filteredPapers.isEmpty()) {
                item {
                    EmptyVaultState(
                        title = "No Model Question Papers",
                        subtitle = "Upload your first Karnataka SSLC 2027 Model Question Paper (1–24) with PDF and Answer Key.",
                        actionLabel = "Upload Model Paper",
                        onAction = {
                            editingPaper = null
                            preselectedSlot = (1..24).firstOrNull { it !in papersBySlot } ?: 1
                            showEditor = true
                        }
                    )
                }
            } else {
                items(filteredPapers, key = { it.id }) { paper ->
                    ModelPaperCard(
                        paper = paper,
                        onEdit = {
                            editingPaper = paper
                            preselectedSlot = paper.paperNumber
                            showEditor = true
                        },
                        onPreviewPdf = {
                            onPreviewPdf(
                                PdfPreviewRequest(
                                    title = "Model Paper #${paper.paperNumber}: ${paper.title}",
                                    fileName = paper.pdfFileName ?: "model_paper_${paper.paperNumber}.pdf",
                                    fileSizeBytes = paper.pdfFileSizeBytes,
                                    pdfUrl = paper.pdfUrl,
                                    blobId = paper.pdfBlobId
                                )
                            )
                        },
                        onPreviewKey = {
                            onPreviewPdf(
                                PdfPreviewRequest(
                                    title = "Answer Key: ${paper.title}",
                                    fileName = paper.answerKeyFileName ?: "answer_key_${paper.paperNumber}.pdf",
                                    fileSizeBytes = paper.answerKeyFileSizeBytes,
                                    pdfUrl = paper.answerKeyUrl,
                                    blobId = paper.answerKeyBlobId
                                )
                            )
                        },
                        onChangeStatus = { onChangeStatus(paper, it) },
                        onDelete = { deletingPaper = paper }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        ModelPaperEditorDialog(
            existing = editingPaper,
            initialSlot = preselectedSlot,
            isUploading = uploadProgress.active,
            onPreviewPdf = onPreviewPdf,
            onDismiss = { if (!uploadProgress.active) showEditor = false },
            onSave = { slot, subj, title, year, desc, keyNotes, status, pdfUri, keyUri ->
                onSavePaper(editingPaper, slot, subj, title, year, desc, keyNotes, status, pdfUri, keyUri) { res ->
                    if (res.isSuccess) showEditor = false
                }
            }
        )
    }

    deletingPaper?.let { paper ->
        ConfirmDeleteDialog(
            title = "Delete Model Paper #${paper.paperNumber}?",
            message = "This will permanently remove \"${paper.title}\" and its cloud PDF files from both Admin and Student apps.",
            onConfirm = {
                onDeletePaper(paper)
                deletingPaper = null
            },
            onDismiss = { deletingPaper = null }
        )
    }
}

@Composable
private fun ModelPaperCard(
    paper: ModelPaper,
    onEdit: () -> Unit,
    onPreviewPdf: () -> Unit,
    onPreviewKey: () -> Unit,
    onChangeStatus: (PublicationStatus) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("model_paper_card_${paper.paperNumber}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "PAPER #${paper.paperNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    SubjectPill(subjectName = paper.subject)
                }
                PublicationStatusBadge(status = paper.statusEnum)
            }

            Text(paper.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (paper.description.isNotBlank()) {
                Text(
                    paper.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = buildString {
                    append("Year: ${paper.academicYear}")
                    if (paper.hasPdf) {
                        append(" • ${paper.pdfFileName ?: "PDF"} (${formatFileSize(paper.pdfFileSizeBytes)}, ${paper.pdfPageCount}p)")
                    } else {
                        append(" • PDF Pending Upload")
                    }
                    if (paper.hasAnswerKey) append(" • Key Attached")
                    append(" • ${formatTimestamp(paper.updatedAt ?: paper.createdAt)}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (paper.hasPdf) {
                    OutlinedButton(onClick = onPreviewPdf, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (paper.hasAnswerKey) {
                    OutlinedButton(onClick = onPreviewKey, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Key", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit / Replace", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (paper.statusEnum != PublicationStatus.PUBLISHED) {
                        Button(
                            onClick = { onChangeStatus(PublicationStatus.PUBLISHED) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Publish", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onChangeStatus(PublicationStatus.DRAFT) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.Unpublished, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Unpublish", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (paper.statusEnum != PublicationStatus.ARCHIVED) {
                        TextButton(onClick = { onChangeStatus(PublicationStatus.ARCHIVED) }) {
                            Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archive")
                        }
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete model paper",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelPaperEditorDialog(
    existing: ModelPaper?,
    initialSlot: Int,
    isUploading: Boolean,
    onPreviewPdf: (PdfPreviewRequest) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        slot: Int,
        subject: SslcSubject,
        title: String,
        academicYear: String,
        description: String,
        answerKeyNotes: String,
        status: PublicationStatus,
        pickedPdf: Uri?,
        pickedKey: Uri?
    ) -> Unit
) {
    var slot by remember { mutableIntStateOf(existing?.paperNumber ?: initialSlot) }
    var subject by remember {
        mutableStateOf(
            existing?.let { SslcSubject.fromNameOrId(it.subject) }
                ?: SslcSubject.entries[(initialSlot - 1) % SslcSubject.entries.size]
        )
    }
    var title by remember {
        mutableStateOf(
            existing?.title ?: "SSLC 2027 ${subject.displayName} Model Question Paper $slot"
        )
    }
    var academicYear by remember { mutableStateOf(existing?.academicYear ?: "2026-27") }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var answerKeyNotes by remember { mutableStateOf(existing?.answerKeyNotes.orEmpty()) }
    var pickedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pickedKeyUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pickedPdfUri = uri
            validationError = null
        }
    }
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pickedKeyUri = uri
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(if (existing == null) "Upload Model Question Paper" else "Edit Model Paper #$slot")
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, enabled = !isUploading) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close editor")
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Select Model Paper Slot (1–24)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..24).toList()) { num ->
                        FilterChip(
                            selected = slot == num,
                            onClick = { slot = num },
                            label = { Text("#$num") }
                        )
                    }
                }

                Text("Select Subject", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SslcSubject.entries) { subj ->
                        FilterChip(
                            selected = subject == subj,
                            onClick = { subject = subj },
                            label = { Text(subj.displayName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Paper Title") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("model_paper_title_input"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = academicYear,
                    onValueChange = { academicYear = it },
                    label = { Text("Academic Year") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description & Blueprint Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )

                PdfPickerCard(
                    label = "Question Paper PDF (Required to Publish)",
                    existingFileName = existing?.pdfFileName,
                    existingFileSizeBytes = existing?.pdfFileSizeBytes ?: 0L,
                    existingHasFile = existing?.hasPdf == true,
                    pickedUri = pickedPdfUri,
                    onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                    onPreviewCurrent = {
                        onPreviewPdf(
                            PdfPreviewRequest(
                                title = title.ifBlank { "Model Paper #$slot" },
                                fileName = existing?.pdfFileName ?: "selected.pdf",
                                fileSizeBytes = existing?.pdfFileSizeBytes ?: 0L,
                                localUriString = pickedPdfUri?.toString(),
                                pdfUrl = existing?.pdfUrl,
                                blobId = existing?.pdfBlobId
                            )
                        )
                    }
                )

                PdfPickerCard(
                    label = "Answer Key PDF (Optional)",
                    existingFileName = existing?.answerKeyFileName,
                    existingFileSizeBytes = existing?.answerKeyFileSizeBytes ?: 0L,
                    existingHasFile = existing?.hasAnswerKey == true,
                    pickedUri = pickedKeyUri,
                    onPickPdf = { keyPicker.launch(arrayOf("application/pdf")) },
                    onPreviewCurrent = {
                        onPreviewPdf(
                            PdfPreviewRequest(
                                title = "Answer Key: $title",
                                fileName = existing?.answerKeyFileName ?: "answer_key.pdf",
                                fileSizeBytes = existing?.answerKeyFileSizeBytes ?: 0L,
                                localUriString = pickedKeyUri?.toString(),
                                pdfUrl = existing?.answerKeyUrl,
                                blobId = existing?.answerKeyBlobId
                            )
                        )
                    }
                )

                OutlinedTextField(
                    value = answerKeyNotes,
                    onValueChange = { answerKeyNotes = it },
                    label = { Text("Answer Key / Scheme of Evaluation Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isUploading,
                        onClick = {
                            if (title.isBlank()) {
                                validationError = "Enter a paper title."
                                return@OutlinedButton
                            }
                            onSave(slot, subject, title, academicYear, description, answerKeyNotes, PublicationStatus.DRAFT, pickedPdfUri, pickedKeyUri)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_model_paper_draft_button")
                    ) {
                        Text("Save Draft")
                    }

                    Button(
                        enabled = !isUploading,
                        onClick = {
                            if (title.isBlank()) {
                                validationError = "Enter a paper title."
                                return@Button
                            }
                            if (pickedPdfUri == null && existing?.hasPdf != true) {
                                validationError = "Select a verified PDF file before publishing to students."
                                return@Button
                            }
                            onSave(slot, subject, title, academicYear, description, answerKeyNotes, PublicationStatus.PUBLISHED, pickedPdfUri, pickedKeyUri)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("publish_model_paper_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Publish Live")
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
