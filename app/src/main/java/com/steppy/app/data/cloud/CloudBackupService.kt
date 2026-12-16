package com.steppy.app.data.cloud

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

/**
 * Starts and stops the background cloud jobs ([com.steppy.app.platform.work.CloudBackupWorker]
 * and [com.steppy.app.platform.work.CloudDeleteWorker]). An interface, so the data layer and the
 * ViewModel don't need WorkManager or a `Context`.
 */
interface CloudUploadScheduler {
    /** Uploads once a connection is available; replaces an upload that is still waiting. */
    fun schedule()

    /** Drops an upload that has not run yet. */
    fun cancel()

    /** Deletes the pending cloud copy ([CloudRestoreCheckStore.pendingDeleteUid]) once online. */
    fun scheduleDelete()
}

/**
 * The account and cloud backup actions the app offers (PROJECT_PLAN §5 "Cloud backup with an
 * account", §7 Privacy). Keeps the rule that an account's cloud backup is offered for restore
 * before any upload can overwrite it, and deletes the cloud copy together with the account.
 */
class CloudBackupService(
    private val accounts: AccountRepository,
    private val backups: CloudBackupRepository,
    private val restoreCheck: CloudRestoreCheckStore,
    private val uploads: CloudUploadScheduler
) {
    val currentAccount: StateFlow<CloudAccount?> get() = accounts.currentAccount

    /** When this phone last uploaded a backup, for "Last backed up …"; null when it hasn't. */
    fun lastBackedUpAt(): Flow<Instant?> = restoreCheck.lastBackedUpAt()

    suspend fun signUp(email: String, password: String): AuthResult =
        accounts.signUp(email, password).also { resumePendingDelete(it) }

    suspend fun signIn(email: String, password: String): AuthResult =
        accounts.signIn(email, password).also { resumePendingDelete(it) }

    /** Signed back in to an account whose cloud copy still has to be deleted: delete it once online. */
    private suspend fun resumePendingDelete(result: AuthResult) {
        if (result is AuthResult.Success && restoreCheck.pendingDeleteUid() == result.account.uid) {
            uploads.scheduleDelete()
        }
    }

    /** True when [uid]'s cloud backup was already offered for restore on this phone. */
    suspend fun isRestoreDecided(uid: String): Boolean = restoreCheck.isDecided(uid)

    /**
     * Downloads [uid]'s backup for restore. When there is nothing to restore (no backup, or one
     * that can't be read), the next upload may replace it, so uploads are allowed from now on.
     */
    suspend fun downloadForRestore(uid: String): CloudDownloadResult {
        // The user deleted this copy with "Delete my data"; it is only still there because the
        // phone was offline. Never offer it back.
        if (restoreCheck.pendingDeleteUid() == uid) {
            restoreCheck.markDecided(uid)
            return CloudDownloadResult.NotFound
        }
        val result = backups.downloadBackup(uid)
        if (result is CloudDownloadResult.NotFound || result is CloudDownloadResult.Invalid) {
            restoreCheck.markDecided(uid)
        }
        return result
    }

    /** The user restored [uid]'s cloud backup or chose to keep this phone's data. */
    suspend fun onRestoreDecided(uid: String) = restoreCheck.markDecided(uid)

    /** Starts an upload when signed in; returns false when signed out. */
    fun scheduleUpload(): Boolean {
        if (accounts.currentAccount.value == null) return false
        uploads.schedule()
        return true
    }

    /** Signs out; a waiting upload is dropped and the next sign-in offers a restore again. */
    suspend fun signOut() {
        uploads.cancel()
        restoreCheck.clear()
        accounts.signOut()
    }

    /**
     * Deletes the signed-in user's cloud backup ("Delete my data"); the user stays signed in.
     * Offline (a retryable [CloudUploadResult.Error]) the delete is remembered and a background
     * job finishes it once there is a connection; until then that copy is never offered for
     * restore and no upload replaces it. The stored restore check and last backup time are
     * cleared either way. Signed out: only that clearing, and [CloudUploadResult.SignedOut].
     */
    suspend fun deleteBackup(): CloudUploadResult {
        restoreCheck.clear()
        val account = accounts.currentAccount.value ?: return CloudUploadResult.SignedOut
        uploads.cancel()
        val result = backups.deleteBackup(account.uid)
        when {
            result is CloudUploadResult.Success -> restoreCheck.setPendingDelete(null)
            result is CloudUploadResult.Error && result.isRetryable -> {
                restoreCheck.setPendingDelete(account.uid)
                uploads.scheduleDelete()
            }
        }
        return result
    }

    /**
     * Run by the background delete job: deletes the cloud copy that "Delete my data" couldn't
     * delete offline. It needs that account to be signed in (the security rules only let the
     * owner delete); otherwise it waits, and signing in again restarts it.
     */
    suspend fun retryPendingDelete(): CloudUploadResult {
        val uid = restoreCheck.pendingDeleteUid() ?: return CloudUploadResult.Success
        val account = accounts.currentAccount.value
        if (account?.uid != uid) return CloudUploadResult.SignedOut
        val result = backups.deleteBackup(uid)
        if (result is CloudUploadResult.Success) restoreCheck.setPendingDelete(null)
        return result
    }

    /**
     * Deletes the cloud backup, then the account. Offline nothing is deleted. If the backup is
     * deleted but the account can't be (Firebase wants a recent sign-in), the user is signed out
     * and the error says to sign in again and repeat it.
     */
    suspend fun deleteAccount(): AccountActionResult {
        val account = accounts.currentAccount.value ?: return AccountActionResult.Error(NOT_SIGNED_IN)
        // Offline nothing is deleted here (no background retry): the account must go with it
        restoreCheck.clear()
        uploads.cancel()
        val deleted = backups.deleteBackup(account.uid)
        if (deleted is CloudUploadResult.Success) restoreCheck.setPendingDelete(null)
        if (deleted is CloudUploadResult.Error) {
            return AccountActionResult.Error("${deleted.message} Nothing was deleted.")
        }
        return when (val result = accounts.deleteAccount()) {
            AccountActionResult.Success -> result
            is AccountActionResult.Error -> {
                accounts.signOut()
                AccountActionResult.Error(
                    "Your cloud backup was deleted, but the account wasn't: ${result.message}"
                )
            }
        }
    }

    companion object {
        const val NOT_SIGNED_IN = "You are not signed in."
    }
}
