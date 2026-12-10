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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.firebase.formatFileSize
import com.example.data.model.PdfPreviewRequest
import com.example.data.model.PreviousYearPaper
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

private val PYQ_YEARS = (2026 downTo 2015).toList()
private val PYQ_MEDIUMS = listOf("English", "Kannada", "Hindi")
private val PYQ_SERIES = listOf("Exam 1 (Annual)", "Exam 2", "Exam 3", "Preparatory", "Supplementary")

@Composable
fun PyqPapersScreen(
    papers: List<PreviousYearPaper>,
    uploadProgress: UploadProgressState,
    onDismissUploadProgress: () -> Unit,
    onSavePyq: (
        existing: PreviousYearPaper?,
        subject: SslcSubject,
        examinationYear: Int,
        examSeries: String,
        medium: String,
        title: String,
        solutionsText: String,
        status: PublicationStatus,
        pickedPdf: Uri?,
        pickedKey: Uri?,
        onDone: (Result<Unit>) -> Unit
    ) -> Unit,
    onChangeStatus: (PreviousYearPaper, PublicationStatus) -> Unit,
    onDeletePyq: (PreviousYearPaper) -> Unit,
    onPreviewPdf: (PdfPreviewRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<SslcSubject?>(null) }
    var selectedStatus by remember { mutableStateOf<PublicationStatus?>(null) }
    var selectedYear by remember { mutableStateOf<Int?>(null) }
    var editingPyq by remember { mutableStateOf<PreviousYearPaper?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingPyq by remember { mutableStateOf<PreviousYearPaper?>(null) }

    val filtered = remember(papers, searchQuery, selectedSubject, selectedStatus, selectedYear) {
        papers.filter { pyq ->
            val matchQ = searchQuery.isBlank() ||
                pyq.title.contains(searchQuery, ignoreCase = true) ||
                pyq.subject.contains(searchQuery, ignoreCase = true) ||
                pyq.examinationYear.toString().contains(searchQuery)
            val matchS = selectedSubject == null || pyq.subject == selectedSubject!!.displayName
            val matchSt = selectedStatus == null || pyq.statusEnum == selectedStatus
            val matchY = selectedYear == null || pyq.examinationYear == selectedYear
            matchQ && matchS && matchSt && matchY
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingPyq = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_pyq_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Upload Previous Year Paper")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("pyq_papers_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Previous Year Question Papers", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Upload multi-year Karnataka SSLC exam papers, mediums, official answer keys & detailed solutions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { UploadProgressCard(state = uploadProgress, onDismiss = onDismissUploadProgress) }

            item {
                SearchAndSubjectFilterBar(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    selectedSubject = selectedSubject,
                    onSubjectSelected = { selectedSubject = it },
                    selectedStatus = selectedStatus,
                    onStatusSelected = { selectedStatus = it },
                    searchPlaceholder = "Search PYQs by year, title, or subject..."
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedYear == null,
                            onClick = { selectedYear = null },
                            label = { Text("All Years") }
                        )
                    }
                    items(PYQ_YEARS) { yr ->
                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = { selectedYear = if (selectedYear == yr) null else yr },
                            label = { Text("$yr") }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyVaultState(
                        title = "No Previous Year Papers",
                        subtitle = "Upload Karnataka SSLC Previous Year Question Papers with Answer Keys and Solutions across all 6 subjects.",
                        actionLabel = "Upload PYQ Paper",
                        onAction = {
                            editingPyq = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { pyq ->
                    PyqCard(
                        pyq = pyq,
                        onEdit = { editingPyq = pyq; showEditor = true },
                        onPreviewPdf = {
                            onPreviewPdf(
                                PdfPreviewRequest(
                                    title = "${pyq.examinationYear} • ${pyq.title}",
                                    fileName = pyq.pdfFileName ?: "pyq_${pyq.examinationYear}.pdf",
                                    fileSizeBytes = pyq.pdfFileSizeBytes,
                                    pdfUrl = pyq.pdfUrl,
                                    blobId = pyq.pdfBlobId
                                )
                            )
                        },
                        onPreviewKey = {
                            onPreviewPdf(
                                PdfPreviewRequest(
                                    title = "Answer Key: ${pyq.title}",
                                    fileName = pyq.answerKeyFileName ?: "pyq_key_${pyq.examinationYear}.pdf",
                                    fileSizeBytes = pyq.answerKeyFileSizeBytes,
                                    pdfUrl = pyq.answerKeyUrl,
                                    blobId = pyq.answerKeyBlobId
                                )
                            )
                        },
                        onChangeStatus = { onChangeStatus(pyq, it) },
                        onDelete = { deletingPyq = pyq }
                    )
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        PyqEditorDialog(
            existing = editingPyq,
            isUploading = uploadProgress.active,
            onPreviewPdf = onPreviewPdf,
            onDismiss = { if (!uploadProgress.active) showEditor = false },
            onSave = { subj, yr, series, medium, title, solutions, status, pdfUri, keyUri ->
                onSavePyq(editingPyq, subj, yr, series, medium, title, solutions, status, pdfUri, keyUri) { res ->
                    if (res.isSuccess) showEditor = false
                }
            }
        )
    }

    deletingPyq?.let { pyq ->
        ConfirmDeleteDialog(
            title = "Delete ${pyq.examinationYear} PYQ?",
            message = "This will permanently delete \"${pyq.title}\" and its cloud PDF files.",
            onConfirm = {
                onDeletePyq(pyq)
                deletingPyq = null
            },
            onDismiss = { deletingPyq = null }
        )
    }
}

@Composable
private fun PyqCard(
    pyq: PreviousYearPaper,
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
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = "${pyq.examinationYear}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    SubjectPill(subjectName = pyq.subject)
                }
                PublicationStatusBadge(status = pyq.statusEnum)
            }

            Text(pyq.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "${pyq.examSeries} • ${pyq.medium} Medium" +
                    if (pyq.hasPdf) " • ${formatFileSize(pyq.pdfFileSizeBytes)} (${pyq.pdfPageCount}p)" else " • PDF Pending" +
                    " • ${formatTimestamp(pyq.updatedAt ?: pyq.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pyq.hasPdf) {
                    OutlinedButton(onClick = onPreviewPdf, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (pyq.hasAnswerKey) {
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
                    if (pyq.statusEnum != PublicationStatus.PUBLISHED) {
                        Button(onClick = { onChangeStatus(PublicationStatus.PUBLISHED) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Publish")
                        }
                    } else {
                        OutlinedButton(onClick = { onChangeStatus(PublicationStatus.DRAFT) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Icon(Icons.Outlined.Unpublished, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Unpublish")
                        }
                    }
                    if (pyq.statusEnum != PublicationStatus.ARCHIVED) {
                        TextButton(onClick = { onChangeStatus(PublicationStatus.ARCHIVED) }) {
                            Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archive")
                        }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete PYQ", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PyqEditorDialog(
    existing: PreviousYearPaper?,
    isUploading: Boolean,
    onPreviewPdf: (PdfPreviewRequest) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        subject: SslcSubject,
        year: Int,
        series: String,
        medium: String,
        title: String,
        solutions: String,
        status: PublicationStatus,
        pickedPdf: Uri?,
        pickedKey: Uri?
    ) -> Unit
) {
    var subject by remember { mutableStateOf(existing?.let { SslcSubject.fromNameOrId(it.subject) } ?: SslcSubject.MATHEMATICS) }
    var year by remember { mutableIntStateOf(existing?.examinationYear ?: 2026) }
    var series by remember { mutableStateOf(existing?.examSeries ?: PYQ_SERIES.first()) }
    var medium by remember { mutableStateOf(existing?.medium ?: "English") }
    var title by remember { mutableStateOf(existing?.title ?: "SSLC $year ${subject.displayName} Question Paper") }
    var solutionsText by remember { mutableStateOf(existing?.solutionsText.orEmpty()) }
    var pickedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pickedKeyUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pickedPdfUri = uri; validationError = null }
    }
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedKeyUri = uri
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (existing == null) "Upload Previous Year Paper" else "Edit PYQ ($year)") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, enabled = !isUploading) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close PYQ editor")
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
                Text("Select Subject", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SslcSubject.entries) { subj ->
                        FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj.displayName) })
                    }
                }

                Text("Examination Year", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PYQ_YEARS) { yr ->
                        FilterChip(selected = year == yr, onClick = { year = yr }, label = { Text("$yr") })
                    }
                }

                Text("Examination Series", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PYQ_SERIES) { s ->
                        FilterChip(selected = series == s, onClick = { series = s }, label = { Text(s) })
                    }
                }

                Text("Medium", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PYQ_MEDIUMS.forEach { m ->
                        FilterChip(selected = medium == m, onClick = { medium = m }, label = { Text(m) })
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Paper Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                PdfPickerCard(
                    label = "Previous Year Question Paper PDF",
                    existingFileName = existing?.pdfFileName,
                    existingFileSizeBytes = existing?.pdfFileSizeBytes ?: 0L,
                    existingHasFile = existing?.hasPdf == true,
                    pickedUri = pickedPdfUri,
                    onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                    onPreviewCurrent = {
                        onPreviewPdf(
                            PdfPreviewRequest(
                                title = title,
                                fileName = existing?.pdfFileName ?: "pyq_$year.pdf",
                                fileSizeBytes = existing?.pdfFileSizeBytes ?: 0L,
                                localUriString = pickedPdfUri?.toString(),
                                pdfUrl = existing?.pdfUrl,
                                blobId = existing?.pdfBlobId
                            )
                        )
                    }
                )

                PdfPickerCard(
                    label = "Official Answer Key PDF (Optional)",
                    existingFileName = existing?.answerKeyFileName,
                    existingFileSizeBytes = existing?.answerKeyFileSizeBytes ?: 0L,
                    existingHasFile = existing?.hasAnswerKey == true,
                    pickedUri = pickedKeyUri,
                    onPickPdf = { keyPicker.launch(arrayOf("application/pdf")) },
                    onPreviewCurrent = {
                        onPreviewPdf(
                            PdfPreviewRequest(
                                title = "Answer Key: $title",
                                fileName = existing?.answerKeyFileName ?: "answer_key_$year.pdf",
                                fileSizeBytes = existing?.answerKeyFileSizeBytes ?: 0L,
                                localUriString = pickedKeyUri?.toString(),
                                pdfUrl = existing?.answerKeyUrl,
                                blobId = existing?.answerKeyBlobId
                            )
                        )
                    }
                )

                OutlinedTextField(
                    value = solutionsText,
                    onValueChange = { solutionsText = it },
                    label = { Text("Detailed Solutions & Marking Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )

                if (validationError != null) {
                    Text(validationError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = !isUploading,
                        onClick = {
                            if (title.isBlank()) { validationError = "Enter a paper title."; return@OutlinedButton }
                            onSave(subject, year, series, medium, title, solutionsText, PublicationStatus.DRAFT, pickedPdfUri, pickedKeyUri)
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("Save Draft") }

                    Button(
                        enabled = !isUploading,
                        onClick = {
                            if (title.isBlank()) { validationError = "Enter a paper title."; return@Button }
                            if (pickedPdfUri == null && existing?.hasPdf != true) {
                                validationError = "Select a verified PDF file before publishing."
                                return@Button
                            }
                            onSave(subject, year, series, medium, title, solutionsText, PublicationStatus.PUBLISHED, pickedPdfUri, pickedKeyUri)
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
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
