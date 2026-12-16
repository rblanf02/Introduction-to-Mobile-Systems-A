package com.steppy.app.data.cloud

import com.steppy.app.data.backup.Backup
import com.steppy.app.data.backup.BackupCodec
import com.steppy.app.data.backup.BackupReadResult

/** A validated cloud backup downloaded from Firestore together with its server timestamp. */
data class CloudBackupSnapshot(
    val backup: Backup,
    val updatedAtEpochMillis: Long?
)

sealed interface CloudUploadResult {
    data object Success : CloudUploadResult
    /** Nobody is signed in, so there is nothing to back up to; not an error. */
    data object SignedOut : CloudUploadResult
    /**
     * The cloud backup has not been offered for restore on this phone yet, so nothing is sent:
     * an upload now could overwrite it ([CloudRestoreCheckStore]). Not an error.
     */
    data object AwaitingRestoreDecision : CloudUploadResult
    /** Onboarding isn't finished, so there is none of the user's data to send yet. Not an error. */
    data object NothingToUpload : CloudUploadResult
    /**
     * @param message shown to the user
     * @param isRetryable true when trying again later may work (no connection, server busy)
     */
    data class Error(val message: String, val isRetryable: Boolean = false) : CloudUploadResult
}

sealed interface CloudDownloadResult {
    data class Found(val snapshot: CloudBackupSnapshot) : CloudDownloadResult
    data object NotFound : CloudDownloadResult
    /** @param reason shown to the user; the same reasons as a file restore */
    data class Invalid(val reason: String) : CloudDownloadResult
    data class Error(val message: String) : CloudDownloadResult
}

/**
 * Stores and retrieves the user's [BackupCodec] JSON backup in Firestore at `users/{uid}`
 * (PROJECT_PLAN §5 "Cloud backup with an account").
 */
interface CloudBackupRepository {
    suspend fun uploadBackup(uid: String, backupJson: String): CloudUploadResult

    /** Downloads the backup and checks it with [BackupCodec.decode], like a file restore. */
    suspend fun downloadBackup(uid: String): CloudDownloadResult

    suspend fun deleteBackup(uid: String): CloudUploadResult
}

/**
 * [CloudBackupRepository] on the Firestore document in [store]. Checks the JSON before it is
 * uploaded and after it is downloaded, so a damaged or edited cloud copy is refused before
 * anything uses it.
 */
class FirestoreCloudBackupRepository(
    private val store: BackupDocumentStore
) : CloudBackupRepository {

    override suspend fun uploadBackup(uid: String, backupJson: String): CloudUploadResult {
        if (uid.isBlank()) return CloudUploadResult.Error("Sign in before backing up.")
        val validationError = validatePayloadForUpload(backupJson)
        if (validationError != null) return CloudUploadResult.Error(validationError)

        return try {
            store.write(uid, backupJson, BackupCodec.VERSION)
            CloudUploadResult.Success
        } catch (e: CloudStoreException) {
            CloudUploadResult.Error(e.message.orEmpty(), e.isRetryable)
        }
    }

    override suspend fun downloadBackup(uid: String): CloudDownloadResult {
        if (uid.isBlank()) return CloudDownloadResult.Error("Sign in before restoring.")

        val document = try {
            store.read(uid)
        } catch (e: CloudStoreException) {
            return CloudDownloadResult.Error(e.message.orEmpty())
        } ?: return CloudDownloadResult.NotFound

        val backupJson = document.backupJson
            ?: return CloudDownloadResult.Invalid("Cloud backup is missing its data.")
        return when (val decoded = BackupCodec.decode(backupJson)) {
            is BackupReadResult.Valid ->
                CloudDownloadResult.Found(CloudBackupSnapshot(decoded.backup, document.updatedAtEpochMillis))
            is BackupReadResult.Invalid -> CloudDownloadResult.Invalid(decoded.reason)
        }
    }

    override suspend fun deleteBackup(uid: String): CloudUploadResult {
        if (uid.isBlank()) return CloudUploadResult.Error("Sign in before deleting cloud data.")

        return try {
            store.delete(uid)
            CloudUploadResult.Success
        } catch (e: CloudStoreException) {
            CloudUploadResult.Error(e.message.orEmpty(), e.isRetryable)
        }
    }

    companion object {
        /** Same cap as `firestore.rules`, so uploads stay well under Firestore's 1 MiB document limit. */
        const val MAX_BACKUP_CHARS = 900_000

        /** Null when [backupJson] may be uploaded; otherwise the reason, shown to the user. */
        internal fun validatePayloadForUpload(backupJson: String): String? {
            if (backupJson.isBlank()) return "Backup data is empty."
            if (backupJson.length > MAX_BACKUP_CHARS) {
                return "Backup is too large for cloud storage."
            }
            return when (val decoded = BackupCodec.decode(backupJson)) {
                is BackupReadResult.Valid -> null
                is BackupReadResult.Invalid -> decoded.reason
            }
        }
    }
}
