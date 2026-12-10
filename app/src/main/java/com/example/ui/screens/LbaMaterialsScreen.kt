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
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Unpublished
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.model.LbaMaterial
import com.example.data.model.LbaMcqItem
import com.example.data.model.LbaQuestionItem
import com.example.data.model.PdfPreviewRequest
import com.example.data.model.PublicationStatus
import com.example.data.model.SslcSubject
import com.example.data.model.SslcSyllabusCatalog
import com.example.data.model.TextbookChapter
import com.example.data.model.UploadProgressState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.PdfPickerCard
import com.example.ui.components.PublicationStatusBadge
import com.example.ui.components.SearchAndSubjectFilterBar
import com.example.ui.components.SubjectPill
import com.example.ui.components.UploadProgressCard
import com.example.ui.components.formatTimestamp

@Composable
fun LbaMaterialsScreen(
    materials: List<LbaMaterial>,
    chapters: List<TextbookChapter>,
    uploadProgress: UploadProgressState,
    onDismissUploadProgress: () -> Unit,
    onSaveLba: (
        existing: LbaMaterial?,
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        chapterId: String?,
        title: String,
        questions: List<LbaQuestionItem>,
        mcqs: List<LbaMcqItem>,
        explanations: String,
        status: PublicationStatus,
        pickedPdf: Uri?,
        onDone: (Result<Unit>) -> Unit
    ) -> Unit,
    onChangeStatus: (LbaMaterial, PublicationStatus) -> Unit,
    onDeleteLba: (LbaMaterial) -> Unit,
    onPreviewPdf: (PdfPreviewRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<SslcSubject?>(null) }
    var selectedStatus by remember { mutableStateOf<PublicationStatus?>(null) }
    var editingLba by remember { mutableStateOf<LbaMaterial?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingLba by remember { mutableStateOf<LbaMaterial?>(null) }

    val filtered = remember(materials, searchQuery, selectedSubject, selectedStatus) {
        materials.filter { item ->
            val matchQ = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.chapterName.contains(searchQuery, ignoreCase = true) ||
                item.subject.contains(searchQuery, ignoreCase = true)
            val matchS = selectedSubject == null || item.subject == selectedSubject!!.displayName
            val matchSt = selectedStatus == null || item.statusEnum == selectedStatus
            matchQ && matchS && matchSt
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingLba = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_lba_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add LBA Material")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("lba_materials_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("LBA Material Management", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Organize Lesson-Based Assessment PDFs, Q&A sets, MCQs & explanations subject-wise and chapter-wise.",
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
                    searchPlaceholder = "Search LBA by title, subject, or chapter..."
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyVaultState(
                        title = "No LBA Materials Found",
                        subtitle = "Create chapter-wise LBA materials with PDFs, structured Q&A, MCQs, and explanations for all 6 subjects.",
                        actionLabel = "Add LBA Material",
                        onAction = {
                            editingLba = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    LbaCard(
                        item = item,
                        onEdit = {
                            editingLba = item
                            showEditor = true
                        },
                        onPreview = {
                            onPreviewPdf(
                                PdfPreviewRequest(
                                    title = item.title,
                                    fileName = item.pdfFileName ?: "lba_ch_${item.chapterNumber}.pdf",
                                    fileSizeBytes = item.pdfFileSizeBytes,
                                    pdfUrl = item.pdfUrl,
                                    blobId = item.pdfBlobId
                                )
                            )
                        },
                        onChangeStatus = { onChangeStatus(item, it) },
                        onDelete = { deletingLba = item }
                    )
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        LbaEditorDialog(
            existing = editingLba,
            chapters = chapters,
            isUploading = uploadProgress.active,
            onPreviewPdf = onPreviewPdf,
            onDismiss = { if (!uploadProgress.active) showEditor = false },
            onSave = { subj, chNum, chName, chId, title, qa, mcqs, exp, status, uri ->
                onSaveLba(editingLba, subj, chNum, chName, chId, title, qa, mcqs, exp, status, uri) { res ->
                    if (res.isSuccess) showEditor = false
                }
            }
        )
    }

    deletingLba?.let { lba ->
        ConfirmDeleteDialog(
            title = "Delete LBA Material?",
            message = "Delete \"${lba.title}\" (Ch ${lba.chapterNumber}: ${lba.chapterName}) and its uploaded PDF permanently?",
            onConfirm = {
                onDeleteLba(lba)
                deletingLba = null
            },
            onDismiss = { deletingLba = null }
        )
    }
}

@Composable
private fun LbaCard(
    item: LbaMaterial,
    onEdit: () -> Unit,
    onPreview: () -> Unit,
    onChangeStatus: (PublicationStatus) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SubjectPill(subjectName = item.subject)
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = "Ch ${item.chapterNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                PublicationStatusBadge(status = item.statusEnum)
            }

            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Chapter: ${item.chapterName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = buildString {
                    append("${item.questions.size} Q&A • ${item.mcqs.size} MCQs")
                    if (item.hasPdf) append(" • PDF ${formatFileSize(item.pdfFileSizeBytes)} (${item.pdfPageCount}p)")
                    append(" • ${formatTimestamp(item.updatedAt ?: item.createdAt)}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.hasPdf) {
                    OutlinedButton(onClick = onPreview, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit / Q&A / Replace", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.statusEnum != PublicationStatus.PUBLISHED) {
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
                    if (item.statusEnum != PublicationStatus.ARCHIVED) {
                        TextButton(onClick = { onChangeStatus(PublicationStatus.ARCHIVED) }) {
                            Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archive")
                        }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete LBA", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LbaEditorDialog(
    existing: LbaMaterial?,
    chapters: List<TextbookChapter>,
    isUploading: Boolean,
    onPreviewPdf: (PdfPreviewRequest) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        chapterId: String?,
        title: String,
        questions: List<LbaQuestionItem>,
        mcqs: List<LbaMcqItem>,
        explanations: String,
        status: PublicationStatus,
        pickedPdf: Uri?
    ) -> Unit
) {
    var subject by remember { mutableStateOf(existing?.let { SslcSubject.fromNameOrId(it.subject) } ?: SslcSubject.MATHEMATICS) }
    var chapterNumberText by remember { mutableStateOf((existing?.chapterNumber ?: 1).toString()) }
    var chapterName by remember {
        mutableStateOf(
            existing?.chapterName
                ?: SslcSyllabusCatalog.chaptersForSubject(subject).firstOrNull()?.chapterName.orEmpty()
        )
    }
    var chapterId by remember { mutableStateOf(existing?.chapterId) }
    var title by remember { mutableStateOf(existing?.title ?: "LBA Assessment Pack") }
    var explanations by remember { mutableStateOf(existing?.explanations.orEmpty()) }
    var pickedPdfUri by remember { mutableStateOf<Uri?>(null) }

    val questions = remember { mutableStateListOf<LbaQuestionItem>().apply { existing?.questions?.let { addAll(it) } } }
    val mcqs = remember { mutableStateListOf<LbaMcqItem>().apply { existing?.mcqs?.let { addAll(it) } } }

    var newQ by remember { mutableStateOf("") }
    var newA by remember { mutableStateOf("") }
    var newMarks by remember { mutableIntStateOf(2) }

    var newMcqQ by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctOpt by remember { mutableStateOf("A") }
    var mcqExp by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedPdfUri = uri
    }

    val subjectChapterOptions = remember(subject, chapters) {
        val fromDb = chapters.filter { it.subjectId == subject.id }.sortedBy { it.chapterNumber }
        if (fromDb.isNotEmpty()) {
            fromDb.map { Triple(it.chapterNumber, it.chapterName, it.id as String?) }
        } else {
            SslcSyllabusCatalog.chaptersForSubject(subject).map { Triple(it.chapterNumber, it.chapterName, null) }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (existing == null) "Upload LBA Material" else "Edit LBA Material") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, enabled = !isUploading) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close LBA editor")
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
                        FilterChip(
                            selected = subject == subj,
                            onClick = {
                                subject = subj
                                val first = SslcSyllabusCatalog.chaptersForSubject(subj).firstOrNull()
                                if (first != null) {
                                    chapterNumberText = first.chapterNumber.toString()
                                    chapterName = first.chapterName
                                    chapterId = null
                                }
                            },
                            label = { Text(subj.displayName) }
                        )
                    }
                }

                Text("Select Verified Chapter (or type below)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjectChapterOptions) { (num, name, id) ->
                        FilterChip(
                            selected = chapterNumberText == num.toString() && chapterName == name,
                            onClick = {
                                chapterNumberText = num.toString()
                                chapterName = name
                                chapterId = id
                            },
                            label = { Text("Ch $num: ${name.take(22)}") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = chapterNumberText,
                        onValueChange = { chapterNumberText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Ch #") },
                        modifier = Modifier.width(88.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = chapterName,
                        onValueChange = { chapterName = it },
                        label = { Text("Chapter Name") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("LBA Material Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                PdfPickerCard(
                    label = "LBA Assessment PDF",
                    existingFileName = existing?.pdfFileName,
                    existingFileSizeBytes = existing?.pdfFileSizeBytes ?: 0L,
                    existingHasFile = existing?.hasPdf == true,
                    pickedUri = pickedPdfUri,
                    onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                    onPreviewCurrent = {
                        onPreviewPdf(
                            PdfPreviewRequest(
                                title = title,
                                fileName = existing?.pdfFileName ?: "lba.pdf",
                                fileSizeBytes = existing?.pdfFileSizeBytes ?: 0L,
                                localUriString = pickedPdfUri?.toString(),
                                pdfUrl = existing?.pdfUrl,
                                blobId = existing?.pdfBlobId
                            )
                        )
                    }
                )

                HorizontalDivider()

                // Structured Questions & Answers Section
                Text("Questions & Answers (${questions.size})", style = MaterialTheme.typography.titleSmall)
                questions.forEachIndexed { idx, qa ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Q${idx + 1} (${qa.marks}M): ${qa.question}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("Ans: ${qa.answer}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { questions.removeAt(idx) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove question")
                            }
                        }
                    }
                }
                OutlinedTextField(value = newQ, onValueChange = { newQ = it }, label = { Text("Add Question") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = newA, onValueChange = { newA = it }, label = { Text("Add Answer") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(1, 2, 3, 4).forEach { m ->
                        FilterChip(selected = newMarks == m, onClick = { newMarks = m }, label = { Text("${m}M") })
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            if (newQ.isNotBlank() && newA.isNotBlank()) {
                                questions.add(LbaQuestionItem(question = newQ, answer = newA, marks = newMarks))
                                newQ = ""
                                newA = ""
                            }
                        }
                    ) { Text("+ Add Q&A") }
                }

                HorizontalDivider()

                // Structured MCQs Section
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Multiple Choice Questions (${mcqs.size})", style = MaterialTheme.typography.titleSmall)
                }
                mcqs.forEachIndexed { idx, mcq ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("MCQ ${idx + 1}: ${mcq.question}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("A) ${mcq.optionA}  B) ${mcq.optionB}  C) ${mcq.optionC}  D) ${mcq.optionD}  • Key: ${mcq.correctOption}", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { mcqs.removeAt(idx) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove MCQ")
                            }
                        }
                    }
                }
                OutlinedTextField(value = newMcqQ, onValueChange = { newMcqQ = it }, label = { Text("MCQ Question") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = mcqExp, onValueChange = { mcqExp = it }, label = { Text("MCQ Explanation (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Correct:", style = MaterialTheme.typography.labelMedium)
                    listOf("A", "B", "C", "D").forEach { opt ->
                        FilterChip(selected = correctOpt == opt, onClick = { correctOpt = opt }, label = { Text(opt) })
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            if (newMcqQ.isNotBlank() && optA.isNotBlank() && optB.isNotBlank()) {
                                mcqs.add(LbaMcqItem(newMcqQ, optA, optB, optC, optD, correctOpt, mcqExp))
                                newMcqQ = ""; optA = ""; optB = ""; optC = ""; optD = ""; mcqExp = ""
                            }
                        }
                    ) { Text("+ Add MCQ") }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = explanations,
                    onValueChange = { explanations = it },
                    label = { Text("Chapter Explanations & Teacher Notes") },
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
                            val chNum = chapterNumberText.toIntOrNull() ?: 1
                            if (title.isBlank() || chapterName.isBlank()) {
                                validationError = "Enter both chapter name and LBA title."
                                return@OutlinedButton
                            }
                            onSave(subject, chNum, chapterName, chapterId, title, questions.toList(), mcqs.toList(), explanations, PublicationStatus.DRAFT, pickedPdfUri)
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("Save Draft") }

                    Button(
                        enabled = !isUploading,
                        onClick = {
                            val chNum = chapterNumberText.toIntOrNull() ?: 1
                            if (title.isBlank() || chapterName.isBlank()) {
                                validationError = "Enter both chapter name and LBA title."
                                return@Button
                            }
                            onSave(subject, chNum, chapterName, chapterId, title, questions.toList(), mcqs.toList(), explanations, PublicationStatus.PUBLISHED, pickedPdfUri)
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
