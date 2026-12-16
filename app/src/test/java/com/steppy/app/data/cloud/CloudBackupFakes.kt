package com.steppy.app.data.cloud

import com.steppy.app.data.backup.Backup
import com.steppy.app.data.backup.BackupCodec
import com.steppy.app.data.backup.HistoryData
import com.steppy.app.data.repository.ProgressSnapshot
import com.steppy.app.data.settings.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

/** In-memory [BackupDocumentStore] that records every call and can be made to fail. */
class FakeBackupDocumentStore(
    /** Shared with [FakeAccountRepository], so a test can check the order of cloud and account calls. */
    val events: MutableList<String> = mutableListOf()
) : BackupDocumentStore {
    data class Write(val uid: String, val backupJson: String, val formatVersion: Int)

    val writes = mutableListOf<Write>()
    val reads = mutableListOf<String>()
    val deletes = mutableListOf<String>()
    var document: StoredBackupDocument? = null
    var failure: CloudStoreException? = null

    override suspend fun write(uid: String, backupJson: String, formatVersion: Int) {
        failure?.let { throw it }
        writes += Write(uid, backupJson, formatVersion)
    }

    override suspend fun read(uid: String): StoredBackupDocument? {
        failure?.let { throw it }
        reads += uid
        return document
    }

    override suspend fun delete(uid: String) {
        failure?.let { throw it }
        deletes += uid
        events += "deleteDocument:$uid"
    }
}

/** In-memory [CloudRestoreCheckStore]; [decidedUid] is the account whose restore offer was answered. */
class FakeRestoreCheck(var decidedUid: String? = null) : CloudRestoreCheckStore {
    var pendingDelete: String? = null
    val lastBackup = MutableStateFlow<Instant?>(null)

    override suspend fun isDecided(uid: String) = decidedUid == uid
    override suspend fun markDecided(uid: String) { decidedUid = uid }
    override suspend fun clear() {
        decidedUid = null
        lastBackup.value = null
    }
    override suspend fun pendingDeleteUid() = pendingDelete
    override suspend fun setPendingDelete(uid: String?) { pendingDelete = uid }
    override fun lastBackedUpAt(): Flow<Instant?> = lastBackup
    override suspend fun setLastBackedUpAt(time: Instant?) { lastBackup.value = time }
}

val backupDay: LocalDate = LocalDate.of(2026, 12, 15)

fun sampleBackup(username: String = "Alex") = Backup(
    createdOn = backupDay,
    settings = UserSettings(isOnboardingCompleted = true, username = username),
    progress = ProgressSnapshot(todayDate = backupDay, todaySteps = 2500, streak = 2, baseXp = 150),
    history = HistoryData(baseline = null, days = emptyList(), challenges = emptyList())
)

fun sampleBackupJson(username: String = "Alex"): String = BackupCodec.encode(sampleBackup(username))

val testAccount = CloudAccount("user-1", "a@example.com")

/** In-memory [AccountRepository]; every sign-out and account deletion is added to [events]. */
class FakeAccountRepository(
    account: CloudAccount? = null,
    private val events: MutableList<String> = mutableListOf()
) : AccountRepository {
    val account = MutableStateFlow(account)
    var signInResult: AuthResult = AuthResult.Success(testAccount)
    var deleteResult: AccountActionResult = AccountActionResult.Success

    override val currentAccount: StateFlow<CloudAccount?> get() = account

    override suspend fun signUp(email: String, password: String): AuthResult = signIn(email, password)

    override suspend fun signIn(email: String, password: String): AuthResult {
        (signInResult as? AuthResult.Success)?.let { account.value = it.account }
        return signInResult
    }

    override fun signOut() {
        events += "signOut"
        account.value = null
    }

    override suspend fun deleteAccount(): AccountActionResult {
        events += "deleteAccount"
        if (deleteResult == AccountActionResult.Success) account.value = null
        return deleteResult
    }
}

/** [CloudUploadScheduler] that only counts the calls. */
class FakeUploadScheduler : CloudUploadScheduler {
    var scheduled = 0
    var cancelled = 0

    var deletesScheduled = 0

    override fun schedule() { scheduled++ }
    override fun cancel() { cancelled++ }
    override fun scheduleDelete() { deletesScheduled++ }
}
