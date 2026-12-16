package com.steppy.app.data.cloud

import com.steppy.app.data.backup.Backup
import com.steppy.app.data.backup.BackupCodec
import com.steppy.app.data.backup.HistoryData
import com.steppy.app.data.repository.ProgressSnapshot
import com.steppy.app.data.settings.UserSettings
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CloudBackupValidationTest {

    @Test
    fun `valid BackupCodec payload passes cloud upload validation`() {
        val json = BackupCodec.encode(
            Backup(
                createdOn = LocalDate.of(2026, 12, 15),
                settings = UserSettings(isOnboardingCompleted = true, username = "Alex"),
                progress = ProgressSnapshot(
                    todayDate = LocalDate.of(2026, 12, 15),
                    todaySteps = 2500,
                    streak = 2,
                    baseXp = 150
                ),
                history = HistoryData(baseline = null, days = emptyList(), challenges = emptyList())
            )
        )
        assertNull(FirestoreCloudBackupRepository.validatePayloadForUpload(json))
    }

    @Test
    fun `blank or malformed payload is rejected before cloud upload`() {
        assertNotNull(FirestoreCloudBackupRepository.validatePayloadForUpload(""))
        assertNotNull(FirestoreCloudBackupRepository.validatePayloadForUpload("{not valid}"))
    }

    @Test
    fun `email and password validation rejects invalid inputs`() {
        assertNotNull(FirebaseAccountRepository.validateCredentials("", "secret123"))
        assertNotNull(FirebaseAccountRepository.validateCredentials("not-an-email", "secret123"))
        assertNotNull(FirebaseAccountRepository.validateCredentials("alex@example.com", "12345"))
        assertNull(FirebaseAccountRepository.validateCredentials("alex@example.com", "123456"))
    }
}
