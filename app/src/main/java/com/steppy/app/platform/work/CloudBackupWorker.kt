package com.steppy.app.platform.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.steppy.app.SteppyApplication
import com.steppy.app.data.cloud.CloudUploadResult
import com.steppy.app.data.cloud.CloudUploadScheduler
import java.time.LocalDate

/** What WorkManager does after an upload attempt. */
enum class CloudUploadOutcome { SUCCESS, RETRY, FAILURE }

/**
 * The rules of [CloudBackupWorker] as pure functions, so they can be tested on the JVM
 * (PROJECT_PLAN §5 "Cloud backup with an account").
 */
object CloudBackupWorkPolicy {
    /** The upload waits until the phone has a connection, so offline the app works the same. */
    val REQUIRED_NETWORK: NetworkType = NetworkType.CONNECTED

    /**
     * Done, or nothing to do (signed out, restore not offered yet, onboarding not finished) → done.
     * Lost the connection or the server was busy → WorkManager tries again with backoff.
     * Anything else (invalid data, no permission) would fail again → stop.
     */
    fun outcomeOf(result: CloudUploadResult): CloudUploadOutcome = when (result) {
        CloudUploadResult.Success,
        CloudUploadResult.SignedOut,
        CloudUploadResult.AwaitingRestoreDecision,
        CloudUploadResult.NothingToUpload -> CloudUploadOutcome.SUCCESS
        is CloudUploadResult.Error ->
            if (result.isRetryable) CloudUploadOutcome.RETRY else CloudUploadOutcome.FAILURE
    }

    fun constraints(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(REQUIRED_NETWORK)
            .build()
}

/**
 * Uploads the backup to the cloud for the signed-in user (PROJECT_PLAN §5 "Cloud backup with
 * an account"). Runs only with a connection, so in airplane mode the upload waits and the app
 * works the same. Signed out, or before the cloud backup was offered for restore, it sends
 * nothing and succeeds.
 */
class CloudBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as SteppyApplication).container
        // A job left from a build with Firebase: nothing to upload to in this one
        if (!container.isCloudAvailable) return Result.success()
        val result = container.cloudBackupUploader.upload(LocalDate.now())
        return when (CloudBackupWorkPolicy.outcomeOf(result)) {
            CloudUploadOutcome.SUCCESS -> Result.success()
            CloudUploadOutcome.RETRY -> Result.retry()
            CloudUploadOutcome.FAILURE -> Result.failure()
        }
    }

    /** [CloudUploadScheduler] on WorkManager. */
    class Scheduler(context: Context) : CloudUploadScheduler {
        private val appContext = context.applicationContext

        /**
         * Uploads once a connection is available. Replaces a waiting upload: the job reads the
         * data when it runs, so one upload with the latest data is enough.
         */
        override fun schedule() {
            val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
                .setConstraints(CloudBackupWorkPolicy.constraints())
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        override fun cancel() {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_NAME)
        }

        /** Deletes the pending cloud copy once a connection is available; one job at a time. */
        override fun scheduleDelete() {
            val request = OneTimeWorkRequestBuilder<CloudDeleteWorker>()
                .setConstraints(CloudBackupWorkPolicy.constraints())
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                CloudDeleteWorker.UNIQUE_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }

    private companion object {
        const val UNIQUE_NAME = "cloud_backup"
    }
}

/**
 * Finishes a "Delete my data" that couldn't delete the cloud copy because the phone was offline
 * (PROJECT_PLAN §5 "Cloud backup with an account", §7). Runs only with a connection and tries
 * again with backoff, like [CloudBackupWorker].
 */
class CloudDeleteWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as SteppyApplication).container
        val service = container.cloudBackupService ?: return Result.success()
        return when (CloudBackupWorkPolicy.outcomeOf(service.retryPendingDelete())) {
            CloudUploadOutcome.SUCCESS -> Result.success()
            CloudUploadOutcome.RETRY -> Result.retry()
            CloudUploadOutcome.FAILURE -> Result.failure()
        }
    }

    internal companion object {
        const val UNIQUE_NAME = "cloud_delete"
    }
}
