package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PublicationStatus(val value: String, val label: String) {
    DRAFT("draft", "Draft"),
    PUBLISHED("published", "Published"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun fromValue(raw: String?): PublicationStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: DRAFT
    }
}

enum class UploadStatus(val value: String, val label: String) {
    PENDING("pending", "Pending"),
    UPLOADED("uploaded", "Uploaded"),
    FAILED("failed", "Failed");

    companion object {
        fun fromValue(raw: String?): UploadStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class StorageProvider(val value: String, val label: String) {
    FIREBASE_STORAGE("firebase_storage", "Firebase Cloud Storage"),
    FIRESTORE_CHUNKS("firestore_chunks", "Cloud Vault Storage"),
    EXTERNAL_HTTPS("external_https", "HTTPS Cloud URL"),
    NONE("none", "No File");

    companion object {
        fun fromValue(raw: String?): StorageProvider =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class SslcSubject(
    val id: String,
    val displayName: String,
    val code: String,
    val defaultMedium: String,
    val order: Int
) {
    MATHEMATICS("mathematics", "Mathematics", "81E", "English", 1),
    SCIENCE("science", "Science", "83E", "English", 2),
    SOCIAL_SCIENCE("social_science", "Social Science", "85E", "English", 3),
    ENGLISH("english", "English", "31E", "English", 4),
    KANNADA("kannada", "Kannada", "01K", "Kannada", 5),
    HINDI("hindi", "Hindi", "61H", "Hindi", 6);

    companion object {
        fun fromNameOrId(raw: String?): SslcSubject =
            entries.firstOrNull {
                it.displayName.equals(raw, ignoreCase = true) || it.id.equals(raw, ignoreCase = true)
            } ?: MATHEMATICS
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class UploadProgressState(
    val active: Boolean = false,
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val progress: Float = 0f,
    val stageMessage: String = "",
    val errorMessage: String? = null,
    val successMessage: String? = null
)

data class UploadedPdfResult(
    val pdfUrl: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val blobId: String?,
    val storageProvider: StorageProvider,
    val sha256Checksum: String
)

@Keep
@IgnoreExtraProperties
data class AdminProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "Preetam Badiger",
    val role: String = "super_admin",
    val passcodeEnabled: Boolean = false,
    val passcodeHash: String? = null,
    val passcodeSalt: String? = null,
    @ServerTimestamp val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubjectRecord(
    @DocumentId val id: String = "",
    val subjectName: String = "",
    val subjectCode: String = "",
    val medium: String = "English",
    val displayOrder: Int = 1,
    val chapterCount: Int = 0,
    val description: String? = null,
    val publicationStatus: String = PublicationStatus.PUBLISHED.value,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TextbookChapter(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val chapterNumber: Int = 1,
    val chapterName: String = "",
    val part: String = "",
    val description: String? = null,
    val notesPdfUrl: String? = null,
    val notesFileName: String? = null,
    val notesFileSizeBytes: Long = 0L,
    val notesBlobId: String? = null,
    val assignedMcqCount: Int = 0,
    val assignedLbaCount: Int = 0,
    val assignedPyqCount: Int = 0,
    val publicationStatus: String = PublicationStatus.DRAFT.value,
    val uploadedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: PublicationStatus get() = PublicationStatus.fromValue(publicationStatus)
    val hasNotesPdf: Boolean get() = !notesPdfUrl.isNullOrBlank() || !notesBlobId.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class ModelPaper(
    @DocumentId val id: String = "",
    val paperNumber: Int = 1,
    val subject: String = SslcSubject.MATHEMATICS.displayName,
    val subjectId: String = SslcSubject.MATHEMATICS.id,
    val title: String = "",
    val academicYear: String = "2026-27",
    val description: String = "",
    val pdfUrl: String? = null,
    val pdfFileName: String? = null,
    val pdfFileSizeBytes: Long = 0L,
    val pdfPageCount: Int = 0,
    val pdfBlobId: String? = null,
    val pdfStorageProvider: String = StorageProvider.NONE.value,
    val pdfChecksum: String? = null,
    val answerKeyUrl: String? = null,
    val answerKeyFileName: String? = null,
    val answerKeyFileSizeBytes: Long = 0L,
    val answerKeyBlobId: String? = null,
    val answerKeyNotes: String? = null,
    val publicationStatus: String = PublicationStatus.DRAFT.value,
    val uploadStatus: String = UploadStatus.PENDING.value,
    val uploadedBy: String = "",
    val uploadedByName: String = "Preetam Badiger",
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: PublicationStatus get() = PublicationStatus.fromValue(publicationStatus)
    val uploadStatusEnum: UploadStatus get() = UploadStatus.fromValue(uploadStatus)
    val hasPdf: Boolean get() = uploadStatusEnum == UploadStatus.UPLOADED && (!pdfUrl.isNullOrBlank() || !pdfBlobId.isNullOrBlank())
    val hasAnswerKey: Boolean get() = !answerKeyUrl.isNullOrBlank() || !answerKeyBlobId.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class LbaQuestionItem(
    val question: String = "",
    val answer: String = "",
    val marks: Int = 2,
    val explanation: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "question" to question.trim(),
        "answer" to answer.trim(),
        "marks" to marks.coerceIn(1, 20),
        "explanation" to explanation.trim()
    )
}

@Keep
@IgnoreExtraProperties
data class LbaMcqItem(
    val question: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val optionD: String = "",
    val correctOption: String = "A",
    val explanation: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "question" to question.trim(),
        "optionA" to optionA.trim(),
        "optionB" to optionB.trim(),
        "optionC" to optionC.trim(),
        "optionD" to optionD.trim(),
        "correctOption" to correctOption.uppercase().take(1).ifBlank { "A" },
        "explanation" to explanation.trim()
    )
}

@Keep
@IgnoreExtraProperties
data class LbaMaterial(
    @DocumentId val id: String = "",
    val subject: String = SslcSubject.MATHEMATICS.displayName,
    val subjectId: String = SslcSubject.MATHEMATICS.id,
    val chapterNumber: Int = 1,
    val chapterName: String = "",
    val chapterId: String? = null,
    val title: String = "",
    val pdfUrl: String? = null,
    val pdfFileName: String? = null,
    val pdfFileSizeBytes: Long = 0L,
    val pdfPageCount: Int = 0,
    val pdfBlobId: String? = null,
    val pdfStorageProvider: String = StorageProvider.NONE.value,
    val pdfChecksum: String? = null,
    val questions: List<LbaQuestionItem> = emptyList(),
    val mcqs: List<LbaMcqItem> = emptyList(),
    val explanations: String = "",
    val publicationStatus: String = PublicationStatus.DRAFT.value,
    val uploadStatus: String = UploadStatus.PENDING.value,
    val uploadedBy: String = "",
    val uploadedByName: String = "Preetam Badiger",
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: PublicationStatus get() = PublicationStatus.fromValue(publicationStatus)
    val uploadStatusEnum: UploadStatus get() = UploadStatus.fromValue(uploadStatus)
    val hasPdf: Boolean get() = uploadStatusEnum == UploadStatus.UPLOADED && (!pdfUrl.isNullOrBlank() || !pdfBlobId.isNullOrBlank())
}

@Keep
@IgnoreExtraProperties
data class PreviousYearPaper(
    @DocumentId val id: String = "",
    val subject: String = SslcSubject.MATHEMATICS.displayName,
    val subjectId: String = SslcSubject.MATHEMATICS.id,
    val examinationYear: Int = 2026,
    val examSeries: String = "Exam 1 (Annual)",
    val medium: String = "English",
    val title: String = "",
    val pdfUrl: String? = null,
    val pdfFileName: String? = null,
    val pdfFileSizeBytes: Long = 0L,
    val pdfPageCount: Int = 0,
    val pdfBlobId: String? = null,
    val pdfStorageProvider: String = StorageProvider.NONE.value,
    val pdfChecksum: String? = null,
    val answerKeyUrl: String? = null,
    val answerKeyFileName: String? = null,
    val answerKeyFileSizeBytes: Long = 0L,
    val answerKeyBlobId: String? = null,
    val solutionsText: String = "",
    val publicationStatus: String = PublicationStatus.DRAFT.value,
    val uploadStatus: String = UploadStatus.PENDING.value,
    val uploadedBy: String = "",
    val uploadedByName: String = "Preetam Badiger",
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: PublicationStatus get() = PublicationStatus.fromValue(publicationStatus)
    val uploadStatusEnum: UploadStatus get() = UploadStatus.fromValue(uploadStatus)
    val hasPdf: Boolean get() = uploadStatusEnum == UploadStatus.UPLOADED && (!pdfUrl.isNullOrBlank() || !pdfBlobId.isNullOrBlank())
    val hasAnswerKey: Boolean get() = !answerKeyUrl.isNullOrBlank() || !answerKeyBlobId.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class UploadAuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val category: String = "",
    val documentId: String = "",
    val documentTitle: String = "",
    val subject: String = "",
    val status: String = "success",
    val fileSizeBytes: Long = 0L,
    val errorMessage: String? = null,
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorName: String = "Preetam Badiger",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class RecentUploadItem(
    val id: String,
    val title: String,
    val subject: String,
    val categoryLabel: String,
    val fileName: String?,
    val fileSizeBytes: Long,
    val publicationStatus: PublicationStatus,
    val uploadStatus: UploadStatus,
    val updatedAt: Timestamp?,
    val pdfUrl: String?,
    val pdfBlobId: String?
)

data class AdminAnalyticsSummary(
    val totalModelPapers: Int = 0,
    val uploadedModelPapers: Int = 0,
    val totalLbaMaterials: Int = 0,
    val totalPyqPapers: Int = 0,
    val totalChapters: Int = 0,
    val totalSubjects: Int = 6,
    val totalUploadedFiles: Int = 0,
    val totalPublishedDocs: Int = 0,
    val totalDraftDocs: Int = 0,
    val totalArchivedDocs: Int = 0,
    val pendingUploads: Int = 0,
    val failedUploads: Int = 0,
    val totalStorageBytes: Long = 0L,
    val storageQuotaBytes: Long = 500L * 1024L * 1024L,
    val filesBySubject: Map<String, Int> = emptyMap(),
    val recentUploads: List<RecentUploadItem> = emptyList()
)

data class PdfPreviewRequest(
    val title: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val localUriString: String? = null,
    val pdfUrl: String? = null,
    val blobId: String? = null
)
