package com.example

import com.example.data.firebase.CloudPdfStorageService
import com.example.data.firebase.PasscodeCrypto
import com.example.data.model.PublicationStatus
import com.example.data.model.SslcSubject
import com.example.data.model.SslcSyllabusCatalog
import com.example.data.model.StorageProvider
import com.example.data.model.UploadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun passcodeCrypto_saltedPbkdf2HashAndVerify() {
        val salt1 = PasscodeCrypto.generateSalt()
        val salt2 = PasscodeCrypto.generateSalt()
        assertNotEquals("Salts must be randomly generated", salt1, salt2)

        val hash = PasscodeCrypto.hashPasscode("SSLC#2027", salt1)
        assertTrue(PasscodeCrypto.verifyPasscode("SSLC#2027", salt1, hash))
        assertFalse(PasscodeCrypto.verifyPasscode("wrong-pass", salt1, hash))
        assertFalse(PasscodeCrypto.verifyPasscode("SSLC#2027", salt2, hash))
        assertFalse(PasscodeCrypto.verifyPasscode("SSLC#2027", null, hash))
        assertFalse(PasscodeCrypto.verifyPasscode("SSLC#2027", salt1, null))
    }

    @Test
    fun sslcSyllabusCatalog_coversAllSixSubjectsWithVerifiedChapters() {
        assertEquals(6, SslcSubject.entries.size)
        assertEquals(114, SslcSyllabusCatalog.verifiedChapters.size)

        for (subject in SslcSubject.entries) {
            val chapters = SslcSyllabusCatalog.chaptersForSubject(subject)
            assertTrue("Expected chapters for ${subject.displayName}", chapters.isNotEmpty())
            val numbers = chapters.map { it.chapterNumber }
            assertEquals(
                "Duplicate chapter numbers found in ${subject.displayName}",
                numbers.size,
                numbers.toSet().size
            )
            assertTrue(chapters.all { it.chapterName.isNotBlank() })
        }
    }

    @Test
    fun enums_handleUnknownValuesSafely() {
        assertEquals(PublicationStatus.PUBLISHED, PublicationStatus.fromValue("published"))
        assertEquals(PublicationStatus.DRAFT, PublicationStatus.fromValue("unknown_status"))
        assertEquals(UploadStatus.UPLOADED, UploadStatus.fromValue("uploaded"))
        assertEquals(UploadStatus.PENDING, UploadStatus.fromValue("weird"))
        assertEquals(StorageProvider.FIRESTORE_CHUNKS, StorageProvider.fromValue("firestore_chunks"))
        assertEquals(StorageProvider.NONE, StorageProvider.fromValue(null))
        assertEquals(SslcSubject.SCIENCE, SslcSubject.fromNameOrId("science"))
        assertEquals(SslcSubject.MATHEMATICS, SslcSubject.fromNameOrId("nonexistent"))
    }

    @Test
    fun publicHttpsUrlValidator_blocksInsecureAndLocalTargets() {
        assertTrue(
            CloudPdfStorageService.validatePublicHttpsUrlStatic(
                "https://firebasestorage.googleapis.com/v0/b/test/o/paper.pdf"
            ).isSuccess
        )
        assertTrue(
            CloudPdfStorageService.validatePublicHttpsUrlStatic("http://example.com/paper.pdf").isFailure
        )
        assertTrue(
            CloudPdfStorageService.validatePublicHttpsUrlStatic("https://localhost/secret.pdf").isFailure
        )
        assertTrue(
            CloudPdfStorageService.validatePublicHttpsUrlStatic("https://127.0.0.1/secret.pdf").isFailure
        )
        assertTrue(
            CloudPdfStorageService.validatePublicHttpsUrlStatic("https://169.254.169.254/latest/meta-data").isFailure
        )
        assertTrue(
            CloudPdfStorageService.validatePublicHttpsUrlStatic("file:///etc/passwd").isFailure
        )
    }
}
