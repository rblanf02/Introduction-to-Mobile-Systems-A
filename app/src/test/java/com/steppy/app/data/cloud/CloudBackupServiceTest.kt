package com.steppy.app.data.cloud

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudBackupServiceTest {

    private val store = FakeBackupDocumentStore()
    private val accounts = FakeAccountRepository(testAccount, store.events)
    private val restoreCheck = FakeRestoreCheck(decidedUid = testAccount.uid)
    private val scheduler = FakeUploadScheduler()
    private val service = CloudBackupService(
        accounts, FirestoreCloudBackupRepository(store), restoreCheck, scheduler
    )
    private val offline = CloudStoreException("No internet connection.", isRetryable = true)

    @Test
    fun deleteAccount_deletesTheCloudDocumentBeforeTheAccount() = runTest {
        val result = service.deleteAccount()

        assertEquals(AccountActionResult.Success, result)
        assertEquals(listOf("deleteDocument:user-1", "deleteAccount"), store.events)
        assertNull(accounts.account.value)
    }

    @Test
    fun deleteAccount_offline_deletesNothingAndKeepsTheAccount() = runTest {
        store.failure = offline

        val result = service.deleteAccount()

        assertEquals(AccountActionResult.Error("No internet connection. Nothing was deleted."), result)
        assertTrue(store.events.isEmpty())
        assertEquals(testAccount, accounts.account.value)
    }

    @Test
    fun deleteAccount_signedOut_isAnErrorAndTouchesNothing() = runTest {
        accounts.account.value = null

        val result = service.deleteAccount()

        assertEquals(AccountActionResult.Error(CloudBackupService.NOT_SIGNED_IN), result)
        assertTrue(store.events.isEmpty())
    }

    @Test
    fun deleteAccount_accountRefusesAfterTheDocumentIsGone_signsOutAndSaysSo() = runTest {
        accounts.deleteResult = AccountActionResult.Error("Please sign in again.")

        val result = service.deleteAccount()

        assertEquals(
            AccountActionResult.Error(
                "Your cloud backup was deleted, but the account wasn't: Please sign in again."
            ),
            result
        )
        assertEquals(listOf("deleteDocument:user-1", "deleteAccount", "signOut"), store.events)
    }

    @Test
    fun deleteAccount_clearsTheRestoreDecision() = runTest {
        service.deleteAccount()

        assertNull(restoreCheck.decidedUid)
    }

    @Test
    fun deleteBackup_signedIn_deletesTheDocumentAndClearsTheDecision() = runTest {
        val result = service.deleteBackup()

        assertEquals(CloudUploadResult.Success, result)
        assertEquals(listOf("user-1"), store.deletes)
        assertNull(restoreCheck.decidedUid)
        assertEquals(1, scheduler.cancelled)
    }

    @Test
    fun deleteBackup_offline_keepsTheCloudCopyButClearsTheDecision() = runTest {
        store.failure = offline

        val result = service.deleteBackup()

        assertEquals(CloudUploadResult.Error("No internet connection.", isRetryable = true), result)
        assertTrue(store.deletes.isEmpty())
        assertNull(restoreCheck.decidedUid)
    }

    @Test
    fun deleteBackup_signedOut_isSignedOutAndStillClearsTheDecision() = runTest {
        accounts.account.value = null

        val result = service.deleteBackup()

        assertEquals(CloudUploadResult.SignedOut, result)
        assertTrue(store.deletes.isEmpty())
        assertNull(restoreCheck.decidedUid)
    }

    @Test
    fun signOut_dropsTheWaitingUploadAndTheDecision() = runTest {
        service.signOut()

        assertEquals(1, scheduler.cancelled)
        assertNull(restoreCheck.decidedUid)
        assertNull(accounts.account.value)
    }

    @Test
    fun downloadForRestore_noBackup_allowsUploads() = runTest {
        restoreCheck.decidedUid = null

        val result = service.downloadForRestore("user-1")

        assertEquals(CloudDownloadResult.NotFound, result)
        assertTrue(service.isRestoreDecided("user-1"))
    }

    @Test
    fun downloadForRestore_unreadableBackup_allowsUploads() = runTest {
        restoreCheck.decidedUid = null
        store.document = StoredBackupDocument("not a backup", 1L)

        val result = service.downloadForRestore("user-1")

        assertTrue(result is CloudDownloadResult.Invalid)
        assertTrue(service.isRestoreDecided("user-1"))
    }

    @Test
    fun downloadForRestore_validBackup_stillWaitsForTheUsersDecision() = runTest {
        restoreCheck.decidedUid = null
        store.document = StoredBackupDocument(sampleBackupJson(), 1L)

        val result = service.downloadForRestore("user-1")

        assertTrue(result is CloudDownloadResult.Found)
        assertFalse(service.isRestoreDecided("user-1"))
    }

    @Test
    fun downloadForRestore_offline_doesNotAllowUploads() = runTest {
        restoreCheck.decidedUid = null
        store.failure = offline

        val result = service.downloadForRestore("user-1")

        assertTrue(result is CloudDownloadResult.Error)
        assertFalse(service.isRestoreDecided("user-1"))
    }

    @Test
    fun onRestoreDecided_allowsUploadsForThatAccountOnly() = runTest {
        restoreCheck.decidedUid = null

        service.onRestoreDecided("user-1")

        assertTrue(service.isRestoreDecided("user-1"))
        assertFalse(service.isRestoreDecided("user-2"))
    }

    @Test
    fun scheduleUpload_signedIn_schedulesOne() {
        val started = service.scheduleUpload()

        assertTrue(started)
        assertEquals(1, scheduler.scheduled)
    }

    @Test
    fun scheduleUpload_signedOut_schedulesNothing() {
        accounts.account.value = null

        val started = service.scheduleUpload()

        assertFalse(started)
        assertEquals(0, scheduler.scheduled)
    }
}
