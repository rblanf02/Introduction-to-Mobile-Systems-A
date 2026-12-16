package com.steppy.app.data.cloud

import com.steppy.app.data.backup.BackupCodec
import com.steppy.app.data.backup.BackupReadResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudBackupRepositoryTest {

    private val store = FakeBackupDocumentStore()
    private val repository = FirestoreCloudBackupRepository(store)
    private val uid = "user-1"

    @Test
    fun upload_writesTheCodecJsonForTheUidWithTheFormatVersion() = runTest {
        val json = sampleBackupJson()

        val result = repository.uploadBackup(uid, json)

        assertEquals(CloudUploadResult.Success, result)
        assertEquals(listOf(FakeBackupDocumentStore.Write(uid, json, BackupCodec.VERSION)), store.writes)
    }

    @Test
    fun upload_blankUid_sendsNothingAndAsksToSignIn() = runTest {
        val result = repository.uploadBackup("  ", sampleBackupJson())

        assertTrue(result is CloudUploadResult.Error)
        assertEquals(emptyList<FakeBackupDocumentStore.Write>(), store.writes)
    }

    @Test
    fun upload_emptyPayload_isNotSent() = runTest {
        val result = repository.uploadBackup(uid, "")

        assertEquals(CloudUploadResult.Error("Backup data is empty."), result)
        assertEquals(emptyList<FakeBackupDocumentStore.Write>(), store.writes)
    }

    @Test
    fun upload_payloadOverTheCap_isNotSent() = runTest {
        val oversized = "x".repeat(FirestoreCloudBackupRepository.MAX_BACKUP_CHARS + 1)

        val result = repository.uploadBackup(uid, oversized)

        assertEquals(CloudUploadResult.Error("Backup is too large for cloud storage."), result)
        assertEquals(emptyList<FakeBackupDocumentStore.Write>(), store.writes)
    }

    @Test
    fun upload_payloadThatIsNotABackup_isNotSent() = runTest {
        val result = repository.uploadBackup(uid, "{not valid}")

        assertTrue(result is CloudUploadResult.Error)
        assertEquals(emptyList<FakeBackupDocumentStore.Write>(), store.writes)
    }

    @Test
    fun upload_tamperedPayload_isNotSent() = runTest {
        val tampered = sampleBackupJson().replace("Alex", "Eve")

        val result = repository.uploadBackup(uid, tampered)

        assertTrue(result is CloudUploadResult.Error)
        assertEquals(emptyList<FakeBackupDocumentStore.Write>(), store.writes)
    }

    @Test
    fun upload_offlineFailure_isARetryableError() = runTest {
        store.failure = CloudStoreException("No internet connection.", isRetryable = true)

        val result = repository.uploadBackup(uid, sampleBackupJson())

        assertEquals(CloudUploadResult.Error("No internet connection.", isRetryable = true), result)
    }

    @Test
    fun upload_permissionFailure_isNotRetryable() = runTest {
        store.failure = CloudStoreException("No permission.", isRetryable = false)

        val result = repository.uploadBackup(uid, sampleBackupJson())

        assertEquals(CloudUploadResult.Error("No permission.", isRetryable = false), result)
    }

    @Test
    fun download_validDocument_isFoundWithTheBackupAndTimestamp() = runTest {
        store.document = StoredBackupDocument(sampleBackupJson(), updatedAtEpochMillis = 1_700_000_000_000)

        val result = repository.downloadBackup(uid)

        val expected = CloudDownloadResult.Found(CloudBackupSnapshot(sampleBackup(), 1_700_000_000_000))
        assertEquals(expected, result)
        assertEquals(listOf(uid), store.reads)
    }

    @Test
    fun download_noDocument_isNotFound() = runTest {
        store.document = null

        val result = repository.downloadBackup(uid)

        assertEquals(CloudDownloadResult.NotFound, result)
    }

    @Test
    fun download_documentWithoutBackupJson_isInvalid() = runTest {
        store.document = StoredBackupDocument(backupJson = null, updatedAtEpochMillis = 1L)

        val result = repository.downloadBackup(uid)

        assertEquals(CloudDownloadResult.Invalid("Cloud backup is missing its data."), result)
    }

    @Test
    fun download_tamperedJson_isInvalidWithTheChecksumReason() = runTest {
        store.document = StoredBackupDocument(sampleBackupJson().replace("Alex", "Eve"), 1L)

        val result = repository.downloadBackup(uid)

        val expected = (BackupCodec.decode(sampleBackupJson().replace("Alex", "Eve")) as BackupReadResult.Invalid).reason
        assertEquals(CloudDownloadResult.Invalid(expected), result)
        assertEquals("The file is damaged or was changed after it was saved.", expected)
    }

    @Test
    fun download_newerFormatVersion_isInvalid() = runTest {
        val newer = sampleBackupJson().replace("\"version\": ${BackupCodec.VERSION}", "\"version\": ${BackupCodec.VERSION + 1}")
        store.document = StoredBackupDocument(newer, 1L)

        val result = repository.downloadBackup(uid)

        val expected = "This backup was made by a newer version of Steppy. Update the app first."
        assertEquals(CloudDownloadResult.Invalid(expected), result)
    }

    @Test
    fun download_garbageJson_isInvalid() = runTest {
        store.document = StoredBackupDocument("garbage", 1L)

        val result = repository.downloadBackup(uid)

        assertEquals(CloudDownloadResult.Invalid("This isn't a Steppy backup file."), result)
    }

    @Test
    fun download_storeFailure_isAnErrorNotInvalid() = runTest {
        store.failure = CloudStoreException("No internet connection.", isRetryable = true)

        val result = repository.downloadBackup(uid)

        assertEquals(CloudDownloadResult.Error("No internet connection."), result)
    }

    @Test
    fun download_blankUid_readsNothing() = runTest {
        val result = repository.downloadBackup("")

        assertTrue(result is CloudDownloadResult.Error)
        assertEquals(emptyList<String>(), store.reads)
    }

    @Test
    fun delete_removesTheDocumentOfTheUid() = runTest {
        val result = repository.deleteBackup(uid)

        assertEquals(CloudUploadResult.Success, result)
        assertEquals(listOf(uid), store.deletes)
    }

    @Test
    fun delete_blankUid_deletesNothing() = runTest {
        val result = repository.deleteBackup(" ")

        assertTrue(result is CloudUploadResult.Error)
        assertEquals(emptyList<String>(), store.deletes)
    }

    @Test
    fun delete_offlineFailure_isARetryableError() = runTest {
        store.failure = CloudStoreException("No internet connection.", isRetryable = true)

        val result = repository.deleteBackup(uid)

        assertEquals(CloudUploadResult.Error("No internet connection.", isRetryable = true), result)
    }
}
