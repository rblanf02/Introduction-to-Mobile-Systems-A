package com.steppy.app.data.backup

import com.steppy.app.data.repository.ProgressSnapshot
import com.steppy.app.data.repository.SavedChallenge
import com.steppy.app.data.settings.UserSettings
import com.steppy.app.domain.ActivityLevel
import com.steppy.app.domain.MainMotivation
import com.steppy.app.ui.Mascot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.zip.CRC32

class SessionQrCodecTest {

    private val today = LocalDate.of(2026, 12, 8)

    private val settings = UserSettings(
        isOnboardingCompleted = true,
        username = "Test walker",
        mascot = Mascot.PUPPY,
        mainGoal = MainMotivation.MOVE_MORE,
        activityLevel = ActivityLevel.JUST_STARTING,
        dailyGoal = 3000,
        isManualMode = false,
        remindersEnabled = true
    )

    private val challenges = listOf(
        SavedChallenge("c1", tier = 2, isActive = true, target = 5000, xpReward = 125),
        SavedChallenge("c3", tier = 4, isActive = false)
    )

    private val progress = ProgressSnapshot(today, 1200, 3, 450, challenges)

    private fun decodeValid(text: String): Backup {
        val result = SessionQrCodec.decode(text)
        assertTrue("Expected a valid code, got $result", result is BackupReadResult.Valid)
        return (result as BackupReadResult.Valid).backup
    }

    private fun invalidReason(text: String): String {
        val result = SessionQrCodec.decode(text)
        assertTrue("Expected invalid, got $result", result is BackupReadResult.Invalid)
        return (result as BackupReadResult.Invalid).reason
    }

    /** Puts a correct checksum on [body], to test the checks behind it. */
    private fun withCrc(body: String): String {
        val crc = CRC32().apply { update(body.toByteArray(Charsets.UTF_8)) }
        return "$body|%08x".format(crc.value)
    }

    @Test
    fun roundTrip_keepsTiersAndActiveTargets() {
        val code = SessionQrCodec.encode(today, settings, progress, totalActiveDays = 10)
        assertTrue(code.startsWith("SQ2|"))

        val restored = decodeValid(code)
        assertEquals(challenges, restored.progress.challenges)
        assertEquals(settings, restored.settings)
        assertEquals(listOf("c1"), restored.history.challenges.map { it.challengeId })
    }

    @Test
    fun oldSq1Code_isStillRead() {
        val code = withCrc("SQ1|Walker|0|100|2|500|2|6000|1|0|c1:0,c2:1|2026-12-08")
        assertEquals(
            listOf(
                SavedChallenge("c1", tier = 1, isActive = true, target = 10000, xpReward = 100),
                SavedChallenge("c2", tier = 2, isActive = false)
            ),
            decodeValid(code).progress.challenges
        )
    }

    @Test
    fun badChallenges_areRefused() {
        val start = "SQ2|Walker|0|100|2|500|2|6000|1|0"
        assertTrue(invalidReason(withCrc("$start|c99:1:0:0:0|2026-12-08")).contains("Unknown challenge"))
        assertTrue(invalidReason(withCrc("$start|c1:0:0:0:0|2026-12-08")).contains("Invalid challenge"))
        assertTrue(invalidReason(withCrc("$start|c1:1:1|2026-12-08")).contains("Invalid challenge format"))
        assertTrue(invalidReason(withCrc("$start|c1:2:0:0:0,c1:3:0:0:0|2026-12-08")).contains("Invalid challenge format"))
        assertTrue(
            invalidReason(withCrc("$start|c1:1:1:1000:100,c2:1:1:5:150,c3:1:1:2000:100,c4:1:1:5000:250|2026-12-08"))
                .contains("Too many active")
        )
    }

    @Test
    fun damagedCode_isRefused() {
        val code = SessionQrCodec.encode(today, settings, progress, totalActiveDays = 10)
        assertTrue(invalidReason(code.replace("c3:4", "c3:5")).contains("damaged"))
    }
}
