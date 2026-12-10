package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AdminProfile
import com.example.data.model.LbaMaterial
import com.example.data.model.LbaMcqItem
import com.example.data.model.LbaQuestionItem
import com.example.data.model.ModelPaper
import com.example.data.model.PreviousYearPaper
import com.example.data.model.PublicationStatus
import com.example.data.model.SslcSubject
import com.example.data.model.SslcSyllabusCatalog
import com.example.data.model.StorageProvider
import com.example.data.model.SubjectRecord
import com.example.data.model.TextbookChapter
import com.example.data.model.UploadAuditLog
import com.example.data.model.UploadStatus
import com.example.data.model.UploadedPdfResult
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SslcAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Administrator must be signed in with Google before accessing Firestore.")

    private fun currentEmail(): String = auth.currentUser?.email ?: SUPER_ADMIN_EMAIL
    private fun currentName(): String = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: SUPER_ADMIN_DISPLAY_NAME

    // -------------------------------------------------------------------------
    // Admin Profile & Authorization
    // -------------------------------------------------------------------------
    suspend fun checkAdminAccess(uid: String, email: String?, emailVerified: Boolean): Result<AdminProfile?> {
        val path = "admins/$uid"
        return try {
            val isSuper = email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && emailVerified
            val docRef = db.collection("admins").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(AdminProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                docRef.update(
                    mapOf(
                        "lastLoginAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existing)
            } else if (isSuper) {
                val payload = mapOf(
                    "uid" to uid,
                    "email" to SUPER_ADMIN_EMAIL,
                    "displayName" to SUPER_ADMIN_DISPLAY_NAME,
                    "role" to "super_admin",
                    "passcodeEnabled" to false,
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                val created = docRef.get().await()
                    .toObject(AdminProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                Result.success(created)
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeAdminProfile(uid: String): Flow<AdminProfile?> =
        db.collection("admins").document(uid)
            .snapshots()
            .map { snap -> snap.toObject(AdminProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, OperationType.GET, "admins/$uid", uid); throw error }

    suspend fun updateAdminPasscode(
        uid: String,
        enabled: Boolean,
        passcodeHash: String?,
        passcodeSalt: String?
    ): Result<Unit> {
        val path = "admins/$uid"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any?>(
                "passcodeEnabled" to enabled,
                "passcodeHash" to passcodeHash,
                "passcodeSalt" to passcodeSalt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("admins").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Real-time Observers (First-party Query.snapshots() with ServerTimestampBehavior.ESTIMATE)
    // -------------------------------------------------------------------------
    fun observeSubjects(uid: String, isSuperAdmin: Boolean): Flow<List<SubjectRecord>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("subjects")
        } else {
            db.collection("subjects").whereEqualTo("publicationStatus", PublicationStatus.PUBLISHED.value)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SubjectRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayOrder }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "subjects", uid); throw error }
        )
    }

    fun observeModelPapers(uid: String, isSuperAdmin: Boolean): Flow<List<ModelPaper>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("model_papers")
        } else {
            db.collection("model_papers").whereEqualTo("uploadedBy", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ModelPaper::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.paperNumber }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "model_papers", uid); throw error }
        )
    }

    fun observeLbaMaterials(uid: String, isSuperAdmin: Boolean): Flow<List<LbaMaterial>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("lba_materials")
        } else {
            db.collection("lba_materials").whereEqualTo("uploadedBy", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(LbaMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<LbaMaterial> { SslcSubject.fromNameOrId(it.subject).order }.thenBy { it.chapterNumber })
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "lba_materials", uid); throw error }
        )
    }

    fun observePyqPapers(uid: String, isSuperAdmin: Boolean): Flow<List<PreviousYearPaper>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("previous_year_papers")
        } else {
            db.collection("previous_year_papers").whereEqualTo("uploadedBy", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PreviousYearPaper::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<PreviousYearPaper> { it.examinationYear }.thenBy { SslcSubject.fromNameOrId(it.subject).order })
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "previous_year_papers", uid); throw error }
        )
    }

    fun observeTextbookChapters(uid: String, isSuperAdmin: Boolean): Flow<List<TextbookChapter>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("textbook_chapters")
        } else {
            db.collection("textbook_chapters").whereEqualTo("uploadedBy", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(TextbookChapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<TextbookChapter> { SslcSubject.fromNameOrId(it.subjectId).order }.thenBy { it.chapterNumber })
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "textbook_chapters", uid); throw error }
        )
    }

    fun observeAuditLogs(uid: String, isSuperAdmin: Boolean): Flow<List<UploadAuditLog>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("upload_audit_logs")
        } else {
            db.collection("upload_audit_logs").whereEqualTo("actorUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(UploadAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(100)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "upload_audit_logs", uid); throw error }
        )
    }

    // -------------------------------------------------------------------------
    // Subjects & Verified Karnataka SSLC 2026-27 Textbook Syllabus
    // -------------------------------------------------------------------------
    suspend fun ensureSubjectsSeeded(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val existing = db.collection("subjects").get().await()
            val existingIds = existing.documents.map { it.id }.toSet()
            for (subject in SslcSubject.entries) {
                if (subject.id !in existingIds) {
                    val count = SslcSyllabusCatalog.chaptersForSubject(subject).size
                    val payload = mapOf(
                        "subjectName" to subject.displayName,
                        "subjectCode" to subject.code,
                        "medium" to subject.defaultMedium,
                        "displayOrder" to subject.order,
                        "chapterCount" to count,
                        "description" to "Karnataka SSLC 2026–27 ${subject.displayName} (KSEAB)",
                        "publicationStatus" to PublicationStatus.PUBLISHED.value,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    db.collection("subjects").document(subject.id).set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "subjects")
            Result.failure(e)
        }
    }

    suspend fun importVerifiedSslcChapters(subjectFilter: SslcSubject? = null): Result<Int> {
        return try {
            val uid = requireUserId()
            ensureSubjectsSeeded()
            val seeds = if (subjectFilter != null) {
                SslcSyllabusCatalog.chaptersForSubject(subjectFilter)
            } else {
                SslcSyllabusCatalog.verifiedChapters
            }

            var createdCount = 0
            val batchChunks = seeds.chunked(40)
            for (chunk in batchChunks) {
                val batch = db.batch()
                for (seed in chunk) {
                    val docId = "${seed.subject.id}_ch_${seed.chapterNumber.toString().padStart(2, '0')}"
                    val ref = db.collection("textbook_chapters").document(docId)
                    val snap = ref.get().await()
                    if (!snap.exists()) {
                        val payload = mapOf(
                            "subjectId" to seed.subject.id,
                            "subjectName" to seed.subject.displayName,
                            "chapterNumber" to seed.chapterNumber,
                            "chapterName" to seed.chapterName,
                            "part" to seed.part,
                            "description" to "Verified KTBS / KSEAB Karnataka SSLC 2026–27 chapter",
                            "assignedMcqCount" to 0,
                            "assignedLbaCount" to 0,
                            "assignedPyqCount" to 0,
                            "publicationStatus" to PublicationStatus.PUBLISHED.value,
                            "uploadedBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        batch.set(ref, payload)
                        createdCount++
                    }
                }
                batch.commit().await()
            }

            if (createdCount > 0) {
                logAuditEvent(
                    action = "create",
                    category = "chapter",
                    documentId = subjectFilter?.id ?: "all_subjects",
                    documentTitle = "Imported $createdCount verified SSLC 2026–27 chapters",
                    subject = subjectFilter?.displayName ?: "All Subjects",
                    status = "success",
                    fileSizeBytes = 0L
                )
            }
            Result.success(createdCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "textbook_chapters")
            Result.failure(e)
        }
    }

    suspend fun saveTextbookChapter(
        existingId: String?,
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        part: String,
        description: String,
        assignedMcqCount: Int,
        assignedLbaCount: Int,
        assignedPyqCount: Int,
        publicationStatus: PublicationStatus,
        notesUpload: UploadedPdfResult?
    ): Result<String> {
        val docRef = if (existingId.isNullOrBlank()) {
            db.collection("textbook_chapters").document()
        } else {
            db.collection("textbook_chapters").document(existingId)
        }
        return try {
            val uid = requireUserId()
            val trimmedName = chapterName.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 200) { "Chapter name must be 1–200 characters." }
            require(chapterNumber in 1..100) { "Chapter number must be between 1 and 100." }

            if (existingId.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any?>(
                    "subjectId" to subject.id,
                    "subjectName" to subject.displayName,
                    "chapterNumber" to chapterNumber,
                    "chapterName" to trimmedName,
                    "part" to part.trim().take(60),
                    "description" to description.trim().take(1000).ifBlank { null },
                    "notesPdfUrl" to notesUpload?.pdfUrl,
                    "notesFileName" to notesUpload?.fileName,
                    "notesFileSizeBytes" to (notesUpload?.fileSizeBytes ?: 0L),
                    "notesBlobId" to notesUpload?.blobId,
                    "assignedMcqCount" to assignedMcqCount.coerceIn(0, 5000),
                    "assignedLbaCount" to assignedLbaCount.coerceIn(0, 5000),
                    "assignedPyqCount" to assignedPyqCount.coerceIn(0, 5000),
                    "publicationStatus" to publicationStatus.value,
                    "uploadedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "subjectId" to subject.id,
                    "subjectName" to subject.displayName,
                    "chapterNumber" to chapterNumber,
                    "chapterName" to trimmedName,
                    "part" to part.trim().take(60),
                    "description" to description.trim().take(1000),
                    "assignedMcqCount" to assignedMcqCount.coerceIn(0, 5000),
                    "assignedLbaCount" to assignedLbaCount.coerceIn(0, 5000),
                    "assignedPyqCount" to assignedPyqCount.coerceIn(0, 5000),
                    "publicationStatus" to publicationStatus.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (notesUpload != null) {
                    updates["notesPdfUrl"] = notesUpload.pdfUrl
                    updates["notesFileName"] = notesUpload.fileName
                    updates["notesFileSizeBytes"] = notesUpload.fileSizeBytes
                    updates["notesBlobId"] = notesUpload.blobId
                }
                docRef.update(updates).await()
            }

            logAuditEvent(
                action = if (existingId.isNullOrBlank()) "create" else "edit",
                category = "chapter",
                documentId = docRef.id,
                documentTitle = "Ch $chapterNumber: $trimmedName",
                subject = subject.displayName,
                status = "success",
                fileSizeBytes = notesUpload?.fileSizeBytes ?: 0L
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun swapChapterOrder(first: TextbookChapter, second: TextbookChapter): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("textbook_chapters").document(first.id),
                mapOf("chapterNumber" to second.chapterNumber, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("textbook_chapters").document(second.id),
                mapOf("chapterNumber" to first.chapterNumber, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "textbook_chapters")
            Result.failure(e)
        }
    }

    suspend fun updateChapterStatus(chapter: TextbookChapter, status: PublicationStatus): Result<Unit> {
        val path = "textbook_chapters/${chapter.id}"
        return try {
            requireUserId()
            db.collection("textbook_chapters").document(chapter.id).update(
                mapOf(
                    "publicationStatus" to status.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAuditEvent(
                action = statusToAction(status),
                category = "chapter",
                documentId = chapter.id,
                documentTitle = chapter.chapterName,
                subject = chapter.subjectName,
                status = "success",
                fileSizeBytes = chapter.notesFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChapter(chapter: TextbookChapter): Result<Unit> {
        val path = "textbook_chapters/${chapter.id}"
        return try {
            requireUserId()
            db.collection("textbook_chapters").document(chapter.id).delete().await()
            logAuditEvent(
                action = "delete",
                category = "chapter",
                documentId = chapter.id,
                documentTitle = chapter.chapterName,
                subject = chapter.subjectName,
                status = "success",
                fileSizeBytes = chapter.notesFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Model Question Papers (1-24)
    // -------------------------------------------------------------------------
    suspend fun saveModelPaper(
        existingId: String?,
        paperNumber: Int,
        subject: SslcSubject,
        title: String,
        academicYear: String,
        description: String,
        answerKeyNotes: String,
        publicationStatus: PublicationStatus,
        pdfUpload: UploadedPdfResult?,
        answerKeyUpload: UploadedPdfResult?,
        keepExistingPdf: Boolean = false
    ): Result<String> {
        val docRef = if (existingId.isNullOrBlank()) {
            db.collection("model_papers").document()
        } else {
            db.collection("model_papers").document(existingId)
        }
        return try {
            val uid = requireUserId()
            val trimmedTitle = title.trim()
            val trimmedYear = academicYear.trim().ifBlank { "2026-27" }
            require(paperNumber in 1..24) { "Model paper number must be between 1 and 24." }
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 200) { "Title must be 1–200 characters." }

            if (existingId.isNullOrBlank()) {
                val uploadStatus = if (pdfUpload != null) UploadStatus.UPLOADED else UploadStatus.PENDING
                val payload = mutableMapOf<String, Any?>(
                    "paperNumber" to paperNumber,
                    "subject" to subject.displayName,
                    "subjectId" to subject.id,
                    "title" to trimmedTitle,
                    "academicYear" to trimmedYear.take(20),
                    "description" to description.trim().take(2000),
                    "pdfUrl" to pdfUpload?.pdfUrl,
                    "pdfFileName" to pdfUpload?.fileName,
                    "pdfFileSizeBytes" to (pdfUpload?.fileSizeBytes ?: 0L),
                    "pdfPageCount" to (pdfUpload?.pageCount ?: 0),
                    "pdfBlobId" to pdfUpload?.blobId,
                    "pdfStorageProvider" to (pdfUpload?.storageProvider ?: StorageProvider.NONE).value,
                    "pdfChecksum" to pdfUpload?.sha256Checksum,
                    "answerKeyUrl" to answerKeyUpload?.pdfUrl,
                    "answerKeyFileName" to answerKeyUpload?.fileName,
                    "answerKeyFileSizeBytes" to (answerKeyUpload?.fileSizeBytes ?: 0L),
                    "answerKeyBlobId" to answerKeyUpload?.blobId,
                    "answerKeyNotes" to answerKeyNotes.trim().take(4000).ifBlank { null },
                    "publicationStatus" to publicationStatus.value,
                    "uploadStatus" to uploadStatus.value,
                    "uploadedBy" to uid,
                    "uploadedByName" to currentName(),
                    "publishedAt" to if (publicationStatus == PublicationStatus.PUBLISHED) FieldValue.serverTimestamp() else null,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "paperNumber" to paperNumber,
                    "subject" to subject.displayName,
                    "subjectId" to subject.id,
                    "title" to trimmedTitle,
                    "academicYear" to trimmedYear.take(20),
                    "description" to description.trim().take(2000),
                    "answerKeyNotes" to answerKeyNotes.trim().take(4000),
                    "publicationStatus" to publicationStatus.value,
                    "uploadedByName" to currentName(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (publicationStatus == PublicationStatus.PUBLISHED) {
                    updates["publishedAt"] = FieldValue.serverTimestamp()
                }
                if (pdfUpload != null) {
                    updates["pdfUrl"] = pdfUpload.pdfUrl
                    updates["pdfFileName"] = pdfUpload.fileName
                    updates["pdfFileSizeBytes"] = pdfUpload.fileSizeBytes
                    updates["pdfPageCount"] = pdfUpload.pageCount
                    updates["pdfBlobId"] = pdfUpload.blobId
                    updates["pdfStorageProvider"] = pdfUpload.storageProvider.value
                    updates["pdfChecksum"] = pdfUpload.sha256Checksum
                    updates["uploadStatus"] = UploadStatus.UPLOADED.value
                } else if (!keepExistingPdf) {
                    updates["uploadStatus"] = UploadStatus.PENDING.value
                }
                if (answerKeyUpload != null) {
                    updates["answerKeyUrl"] = answerKeyUpload.pdfUrl
                    updates["answerKeyFileName"] = answerKeyUpload.fileName
                    updates["answerKeyFileSizeBytes"] = answerKeyUpload.fileSizeBytes
                    updates["answerKeyBlobId"] = answerKeyUpload.blobId
                }
                docRef.update(updates).await()
            }

            logAuditEvent(
                action = when {
                    existingId.isNullOrBlank() && pdfUpload != null -> "upload"
                    existingId.isNullOrBlank() -> "create"
                    pdfUpload != null -> "replace"
                    else -> "edit"
                },
                category = "model_paper",
                documentId = docRef.id,
                documentTitle = "Model #$paperNumber: $trimmedTitle",
                subject = subject.displayName,
                status = "success",
                fileSizeBytes = (pdfUpload?.fileSizeBytes ?: 0L) + (answerKeyUpload?.fileSizeBytes ?: 0L)
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateModelPaperStatus(paper: ModelPaper, status: PublicationStatus): Result<Unit> {
        val path = "model_papers/${paper.id}"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "publicationStatus" to status.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == PublicationStatus.PUBLISHED) {
                updates["publishedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("model_papers").document(paper.id).update(updates).await()
            logAuditEvent(
                action = statusToAction(status),
                category = "model_paper",
                documentId = paper.id,
                documentTitle = paper.title,
                subject = paper.subject,
                status = "success",
                fileSizeBytes = paper.pdfFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteModelPaper(paper: ModelPaper): Result<Unit> {
        val path = "model_papers/${paper.id}"
        return try {
            requireUserId()
            db.collection("model_papers").document(paper.id).delete().await()
            logAuditEvent(
                action = "delete",
                category = "model_paper",
                documentId = paper.id,
                documentTitle = paper.title,
                subject = paper.subject,
                status = "success",
                fileSizeBytes = paper.pdfFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // LBA Materials
    // -------------------------------------------------------------------------
    suspend fun saveLbaMaterial(
        existingId: String?,
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        chapterId: String?,
        title: String,
        questions: List<LbaQuestionItem>,
        mcqs: List<LbaMcqItem>,
        explanations: String,
        publicationStatus: PublicationStatus,
        pdfUpload: UploadedPdfResult?,
        keepExistingPdf: Boolean = false
    ): Result<String> {
        val docRef = if (existingId.isNullOrBlank()) {
            db.collection("lba_materials").document()
        } else {
            db.collection("lba_materials").document(existingId)
        }
        return try {
            val uid = requireUserId()
            val trimmedTitle = title.trim()
            val trimmedChapter = chapterName.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 200) { "LBA title must be 1–200 characters." }
            require(trimmedChapter.isNotEmpty() && trimmedChapter.length <= 200) { "Chapter name is required." }
            require(chapterNumber in 1..100) { "Chapter number must be 1–100." }

            val questionMaps = questions.take(50).map { it.toMap() }
            val mcqMaps = mcqs.take(50).map { it.toMap() }

            if (existingId.isNullOrBlank()) {
                val uploadStatus = if (pdfUpload != null) UploadStatus.UPLOADED else UploadStatus.PENDING
                val payload = mutableMapOf<String, Any?>(
                    "subject" to subject.displayName,
                    "subjectId" to subject.id,
                    "chapterNumber" to chapterNumber,
                    "chapterName" to trimmedChapter,
                    "chapterId" to chapterId?.takeIf { it.isNotBlank() },
                    "title" to trimmedTitle,
                    "pdfUrl" to pdfUpload?.pdfUrl,
                    "pdfFileName" to pdfUpload?.fileName,
                    "pdfFileSizeBytes" to (pdfUpload?.fileSizeBytes ?: 0L),
                    "pdfPageCount" to (pdfUpload?.pageCount ?: 0),
                    "pdfBlobId" to pdfUpload?.blobId,
                    "pdfStorageProvider" to (pdfUpload?.storageProvider ?: StorageProvider.NONE).value,
                    "pdfChecksum" to pdfUpload?.sha256Checksum,
                    "questions" to questionMaps,
                    "mcqs" to mcqMaps,
                    "explanations" to explanations.trim().take(8000),
                    "publicationStatus" to publicationStatus.value,
                    "uploadStatus" to uploadStatus.value,
                    "uploadedBy" to uid,
                    "uploadedByName" to currentName(),
                    "publishedAt" to if (publicationStatus == PublicationStatus.PUBLISHED) FieldValue.serverTimestamp() else null,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "subject" to subject.displayName,
                    "subjectId" to subject.id,
                    "chapterNumber" to chapterNumber,
                    "chapterName" to trimmedChapter,
                    "chapterId" to chapterId,
                    "title" to trimmedTitle,
                    "questions" to questionMaps,
                    "mcqs" to mcqMaps,
                    "explanations" to explanations.trim().take(8000),
                    "publicationStatus" to publicationStatus.value,
                    "uploadedByName" to currentName(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (publicationStatus == PublicationStatus.PUBLISHED) {
                    updates["publishedAt"] = FieldValue.serverTimestamp()
                }
                if (pdfUpload != null) {
                    updates["pdfUrl"] = pdfUpload.pdfUrl
                    updates["pdfFileName"] = pdfUpload.fileName
                    updates["pdfFileSizeBytes"] = pdfUpload.fileSizeBytes
                    updates["pdfPageCount"] = pdfUpload.pageCount
                    updates["pdfBlobId"] = pdfUpload.blobId
                    updates["pdfStorageProvider"] = pdfUpload.storageProvider.value
                    updates["pdfChecksum"] = pdfUpload.sha256Checksum
                    updates["uploadStatus"] = UploadStatus.UPLOADED.value
                } else if (!keepExistingPdf) {
                    updates["uploadStatus"] = UploadStatus.PENDING.value
                }
                docRef.update(updates).await()
            }

            logAuditEvent(
                action = when {
                    existingId.isNullOrBlank() && pdfUpload != null -> "upload"
                    existingId.isNullOrBlank() -> "create"
                    pdfUpload != null -> "replace"
                    else -> "edit"
                },
                category = "lba",
                documentId = docRef.id,
                documentTitle = trimmedTitle,
                subject = subject.displayName,
                status = "success",
                fileSizeBytes = pdfUpload?.fileSizeBytes ?: 0L
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateLbaStatus(lba: LbaMaterial, status: PublicationStatus): Result<Unit> {
        val path = "lba_materials/${lba.id}"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "publicationStatus" to status.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == PublicationStatus.PUBLISHED) {
                updates["publishedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("lba_materials").document(lba.id).update(updates).await()
            logAuditEvent(
                action = statusToAction(status),
                category = "lba",
                documentId = lba.id,
                documentTitle = lba.title,
                subject = lba.subject,
                status = "success",
                fileSizeBytes = lba.pdfFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLbaMaterial(lba: LbaMaterial): Result<Unit> {
        val path = "lba_materials/${lba.id}"
        return try {
            requireUserId()
            db.collection("lba_materials").document(lba.id).delete().await()
            logAuditEvent(
                action = "delete",
                category = "lba",
                documentId = lba.id,
                documentTitle = lba.title,
                subject = lba.subject,
                status = "success",
                fileSizeBytes = lba.pdfFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Previous Year Question Papers (PYQs)
    // -------------------------------------------------------------------------
    suspend fun savePyqPaper(
        existingId: String?,
        subject: SslcSubject,
        examinationYear: Int,
        examSeries: String,
        medium: String,
        title: String,
        solutionsText: String,
        publicationStatus: PublicationStatus,
        pdfUpload: UploadedPdfResult?,
        answerKeyUpload: UploadedPdfResult?,
        keepExistingPdf: Boolean = false
    ): Result<String> {
        val docRef = if (existingId.isNullOrBlank()) {
            db.collection("previous_year_papers").document()
        } else {
            db.collection("previous_year_papers").document(existingId)
        }
        return try {
            val uid = requireUserId()
            val trimmedTitle = title.trim()
            require(examinationYear in 2000..2035) { "Examination year must be between 2000 and 2035." }
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 200) { "Paper title must be 1–200 characters." }

            if (existingId.isNullOrBlank()) {
                val uploadStatus = if (pdfUpload != null) UploadStatus.UPLOADED else UploadStatus.PENDING
                val payload = mutableMapOf<String, Any?>(
                    "subject" to subject.displayName,
                    "subjectId" to subject.id,
                    "examinationYear" to examinationYear,
                    "examSeries" to examSeries.trim().take(60).ifBlank { "Exam 1 (Annual)" },
                    "medium" to medium,
                    "title" to trimmedTitle,
                    "pdfUrl" to pdfUpload?.pdfUrl,
                    "pdfFileName" to pdfUpload?.fileName,
                    "pdfFileSizeBytes" to (pdfUpload?.fileSizeBytes ?: 0L),
                    "pdfPageCount" to (pdfUpload?.pageCount ?: 0),
                    "pdfBlobId" to pdfUpload?.blobId,
                    "pdfStorageProvider" to (pdfUpload?.storageProvider ?: StorageProvider.NONE).value,
                    "pdfChecksum" to pdfUpload?.sha256Checksum,
                    "answerKeyUrl" to answerKeyUpload?.pdfUrl,
                    "answerKeyFileName" to answerKeyUpload?.fileName,
                    "answerKeyFileSizeBytes" to (answerKeyUpload?.fileSizeBytes ?: 0L),
                    "answerKeyBlobId" to answerKeyUpload?.blobId,
                    "solutionsText" to solutionsText.trim().take(8000),
                    "publicationStatus" to publicationStatus.value,
                    "uploadStatus" to uploadStatus.value,
                    "uploadedBy" to uid,
                    "uploadedByName" to currentName(),
                    "publishedAt" to if (publicationStatus == PublicationStatus.PUBLISHED) FieldValue.serverTimestamp() else null,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "subject" to subject.displayName,
                    "subjectId" to subject.id,
                    "examinationYear" to examinationYear,
                    "examSeries" to examSeries.trim().take(60).ifBlank { "Exam 1 (Annual)" },
                    "medium" to medium,
                    "title" to trimmedTitle,
                    "solutionsText" to solutionsText.trim().take(8000),
                    "publicationStatus" to publicationStatus.value,
                    "uploadedByName" to currentName(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (publicationStatus == PublicationStatus.PUBLISHED) {
                    updates["publishedAt"] = FieldValue.serverTimestamp()
                }
                if (pdfUpload != null) {
                    updates["pdfUrl"] = pdfUpload.pdfUrl
                    updates["pdfFileName"] = pdfUpload.fileName
                    updates["pdfFileSizeBytes"] = pdfUpload.fileSizeBytes
                    updates["pdfPageCount"] = pdfUpload.pageCount
                    updates["pdfBlobId"] = pdfUpload.blobId
                    updates["pdfStorageProvider"] = pdfUpload.storageProvider.value
                    updates["pdfChecksum"] = pdfUpload.sha256Checksum
                    updates["uploadStatus"] = UploadStatus.UPLOADED.value
                } else if (!keepExistingPdf) {
                    updates["uploadStatus"] = UploadStatus.PENDING.value
                }
                if (answerKeyUpload != null) {
                    updates["answerKeyUrl"] = answerKeyUpload.pdfUrl
                    updates["answerKeyFileName"] = answerKeyUpload.fileName
                    updates["answerKeyFileSizeBytes"] = answerKeyUpload.fileSizeBytes
                    updates["answerKeyBlobId"] = answerKeyUpload.blobId
                }
                docRef.update(updates).await()
            }

            logAuditEvent(
                action = when {
                    existingId.isNullOrBlank() && pdfUpload != null -> "upload"
                    existingId.isNullOrBlank() -> "create"
                    pdfUpload != null -> "replace"
                    else -> "edit"
                },
                category = "pyq",
                documentId = docRef.id,
                documentTitle = "$examinationYear $trimmedTitle",
                subject = subject.displayName,
                status = "success",
                fileSizeBytes = (pdfUpload?.fileSizeBytes ?: 0L) + (answerKeyUpload?.fileSizeBytes ?: 0L)
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePyqStatus(pyq: PreviousYearPaper, status: PublicationStatus): Result<Unit> {
        val path = "previous_year_papers/${pyq.id}"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "publicationStatus" to status.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == PublicationStatus.PUBLISHED) {
                updates["publishedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("previous_year_papers").document(pyq.id).update(updates).await()
            logAuditEvent(
                action = statusToAction(status),
                category = "pyq",
                documentId = pyq.id,
                documentTitle = pyq.title,
                subject = pyq.subject,
                status = "success",
                fileSizeBytes = pyq.pdfFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePyqPaper(pyq: PreviousYearPaper): Result<Unit> {
        val path = "previous_year_papers/${pyq.id}"
        return try {
            requireUserId()
            db.collection("previous_year_papers").document(pyq.id).delete().await()
            logAuditEvent(
                action = "delete",
                category = "pyq",
                documentId = pyq.id,
                documentTitle = pyq.title,
                subject = pyq.subject,
                status = "success",
                fileSizeBytes = pyq.pdfFileSizeBytes
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Immutable Upload & Security Audit Logging
    // -------------------------------------------------------------------------
    suspend fun logAuditEvent(
        action: String,
        category: String,
        documentId: String,
        documentTitle: String,
        subject: String,
        status: String,
        fileSizeBytes: Long,
        errorMessage: String? = null
    ) {
        val uid = auth.currentUser?.uid ?: return
        val docRef = db.collection("upload_audit_logs").document()
        try {
            val payload = mutableMapOf<String, Any?>(
                "action" to action,
                "category" to category,
                "documentId" to documentId.take(128),
                "documentTitle" to documentTitle.take(200).ifBlank { "Untitled" },
                "subject" to subject.take(60),
                "status" to status,
                "fileSizeBytes" to fileSizeBytes.coerceIn(0L, 52428800L),
                "errorMessage" to errorMessage?.take(1000),
                "actorUid" to uid,
                "actorEmail" to currentEmail().take(200),
                "actorName" to currentName().take(120),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
        }
    }

    private fun statusToAction(status: PublicationStatus): String = when (status) {
        PublicationStatus.PUBLISHED -> "publish"
        PublicationStatus.DRAFT -> "unpublish"
        PublicationStatus.ARCHIVED -> "archive"
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
