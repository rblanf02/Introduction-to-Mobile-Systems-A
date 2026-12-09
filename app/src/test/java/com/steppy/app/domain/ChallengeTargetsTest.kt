package com.steppy.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChallengeTargetsTest {

    private fun def(id: String) = ChallengeCatalogue.byId(id)!!
    private val bigDay = def(ChallengeCatalogue.BIG_DAY)
    private val streak = def(ChallengeCatalogue.STREAK_BUILDER)
    private val weekend = def(ChallengeCatalogue.WEEKEND_WALKER)
    private val weekly = def(ChallengeCatalogue.WEEKLY_TOTAL)
    private val morning = def(ChallengeCatalogue.MORNING_MOVER)

    private val level = ActivityLevel.SOMEWHAT_ACTIVE

    private fun tierOne(definition: ChallengeDefinition, goal: Int) =
        ChallengeTargets.target(definition, goal, level, tier = 1)

    // Tier 1 from the Setup options (the table in PROJECT_PLAN §5)

    @Test
    fun tierOne_followsTheDailyGoal() {
        assertEquals(listOf(4000, 8000, 13000), listOf(3000, 6000, 10000).map { tierOne(bigDay, it) })
        assertEquals(listOf(6000, 12000, 20000), listOf(3000, 6000, 10000).map { tierOne(weekend, it) })
        assertEquals(listOf(15000, 30000, 50000), listOf(3000, 6000, 10000).map { tierOne(weekly, it) })
        assertEquals(listOf(1000, 1500, 2500), listOf(3000, 6000, 10000).map { tierOne(morning, it) })
    }

    @Test
    fun aJustStartingUser_isNotOffered10000StepsOnDayOne() {
        val target = ChallengeTargets.target(bigDay, 3000, ActivityLevel.JUST_STARTING, tier = 1)
        assertTrue(target < 10000)
    }

    @Test
    fun tierOne_neverGoesBelowTheMinimum() {
        assertEquals(1000, tierOne(bigDay, 500))
        assertEquals(1000, tierOne(morning, 500))
        assertEquals(2000, tierOne(weekend, 500))
        assertEquals(5000, tierOne(weekly, 500))
    }

    @Test
    fun stepTargets_areRoundedTo500() {
        listOf(500, 3000, 4200, 6000, 7777, 10000, 15000, 50000).forEach { goal ->
            ChallengeCatalogue.ALL.filter { it.metric != ChallengeMetric.STREAK_DAYS }.forEach { definition ->
                (1..10).forEach { tier ->
                    val target = ChallengeTargets.target(definition, goal, level, tier)
                    assertEquals("${definition.id} goal $goal tier $tier", 0, target % 500)
                }
            }
        }
    }

    @Test
    fun streakStart_followsTheActivityLevel() {
        assertEquals(3, ChallengeTargets.target(streak, 3000, ActivityLevel.JUST_STARTING, 1))
        assertEquals(5, ChallengeTargets.target(streak, 3000, ActivityLevel.SOMEWHAT_ACTIVE, 1))
        assertEquals(7, ChallengeTargets.target(streak, 3000, ActivityLevel.VERY_ACTIVE, 1))
    }

    @Test
    fun streakTarget_doesNotDependOnTheGoal() {
        assertEquals(
            ChallengeTargets.target(streak, 3000, level, 2),
            ChallengeTargets.target(streak, 15000, level, 2)
        )
    }

    // Tiers

    @Test
    fun eachTier_isHarder() {
        assertEquals(listOf(8000, 10000, 12500), (1..3).map { ChallengeTargets.target(bigDay, 6000, level, it) })
        assertEquals(listOf(5, 8, 11), (1..3).map { ChallengeTargets.target(streak, 6000, level, it) })
    }

    @Test
    fun stepTargets_neverGoDownAndStopAtTheCap() {
        ChallengeCatalogue.ALL.filter { it.metric != ChallengeMetric.STREAK_DAYS }.forEach { definition ->
            val targets = (1..30).map { ChallengeTargets.target(definition, 6000, level, it) }
            assertEquals(definition.id, targets.sorted(), targets)
        }
        // 3 × the goal for one day, 6 × for a weekend, 21 × for a week, 1 × before noon
        assertEquals(18000, ChallengeTargets.target(bigDay, 6000, level, 50))
        assertEquals(36000, ChallengeTargets.target(weekend, 6000, level, 50))
        assertEquals(126000, ChallengeTargets.target(weekly, 6000, level, 50))
        assertEquals(6000, ChallengeTargets.target(morning, 6000, level, 50))
    }

    @Test
    fun veryHighTiers_doNotOverflow() {
        assertEquals(18000, ChallengeTargets.target(bigDay, 6000, level, 1000))
        assertTrue(ChallengeTargets.xpReward(bigDay, 1000) > 0)
    }

    @Test
    fun xp_growsWithTheTierUpToFiveTimes() {
        assertEquals(listOf(100, 125, 155), (1..3).map { ChallengeTargets.xpReward(bigDay, it) })
        assertEquals(150, ChallengeTargets.xpReward(streak, 1))
        assertEquals(500, ChallengeTargets.xpReward(bigDay, 100))
        ChallengeCatalogue.ALL.forEach { assertEquals(it.baseXpReward, ChallengeTargets.xpReward(it, 1)) }
    }

    @Test(expected = IllegalArgumentException::class)
    fun tierZero_isRefused() {
        ChallengeTargets.target(bigDay, 6000, level, 0)
    }
}
