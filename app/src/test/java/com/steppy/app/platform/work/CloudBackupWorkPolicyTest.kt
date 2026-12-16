package com.steppy.app.platform.work

import androidx.work.NetworkType
import com.steppy.app.data.cloud.CloudUploadResult
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudBackupWorkPolicyTest {

    @Test
    fun upload_requiresAConnectedNetwork_soItWaitsOffline() {
        assertEquals(NetworkType.CONNECTED, CloudBackupWorkPolicy.REQUIRED_NETWORK)
        assertEquals(NetworkType.CONNECTED, CloudBackupWorkPolicy.constraints().requiredNetworkType)
    }

    @Test
    fun outcome_mapsEveryUploadResult() {
        val results = listOf(
            CloudUploadResult.Success,
            CloudUploadResult.SignedOut,
            CloudUploadResult.AwaitingRestoreDecision,
            CloudUploadResult.NothingToUpload,
            CloudUploadResult.Error("No internet connection.", isRetryable = true),
            CloudUploadResult.Error("No permission.", isRetryable = false),
            CloudUploadResult.Error("Backup is too large for cloud storage.")
        )

        val outcomes = results.map { CloudBackupWorkPolicy.outcomeOf(it) }

        assertEquals(
            listOf(
                CloudUploadOutcome.SUCCESS,
                CloudUploadOutcome.SUCCESS,
                CloudUploadOutcome.SUCCESS,
                CloudUploadOutcome.SUCCESS,
                CloudUploadOutcome.RETRY,
                CloudUploadOutcome.FAILURE,
                CloudUploadOutcome.FAILURE
            ),
            outcomes
        )
    }
}
