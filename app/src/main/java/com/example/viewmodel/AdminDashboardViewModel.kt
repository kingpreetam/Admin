package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CloudPdfStorageService
import com.example.data.firebase.PasscodeCrypto
import com.example.data.firebase.SUPER_ADMIN_EMAIL
import com.example.data.firebase.SslcAdminRepository
import com.example.data.model.AdminAnalyticsSummary
import com.example.data.model.AdminProfile
import com.example.data.model.LbaMaterial
import com.example.data.model.LbaMcqItem
import com.example.data.model.LbaQuestionItem
import com.example.data.model.ModelPaper
import com.example.data.model.PdfPreviewRequest
import com.example.data.model.PreviousYearPaper
import com.example.data.model.PublicationStatus
import com.example.data.model.RecentUploadItem
import com.example.data.model.SslcSubject
import com.example.data.model.SubjectRecord
import com.example.data.model.TextbookChapter
import com.example.data.model.UiState
import com.example.data.model.UploadAuditLog
import com.example.data.model.UploadProgressState
import com.example.data.model.UploadStatus
import com.example.data.model.UploadedPdfResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AdminAccessState {
    CHECKING, AUTHORIZED, DENIED, ERROR
}

class AdminDashboardViewModel(
    private val repository: SslcAdminRepository,
    val storageService: CloudPdfStorageService,
    private val currentUserId: String,
    private val currentUserEmail: String?,
    private val currentUserEmailVerified: Boolean
) : ViewModel() {

    private val isSuperAdmin: Boolean =
        currentUserEmail.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && currentUserEmailVerified

    private val _accessState = MutableStateFlow(AdminAccessState.CHECKING)
    val accessState: StateFlow<AdminAccessState> = _accessState.asStateFlow()

    private val _accessError = MutableStateFlow<String?>(null)
    val accessError: StateFlow<String?> = _accessError.asStateFlow()

    private val _adminProfile = MutableStateFlow<AdminProfile?>(null)
    val adminProfile: StateFlow<AdminProfile?> = _adminProfile.asStateFlow()

    private val _consoleLocked = MutableStateFlow(false)
    val consoleLocked: StateFlow<Boolean> = _consoleLocked.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _activePreview = MutableStateFlow<PdfPreviewRequest?>(null)
    val activePreview: StateFlow<PdfPreviewRequest?> = _activePreview.asStateFlow()

    val subjectsState: StateFlow<UiState<List<SubjectRecord>>> =
        repository.observeSubjects(currentUserId, isSuperAdmin)
            .asUiState("Failed to load subjects")

    val modelPapersState: StateFlow<UiState<List<ModelPaper>>> =
        repository.observeModelPapers(currentUserId, isSuperAdmin)
            .asUiState("Failed to load model papers")

    val lbaMaterialsState: StateFlow<UiState<List<LbaMaterial>>> =
        repository.observeLbaMaterials(currentUserId, isSuperAdmin)
            .asUiState("Failed to load LBA materials")

    val pyqPapersState: StateFlow<UiState<List<PreviousYearPaper>>> =
        repository.observePyqPapers(currentUserId, isSuperAdmin)
            .asUiState("Failed to load previous year papers")

    val chaptersState: StateFlow<UiState<List<TextbookChapter>>> =
        repository.observeTextbookChapters(currentUserId, isSuperAdmin)
            .asUiState("Failed to load textbook chapters")

    val auditLogsState: StateFlow<UiState<List<UploadAuditLog>>> =
        repository.observeAuditLogs(currentUserId, isSuperAdmin)
            .asUiState("Failed to load audit logs")

    val analyticsSummary: StateFlow<AdminAnalyticsSummary> = combine(
        modelPapersState,
        lbaMaterialsState,
        pyqPapersState,
        chaptersState,
        auditLogsState
    ) { mpState, lbaState, pyqState, chState, logState ->
        val mps = (mpState as? UiState.Success)?.data.orEmpty()
        val lbas = (lbaState as? UiState.Success)?.data.orEmpty()
        val pyqs = (pyqState as? UiState.Success)?.data.orEmpty()
        val chapters = (chState as? UiState.Success)?.data.orEmpty()
        val logs = (logState as? UiState.Success)?.data.orEmpty()

        val published = mps.count { it.statusEnum == PublicationStatus.PUBLISHED } +
            lbas.count { it.statusEnum == PublicationStatus.PUBLISHED } +
            pyqs.count { it.statusEnum == PublicationStatus.PUBLISHED }

        val drafts = mps.count { it.statusEnum == PublicationStatus.DRAFT } +
            lbas.count { it.statusEnum == PublicationStatus.DRAFT } +
            pyqs.count { it.statusEnum == PublicationStatus.DRAFT }

        val archived = mps.count { it.statusEnum == PublicationStatus.ARCHIVED } +
            lbas.count { it.statusEnum == PublicationStatus.ARCHIVED } +
            pyqs.count { it.statusEnum == PublicationStatus.ARCHIVED }

        val uploadedFiles = mps.count { it.hasPdf } +
            mps.count { it.hasAnswerKey } +
            lbas.count { it.hasPdf } +
            pyqs.count { it.hasPdf } +
            pyqs.count { it.hasAnswerKey } +
            chapters.count { it.hasNotesPdf }

        val pendingUploads = mps.count { !it.hasPdf } +
            lbas.count { !it.hasPdf } +
            pyqs.count { !it.hasPdf }

        val failedUploads = logs.count { it.status == "failed" || it.action == "upload_failed" }

        val totalStorageBytes = mps.sumOf { it.pdfFileSizeBytes + it.answerKeyFileSizeBytes } +
            lbas.sumOf { it.pdfFileSizeBytes } +
            pyqs.sumOf { it.pdfFileSizeBytes + it.answerKeyFileSizeBytes } +
            chapters.sumOf { it.notesFileSizeBytes }

        val bySubject = linkedMapOf<String, Int>()
        SslcSubject.entries.forEach { subj ->
            val count = mps.count { it.subject == subj.displayName } +
                lbas.count { it.subject == subj.displayName } +
                pyqs.count { it.subject == subj.displayName }
            bySubject[subj.displayName] = count
        }

        val recent = buildList {
            mps.forEach {
                add(
                    RecentUploadItem(
                        id = it.id,
                        title = "Paper #${it.paperNumber}: ${it.title}",
                        subject = it.subject,
                        categoryLabel = "Model Paper",
                        fileName = it.pdfFileName,
                        fileSizeBytes = it.pdfFileSizeBytes,
                        publicationStatus = it.statusEnum,
                        uploadStatus = it.uploadStatusEnum,
                        updatedAt = it.updatedAt ?: it.createdAt,
                        pdfUrl = it.pdfUrl,
                        pdfBlobId = it.pdfBlobId
                    )
                )
            }
            lbas.forEach {
                add(
                    RecentUploadItem(
                        id = it.id,
                        title = "Ch ${it.chapterNumber}: ${it.title}",
                        subject = it.subject,
                        categoryLabel = "LBA Material",
                        fileName = it.pdfFileName,
                        fileSizeBytes = it.pdfFileSizeBytes,
                        publicationStatus = it.statusEnum,
                        uploadStatus = it.uploadStatusEnum,
                        updatedAt = it.updatedAt ?: it.createdAt,
                        pdfUrl = it.pdfUrl,
                        pdfBlobId = it.pdfBlobId
                    )
                )
            }
            pyqs.forEach {
                add(
                    RecentUploadItem(
                        id = it.id,
                        title = "${it.examinationYear} • ${it.title}",
                        subject = it.subject,
                        categoryLabel = "PYQ Paper",
                        fileName = it.pdfFileName,
                        fileSizeBytes = it.pdfFileSizeBytes,
                        publicationStatus = it.statusEnum,
                        uploadStatus = it.uploadStatusEnum,
                        updatedAt = it.updatedAt ?: it.createdAt,
                        pdfUrl = it.pdfUrl,
                        pdfBlobId = it.pdfBlobId
                    )
                )
            }
        }.sortedByDescending { it.updatedAt?.seconds ?: 0L }.take(12)

        AdminAnalyticsSummary(
            totalModelPapers = mps.size,
            uploadedModelPapers = mps.count { it.hasPdf },
            totalLbaMaterials = lbas.size,
            totalPyqPapers = pyqs.size,
            totalChapters = chapters.size,
            totalSubjects = 6,
            totalUploadedFiles = uploadedFiles,
            totalPublishedDocs = published,
            totalDraftDocs = drafts,
            totalArchivedDocs = archived,
            pendingUploads = pendingUploads,
            failedUploads = failedUploads,
            totalStorageBytes = totalStorageBytes,
            filesBySubject = bySubject,
            recentUploads = recent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AdminAnalyticsSummary()
    )

    init {
        verifyAndBootstrapAdmin()
    }

    private fun verifyAndBootstrapAdmin() {
        viewModelScope.launch {
            _accessState.value = AdminAccessState.CHECKING
            val result = repository.checkAdminAccess(currentUserId, currentUserEmail, currentUserEmailVerified)
            result.fold(
                onSuccess = { profile ->
                    if (profile != null) {
                        _adminProfile.value = profile
                        _consoleLocked.value = profile.passcodeEnabled
                        _accessState.value = AdminAccessState.AUTHORIZED
                        repository.ensureSubjectsSeeded()
                        observeProfileUpdates()
                    } else {
                        _accessState.value = AdminAccessState.DENIED
                    }
                },
                onFailure = { error ->
                    _accessError.value = error.localizedMessage ?: "Failed to verify administrator access."
                    _accessState.value = AdminAccessState.ERROR
                }
            )
        }
    }

    private fun observeProfileUpdates() {
        viewModelScope.launch {
            repository.observeAdminProfile(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Profile observer error: ${e.message}")
                }
                .collect { profile ->
                    if (profile != null) {
                        _adminProfile.value = profile
                    }
                }
        }
    }

    fun retryAdminCheck() = verifyAndBootstrapAdmin()

    fun unlockConsole(passcode: String): Boolean {
        val profile = _adminProfile.value ?: return false
        val ok = PasscodeCrypto.verifyPasscode(passcode, profile.passcodeSalt, profile.passcodeHash)
        if (ok) {
            _consoleLocked.value = false
        }
        return ok
    }

    fun lockConsoleNow() {
        if (_adminProfile.value?.passcodeEnabled == true) {
            _consoleLocked.value = true
        }
    }

    fun updateConsolePasscode(
        currentPasscode: String?,
        newPasscode: String?,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val profile = _adminProfile.value
            if (profile?.passcodeEnabled == true) {
                val valid = PasscodeCrypto.verifyPasscode(
                    currentPasscode.orEmpty(),
                    profile.passcodeSalt,
                    profile.passcodeHash
                )
                if (!valid) {
                    onResult(Result.failure(IllegalArgumentException("Current console passcode is incorrect.")))
                    return@launch
                }
            }

            if (newPasscode.isNullOrBlank()) {
                val res = repository.updateAdminPasscode(currentUserId, false, null, null)
                res.fold(
                    onSuccess = {
                        _bannerMessage.value = "Secondary console lock disabled."
                        onResult(Result.success("Console passcode removed."))
                    },
                    onFailure = { onResult(Result.failure(it)) }
                )
            } else {
                if (newPasscode.length < 4 || newPasscode.length > 24) {
                    onResult(Result.failure(IllegalArgumentException("Passcode must be 4–24 characters.")))
                    return@launch
                }
                val salt = PasscodeCrypto.generateSalt()
                val hash = PasscodeCrypto.hashPasscode(newPasscode, salt)
                val res = repository.updateAdminPasscode(currentUserId, true, hash, salt)
                res.fold(
                    onSuccess = {
                        _bannerMessage.value = "Console lock passcode updated securely."
                        onResult(Result.success("Console passcode saved."))
                    },
                    onFailure = { onResult(Result.failure(it)) }
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Model Question Papers (1-24) Actions
    // -------------------------------------------------------------------------
    fun saveModelPaper(
        existing: ModelPaper?,
        paperNumber: Int,
        subject: SslcSubject,
        title: String,
        academicYear: String,
        description: String,
        answerKeyNotes: String,
        publicationStatus: PublicationStatus,
        pickedPdfUri: Uri?,
        pickedAnswerKeyUri: Uri?,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            var uploadedPdf: UploadedPdfResult? = null
            var uploadedKey: UploadedPdfResult? = null

            if (pickedPdfUri != null) {
                val res = uploadValidatedPdf(pickedPdfUri, "model_paper", subject.id, subject.displayName, title, publicationStatus)
                if (res.isFailure) {
                    onComplete(Result.failure(res.exceptionOrNull() ?: Exception("PDF upload failed.")))
                    return@launch
                }
                uploadedPdf = res.getOrThrow()
            }

            if (pickedAnswerKeyUri != null) {
                val res = uploadValidatedPdf(pickedAnswerKeyUri, "answer_key", subject.id, subject.displayName, "$title (Answer Key)", publicationStatus)
                if (res.isFailure) {
                    onComplete(Result.failure(res.exceptionOrNull() ?: Exception("Answer key upload failed.")))
                    return@launch
                }
                uploadedKey = res.getOrThrow()
            }

            val saveRes = repository.saveModelPaper(
                existingId = existing?.id,
                paperNumber = paperNumber,
                subject = subject,
                title = title,
                academicYear = academicYear,
                description = description,
                answerKeyNotes = answerKeyNotes,
                publicationStatus = publicationStatus,
                pdfUpload = uploadedPdf,
                answerKeyUpload = uploadedKey,
                keepExistingPdf = existing?.hasPdf == true
            )

            saveRes.fold(
                onSuccess = {
                    // Clean up old replaced files only after metadata write succeeds
                    if (uploadedPdf != null && existing != null) {
                        storageService.deleteStoredPdf(existing.pdfUrl, existing.pdfBlobId)
                    }
                    if (uploadedKey != null && existing != null) {
                        storageService.deleteStoredPdf(existing.answerKeyUrl, existing.answerKeyBlobId)
                    }
                    if (existing != null && uploadedPdf == null) {
                        storageService.syncBlobPublicationStatus(existing.pdfBlobId, publicationStatus)
                        storageService.syncBlobPublicationStatus(existing.answerKeyBlobId, publicationStatus)
                    }
                    _bannerMessage.value = if (publicationStatus == PublicationStatus.PUBLISHED) {
                        "Model Paper #$paperNumber published to Student App."
                    } else {
                        "Model Paper #$paperNumber saved as ${publicationStatus.label}."
                    }
                    onComplete(Result.success(Unit))
                },
                onFailure = { error ->
                    _bannerMessage.value = error.localizedMessage ?: "Failed to save Model Paper."
                    onComplete(Result.failure(error))
                }
            )
        }
    }

    fun changeModelPaperStatus(paper: ModelPaper, status: PublicationStatus) {
        viewModelScope.launch {
            if (status == PublicationStatus.PUBLISHED && !paper.hasPdf) {
                _bannerMessage.value = "Upload and verify the PDF file before publishing Model Paper #${paper.paperNumber}."
                return@launch
            }
            val res = repository.updateModelPaperStatus(paper, status)
            res.fold(
                onSuccess = {
                    storageService.syncBlobPublicationStatus(paper.pdfBlobId, status)
                    storageService.syncBlobPublicationStatus(paper.answerKeyBlobId, status)
                    _bannerMessage.value = "Model Paper #${paper.paperNumber} marked ${status.label}."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Status update failed." }
            )
        }
    }

    fun deleteModelPaper(paper: ModelPaper) {
        viewModelScope.launch {
            val res = repository.deleteModelPaper(paper)
            res.fold(
                onSuccess = {
                    storageService.deleteStoredPdf(paper.pdfUrl, paper.pdfBlobId)
                    storageService.deleteStoredPdf(paper.answerKeyUrl, paper.answerKeyBlobId)
                    _bannerMessage.value = "Deleted Model Paper #${paper.paperNumber}."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Delete failed." }
            )
        }
    }

    // -------------------------------------------------------------------------
    // LBA Materials Actions
    // -------------------------------------------------------------------------
    fun saveLbaMaterial(
        existing: LbaMaterial?,
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        chapterId: String?,
        title: String,
        questions: List<LbaQuestionItem>,
        mcqs: List<LbaMcqItem>,
        explanations: String,
        publicationStatus: PublicationStatus,
        pickedPdfUri: Uri?,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            var uploadedPdf: UploadedPdfResult? = null
            if (pickedPdfUri != null) {
                val res = uploadValidatedPdf(pickedPdfUri, "lba", subject.id, subject.displayName, title, publicationStatus)
                if (res.isFailure) {
                    onComplete(Result.failure(res.exceptionOrNull() ?: Exception("LBA PDF upload failed.")))
                    return@launch
                }
                uploadedPdf = res.getOrThrow()
            }

            val saveRes = repository.saveLbaMaterial(
                existingId = existing?.id,
                subject = subject,
                chapterNumber = chapterNumber,
                chapterName = chapterName,
                chapterId = chapterId,
                title = title,
                questions = questions,
                mcqs = mcqs,
                explanations = explanations,
                publicationStatus = publicationStatus,
                pdfUpload = uploadedPdf,
                keepExistingPdf = existing?.hasPdf == true
            )

            saveRes.fold(
                onSuccess = {
                    if (uploadedPdf != null && existing != null) {
                        storageService.deleteStoredPdf(existing.pdfUrl, existing.pdfBlobId)
                    } else if (existing != null) {
                        storageService.syncBlobPublicationStatus(existing.pdfBlobId, publicationStatus)
                    }
                    _bannerMessage.value = if (publicationStatus == PublicationStatus.PUBLISHED) {
                        "LBA material published to Student App."
                    } else {
                        "LBA material saved as ${publicationStatus.label}."
                    }
                    onComplete(Result.success(Unit))
                },
                onFailure = { error ->
                    _bannerMessage.value = error.localizedMessage ?: "Failed to save LBA material."
                    onComplete(Result.failure(error))
                }
            )
        }
    }

    fun changeLbaStatus(lba: LbaMaterial, status: PublicationStatus) {
        viewModelScope.launch {
            val res = repository.updateLbaStatus(lba, status)
            res.fold(
                onSuccess = {
                    storageService.syncBlobPublicationStatus(lba.pdfBlobId, status)
                    _bannerMessage.value = "${lba.title} marked ${status.label}."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Status update failed." }
            )
        }
    }

    fun deleteLbaMaterial(lba: LbaMaterial) {
        viewModelScope.launch {
            val res = repository.deleteLbaMaterial(lba)
            res.fold(
                onSuccess = {
                    storageService.deleteStoredPdf(lba.pdfUrl, lba.pdfBlobId)
                    _bannerMessage.value = "Deleted LBA material."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Delete failed." }
            )
        }
    }

    // -------------------------------------------------------------------------
    // Previous Year Question Papers (PYQs) Actions
    // -------------------------------------------------------------------------
    fun savePyqPaper(
        existing: PreviousYearPaper?,
        subject: SslcSubject,
        examinationYear: Int,
        examSeries: String,
        medium: String,
        title: String,
        solutionsText: String,
        publicationStatus: PublicationStatus,
        pickedPdfUri: Uri?,
        pickedAnswerKeyUri: Uri?,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            var uploadedPdf: UploadedPdfResult? = null
            var uploadedKey: UploadedPdfResult? = null

            if (pickedPdfUri != null) {
                val res = uploadValidatedPdf(pickedPdfUri, "pyq", subject.id, subject.displayName, title, publicationStatus)
                if (res.isFailure) {
                    onComplete(Result.failure(res.exceptionOrNull() ?: Exception("PYQ PDF upload failed.")))
                    return@launch
                }
                uploadedPdf = res.getOrThrow()
            }

            if (pickedAnswerKeyUri != null) {
                val res = uploadValidatedPdf(pickedAnswerKeyUri, "answer_key", subject.id, subject.displayName, "$title (Answer Key)", publicationStatus)
                if (res.isFailure) {
                    onComplete(Result.failure(res.exceptionOrNull() ?: Exception("Answer key upload failed.")))
                    return@launch
                }
                uploadedKey = res.getOrThrow()
            }

            val saveRes = repository.savePyqPaper(
                existingId = existing?.id,
                subject = subject,
                examinationYear = examinationYear,
                examSeries = examSeries,
                medium = medium,
                title = title,
                solutionsText = solutionsText,
                publicationStatus = publicationStatus,
                pdfUpload = uploadedPdf,
                answerKeyUpload = uploadedKey,
                keepExistingPdf = existing?.hasPdf == true
            )

            saveRes.fold(
                onSuccess = {
                    if (uploadedPdf != null && existing != null) {
                        storageService.deleteStoredPdf(existing.pdfUrl, existing.pdfBlobId)
                    }
                    if (uploadedKey != null && existing != null) {
                        storageService.deleteStoredPdf(existing.answerKeyUrl, existing.answerKeyBlobId)
                    }
                    if (existing != null && uploadedPdf == null) {
                        storageService.syncBlobPublicationStatus(existing.pdfBlobId, publicationStatus)
                        storageService.syncBlobPublicationStatus(existing.answerKeyBlobId, publicationStatus)
                    }
                    _bannerMessage.value = if (publicationStatus == PublicationStatus.PUBLISHED) {
                        "$examinationYear PYQ published to Student App."
                    } else {
                        "$examinationYear PYQ saved as ${publicationStatus.label}."
                    }
                    onComplete(Result.success(Unit))
                },
                onFailure = { error ->
                    _bannerMessage.value = error.localizedMessage ?: "Failed to save PYQ."
                    onComplete(Result.failure(error))
                }
            )
        }
    }

    fun changePyqStatus(pyq: PreviousYearPaper, status: PublicationStatus) {
        viewModelScope.launch {
            if (status == PublicationStatus.PUBLISHED && !pyq.hasPdf) {
                _bannerMessage.value = "Upload and verify the PDF file before publishing this PYQ."
                return@launch
            }
            val res = repository.updatePyqStatus(pyq, status)
            res.fold(
                onSuccess = {
                    storageService.syncBlobPublicationStatus(pyq.pdfBlobId, status)
                    storageService.syncBlobPublicationStatus(pyq.answerKeyBlobId, status)
                    _bannerMessage.value = "${pyq.title} marked ${status.label}."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Status update failed." }
            )
        }
    }

    fun deletePyqPaper(pyq: PreviousYearPaper) {
        viewModelScope.launch {
            val res = repository.deletePyqPaper(pyq)
            res.fold(
                onSuccess = {
                    storageService.deleteStoredPdf(pyq.pdfUrl, pyq.pdfBlobId)
                    storageService.deleteStoredPdf(pyq.answerKeyUrl, pyq.answerKeyBlobId)
                    _bannerMessage.value = "Deleted PYQ paper."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Delete failed." }
            )
        }
    }

    // -------------------------------------------------------------------------
    // Textbook Chapters Actions
    // -------------------------------------------------------------------------
    fun importVerifiedSyllabus(subject: SslcSubject? = null) {
        viewModelScope.launch {
            val res = repository.importVerifiedSslcChapters(subject)
            res.fold(
                onSuccess = { count ->
                    _bannerMessage.value = if (count > 0) {
                        "Imported $count verified Karnataka SSLC 2026–27 chapters."
                    } else {
                        "All verified chapters for this subject are already present."
                    }
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Import failed." }
            )
        }
    }

    fun saveTextbookChapter(
        existing: TextbookChapter?,
        subject: SslcSubject,
        chapterNumber: Int,
        chapterName: String,
        part: String,
        description: String,
        assignedMcqCount: Int,
        assignedLbaCount: Int,
        assignedPyqCount: Int,
        publicationStatus: PublicationStatus,
        pickedNotesUri: Uri?,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            var uploadedNotes: UploadedPdfResult? = null
            if (pickedNotesUri != null) {
                val res = uploadValidatedPdf(pickedNotesUri, "chapter_notes", subject.id, subject.displayName, chapterName, publicationStatus)
                if (res.isFailure) {
                    onComplete(Result.failure(res.exceptionOrNull() ?: Exception("Chapter notes upload failed.")))
                    return@launch
                }
                uploadedNotes = res.getOrThrow()
            }

            val saveRes = repository.saveTextbookChapter(
                existingId = existing?.id,
                subject = subject,
                chapterNumber = chapterNumber,
                chapterName = chapterName,
                part = part,
                description = description,
                assignedMcqCount = assignedMcqCount,
                assignedLbaCount = assignedLbaCount,
                assignedPyqCount = assignedPyqCount,
                publicationStatus = publicationStatus,
                notesUpload = uploadedNotes
            )

            saveRes.fold(
                onSuccess = {
                    if (uploadedNotes != null && existing != null) {
                        storageService.deleteStoredPdf(existing.notesPdfUrl, existing.notesBlobId)
                    } else if (existing != null) {
                        storageService.syncBlobPublicationStatus(existing.notesBlobId, publicationStatus)
                    }
                    _bannerMessage.value = "Chapter $chapterNumber saved."
                    onComplete(Result.success(Unit))
                },
                onFailure = {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to save chapter."
                    onComplete(Result.failure(it))
                }
            )
        }
    }

    fun moveChapter(chapter: TextbookChapter, subjectChapters: List<TextbookChapter>, moveUp: Boolean) {
        val sorted = subjectChapters.sortedBy { it.chapterNumber }
        val idx = sorted.indexOfFirst { it.id == chapter.id }
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (idx < 0 || targetIdx !in sorted.indices) return
        viewModelScope.launch {
            repository.swapChapterOrder(sorted[idx], sorted[targetIdx])
        }
    }

    fun changeChapterStatus(chapter: TextbookChapter, status: PublicationStatus) {
        viewModelScope.launch {
            val res = repository.updateChapterStatus(chapter, status)
            res.fold(
                onSuccess = {
                    storageService.syncBlobPublicationStatus(chapter.notesBlobId, status)
                    _bannerMessage.value = "Chapter ${chapter.chapterNumber} marked ${status.label}."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Failed to update chapter." }
            )
        }
    }

    fun deleteChapter(chapter: TextbookChapter) {
        viewModelScope.launch {
            val res = repository.deleteChapter(chapter)
            res.fold(
                onSuccess = {
                    storageService.deleteStoredPdf(chapter.notesPdfUrl, chapter.notesBlobId)
                    _bannerMessage.value = "Deleted chapter ${chapter.chapterName}."
                },
                onFailure = { _bannerMessage.value = it.localizedMessage ?: "Failed to delete chapter." }
            )
        }
    }

    // -------------------------------------------------------------------------
    // Shared PDF Upload & Preview Helpers
    // -------------------------------------------------------------------------
    private suspend fun uploadValidatedPdf(
        uri: Uri,
        category: String,
        subjectId: String,
        subjectName: String,
        docTitle: String,
        status: PublicationStatus
    ): Result<UploadedPdfResult> {
        _uploadProgress.value = UploadProgressState(
            active = true,
            progress = 0.05f,
            stageMessage = "Validating PDF signature & page structure..."
        )
        val auditCategory = when (category) {
            "model_paper", "lba", "pyq", "chapter" -> category
            "chapter_notes" -> "chapter"
            else -> "model_paper"
        }

        val inspectRes = storageService.inspectAndValidatePdf(uri)
        if (inspectRes.isFailure) {
            val msg = inspectRes.exceptionOrNull()?.localizedMessage ?: "Invalid PDF file."
            _uploadProgress.value = UploadProgressState(active = false, errorMessage = msg)
            repository.logAuditEvent(
                action = "upload_failed",
                category = auditCategory,
                documentId = "validation_error",
                documentTitle = docTitle.ifBlank { "PDF Upload" },
                subject = subjectName,
                status = "failed",
                fileSizeBytes = 0L,
                errorMessage = msg
            )
            return Result.failure(inspectRes.exceptionOrNull() ?: IllegalArgumentException(msg))
        }

        val inspected = inspectRes.getOrThrow()
        _uploadProgress.value = UploadProgressState(
            active = true,
            fileName = inspected.fileName,
            fileSizeBytes = inspected.fileSizeBytes,
            progress = 0.1f,
            stageMessage = "Uploading ${inspected.fileName}..."
        )

        val uploadRes = storageService.uploadPdf(
            inspected = inspected,
            category = category,
            subjectId = subjectId,
            publicationStatus = status
        ) { pct, stage ->
            _uploadProgress.value = _uploadProgress.value.copy(
                active = true,
                progress = pct,
                stageMessage = stage
            )
        }

        return uploadRes.fold(
            onSuccess = { uploaded ->
                _uploadProgress.value = UploadProgressState(
                    active = false,
                    fileName = uploaded.fileName,
                    fileSizeBytes = uploaded.fileSizeBytes,
                    progress = 1f,
                    successMessage = "Uploaded ${uploaded.fileName} (${uploaded.pageCount} pages)"
                )
                Result.success(uploaded)
            },
            onFailure = { error ->
                val msg = error.localizedMessage ?: "Cloud upload failed."
                _uploadProgress.value = UploadProgressState(
                    active = false,
                    fileName = inspected.fileName,
                    fileSizeBytes = inspected.fileSizeBytes,
                    errorMessage = msg
                )
                repository.logAuditEvent(
                    action = "upload_failed",
                    category = auditCategory,
                    documentId = "upload_error",
                    documentTitle = docTitle.ifBlank { inspected.fileName },
                    subject = subjectName,
                    status = "failed",
                    fileSizeBytes = inspected.fileSizeBytes,
                    errorMessage = msg
                )
                Result.failure(error)
            }
        )
    }

    fun openPdfPreview(request: PdfPreviewRequest) {
        _activePreview.value = request
    }

    fun closePdfPreview() {
        _activePreview.value = null
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun clearUploadProgress() {
        _uploadProgress.value = UploadProgressState()
    }

    // Two-tier Kotlin Flow error unwrapping protecting Compose collectors from cancellation/stream crashes
    private fun <T> Flow<T>.asUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    companion object {
        private const val TAG = "AdminDashboardVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
