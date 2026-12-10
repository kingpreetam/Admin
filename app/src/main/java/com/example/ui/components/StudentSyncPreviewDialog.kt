package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.LbaMaterial
import com.example.data.model.ModelPaper
import com.example.data.model.PdfPreviewRequest
import com.example.data.model.PreviousYearPaper
import com.example.data.model.PublicationStatus
import com.example.data.model.TextbookChapter
import com.example.ui.theme.StatusPublished

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentSyncPreviewDialog(
    modelPapers: List<ModelPaper>,
    lbaMaterials: List<LbaMaterial>,
    pyqPapers: List<PreviousYearPaper>,
    chapters: List<TextbookChapter>,
    onPreviewPdf: (PdfPreviewRequest) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val databaseId = context.getString(R.string.firestore_database_id)

    val liveModelPapers = modelPapers.filter { it.statusEnum == PublicationStatus.PUBLISHED }
    val liveLba = lbaMaterials.filter { it.statusEnum == PublicationStatus.PUBLISHED }
    val livePyq = pyqPapers.filter { it.statusEnum == PublicationStatus.PUBLISHED }
    val liveChapters = chapters.filter { it.statusEnum == PublicationStatus.PUBLISHED }
    val hiddenCount = (modelPapers.size - liveModelPapers.size) +
        (lbaMaterials.size - liveLba.size) +
        (pyqPapers.size - livePyq.size)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier.testTag("student_sync_preview_dialog"),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Student App Live Sync Feed", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Read-only preview of published documents",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close student preview")
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StatusPublished.copy(alpha = 0.10f)),
                        border = BorderStroke(1.dp, StatusPublished.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = StatusPublished)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Shared Backend Connected",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StatusPublished
                                )
                            }
                            Text(
                                text = "Firebase Project: gen-lang-client-0860424634\nDatabase: $databaseId\nStudent App ID: com.aistudio.sslcmaster.kmpqrz",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "$hiddenCount draft/archived items remain strictly hidden from students by Firestore security rules.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        "Published Model Question Papers (${liveModelPapers.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (liveModelPapers.isEmpty()) {
                    item {
                        Text(
                            "No Model Question Papers published yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(liveModelPapers, key = { "live_mp_${it.id}" }) { paper ->
                        SyncFeedRow(
                            title = "Paper #${paper.paperNumber}: ${paper.title}",
                            subtitle = "${paper.subject} • ${paper.academicYear} • ${paper.pdfPageCount} pages",
                            canPreview = paper.hasPdf,
                            onPreview = {
                                onPreviewPdf(
                                    PdfPreviewRequest(
                                        title = paper.title,
                                        fileName = paper.pdfFileName ?: "model_paper_${paper.paperNumber}.pdf",
                                        fileSizeBytes = paper.pdfFileSizeBytes,
                                        pdfUrl = paper.pdfUrl,
                                        blobId = paper.pdfBlobId
                                    )
                                )
                            }
                        )
                    }
                }

                item {
                    Text(
                        "Published LBA Materials (${liveLba.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (liveLba.isEmpty()) {
                    item {
                        Text(
                            "No LBA materials published yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(liveLba, key = { "live_lba_${it.id}" }) { lba ->
                        SyncFeedRow(
                            title = "Ch ${lba.chapterNumber}: ${lba.title}",
                            subtitle = "${lba.subject} • ${lba.questions.size} Q&A • ${lba.mcqs.size} MCQs",
                            canPreview = lba.hasPdf,
                            onPreview = {
                                onPreviewPdf(
                                    PdfPreviewRequest(
                                        title = lba.title,
                                        fileName = lba.pdfFileName ?: "lba.pdf",
                                        fileSizeBytes = lba.pdfFileSizeBytes,
                                        pdfUrl = lba.pdfUrl,
                                        blobId = lba.pdfBlobId
                                    )
                                )
                            }
                        )
                    }
                }

                item {
                    Text(
                        "Published Previous Year Papers (${livePyq.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (livePyq.isEmpty()) {
                    item {
                        Text(
                            "No Previous Year Papers published yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(livePyq, key = { "live_pyq_${it.id}" }) { pyq ->
                        SyncFeedRow(
                            title = "${pyq.examinationYear} • ${pyq.title}",
                            subtitle = "${pyq.subject} • ${pyq.medium} Medium • ${pyq.examSeries}",
                            canPreview = pyq.hasPdf,
                            onPreview = {
                                onPreviewPdf(
                                    PdfPreviewRequest(
                                        title = pyq.title,
                                        fileName = pyq.pdfFileName ?: "pyq.pdf",
                                        fileSizeBytes = pyq.pdfFileSizeBytes,
                                        pdfUrl = pyq.pdfUrl,
                                        blobId = pyq.pdfBlobId
                                    )
                                )
                            }
                        )
                    }
                }

                item {
                    Text(
                        "Published Textbook Chapters (${liveChapters.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Students dynamically fetch published chapters and notes without requiring an APK update.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SyncFeedRow(
    title: String,
    subtitle: String,
    canPreview: Boolean,
    onPreview: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (canPreview) {
                IconButton(onClick = onPreview) {
                    Icon(Icons.Outlined.Visibility, contentDescription = "Preview published PDF")
                }
            }
        }
    }
}
