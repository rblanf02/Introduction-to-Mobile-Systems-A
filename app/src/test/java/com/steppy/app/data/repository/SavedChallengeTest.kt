package com.steppy.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedChallengeTest {

    @Test
    fun encodeAndDecode_roundTrip() {
        listOf(
            SavedChallenge("c1", tier = 3, isActive = true, target = 12500, xpReward = 155),
            SavedChallenge("c2", tier = 2, isActive = false)
        ).forEach { assertEquals(it, SavedChallenge.decode(it.encode())) }
    }

    @Test
    fun decode_refusesBadText() {
        listOf(
            "",
            "c1|1|1|8000",
            "c99|1|0|0|0",
            "c1|0|0|0|0",
            "c1|1|2|8000|100",
            "c1|x|1|8000|100",
            // Active needs a target
            "c1|1|1|0|100",
            "c1|${ProgressSnapshot.MAX_TIER + 1}|0|0|0"
        ).forEach { assertNull(it, SavedChallenge.decode(it)) }
    }

    @Test
    fun legacyChallenges_completedMoveToTierTwo_activeKeepTheirOldTarget() {
        assertEquals(
            listOf(
                SavedChallenge("c1", tier = 1, isActive = true, target = 10000, xpReward = 100),
                SavedChallenge("c4", tier = 2, isActive = false),
                // Completed challenges stayed active before tiers; completed wins
                SavedChallenge("c5", tier = 2, isActive = false)
            ),
            SavedChallenge.fromLegacy(active = listOf("c5", "c1", "c99"), completed = listOf("c4", "c5"))
        )
    }
}
