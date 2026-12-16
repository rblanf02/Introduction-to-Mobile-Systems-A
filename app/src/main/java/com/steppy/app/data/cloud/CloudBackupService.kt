package com.steppy.app.data.cloud

import kotlinx.coroutines.flow.StateFlow

/**
 * Starts and stops the background cloud upload ([com.steppy.app.platform.work.CloudBackupWorker]).
 * An interface, so the data layer and the ViewModel don't need WorkManager or a `Context`.
 */
interface CloudUploadScheduler {
    /** Uploads once a connection is available; replaces an upload that is still waiting. */
    fun schedule()

    /** Drops an upload that has not run yet. */
    fun cancel()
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

    suspend fun signUp(email: String, password: String): AuthResult = accounts.signUp(email, password)

    suspend fun signIn(email: String, password: String): AuthResult = accounts.signIn(email, password)

    /** True when [uid]'s cloud backup was already offered for restore on this phone. */
    suspend fun isRestoreDecided(uid: String): Boolean = restoreCheck.isDecided(uid)

    /**
     * Downloads [uid]'s backup for restore. When there is nothing to restore (no backup, or one
     * that can't be read), the next upload may replace it, so uploads are allowed from now on.
     */
    suspend fun downloadForRestore(uid: String): CloudDownloadResult {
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
     * Deletes the signed-in user's cloud backup ("Delete my data"). Needs a connection: offline
     * it returns a retryable [CloudUploadResult.Error] and the cloud copy stays. Either way the
     * stored restore check is cleared, so the next sign-in or app start checks the cloud again
     * and no upload runs before it. Signed out: only that clearing, and [CloudUploadResult.SignedOut].
     */
    suspend fun deleteBackup(): CloudUploadResult {
        restoreCheck.clear()
        val account = accounts.currentAccount.value ?: return CloudUploadResult.SignedOut
        uploads.cancel()
        return backups.deleteBackup(account.uid)
    }

    /**
     * Deletes the cloud backup, then the account. Offline nothing is deleted. If the backup is
     * deleted but the account can't be (Firebase wants a recent sign-in), the user is signed out
     * and the error says to sign in again and repeat it.
     */
    suspend fun deleteAccount(): AccountActionResult {
        if (accounts.currentAccount.value == null) return AccountActionResult.Error(NOT_SIGNED_IN)
        val deleted = deleteBackup()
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
