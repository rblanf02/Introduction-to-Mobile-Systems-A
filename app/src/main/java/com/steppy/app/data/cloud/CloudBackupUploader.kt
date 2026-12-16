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
import java.time.LocalDate

/**
 * Builds the same backup as "Backup to file" from the saved data and uploads it for the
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
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Uploads the saved data as of [today].
     *
     * Signed out: [CloudUploadResult.SignedOut] and nothing is sent. Before this phone has offered
     * the account's cloud backup for restore: [CloudUploadResult.AwaitingRestoreDecision] and
     * nothing is sent, so a new phone never overwrites it unasked. Before onboarding ends
     * there is nothing of the user's to back up, so nothing is sent either: this keeps a fresh
     * install from replacing a good cloud copy with empty data.
     */
    suspend fun upload(today: LocalDate): CloudUploadResult {
        val account = accountRepository.currentAccount.value ?: return CloudUploadResult.SignedOut
        if (!restoreCheck.isDecided(account.uid)) return CloudUploadResult.AwaitingRestoreDecision
        val settings = settingsRepository.load()
        if (!settings.isOnboardingCompleted) return CloudUploadResult.Success

        val backup = withContext(ioDispatcher) {
            Backup(
                createdOn = today,
                settings = settings,
                progress = steppyRepository.loadInitialState().progressSnapshot(),
                history = historyRepository.exportAll()
            )
        }
        return cloudBackupRepository.uploadBackup(account.uid, BackupCodec.encode(backup))
    }
}
