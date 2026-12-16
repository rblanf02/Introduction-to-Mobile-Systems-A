package com.steppy.app.ui

import com.steppy.app.data.backup.HistoryData
import com.steppy.app.data.cloud.AuthResult
import com.steppy.app.data.cloud.CloudAccount
import com.steppy.app.data.cloud.CloudBackupService
import com.steppy.app.data.cloud.CloudStoreException
import com.steppy.app.data.cloud.FakeAccountRepository
import com.steppy.app.data.cloud.FakeBackupDocumentStore
import com.steppy.app.data.cloud.FakeRestoreCheck
import com.steppy.app.data.cloud.FakeUploadScheduler
import com.steppy.app.data.cloud.FirestoreCloudBackupRepository
import com.steppy.app.data.cloud.StoredBackupDocument
import com.steppy.app.data.cloud.backupDay
import com.steppy.app.data.cloud.sampleBackupJson
import com.steppy.app.data.cloud.testAccount
import com.steppy.app.data.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class SteppyViewModelCloudTest {

    private val store = FakeBackupDocumentStore()
    private val accounts = FakeAccountRepository(events = store.events)
    private val restoreCheck = FakeRestoreCheck()
    private val scheduler = FakeUploadScheduler()
    private val progress = SteppyViewModelBackupTest.FakeProgress(
        SteppyUiState(todayDate = backupDay, todaySteps = 123)
    )
    private val settings = SteppyViewModelBackupTest.FakeSettingsRepository(UserSettings(username = "Local"))
    private val history = SteppyViewModelBackupTest.FakeHistory()
    private val offline = CloudStoreException("No internet connection.", isRetryable = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** The view model of a phone that is signed in as [account] (or signed out) when the app starts. */
    private fun viewModel(account: CloudAccount? = null, restoreDecided: Boolean = false): SteppyViewModel {
        accounts.account.value = account
        restoreCheck.decidedUid = account?.uid.takeIf { restoreDecided }
        val cloud = CloudBackupService(accounts, FirestoreCloudBackupRepository(store), restoreCheck, scheduler)
        return SteppyViewModel(progress, settings, history, cloud = cloud, timeOfDay = { LocalTime.of(15, 0) }) { backupDay }
    }

    private fun SteppyViewModel.banner() = uiState.value.statusBannerMessage

    @Test
    fun signIn_withACloudBackup_offersItAndChangesNothing() = runTest {
        val vm = viewModel()
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)

        vm.signIn("a@example.com", "secret1")

        assertEquals("Cloud", vm.pendingRestore.value?.settings?.username)
        assertEquals(123, vm.uiState.value.todaySteps)
        assertEquals("Local", settings.settings.username)
        assertNull(restoreCheck.decidedUid)
    }

    @Test
    fun confirmingTheCloudOffer_replacesDataAndAllowsUploads() = runTest {
        val vm = viewModel()
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        vm.signIn("a@example.com", "secret1")

        vm.confirmRestore()

        assertEquals("Cloud", settings.settings.username)
        assertEquals(2500, vm.uiState.value.todaySteps)
        assertEquals("Backup restored.", vm.banner())
        assertEquals("user-1", restoreCheck.decidedUid)
    }

    @Test
    fun decliningTheCloudOffer_keepsDataAndAllowsUploads() = runTest {
        val vm = viewModel()
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        vm.signIn("a@example.com", "secret1")

        vm.cancelRestore()

        assertNull(vm.pendingRestore.value)
        assertEquals("Local", settings.settings.username)
        assertEquals(123, vm.uiState.value.todaySteps)
        assertEquals("user-1", restoreCheck.decidedUid)
    }

    @Test
    fun backUpNow_whileTheCloudOfferIsUnanswered_uploadsNothing() = runTest {
        val vm = viewModel()
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        vm.signIn("a@example.com", "secret1")

        vm.backUpToCloud()

        assertEquals(0, scheduler.scheduled)
        assertNotNull(vm.pendingRestore.value)
    }

    @Test
    fun backUpNow_afterTheOfferIsAnswered_schedulesTheUpload() = runTest {
        val vm = viewModel()
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        vm.signIn("a@example.com", "secret1")
        vm.cancelRestore()

        vm.backUpToCloud()

        assertEquals(1, scheduler.scheduled)
    }

    @Test
    fun signIn_withoutACloudBackup_offersNothingAndAllowsUploads() = runTest {
        val vm = viewModel()

        vm.signIn("a@example.com", "secret1")
        vm.backUpToCloud()

        assertNull(vm.pendingRestore.value)
        assertEquals("user-1", restoreCheck.decidedUid)
        assertEquals(1, scheduler.scheduled)
    }

    @Test
    fun signIn_whileOffline_doesNotAllowUploadsAndSaysTheCheckFailed() = runTest {
        val vm = viewModel()
        store.failure = offline

        vm.signIn("a@example.com", "secret1")
        vm.backUpToCloud()

        assertNull(restoreCheck.decidedUid)
        assertEquals(0, scheduler.scheduled)
        assertEquals(123, vm.uiState.value.todaySteps)
    }

    @Test
    fun appStartSignedInOnAnUncheckedPhone_offersTheCloudBackup() = runTest {
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)

        val vm = viewModel(account = testAccount, restoreDecided = false)

        assertEquals("Cloud", vm.pendingRestore.value?.settings?.username)
    }

    @Test
    fun restoreFromCloud_validBackup_replacesDataOnlyAfterConfirm() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)

        vm.restoreFromCloud()

        assertEquals(123, vm.uiState.value.todaySteps)
        assertEquals("Local", settings.settings.username)
        vm.confirmRestore()
        assertEquals(2500, vm.uiState.value.todaySteps)
        assertEquals("Cloud", settings.settings.username)
        assertEquals("Backup restored.", vm.banner())
    }

    @Test
    fun restoreFromCloud_noBackup_saysSoAndChangesNothing() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)

        vm.restoreFromCloud()

        assertEquals("There is no cloud backup for this account yet. Nothing was changed.", vm.banner())
        assertNull(vm.pendingRestore.value)
        assertEquals(123, vm.uiState.value.todaySteps)
    }

    @Test
    fun restoreFromCloud_invalidBackup_saysWhyAndChangesNothing() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)
        store.document = StoredBackupDocument("not a backup", 1L)

        vm.restoreFromCloud()

        assertEquals(
            "The cloud backup can't be restored: This isn't a Steppy backup file. " +
                "Nothing was changed; the next backup replaces it.",
            vm.banner()
        )
        assertNull(vm.pendingRestore.value)
        assertEquals(123, vm.uiState.value.todaySteps)
        assertEquals("Local", settings.settings.username)
    }

    @Test
    fun restoreFromCloud_offline_saysSoAndChangesNothing() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)
        store.failure = offline

        vm.restoreFromCloud()

        assertEquals("No internet connection. Nothing was changed.", vm.banner())
        assertNull(vm.pendingRestore.value)
        assertEquals(123, vm.uiState.value.todaySteps)
    }

    @Test
    fun restoreFromCloud_signedOut_asksToSignInAndChangesNothing() = runTest {
        val vm = viewModel()

        vm.restoreFromCloud()

        assertEquals("Sign in to restore from the cloud. Nothing was changed.", vm.banner())
        assertNull(vm.pendingRestore.value)
        assertEquals(emptyList<String>(), store.reads)
    }

    @Test
    fun signOut_dropsAnUnansweredOfferAndForgetsTheDecision() = runTest {
        val vm = viewModel()
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        vm.signIn("a@example.com", "secret1")

        vm.signOut()
        vm.confirmRestore()

        assertNull(vm.pendingRestore.value)
        assertEquals("Local", settings.settings.username)
        assertNull(restoreCheck.decidedUid)
        assertEquals(1, scheduler.cancelled)
    }

    @Test
    fun deleteAccount_removesTheCloudDocumentThenTheAccountAndDropsTheOffer() = runTest {
        val vm = viewModel(testAccount, restoreDecided = false)
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        vm.restoreFromCloud()
        store.events.clear()

        vm.deleteAccount()

        assertEquals(listOf("deleteDocument:user-1", "deleteAccount"), store.events)
        assertNull(vm.pendingRestore.value)
        assertNull(restoreCheck.decidedUid)
        assertEquals(
            "Your account and its cloud backup were deleted. Your data stays on this phone.",
            vm.banner()
        )
    }

    @Test
    fun deleteAccount_offline_deletesNothingAndSaysSo() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)
        store.failure = offline

        vm.deleteAccount()

        assertEquals("No internet connection. Nothing was deleted.", vm.banner())
        assertEquals(testAccount, accounts.account.value)
    }

    @Test
    fun deleteMyData_signedIn_deletesLocalDataAndTheCloudDocument() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)

        vm.resetAllData()

        assertEquals(listOf("user-1"), store.deletes)
        assertEquals(UserSettings(), settings.settings)
        assertEquals(HistoryData(null, emptyList(), emptyList()), history.data)
        assertEquals(0, vm.uiState.value.todaySteps)
        assertNull(restoreCheck.decidedUid)
        assertEquals("Your data was deleted from this phone and from the cloud. You are still signed in.", vm.banner())
        // Signing out is a separate choice
        assertEquals(testAccount, accounts.account.value)
    }

    @Test
    fun deleteMyData_offline_stillDeletesLocallyAndSaysTheCloudCopyRemains() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)
        store.failure = offline

        vm.resetAllData()

        assertEquals(UserSettings(), settings.settings)
        assertEquals(0, vm.uiState.value.todaySteps)
        assertEquals(emptyList<String>(), store.deletes)
        assertEquals(
            "Your data was deleted from this phone. The cloud copy will be deleted as soon as you're online.",
            vm.banner()
        )
        assertEquals("user-1", restoreCheck.pendingDelete)
        assertEquals(1, scheduler.deletesScheduled)
    }

    @Test
    fun deleteMyData_offline_theCloudCopyIsNotOfferedBackAtTheNextCheck() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        store.failure = offline
        vm.resetAllData()
        store.failure = null

        vm.restoreFromCloud()

        assertNull(vm.pendingRestore.value)
    }

    @Test
    fun signIn_wrongPassword_showsTheErrorInTheDialogNotTheBanner() = runTest {
        val vm = viewModel()
        accounts.signInResult = AuthResult.Error("Incorrect email or password.")

        vm.signIn("a@example.com", "wrong12")

        assertEquals("Incorrect email or password.", vm.cloudState.value.signInError)
        assertNull(accounts.account.value)
        assertNull(vm.banner())
    }

    @Test
    fun signIn_retryAfterAnError_clearsTheErrorAndSignsIn() = runTest {
        val vm = viewModel()
        accounts.signInResult = AuthResult.Error("Incorrect email or password.")
        vm.signIn("a@example.com", "wrong12")
        accounts.signInResult = AuthResult.Success(testAccount)

        vm.signIn("a@example.com", "secret1")

        assertNull(vm.cloudState.value.signInError)
        assertEquals(testAccount, vm.cloudState.value.account)
    }

    @Test
    fun clearSignInError_forgetsTheError() = runTest {
        val vm = viewModel()
        accounts.signInResult = AuthResult.Error("Incorrect email or password.")
        vm.signIn("a@example.com", "wrong12")

        vm.clearSignInError()

        assertNull(vm.cloudState.value.signInError)
    }

    @Test
    fun lastBackedUp_followsTheStoredUploadTime() = runTest {
        val vm = viewModel(testAccount, restoreDecided = true)
        assertNull(vm.cloudState.value.lastBackedUpAt)

        val time = java.time.Instant.parse("2026-12-16T14:32:00Z")
        restoreCheck.lastBackup.value = time

        assertEquals(time, vm.cloudState.value.lastBackedUpAt)
    }

    @Test
    fun deleteMyData_signedOut_touchesNoCloudData() = runTest {
        val vm = viewModel()

        vm.resetAllData()

        assertEquals(UserSettings(), settings.settings)
        assertEquals(emptyList<String>(), store.deletes)
        assertEquals(emptyList<String>(), store.events)
    }

    @Test
    fun deleteMyData_dropsAnUnansweredCloudOffer() = runTest {
        val vm = viewModel(testAccount, restoreDecided = false)
        store.document = StoredBackupDocument(sampleBackupJson("Cloud"), 1L)
        vm.restoreFromCloud()

        vm.resetAllData()

        assertNull(vm.pendingRestore.value)
    }
}
