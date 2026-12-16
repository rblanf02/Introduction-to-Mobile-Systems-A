package com.steppy.app.data.cloud

import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.memoryCacheSettings
import kotlinx.coroutines.withTimeoutOrNull

/** The stored cloud document as it is on the server, before any validation. */
data class StoredBackupDocument(
    /** Null when the field is missing or not a string. */
    val backupJson: String?,
    /** Server time of the last upload; null when missing. */
    val updatedAtEpochMillis: Long?
)

/**
 * A cloud call that failed.
 *
 * @param message shown to the user
 * @param isRetryable true when trying again later may work (no connection, server busy)
 */
class CloudStoreException(message: String, val isRetryable: Boolean) : Exception(message)

/**
 * The raw backup document at `users/{uid}` (PROJECT_PLAN §5 "Cloud backup with an account").
 * The only class that talks to Firestore, kept behind an interface so the cloud backup logic
 * can be tested on the JVM with a fake. Every function throws [CloudStoreException] on failure.
 */
interface BackupDocumentStore {
    suspend fun write(uid: String, backupJson: String, formatVersion: Int)

    /** The document, or null when the user has never backed up. */
    suspend fun read(uid: String): StoredBackupDocument?

    suspend fun delete(uid: String)
}

/**
 * [BackupDocumentStore] on Cloud Firestore. The document has exactly the fields `firestore.rules`
 * allows: `uid`, `backupJson`, `formatVersion` and `updatedAt` (server time).
 */
class FirestoreBackupDocumentStore(
    private val db: FirebaseFirestore
) : BackupDocumentStore {

    override suspend fun write(uid: String, backupJson: String, formatVersion: Int) {
        val document = hashMapOf<String, Any>(
            FIELD_UID to uid,
            FIELD_BACKUP_JSON to backupJson,
            FIELD_FORMAT_VERSION to formatVersion,
            FIELD_UPDATED_AT to FieldValue.serverTimestamp()
        )
        call { db.collection(COLLECTION_USERS).document(uid).set(document).awaitResult() }
    }

    override suspend fun read(uid: String): StoredBackupDocument? {
        // From the server only: a restore must never use an old cached copy
        val snapshot = call {
            db.collection(COLLECTION_USERS).document(uid).get(Source.SERVER).awaitResult()
        }
        if (!snapshot.exists()) return null
        return StoredBackupDocument(
            backupJson = snapshot.get(FIELD_BACKUP_JSON) as? String,
            updatedAtEpochMillis = snapshot.getTimestamp(FIELD_UPDATED_AT)?.toDate()?.time
        )
    }

    override suspend fun delete(uid: String) {
        call { db.collection(COLLECTION_USERS).document(uid).delete().awaitResult() }
    }

    /**
     * Runs one Firestore call and turns its failures into [CloudStoreException].
     * A write made offline stays pending in Firestore, so the call gives up after
     * [NETWORK_TIMEOUT_MS] and the caller can try again later.
     */
    private suspend fun <T> call(block: suspend () -> T): T {
        // Wrapped, because a write's own result is null (Void) and must not look like a timeout
        val completed = try {
            withTimeoutOrNull(NETWORK_TIMEOUT_MS) { Completed(block()) }
        } catch (e: FirebaseFirestoreException) {
            throw CloudStoreException(mapFirestoreError(e), isRetryable = e.code in RETRYABLE_CODES)
        }
        if (completed == null) throw CloudStoreException(NO_CONNECTION, isRetryable = true)
        return completed.value
    }

    private class Completed<T>(val value: T)

    companion object {
        const val COLLECTION_USERS = "users"
        const val FIELD_UID = "uid"
        const val FIELD_BACKUP_JSON = "backupJson"
        const val FIELD_FORMAT_VERSION = "formatVersion"
        const val FIELD_UPDATED_AT = "updatedAt"

        /** Longest wait for the server before a call counts as "no connection". */
        const val NETWORK_TIMEOUT_MS = 30_000L

        private const val NO_CONNECTION =
            "No internet connection. Try again when you're back online."

        private val RETRYABLE_CODES = setOf(
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
            FirebaseFirestoreException.Code.ABORTED
        )

        /**
         * The store on the default Firestore instance, with an in-memory cache only: the backup
         * holds step history (§7 Privacy), so Firestore keeps no second copy on the phone that
         * "Delete my data" would miss. Call once per process, before anything else uses Firestore.
         */
        fun create(): FirestoreBackupDocumentStore {
            val db = Firebase.firestore
            db.firestoreSettings = firestoreSettings {
                setLocalCacheSettings(memoryCacheSettings {})
            }
            return FirestoreBackupDocumentStore(db)
        }

        internal fun mapFirestoreError(error: FirebaseFirestoreException): String = when (error.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE -> NO_CONNECTION
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "You don't have permission to access this cloud backup. Try signing in again."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session expired. Please sign in again."
            else -> error.localizedMessage ?: "Cloud backup failed. Please try again."
        }
    }
}
