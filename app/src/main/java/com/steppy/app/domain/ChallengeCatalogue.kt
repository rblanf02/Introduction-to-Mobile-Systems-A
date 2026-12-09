package com.steppy.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/** What a challenge counts. Every challenge is step-based or streak-based (PROJECT_PLAN §5). */
enum class ChallengeMetric(val unit: String) {
    /** Today's steps. */
    DAILY_STEPS("steps"),
    /** Current streak in days. */
    STREAK_DAYS("days"),
    /** Steps on Saturday and Sunday of the current week. */
    WEEKEND_STEPS("steps"),
    /** Steps in the current week. */
    WEEKLY_STEPS("steps"),
    /** Today's steps taken before noon. */
    STEPS_BEFORE_NOON("steps")
}

/**
 * A challenge as it is offered. Its target and XP are not fixed: [ChallengeTargets] works them out
 * from the user's daily goal, activity level and tier (PROJECT_PLAN §5 "Adaptive challenges").
 * It holds no user progress; that lives in the UI state and in the saved progress.
 *
 * @param id stable id, saved with the user's challenges. Never change or reuse one.
 * @param descriptionTemplate the description, with `{target}` where the formatted target goes
 * @param baseXpReward XP for tier 1
 * @param goalMultiplier tier-1 target as a multiple of the daily goal (step metrics only)
 * @param minTarget the smallest tier-1 target (step metrics only)
 * @param maxGoalMultiple the largest target at any tier, as a multiple of the daily goal (step metrics only)
 * @param legacyTarget the fixed target used before adaptive challenges, for challenges activated then
 * @param legacyXpReward the fixed XP used before adaptive challenges
 */
data class ChallengeDefinition(
    val id: String,
    val title: String,
    val descriptionTemplate: String,
    val metric: ChallengeMetric,
    val baseXpReward: Int,
    val goalMultiplier: Double = 0.0,
    val minTarget: Int = 0,
    val maxGoalMultiple: Double = 0.0,
    val legacyTarget: Int,
    val legacyXpReward: Int
) {
    val unit: String get() = metric.unit

    /** The description with [target] in it, e.g. "Reach 8,000 steps in a single day". */
    fun description(target: Int): String =
        descriptionTemplate.replace("{target}", String.format(Locale.getDefault(), "%,d", target))
}

/**
 * The values challenge progress is read from.
 *
 * @param weekendSteps steps on this week's Saturday and Sunday
 * @param stepsBeforeNoon steps before noon today
 */
data class ChallengeProgressInputs(
    val todaySteps: Int,
    val streak: Int,
    val weekSteps: Int,
    val weekendSteps: Int,
    val stepsBeforeNoon: Int
) {
    companion object {
        /**
         * Inputs when only today's steps are known.
         * Until the history is read (U7), weekend steps are today's steps on a Saturday or Sunday.
         *
         * @param stepsBeforeNoon today's steps by noon (see [MorningSteps]), 0 if unknown
         */
        fun forToday(
            date: LocalDate,
            todaySteps: Int,
            streak: Int,
            weekSteps: Int,
            stepsBeforeNoon: Int
        ) =
            ChallengeProgressInputs(
                todaySteps = todaySteps,
                streak = streak,
                weekSteps = weekSteps,
                weekendSteps = if (date.isWeekend()) todaySteps else 0,
                stepsBeforeNoon = stepsBeforeNoon
            )

        private fun LocalDate.isWeekend() =
            dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY
    }
}

/** The challenges built into the app. Steppy has no backend, so this list is the whole catalogue. */
object ChallengeCatalogue {

    const val BIG_DAY = "c1"
    const val STREAK_BUILDER = "c2"
    const val WEEKEND_WALKER = "c3"
    const val WEEKLY_TOTAL = "c4"
    const val MORNING_MOVER = "c5"

    /** In display order. The tier-1 numbers are in PROJECT_PLAN §5 "Adaptive challenges". */
    val ALL: List<ChallengeDefinition> = listOf(
        ChallengeDefinition(
            id = BIG_DAY,
            title = "Big Day",
            descriptionTemplate = "Reach {target} steps in a single day",
            metric = ChallengeMetric.DAILY_STEPS,
            baseXpReward = 100,
            goalMultiplier = 1.3,
            minTarget = 1000,
            maxGoalMultiple = 3.0,
            legacyTarget = 10000,
            legacyXpReward = 100
        ),
        ChallengeDefinition(
            id = STREAK_BUILDER,
            title = "Streak Builder",
            descriptionTemplate = "Keep your daily streak alive for {target} days",
            metric = ChallengeMetric.STREAK_DAYS,
            baseXpReward = 150,
            legacyTarget = 7,
            legacyXpReward = 150
        ),
        ChallengeDefinition(
            id = WEEKEND_WALKER,
            title = "Weekend Walker",
            descriptionTemplate = "Walk {target} steps this weekend",
            metric = ChallengeMetric.WEEKEND_STEPS,
            baseXpReward = 100,
            goalMultiplier = 2.0,
            minTarget = 2000,
            // 3 × the goal on each of the 2 days
            maxGoalMultiple = 6.0,
            legacyTarget = 15000,
            legacyXpReward = 100
        ),
        ChallengeDefinition(
            id = WEEKLY_TOTAL,
            title = "Weekly Total",
            descriptionTemplate = "Reach {target} steps in one week",
            metric = ChallengeMetric.WEEKLY_STEPS,
            baseXpReward = 250,
            goalMultiplier = 5.0,
            minTarget = 5000,
            // 3 × the goal on each of the 7 days
            maxGoalMultiple = 21.0,
            legacyTarget = 50000,
            legacyXpReward = 250
        ),
        ChallengeDefinition(
            id = MORNING_MOVER,
            title = "Morning Mover",
            descriptionTemplate = "Take {target} steps before noon",
            metric = ChallengeMetric.STEPS_BEFORE_NOON,
            baseXpReward = 120,
            goalMultiplier = 0.25,
            minTarget = 1000,
            // Never more than the whole daily goal before noon
            maxGoalMultiple = 1.0,
            legacyTarget = 2000,
            legacyXpReward = 120
        )
    )

    private val byId = ALL.associateBy { it.id }

    fun byId(id: String): ChallengeDefinition? = byId[id]

    /** The value [definition] counts, never below 0. The UI caps it at the challenge's target. */
    fun progress(definition: ChallengeDefinition, inputs: ChallengeProgressInputs): Int {
        val value = when (definition.metric) {
            ChallengeMetric.DAILY_STEPS -> inputs.todaySteps
            ChallengeMetric.STREAK_DAYS -> inputs.streak
            ChallengeMetric.WEEKEND_STEPS -> inputs.weekendSteps
            ChallengeMetric.WEEKLY_STEPS -> inputs.weekSteps
            ChallengeMetric.STEPS_BEFORE_NOON -> inputs.stepsBeforeNoon
        }
        return value.coerceAtLeast(0)
    }

    /** Progress for every challenge in the catalogue, by id. */
    fun progressById(inputs: ChallengeProgressInputs): Map<String, Int> =
        ALL.associate { it.id to progress(it, inputs) }
}
