package com.steppy.app.domain

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Adaptive challenge targets (PROJECT_PLAN §5 "Adaptive challenges").
 *
 * - Tier 1 comes from the options picked in Setup: step targets are a multiple of the daily goal,
 *   and the streak length follows the activity level.
 * - Completing tier n unlocks tier n + 1: step targets × [TIER_GROWTH], streak + [STREAK_TIER_DAYS]
 *   days, XP × [TIER_GROWTH].
 * - Step targets are rounded to [STEP_ROUNDING] and never go above the definition's cap, so a high
 *   tier stays achievable.
 *
 * The difficulty only goes up after a completion; failing or ignoring a challenge never lowers it.
 */
object ChallengeTargets {

    const val STEP_ROUNDING = 500
    const val TIER_GROWTH = 1.25
    const val STREAK_TIER_DAYS = 3
    const val XP_ROUNDING = 5

    /** XP stops growing after this multiple of the tier-1 XP, so challenges can't dwarf daily XP. */
    const val MAX_XP_MULTIPLE = 5

    /** Streak length for tier 1. */
    fun streakStart(level: ActivityLevel): Int = when (level) {
        ActivityLevel.JUST_STARTING -> 3
        ActivityLevel.SOMEWHAT_ACTIVE -> 5
        ActivityLevel.VERY_ACTIVE -> 7
    }

    fun target(definition: ChallengeDefinition, dailyGoal: Int, level: ActivityLevel, tier: Int): Int {
        require(tier >= 1) { "Tiers start at 1." }
        if (definition.metric == ChallengeMetric.STREAK_DAYS) {
            return streakStart(level) + STREAK_TIER_DAYS * (tier - 1)
        }
        val goal = dailyGoal.coerceAtLeast(1)
        val tierOne = maxOf(roundSteps(definition.goalMultiplier * goal), definition.minTarget)
        val cap = maxOf(roundStepsDown(definition.maxGoalMultiple * goal), tierOne)
        val grown = roundSteps(tierOne * growth(tier))
        return grown.coerceIn(tierOne, cap)
    }

    fun xpReward(definition: ChallengeDefinition, tier: Int): Int {
        require(tier >= 1) { "Tiers start at 1." }
        val multiple = growth(tier).coerceAtMost(MAX_XP_MULTIPLE.toDouble())
        return roundTo(definition.baseXpReward * multiple, XP_ROUNDING)
    }

    private fun growth(tier: Int): Double = TIER_GROWTH.pow(tier - 1)

    /** Nearest multiple of [STEP_ROUNDING], at least [STEP_ROUNDING]. */
    private fun roundSteps(value: Double): Int = roundTo(value, STEP_ROUNDING).coerceAtLeast(STEP_ROUNDING)

    private fun roundStepsDown(value: Double): Int =
        ((value / STEP_ROUNDING).toInt() * STEP_ROUNDING).coerceAtLeast(STEP_ROUNDING)

    private fun roundTo(value: Double, step: Int): Int {
        // Doubles above Int.MAX_VALUE saturate in roundToInt; the caps bring them back down
        val steps = (value / step).coerceAtMost(Int.MAX_VALUE.toDouble() / step).roundToInt()
        return steps * step
    }
}
