package com.steppy.app.data.cloud

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * The cloud backup's state on this phone (PROJECT_PLAN §5 "Cloud backup with an account"):
 *
 * - For which account this phone has already been offered the cloud backup for restore. Until
 *   then no upload may run, so a new phone never overwrites a good cloud copy before the user has
 *   chosen to restore or keep it.
 * - Which account's cloud copy still has to be deleted, after "Delete my data" ran offline. A
 *   background job deletes it once there is a connection; until then it is never offered for
 *   restore and no upload replaces it.
 * - When this phone last uploaded a backup, for the "Last backed up …" line in Profile.
 *
 * Device state, not user data: it is not in the backup (restoring it on another phone would skip
 * that phone's offer). The restore check and the last backup time are cleared on sign-out and by
 * "Delete my data"; a pending delete stays until the cloud copy is gone.
 */
interface CloudRestoreCheckStore {
    /** True when the restore offer for [uid] was answered, or there was nothing to restore. */
    suspend fun isDecided(uid: String): Boolean

    suspend fun markDecided(uid: String)

    /** Clears the restore check and the last backup time (sign-out, "Delete my data"). */
    suspend fun clear()

    /** The account whose cloud copy still has to be deleted, or null. */
    suspend fun pendingDeleteUid(): String?

    /** Remembers that [uid]'s cloud copy still has to be deleted; null when it is gone. */
    suspend fun setPendingDelete(uid: String?)

    /** When this phone last uploaded a backup; null when it hasn't since sign-in. Updates live. */
    fun lastBackedUpAt(): Flow<Instant?>

    suspend fun setLastBackedUpAt(time: Instant?)
}

/** [CloudRestoreCheckStore] in its own SharedPreferences file, read and written off the main thread. */
class SharedPreferencesCloudRestoreCheckStore(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : CloudRestoreCheckStore {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        appContext.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE)
    }

    override suspend fun isDecided(uid: String): Boolean = withContext(ioDispatcher) {
        prefs.getString(KEY_DECIDED_UID, null) == uid
    }

    override suspend fun markDecided(uid: String) = withContext(ioDispatcher) {
        // commit, so a worker that runs right after sees it
        prefs.edit().putString(KEY_DECIDED_UID, uid).commit()
        Unit
    }

    override suspend fun clear() = withContext(ioDispatcher) {
        prefs.edit().remove(KEY_DECIDED_UID).remove(KEY_LAST_BACKUP_MILLIS).commit()
        Unit
    }

    override suspend fun pendingDeleteUid(): String? = withContext(ioDispatcher) {
        prefs.getString(KEY_PENDING_DELETE_UID, null)
    }

    override suspend fun setPendingDelete(uid: String?) = withContext(ioDispatcher) {
        val editor = prefs.edit()
        if (uid == null) editor.remove(KEY_PENDING_DELETE_UID) else editor.putString(KEY_PENDING_DELETE_UID, uid)
        editor.commit()
        Unit
    }

    override fun lastBackedUpAt(): Flow<Instant?> = callbackFlow {
        fun read(): Instant? =
            if (prefs.contains(KEY_LAST_BACKUP_MILLIS)) Instant.ofEpochMilli(prefs.getLong(KEY_LAST_BACKUP_MILLIS, 0L))
            else null

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            // key is null when the whole file is cleared
            if (key == null || key == KEY_LAST_BACKUP_MILLIS) trySend(read())
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged().flowOn(ioDispatcher)

    override suspend fun setLastBackedUpAt(time: Instant?) = withContext(ioDispatcher) {
        val editor = prefs.edit()
        if (time == null) editor.remove(KEY_LAST_BACKUP_MILLIS) else editor.putLong(KEY_LAST_BACKUP_MILLIS, time.toEpochMilli())
        editor.commit()
        Unit
    }

    private companion object {
        const val PREFERENCE_NAME = "steppy_cloud"
        const val KEY_DECIDED_UID = "restore_decided_uid"
        const val KEY_PENDING_DELETE_UID = "pending_delete_uid"
        const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"
    }
}
