package com.steppy.app.data.cloud

import com.steppy.app.data.backup.Backup
import com.steppy.app.data.backup.BackupCodec
import com.steppy.app.data.repository.DailyHistoryRepository
import com.steppy.app.data.repository.SteppyRepository
import com.steppy.app.data.settings.SettingsRepository
import com.steppy.app.ui.progressSnapshot
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

/**
 * Builds the same backup as the QR transfer from the saved data and uploads it for the
 * signed-in user (PROJECT_PLAN §5 "Cloud backup with an account"). Run by
 * [com.steppy.app.platform.work.CloudBackupWorker].
 */
class CloudBackupUploader(
    private val accountRepository: AccountRepository,
    private val cloudBackupRepository: CloudBackupRepository,
    private val settingsRepository: SettingsRepository,
    private val steppyRepository: SteppyRepository,
    private val historyRepository: DailyHistoryRepository,
    private val restoreCheck: CloudRestoreCheckStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Instant = { Instant.now() }
) {

    /**
     * Uploads the saved data as of [today].
     *
     * Signed out: [CloudUploadResult.SignedOut] and nothing is sent. Before this phone has offered
     * the account's cloud backup for restore: [CloudUploadResult.AwaitingRestoreDecision] and
     * nothing is sent, so a new phone never overwrites it unasked. Before onboarding ends
     * there is nothing of the user's to back up: [CloudUploadResult.NothingToUpload], which also
     * keeps a fresh install from replacing a good cloud copy with empty data.
     *
     * If "Delete my data" couldn't delete the account's cloud copy (offline), that delete runs
     * first, so the deleted data is never left behind or overwritten out of order. A successful
     * upload records the time for "Last backed up …".
     */
    suspend fun upload(today: LocalDate): CloudUploadResult {
        val account = accountRepository.currentAccount.value ?: return CloudUploadResult.SignedOut
        if (!restoreCheck.isDecided(account.uid)) return CloudUploadResult.AwaitingRestoreDecision
        if (restoreCheck.pendingDeleteUid() == account.uid) {
            val deleted = cloudBackupRepository.deleteBackup(account.uid)
            if (deleted !is CloudUploadResult.Success) return deleted
            restoreCheck.setPendingDelete(null)
        }
        val settings = settingsRepository.load()
        if (!settings.isOnboardingCompleted) return CloudUploadResult.NothingToUpload

        val backup = withContext(ioDispatcher) {
            Backup(
                createdOn = today,
                settings = settings,
                progress = steppyRepository.loadInitialState().progressSnapshot(),
                history = historyRepository.exportAll()
            )
        }
        val result = cloudBackupRepository.uploadBackup(account.uid, BackupCodec.encode(backup))
        if (result is CloudUploadResult.Success) restoreCheck.setLastBackedUpAt(now())
        return result
    }
}
