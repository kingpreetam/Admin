package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.formatFileSize
import com.example.data.model.AdminAnalyticsSummary
import com.example.data.model.AdminProfile
import com.example.data.model.UploadAuditLog
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.formatTimestamp
import com.example.ui.components.subjectAccentColor
import com.example.ui.theme.StatusDraft
import com.example.ui.theme.StatusFailed
import com.example.ui.theme.StatusPublished
import com.example.ui.theme.ThemeMode

@Composable
fun AnalyticsAndSecurityScreen(
    adminProfile: AdminProfile?,
    adminEmail: String?,
    summary: AdminAnalyticsSummary,
    auditLogs: List<UploadAuditLog>,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onUpdatePasscode: (String?, String?, (Result<String>) -> Unit) -> Unit,
    onLockConsoleNow: () -> Unit,
    onOpenStudentPreview: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val databaseId = context.getString(R.string.firestore_database_id)
    var showPasscodeDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("analytics_security_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Analytics KPIs
        item {
            Text("Admin Analytics & Storage", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        label = "Uploaded Files",
                        value = "${summary.totalUploadedFiles}",
                        subtitle = "Verified PDFs",
                        icon = Icons.Outlined.CloudDone,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Published",
                        value = "${summary.totalPublishedDocs}",
                        subtitle = "Live in Student App",
                        icon = Icons.Outlined.Public,
                        accentColor = StatusPublished,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        label = "Draft Files",
                        value = "${summary.totalDraftDocs}",
                        subtitle = "${summary.totalArchivedDocs} archived",
                        icon = Icons.Outlined.Drafts,
                        accentColor = StatusDraft,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Failed Uploads",
                        value = "${summary.failedUploads}",
                        subtitle = "Logged in audit",
                        icon = Icons.Outlined.ErrorOutline,
                        accentColor = StatusFailed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Storage Usage Meter
        item {
            val usedFraction = (summary.totalStorageBytes.toFloat() / summary.storageQuotaBytes.toFloat()).coerceIn(0f, 1f)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Cloud Storage Usage", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "${formatFileSize(summary.totalStorageBytes)} / ${formatFileSize(summary.storageQuotaBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { usedFraction.coerceAtLeast(if (summary.totalStorageBytes > 0) 0.02f else 0f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = "Project: gen-lang-client-0860424634 • DB: $databaseId",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Files by Subject Visual Bar Chart (Canvas using DrawScope.size)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Documents by Subject", style = MaterialTheme.typography.titleMedium)
                    val maxVal = (summary.filesBySubject.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    summary.filesBySubject.forEach { (subjectName, count) ->
                        val accent = subjectAccentColor(subjectName)
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(subjectName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text("$count docs", style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                            ) {
                                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(color = trackColor, size = size, cornerRadius = radius)
                                val barWidth = if (count > 0) (size.width * (count.toFloat() / maxVal.toFloat())).coerceAtLeast(16f) else 0f
                                if (barWidth > 0f) {
                                    drawRoundRect(
                                        color = accent,
                                        topLeft = Offset.Zero,
                                        size = Size(barWidth, size.height),
                                        cornerRadius = radius
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Administrator Session, Password & Theme Settings
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = adminProfile?.displayName ?: "Preetam Badiger",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Super Administrator • ${adminEmail ?: adminProfile?.email.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "Last session verified: ${formatTimestamp(adminProfile?.lastLoginAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusPublished
                    )

                    HorizontalDivider()

                    // Theme Switcher
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Appearance Theme", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider()

                    // Security & Password Actions
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showPasscodeDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manage_passcode_button")
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (adminProfile?.passcodeEnabled == true) "Change Passcode" else "Set Console Lock")
                        }

                        if (adminProfile?.passcodeEnabled == true) {
                            OutlinedButton(
                                onClick = onLockConsoleNow,
                                modifier = Modifier.testTag("lock_console_now_button")
                            ) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Lock")
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/security"))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Change Google Account Password")
                    }

                    OutlinedButton(
                        onClick = onOpenStudentPreview,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Inspect Student App Live Published Feed")
                    }

                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out of Admin Session")
                    }
                }
            }
        }

        // 5. Immutable Upload & Security Audit Logs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Upload & Security Audit Log", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${auditLogs.size} events",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (auditLogs.isEmpty()) {
            item {
                Text(
                    text = "Audit trail is empty. Every upload, publish, unpublish, edit, delete, and failure is immutably logged here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(auditLogs.take(25), key = { it.id }) { log ->
                val isFail = log.status == "failed"
                val accent = if (isFail) StatusFailed else StatusPublished
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isFail) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${log.action.uppercase()} • ${log.documentTitle}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${log.subject.ifBlank { log.category }} • ${formatTimestamp(log.createdAt)}" +
                                    if (log.fileSizeBytes > 0) " • ${formatFileSize(log.fileSizeBytes)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!log.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = log.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusFailed
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showPasscodeDialog) {
        ConsolePasscodeDialog(
            hasExistingPasscode = adminProfile?.passcodeEnabled == true,
            onDismiss = { showPasscodeDialog = false },
            onSubmit = { current, next, onError ->
                onUpdatePasscode(current, next) { res ->
                    res.fold(
                        onSuccess = { showPasscodeDialog = false },
                        onFailure = { onError(it.localizedMessage ?: "Failed to update passcode.") }
                    )
                }
            }
        )
    }
}

@Composable
private fun ConsolePasscodeDialog(
    hasExistingPasscode: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (current: String?, next: String?, onError: (String) -> Unit) -> Unit
) {
    var currentPasscode by remember { mutableStateOf("") }
    var newPasscode by remember { mutableStateOf("") }
    var confirmPasscode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasExistingPasscode) "Change Console Lock Passcode" else "Enable Console Lock Passcode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Stored as a salted PBKDF2-SHA256 hash in your admin profile. Leave new passcode blank to disable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasExistingPasscode) {
                    OutlinedTextField(
                        value = currentPasscode,
                        onValueChange = { currentPasscode = it; error = null },
                        label = { Text("Current Passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = newPasscode,
                    onValueChange = { newPasscode = it; error = null },
                    label = { Text("New Passcode (4–24 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPasscode,
                    onValueChange = { confirmPasscode = it; error = null },
                    label = { Text("Confirm New Passcode") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPasscode.isNotBlank() && newPasscode != confirmPasscode) {
                        error = "Passcodes do not match."
                        return@Button
                    }
                    onSubmit(
                        currentPasscode.ifBlank { null },
                        newPasscode.ifBlank { null }
                    ) { msg -> error = msg }
                }
            ) {
                Text(if (newPasscode.isBlank() && hasExistingPasscode) "Disable Lock" else "Save Passcode")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
