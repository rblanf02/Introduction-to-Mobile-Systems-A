package com.steppy.app.data.cloud

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Remembers for which account this phone has already been offered the cloud backup for restore
 * (PROJECT_PLAN §5 "Cloud backup with an account"). Until then no upload may run, so a new
 * phone never overwrites a good cloud copy before the user has chosen to restore or keep it.
 *
 * Device state, not user data: it is not in the file backup (restoring it on another phone
 * would skip that phone's offer) and it is cleared on sign-out and by "Delete my data".
 */
interface CloudRestoreCheckStore {
    /** True when the restore offer for [uid] was answered, or there was nothing to restore. */
    suspend fun isDecided(uid: String): Boolean

    suspend fun markDecided(uid: String)

    suspend fun clear()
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
        prefs.edit().remove(KEY_DECIDED_UID).commit()
        Unit
    }

    private companion object {
        const val PREFERENCE_NAME = "steppy_cloud"
        const val KEY_DECIDED_UID = "restore_decided_uid"
    }
}
