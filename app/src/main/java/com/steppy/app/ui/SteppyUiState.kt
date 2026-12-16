package com.steppy.app.ui

import com.steppy.app.data.cloud.CloudAccount
import com.steppy.app.data.repository.ProgressSnapshot
import com.steppy.app.data.repository.SavedChallenge
import com.steppy.app.data.settings.UserSettings
import com.steppy.app.domain.ActivityLevel
import com.steppy.app.domain.ChallengeCatalogue
import com.steppy.app.domain.ChallengeDefinition
import com.steppy.app.domain.ChallengeProgressInputs
import com.steppy.app.domain.ChallengeState
import com.steppy.app.domain.ChallengeTargets
import com.steppy.app.domain.DistanceEstimator
import com.steppy.app.domain.LevelProgress
import com.steppy.app.domain.MainMotivation
import com.steppy.app.domain.XpCalculator
import java.time.LocalDate

enum class Mascot(val displayName: String, val emoji: String) {
    SLOTH("Sloth", "🦥"),
    PUPPY("Puppy", "🐶"),
    OSTRICH("Ostrich", "🦤"),
    IGUANA("Iguana", "🦎")
}

/**
 * A catalogue challenge at the user's current tier, plus their progress on it.
 * [target] and [xpReward] follow the daily goal while the challenge is available, and stay fixed
 * once it is activated (PROJECT_PLAN §5 "Adaptive challenges").
 */
data class ChallengeUiItem(
    val definition: ChallengeDefinition,
    val tier: Int = 1,
    val target: Int,
    val xpReward: Int,
    val currentProgress: Int = 0,
    val isActive: Boolean = false,
    /** Only true between the evaluation that completes it and [withChallengeTiers]. */
    val isCompleted: Boolean = false
) {
    val id: String get() = definition.id
    val title: String get() = definition.title
    val description: String get() = definition.description(target)
    val targetProgress: Int get() = target
    val unit: String get() = definition.unit

    val progressFraction: Float
        get() = if (targetProgress > 0) {
            (currentProgress.toFloat() / targetProgress).coerceIn(0f, 1f)
        } else 0f

    companion object {
        /** [definition] at [tier], with the target and XP for [dailyGoal] and [level]. */
        fun forTier(
            definition: ChallengeDefinition,
            tier: Int,
            dailyGoal: Int,
            level: ActivityLevel
        ) = ChallengeUiItem(
            definition = definition,
            tier = tier,
            target = ChallengeTargets.target(definition, dailyGoal, level, tier),
            xpReward = ChallengeTargets.xpReward(definition, tier)
        )
    }
}

fun ChallengeUiItem.toChallengeState(): ChallengeState = ChallengeState(
    id = id,
    target = targetProgress,
    xpReward = xpReward,
    progress = currentProgress,
    isActive = isActive,
    isCompleted = isCompleted
)

/** Copies progress, active and completed from [states] onto the matching UI items. */
fun List<ChallengeUiItem>.withChallengeStates(states: List<ChallengeState>): List<ChallengeUiItem> {
    val byId = states.associateBy { it.id }
    return map { item ->
        val state = byId[item.id] ?: return@map item
        item.copy(
            currentProgress = state.progress.coerceIn(0, item.targetProgress),
            isActive = state.isActive,
            isCompleted = state.isCompleted
        )
    }
}

/**
 * Moves every completed challenge to its next tier (available again, with a harder target),
 * and works out the targets of the available challenges from the current goal and activity level.
 * Active challenges keep the target they were activated with.
 */
fun SteppyUiState.withChallengeTiers(): SteppyUiState = copy(
    challenges = challenges.map { item ->
        when {
            item.isCompleted -> ChallengeUiItem.forTier(item.definition, item.tier + 1, dailyGoal, activityLevel)
            item.isActive -> item
            else -> ChallengeUiItem.forTier(item.definition, item.tier, dailyGoal, activityLevel)
                .let { it.copy(currentProgress = item.currentProgress.coerceAtMost(it.targetProgress)) }
        }
    }
)

data class DayBarUi(
    val dayLabel: String,
    val fullDayName: String,
    val steps: Int,
    val goal: Int,
    val isToday: Boolean = false
) {
    val goalMet: Boolean get() = steps >= goal
    val fillFraction: Float get() = if (goal > 0) (steps.toFloat() / goal).coerceIn(0.12f, 1f) else 0.12f
}

data class SteppyUiState(
    /** False until the settings have been read from storage; nothing is shown or saved before. */
    val isLoaded: Boolean = false,
    val isOnboardingCompleted: Boolean = false,
    val username: String = "Walker",
    val dateLabel: String = "Tuesday, May 21",
    val motivation: MainMotivation = MainMotivation.MOVE_MORE,
    val activityLevel: ActivityLevel = ActivityLevel.SOMEWHAT_ACTIVE,
    val selectedMascot: Mascot = Mascot.SLOTH,
    val dailyGoal: Int = 10000,
    /** The day [todaySteps] belongs to. Null until the ViewModel sets it. */
    val todayDate: LocalDate? = null,
    val todaySteps: Int = 0,
    /**
     * Today's steps by noon, for "Morning Mover". Grows until noon, then stays. Kept in the
     * daily history (with the snapshot worker's value), not in the saved progress.
     */
    val stepsBeforeNoon: Int = 0,
    val currentStreak: Int = 0,
    /** Hearts: a new user has none; 1 is earned per 7-day streak (see StreakCalculator). */
    val streakFreezes: Int = 0,
    val weeklyActiveDays: Int = 0,
    val baseXP: Int = 0,
    val totalHistoricalSteps: Int = 0,
    val totalActiveDays: Int = 0,
    val isManualMode: Boolean = false,
    val remindersEnabled: Boolean = true,
    /** Optional height for the estimated distance; null = not set (default stride). */
    val heightCm: Int? = null,
    val language: String = "English",
    val statusBannerMessage: String? = null,
    val weeklyBars: List<DayBarUi> = defaultWeeklyBars(goal = 10000, todaySteps = 0),
    val challenges: List<ChallengeUiItem> = catalogueChallenges(dailyGoal, activityLevel)
) {
    val stepProgressFraction: Float
        get() = if (dailyGoal > 0) (todaySteps.toFloat() / dailyGoal).coerceIn(0f, 1f) else 0f

    val stepsRemaining: Int
        get() = (dailyGoal - todaySteps).coerceAtLeast(0)

    val isTodayGoalMet: Boolean
        get() = todaySteps >= dailyGoal

    /** Today's estimated distance (PROJECT_PLAN §5 "Estimated distance"). */
    val estimatedDistanceKm: Double
        get() = DistanceEstimator.distanceKm(todaySteps, heightCm)

    val totalXP: Int
        get() = baseXP + XpCalculator.dayXp(todaySteps, dailyGoal)

    private val levelProgress: LevelProgress
        get() = XpCalculator.levelProgress(totalXP)

    val level: Int
        get() = levelProgress.level

    val currentLevelMinXP: Int
        get() = levelProgress.currentLevelMinXp

    val nextLevelXP: Int
        get() = levelProgress.nextLevelXp

    val xpToNextLevel: Int
        get() = levelProgress.xpToNextLevel

    val levelProgressFraction: Float
        get() = levelProgress.fraction
}

/** The part of the state kept in [com.steppy.app.data.settings.SettingsRepository]. */
fun SteppyUiState.settings(): UserSettings = UserSettings(
    isOnboardingCompleted = isOnboardingCompleted,
    username = username,
    mascot = selectedMascot,
    mainGoal = motivation,
    activityLevel = activityLevel,
    dailyGoal = dailyGoal,
    isManualMode = isManualMode,
    remindersEnabled = remindersEnabled,
    heightCm = heightCm
)

fun SteppyUiState.withSettings(settings: UserSettings): SteppyUiState = copy(
    isOnboardingCompleted = settings.isOnboardingCompleted,
    username = settings.username,
    selectedMascot = settings.mascot,
    motivation = settings.mainGoal,
    activityLevel = settings.activityLevel,
    dailyGoal = settings.dailyGoal,
    isManualMode = settings.isManualMode,
    remindersEnabled = settings.remindersEnabled,
    heightCm = settings.heightCm,
    weeklyBars = defaultWeeklyBars(settings.dailyGoal, todaySteps)
).withChallengeTiers()

/** The part of the state kept in [com.steppy.app.data.repository.SteppyRepository]. */
fun SteppyUiState.progressSnapshot(): ProgressSnapshot = ProgressSnapshot(
    todayDate = todayDate,
    todaySteps = todaySteps,
    streak = currentStreak,
    baseXp = baseXP,
    challenges = withChallengeTiers().challenges
        .filter { it.isActive || it.tier > 1 }
        .map { SavedChallenge(it.id, it.tier, it.isActive, it.targetProgress, it.xpReward) }
)

/** Replaces today's progress and rebuilds the challenges from the catalogue. */
fun SteppyUiState.withProgress(progress: ProgressSnapshot): SteppyUiState {
    val inputs = ChallengeProgressInputs.forToday(
        date = progress.todayDate ?: LocalDate.now(),
        todaySteps = progress.todaySteps,
        streak = progress.streak,
        weekSteps = progress.todaySteps,
        // Read from the restored history right after
        stepsBeforeNoon = 0
    )
    val saved = progress.challenges.associateBy { it.id }
    val challenges = ChallengeCatalogue.ALL.map { definition ->
        val entry = saved[definition.id]
        val atTier = ChallengeUiItem.forTier(definition, entry?.tier ?: 1, dailyGoal, activityLevel)
        // An active challenge keeps the target and XP it was activated with
        val item = if (entry?.isActive == true) {
            atTier.copy(isActive = true, target = entry.target, xpReward = entry.xpReward)
        } else atTier
        item.copy(currentProgress = ChallengeCatalogue.progress(definition, inputs).coerceAtMost(item.targetProgress))
    }
    return copy(
        todayDate = progress.todayDate,
        todaySteps = progress.todaySteps,
        stepsBeforeNoon = 0,
        currentStreak = progress.streak,
        baseXP = progress.baseXp,
        totalHistoricalSteps = progress.todaySteps,
        weeklyBars = defaultWeeklyBars(dailyGoal, progress.todaySteps),
        challenges = challenges
    )
}

fun defaultWeeklyBars(goal: Int, todaySteps: Int): List<DayBarUi> = listOf(
    DayBarUi("L", "Monday", 0, goal),
    DayBarUi("M", "Tuesday", 0, goal),
    DayBarUi("X", "Wednesday", 0, goal),
    DayBarUi("J", "Thursday", 0, goal),
    DayBarUi("V", "Friday", 0, goal),
    DayBarUi("S", "Saturday", 0, goal),
    DayBarUi("D", "Sunday", todaySteps, goal, isToday = true)
)

/** Every catalogue challenge at tier 1, not active, with no progress. */
fun catalogueChallenges(dailyGoal: Int, level: ActivityLevel): List<ChallengeUiItem> =
    ChallengeCatalogue.ALL.map { ChallengeUiItem.forTier(it, tier = 1, dailyGoal, level) }

/**
 * The optional account and cloud backup, for the Profile screen
 * (PROJECT_PLAN §5 "Cloud backup with an account").
 *
 * @param isAvailable false when the app runs without cloud services (then nothing is offered)
 * @param account the signed-in user, or null when signed out
 * @param isBusy true while signing in, downloading or deleting, so buttons can wait
 */
data class CloudBackupUiState(
    val isAvailable: Boolean = false,
    val account: CloudAccount? = null,
    val isBusy: Boolean = false
)
