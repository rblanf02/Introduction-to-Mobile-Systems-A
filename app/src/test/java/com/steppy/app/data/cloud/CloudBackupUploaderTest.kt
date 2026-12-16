package com.steppy.app.data.cloud

import com.steppy.app.data.backup.BackupCodec
import com.steppy.app.data.backup.BackupReadResult
import com.steppy.app.data.backup.HistoryData
import com.steppy.app.data.local.DailyRecord
import com.steppy.app.data.local.StepSource
import com.steppy.app.data.repository.DailyHistoryRepository
import com.steppy.app.domain.StreakState
import com.steppy.app.data.repository.SteppyRepository
import com.steppy.app.data.settings.SettingsRepository
import com.steppy.app.data.settings.UserSettings
import com.steppy.app.ui.SteppyUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CloudBackupUploaderTest {

    private class FakeAccounts(account: CloudAccount?) : AccountRepository {
        override val currentAccount: StateFlow<CloudAccount?> = MutableStateFlow(account)
        override suspend fun signUp(email: String, password: String): AuthResult = error("unused")
        override suspend fun signIn(email: String, password: String): AuthResult = error("unused")
        override fun signOut() = Unit
        override suspend fun deleteAccount(): AccountActionResult = error("unused")
    }

    private class FakeProgress(var saved: SteppyUiState = SteppyUiState()) : SteppyRepository {
        override fun loadInitialState(): SteppyUiState = saved
        override fun saveState(state: SteppyUiState) { saved = state }
        override fun clearAllData() { saved = SteppyUiState() }
    }

    private class FakeSettings(var settings: UserSettings) : SettingsRepository {
        override suspend fun load() = settings
        override suspend fun save(settings: UserSettings) { this.settings = settings }
        override suspend fun clear() { settings = UserSettings() }
    }

    private class FakeHistory(var data: HistoryData) : DailyHistoryRepository {
        override suspend fun saveDay(
            date: LocalDate, steps: Int, goal: Int, source: StepSource, stepsBeforeNoon: Int?
        ) = Unit
        override suspend fun getDay(date: LocalDate): DailyRecord? = null
        override suspend fun clearAll() = Unit
        override suspend fun exportAll() = data
        override suspend fun replaceAll(data: HistoryData) { this.data = data }
        override suspend fun streakBefore(date: LocalDate): StreakState? = null
    }

    private val store = FakeBackupDocumentStore()
    private val history = HistoryData(
        baseline = null,
        days = listOf(DailyRecord(backupDay.minusDays(1), 8000, null, 7000, StepSource.SENSOR)),
        challenges = emptyList()
    )

    private fun uploader(
        account: CloudAccount? = CloudAccount("user-1", "a@example.com"),
        settings: UserSettings = UserSettings(isOnboardingCompleted = true, username = "Alex", dailyGoal = 7000),
        restoreDecided: Boolean = true
    ) = CloudBackupUploader(
        FakeAccounts(account),
        FirestoreCloudBackupRepository(store),
        FakeSettings(settings),
        FakeProgress(SteppyUiState(todayDate = backupDay, todaySteps = 2500, currentStreak = 2, baseXP = 150)),
        FakeHistory(history),
        restoreCheck.also { it.decidedUid = account?.uid.takeIf { restoreDecided } },
        UnconfinedTestDispatcher(),
        now = { uploadTime }
    )

    private val restoreCheck = FakeRestoreCheck()
    private val uploadTime: Instant = Instant.parse("2026-12-15T14:32:00Z")

    @Test
    fun upload_success_recordsTheTimeForLastBackedUp() = runTest {
        uploader().upload(backupDay)

        assertEquals(uploadTime, restoreCheck.lastBackup.value)
    }

    @Test
    fun upload_offline_recordsNoBackupTime() = runTest {
        store.failure = CloudStoreException("No internet connection.", isRetryable = true)

        uploader().upload(backupDay)

        assertNull(restoreCheck.lastBackup.value)
    }

    @Test
    fun upload_withAPendingCloudDelete_deletesTheOldCopyFirstThenUploads() = runTest {
        restoreCheck.pendingDelete = "user-1"

        val result = uploader().upload(backupDay)

        assertEquals(CloudUploadResult.Success, result)
        assertEquals(listOf("deleteDocument:user-1"), store.events)
        assertEquals(1, store.writes.size)
        assertNull(restoreCheck.pendingDelete)
    }

    @Test
    fun upload_withAPendingCloudDelete_offline_sendsNothingAndKeepsTheDeletePending() = runTest {
        restoreCheck.pendingDelete = "user-1"
        store.failure = CloudStoreException("No internet connection.", isRetryable = true)

        val result = uploader().upload(backupDay)

        assertTrue(result is CloudUploadResult.Error && result.isRetryable)
        assertTrue(store.writes.isEmpty())
        assertEquals("user-1", restoreCheck.pendingDelete)
    }

    @Test
    fun upload_signedIn_sendsTheSavedDataForTheUid() = runTest {
        val result = uploader().upload(backupDay)

        assertEquals(CloudUploadResult.Success, result)
        assertEquals(listOf("user-1"), store.writes.map { it.uid })
        val sent = (BackupCodec.decode(store.writes.single().backupJson) as BackupReadResult.Valid).backup
        assertEquals(backupDay, sent.createdOn)
        assertEquals("Alex", sent.settings.username)
        assertEquals(7000, sent.settings.dailyGoal)
        assertEquals(2500, sent.progress.todaySteps)
        assertEquals(2, sent.progress.streak)
        assertEquals(150, sent.progress.baseXp)
        assertEquals(history, sent.history)
    }

    @Test
    fun upload_signedOut_returnsSignedOutAndSendsNothing() = runTest {
        val result = uploader(account = null).upload(backupDay)

        assertEquals(CloudUploadResult.SignedOut, result)
        assertEquals(emptyList<FakeBackupDocumentStore.Write>(), store.writes)
    }

    @Test
    fun upload_beforeOnboardingEnds_sendsNothing() = runTest {
        val result = uploader(settings = UserSettings(isOnboardingCompleted = false)).upload(backupDay)

        assertEquals(CloudUploadResult.NothingToUpload, result)
        assertEquals(emptyList<FakeBackupDocumentStore.Write>(), store.writes)
    }

    @Test
    fun upload_offline_returnsARetryableError() = runTest {
        store.failure = CloudStoreException("No internet connection.", isRetryable = true)

        val result = uploader().upload(backupDay)

        assertEquals(CloudUploadResult.Error("No internet connection.", isRetryable = true), result)
    }

    @Test
    fun upload_beforeTheRestoreOfferWasAnswered_sendsNothingAndAwaits() = runTest {
        val result = uploader(restoreDecided = false).upload(backupDay)

        assertEquals(CloudUploadResult.AwaitingRestoreDecision, result)
        assertTrue(store.writes.isEmpty())
    }
}
