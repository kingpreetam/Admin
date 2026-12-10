package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.formatFileSize
import com.example.data.model.AdminAnalyticsSummary
import com.example.data.model.PdfPreviewRequest
import com.example.data.model.RecentUploadItem
import com.example.data.model.UploadProgressState
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PublicationStatusBadge
import com.example.ui.components.SubjectPill
import com.example.ui.components.UploadProgressCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusDraft
import com.example.ui.theme.StatusPublished
import com.example.ui.theme.SubjectEnglishColor
import com.example.ui.theme.SubjectMathColor
import com.example.ui.theme.SubjectScienceColor
import com.example.ui.theme.SubjectSocialColor

@Composable
fun DashboardScreen(
    adminName: String,
    summary: AdminAnalyticsSummary,
    uploadProgress: UploadProgressState,
    onDismissUploadProgress: () -> Unit,
    onOpenModelPapers: () -> Unit,
    onOpenLbaMaterials: () -> Unit,
    onOpenPyqPapers: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenStudentPreview: () -> Unit,
    onPreviewPdf: (PdfPreviewRequest) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Live Sync Banner
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_admin_hero_1796864035117),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xEE0D1D35), Color(0xAA0D1D35))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome, $adminName",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Super Administrator • Karnataka SSLC Master 2027",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0x3310B981),
                                border = BorderStroke(1.dp, Color(0x9910B981))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.CloudDone,
                                        contentDescription = null,
                                        tint = Color(0xFF6EE7B7),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "SYNC LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFA7F3D0),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${summary.totalPublishedDocs} docs live in Student App • ${formatFileSize(summary.totalStorageBytes)} stored",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE2E8F0),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onOpenStudentPreview,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF59E0B),
                                    contentColor = Color(0xFF1E1302)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("student_sync_preview_button")
                            ) {
                                Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Student Feed", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Upload Progress if active
        item {
            UploadProgressCard(
                state = uploadProgress,
                onDismiss = onDismissUploadProgress
            )
        }

        // 2. Dashboard Metrics Overview (All 7 required metrics)
        item {
            Text(
                text = "Publishing Overview",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Model Papers",
                        value = "${summary.totalModelPapers}/24",
                        subtitle = "${summary.uploadedModelPapers} PDFs verified",
                        icon = Icons.Outlined.Description,
                        accentColor = SubjectMathColor,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "LBA Materials",
                        value = "${summary.totalLbaMaterials}",
                        subtitle = "Chapter-wise sets",
                        icon = Icons.Outlined.Assignment,
                        accentColor = SubjectScienceColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Previous Year Papers",
                        value = "${summary.totalPyqPapers}",
                        subtitle = "Multi-year archive",
                        icon = Icons.Outlined.HistoryEdu,
                        accentColor = SubjectEnglishColor,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Total Subjects",
                        value = "${summary.totalSubjects}",
                        subtitle = "${summary.totalChapters} syllabus chapters",
                        icon = Icons.Outlined.LibraryBooks,
                        accentColor = SubjectSocialColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Published",
                        value = "${summary.totalPublishedDocs}",
                        subtitle = "Visible to students",
                        icon = Icons.Outlined.Public,
                        accentColor = StatusPublished,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Drafts",
                        value = "${summary.totalDraftDocs}",
                        subtitle = "Hidden from students",
                        icon = Icons.Outlined.Drafts,
                        accentColor = StatusDraft,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Pending PDF",
                        value = "${summary.pendingUploads}",
                        subtitle = "Awaiting file",
                        icon = Icons.Outlined.HourglassTop,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Three Large Primary Management Buttons (Requirement 2)
        item {
            Text(
                text = "Content Management",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LargeManagementActionCard(
                    title = stringResource(R.string.manage_model_papers),
                    subtitle = "Upload, edit, replace & publish Model Question Papers 1–24 with answer keys across all 6 subjects.",
                    badgeText = "${summary.totalModelPapers} of 24 slots",
                    icon = Icons.Outlined.Description,
                    accent = SubjectMathColor,
                    onClick = onOpenModelPapers,
                    testTag = "manage_model_papers_button"
                )
                LargeManagementActionCard(
                    title = stringResource(R.string.manage_lba_materials),
                    subtitle = "Organize chapter-wise LBA PDFs, Q&A banks, MCQs & explanations across all 6 subjects.",
                    badgeText = "${summary.totalLbaMaterials} LBA units",
                    icon = Icons.Outlined.Assignment,
                    accent = SubjectScienceColor,
                    onClick = onOpenLbaMaterials,
                    testTag = "manage_lba_materials_button"
                )
                LargeManagementActionCard(
                    title = stringResource(R.string.manage_pyq_papers),
                    subtitle = "Upload multi-year Karnataka SSLC exam papers, mediums, answer keys & full solutions.",
                    badgeText = "${summary.totalPyqPapers} PYQ papers",
                    icon = Icons.Outlined.HistoryEdu,
                    accent = SubjectEnglishColor,
                    onClick = onOpenPyqPapers,
                    testTag = "manage_pyq_papers_button"
                )
            }
        }

        // Quick Secondary Utilities Row: Textbook Chapters & Analytics/Security
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryQuickCard(
                    title = "Textbook Chapters",
                    subtitle = "${summary.totalChapters} verified 2026–27 chapters",
                    icon = Icons.Outlined.MenuBook,
                    onClick = onOpenChapters,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manage_chapters_button")
                )
                SecondaryQuickCard(
                    title = "Analytics & Security",
                    subtitle = "${summary.totalUploadedFiles} files • Audit logs",
                    icon = Icons.Outlined.Analytics,
                    onClick = onOpenAnalytics,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_analytics_button")
                )
            }
        }

        // 4. Recent Uploads Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Uploads & Updates",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${summary.recentUploads.size} recent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (summary.recentUploads.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No documents uploaded yet. Tap any management card above to upload your first PDF and publish it to students.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(summary.recentUploads, key = { "${it.categoryLabel}_${it.id}" }) { item ->
                RecentUploadRow(
                    item = item,
                    onPreview = if (!item.pdfUrl.isNullOrBlank() || !item.pdfBlobId.isNullOrBlank()) {
                        {
                            onPreviewPdf(
                                PdfPreviewRequest(
                                    title = item.title,
                                    fileName = item.fileName ?: "document.pdf",
                                    fileSizeBytes = item.fileSizeBytes,
                                    pdfUrl = item.pdfUrl,
                                    blobId = item.pdfBlobId
                                )
                            )
                        }
                    } else null
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LargeManagementActionCard(
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = accent
            )
        }
    }
}

@Composable
private fun SecondaryQuickCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentUploadRow(
    item: RecentUploadItem,
    onPreview: (() -> Unit)?
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubjectPill(subjectName = item.subject)
                    Text(
                        text = item.categoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PublicationStatusBadge(status = item.publicationStatus)
                    Text(
                        text = if (item.fileSizeBytes > 0L) formatFileSize(item.fileSizeBytes) else "No PDF yet",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• ${formatTimestamp(item.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onPreview != null) {
                IconButton(onClick = onPreview) {
                    Icon(Icons.Outlined.Visibility, contentDescription = "Preview PDF")
                }
            }
        }
    }
}
