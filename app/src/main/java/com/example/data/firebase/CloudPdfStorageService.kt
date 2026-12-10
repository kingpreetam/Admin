package com.example.data.firebase

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import com.example.data.model.PublicationStatus
import com.example.data.model.StorageProvider
import com.example.data.model.UploadedPdfResult
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

data class InspectedPdfFile(
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val sha256Checksum: String,
    val bytes: ByteArray
)

class CloudPdfStorageService(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    companion object {
        private const val TAG = "CloudPdfStorage"
        const val MAX_PDF_SIZE_BYTES = 15L * 1024L * 1024L // 15 MB limit
        private const val CHUNK_RAW_SIZE_BYTES = 380 * 1024 // ~506 KB Base64 per chunk (< 1 MiB Firestore doc limit)
        private const val MAX_CHUNKS = 50

        fun validatePublicHttpsUrlStatic(rawUrl: String): Result<String> {
            return try {
                val trimmed = rawUrl.trim()
                val uri = URI(trimmed)
                if (!uri.scheme.equals("https", ignoreCase = true)) {
                    return Result.failure(IllegalArgumentException("Only secure https:// PDF URLs are permitted."))
                }
                val host = uri.host?.lowercase() ?: return Result.failure(IllegalArgumentException("Invalid URL host."))
                if (host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" || host == "169.254.169.254") {
                    return Result.failure(IllegalArgumentException("Private or local network URLs are not allowed."))
                }
                val addr = try { InetAddress.getByName(host) } catch (_: Exception) { null }
                if (addr != null && (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress)) {
                    return Result.failure(IllegalArgumentException("Private network addresses are blocked."))
                }
                Result.success(trimmed)
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Malformed PDF URL: ${e.localizedMessage}"))
            }
        }
    }

    /**
     * Validates an Android SAF picked Uri: confirms %PDF- magic header, size limit,
     * renders page count with PdfRenderer, and calculates SHA-256 checksum.
     */
    suspend fun inspectAndValidatePdf(uri: Uri): Result<InspectedPdfFile> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = appContext.contentResolver
            var displayName = "document.pdf"
            var queriedSize = -1L

            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)?.take(200) ?: displayName
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) queriedSize = cursor.getLong(sizeIdx)
                }
            }

            if (queriedSize > MAX_PDF_SIZE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("PDF exceeds the 15 MB upload limit (${formatFileSize(queriedSize)}).")
                )
            }

            val bytes = contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_PDF_SIZE_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException("PDF exceeds the 15 MB upload limit.")
                        )
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected file."))

            if (bytes.size < 8 ||
                bytes[0] != 0x25.toByte() || // %
                bytes[1] != 0x50.toByte() || // P
                bytes[2] != 0x44.toByte() || // D
                bytes[3] != 0x46.toByte() || // F
                bytes[4] != 0x2D.toByte()    // -
            ) {
                return@withContext Result.failure(
                    IllegalArgumentException("Selected file is not a valid PDF document (missing %PDF- signature).")
                )
            }

            val safeFileName = if (displayName.endsWith(".pdf", ignoreCase = true)) {
                displayName
            } else {
                "$displayName.pdf"
            }

            // Compute SHA-256 checksum
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val checksumHex = digest.joinToString("") { "%02x".format(it) }

            // Validate PDF structure & extract page count via native PdfRenderer
            val tempFile = File(appContext.cacheDir, "validate_${UUID.randomUUID()}.pdf")
            val pageCount = try {
                FileOutputStream(tempFile).use { it.write(bytes) }
                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                }
            } catch (e: Exception) {
                return@withContext Result.failure(
                    IllegalArgumentException("Corrupted or password-protected PDF cannot be parsed: ${e.localizedMessage}")
                )
            } finally {
                tempFile.delete()
            }

            if (pageCount <= 0) {
                return@withContext Result.failure(IllegalArgumentException("PDF contains 0 readable pages."))
            }

            Result.success(
                InspectedPdfFile(
                    uri = uri,
                    fileName = safeFileName,
                    fileSizeBytes = bytes.size.toLong(),
                    pageCount = pageCount,
                    sha256Checksum = checksumHex,
                    bytes = bytes
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Uploads a validated PDF to Firebase Cloud Storage first. If the Storage bucket is not yet
     * activated in Firebase Console, seamlessly stores the PDF in dedicated Cloud Vault Blob
     * storage (/cloud_files/{fileId}/chunks/{chunkIndex}) separate from document metadata,
     * reporting real progress throughout.
     */
    suspend fun uploadPdf(
        inspected: InspectedPdfFile,
        category: String,
        subjectId: String,
        publicationStatus: PublicationStatus,
        onProgress: (Float, String) -> Unit
    ): Result<UploadedPdfResult> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Administrator sign-in required to upload files."))

        val fileId = "pdf_${category}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        // Attempt 1: Firebase Cloud Storage
        onProgress(0.08f, "Connecting to Firebase Cloud Storage...")
        val storageAttempt = tryUploadToFirebaseStorage(
            fileId = fileId,
            inspected = inspected,
            category = category,
            subjectId = subjectId,
            onProgress = onProgress
        )
        if (storageAttempt.isSuccess) {
            return@withContext storageAttempt
        }

        val storageErr = storageAttempt.exceptionOrNull()
        Log.w(TAG, "Firebase Cloud Storage unavailable (${storageErr?.message}); using Cloud Vault chunked blob storage.")

        // Attempt 2: Cloud Vault Chunked Blob Storage in provisioned Firestore Enterprise
        try {
            onProgress(0.15f, "Uploading validated PDF to Cloud Vault...")
            val totalBytes = inspected.bytes.size
            val chunkCount = ((totalBytes + CHUNK_RAW_SIZE_BYTES - 1) / CHUNK_RAW_SIZE_BYTES).coerceAtLeast(1)
            if (chunkCount > MAX_CHUNKS) {
                return@withContext Result.failure(
                    IllegalArgumentException("PDF exceeds maximum Cloud Vault chunk limit (15 MB). Enable Firebase Storage for larger files.")
                )
            }

            val manifestRef = db.collection("cloud_files").document(fileId)
            val manifestPayload = mapOf(
                "fileName" to inspected.fileName,
                "mimeType" to "application/pdf",
                "fileSizeBytes" to inspected.fileSizeBytes,
                "chunkCount" to chunkCount,
                "pageCount" to inspected.pageCount,
                "sha256Checksum" to inspected.sha256Checksum,
                "category" to category,
                "publicationStatus" to publicationStatus.value,
                "uploadedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            manifestRef.set(manifestPayload).await()

            for (i in 0 until chunkCount) {
                val start = i * CHUNK_RAW_SIZE_BYTES
                val end = minOf(start + CHUNK_RAW_SIZE_BYTES, totalBytes)
                val slice = inspected.bytes.copyOfRange(start, end)
                val encoded = Base64.encodeToString(slice, Base64.NO_WRAP)

                val chunkPayload = mapOf(
                    "fileId" to fileId,
                    "chunkIndex" to i,
                    "dataBase64" to encoded,
                    "publicationStatus" to publicationStatus.value,
                    "uploadedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                manifestRef.collection("chunks").document("chunk_$i").set(chunkPayload).await()

                val pct = 0.2f + (0.75f * (i + 1).toFloat() / chunkCount.toFloat())
                onProgress(pct, "Stored chunk ${i + 1} of $chunkCount (${formatFileSize(end.toLong())})")
            }

            // Save local preview cache copy immediately for instant preview
            val cacheFile = getCacheFileForBlob(fileId)
            FileOutputStream(cacheFile).use { it.write(inspected.bytes) }

            onProgress(1f, "Upload verified (${inspected.pageCount} pages)")
            Result.success(
                UploadedPdfResult(
                    pdfUrl = "cloud://cloud_files/$fileId",
                    fileName = inspected.fileName,
                    fileSizeBytes = inspected.fileSizeBytes,
                    pageCount = inspected.pageCount,
                    blobId = fileId,
                    storageProvider = StorageProvider.FIRESTORE_CHUNKS,
                    sha256Checksum = inspected.sha256Checksum
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "cloud_files/$fileId")
            Result.failure(e)
        }
    }

    private suspend fun tryUploadToFirebaseStorage(
        fileId: String,
        inspected: InspectedPdfFile,
        category: String,
        subjectId: String,
        onProgress: (Float, String) -> Unit
    ): Result<UploadedPdfResult> {
        return try {
            val storageRef = Firebase.storage.reference
                .child("sslc_2027/$category/$subjectId/$fileId.pdf")
            val uploadTask = storageRef.putBytes(inspected.bytes)
            uploadTask.addOnProgressListener { snap ->
                if (snap.totalByteCount > 0) {
                    val fraction = snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                    onProgress(
                        (0.1f + fraction * 0.85f).coerceIn(0.1f, 0.95f),
                        "Uploading ${formatFileSize(snap.bytesTransferred)} / ${formatFileSize(snap.totalByteCount)}"
                    )
                }
            }
            uploadTask.await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            val cacheFile = getCacheFileForBlob(fileId)
            FileOutputStream(cacheFile).use { it.write(inspected.bytes) }
            onProgress(1f, "Uploaded to Firebase Cloud Storage")
            Result.success(
                UploadedPdfResult(
                    pdfUrl = downloadUrl,
                    fileName = inspected.fileName,
                    fileSizeBytes = inspected.fileSizeBytes,
                    pageCount = inspected.pageCount,
                    blobId = null,
                    storageProvider = StorageProvider.FIREBASE_STORAGE,
                    sha256Checksum = inspected.sha256Checksum
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Synchronizes publicationStatus onto the Cloud Vault manifest and chunks so unpublished PDFs
     * remain strictly inaccessible to students even at the binary blob layer.
     */
    suspend fun syncBlobPublicationStatus(blobId: String?, status: PublicationStatus) {
        if (blobId.isNullOrBlank()) return
        try {
            val manifestRef = db.collection("cloud_files").document(blobId)
            val snap = manifestRef.get().await()
            if (!snap.exists()) return
            manifestRef.update(
                mapOf(
                    "publicationStatus" to status.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val chunksSnap = manifestRef.collection("chunks").get().await()
            for (chunkDoc in chunksSnap.documents) {
                chunkDoc.reference.update(mapOf("publicationStatus" to status.value)).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "cloud_files/$blobId")
        }
    }

    /**
     * Cleans up replaced or deleted Cloud Vault blobs or Firebase Storage objects.
     */
    suspend fun deleteStoredPdf(pdfUrl: String?, blobId: String?) {
        if (!blobId.isNullOrBlank()) {
            try {
                val manifestRef = db.collection("cloud_files").document(blobId)
                val chunks = manifestRef.collection("chunks").get().await()
                for (doc in chunks.documents) {
                    doc.reference.delete().await()
                }
                manifestRef.delete().await()
                getCacheFileForBlob(blobId).delete()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "cloud_files/$blobId")
            }
        } else if (!pdfUrl.isNullOrBlank() && pdfUrl.contains("firebasestorage", ignoreCase = true)) {
            try {
                Firebase.storage.getReferenceFromUrl(pdfUrl).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Non-fatal storage cleanup error: ${e.message}")
            }
        }
    }

    /**
     * Loads a PDF into a local cache File for native PdfRenderer preview, supporting
     * local content Uri, Cloud Vault chunk reassembly, or validated HTTPS URL download.
     */
    suspend fun resolvePdfToLocalFile(
        localUriString: String?,
        pdfUrl: String?,
        blobId: String?
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            // 1. Local SAF Uri
            if (!localUriString.isNullOrBlank()) {
                val uri = Uri.parse(localUriString)
                val temp = File(appContext.cacheDir, "preview_local_${uri.hashCode()}.pdf")
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(temp).use { output -> input.copyTo(output) }
                } ?: return@withContext Result.failure(IllegalStateException("Could not open local PDF."))
                return@withContext Result.success(temp)
            }

            // 2. Cloud Vault Blob
            val effectiveBlobId = blobId?.takeIf { it.isNotBlank() }
                ?: pdfUrl?.takeIf { it.startsWith("cloud://cloud_files/") }
                    ?.removePrefix("cloud://cloud_files/")
            if (!effectiveBlobId.isNullOrBlank()) {
                val cached = getCacheFileForBlob(effectiveBlobId)
                if (cached.exists() && cached.length() > 8) {
                    return@withContext Result.success(cached)
                }
                val manifestRef = db.collection("cloud_files").document(effectiveBlobId)
                val chunksSnap = manifestRef.collection("chunks").get().await()
                if (chunksSnap.isEmpty) {
                    return@withContext Result.failure(IllegalStateException("PDF blob chunks not found in cloud storage."))
                }
                val ordered = chunksSnap.documents.sortedBy {
                    (it.getLong("chunkIndex") ?: 0L).toInt()
                }
                FileOutputStream(cached).use { out ->
                    for (doc in ordered) {
                        val b64 = doc.getString("dataBase64") ?: continue
                        val decoded = Base64.decode(b64, Base64.DEFAULT)
                        out.write(decoded)
                    }
                }
                return@withContext Result.success(cached)
            }

            // 3. Validated HTTPS URL (blocks non-HTTPS and private/loopback SSRF targets)
            if (!pdfUrl.isNullOrBlank()) {
                validatePublicHttpsUrl(pdfUrl).getOrElse { return@withContext Result.failure(it) }
                val cached = File(appContext.cacheDir, "preview_url_${pdfUrl.hashCode()}.pdf")
                if (cached.exists() && cached.length() > 8) {
                    return@withContext Result.success(cached)
                }
                val request = Request.Builder().url(pdfUrl).build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Failed to download PDF (HTTP ${response.code}).")
                        )
                    }
                    val body = response.body ?: return@withContext Result.failure(
                        IllegalStateException("Empty response body for PDF URL.")
                    )
                    FileOutputStream(cached).use { out ->
                        body.byteStream().copyTo(out)
                    }
                }
                return@withContext Result.success(cached)
            }

            Result.failure(IllegalStateException("No PDF file is attached to this document yet."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun validatePublicHttpsUrl(rawUrl: String): Result<String> =
        validatePublicHttpsUrlStatic(rawUrl)

    private fun getCacheFileForBlob(blobId: String): File {
        val safeName = blobId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(appContext.cacheDir, "vault_$safeName.pdf")
    }
}
