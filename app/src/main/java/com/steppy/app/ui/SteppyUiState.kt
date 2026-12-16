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
import com.steppy.app.domain.DayProgress
import com.steppy.app.domain.Distance
import com.steppy.app.domain.LevelProgress
import com.steppy.app.domain.MainMotivation
import com.steppy.app.domain.XpCalculator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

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

/** One day of this week in the Progress chart. */
data class DayBarUi(
    /** Short day name, such as "Mon". */
    val dayLabel: String,
    val fullDayName: String,
    val steps: Int,
    /** The goal that applied on that day. */
    val goal: Int,
    val isToday: Boolean = false,
    /** A day later this week: nothing to show yet. */
    val isFuture: Boolean = false
) {
    val goalMet: Boolean get() = !isFuture && goal > 0 && steps >= goal

    /** How full the bar is: empty with no steps, and a small part at least once there are some. */
    val fillFraction: Float
        get() {
            if (isFuture || goal <= 0 || steps <= 0) return 0f
            return (steps.toFloat() / goal).coerceIn(0.08f, 1f)
        }
}

/** "Tuesday, December 15": the date under every screen title. */
private val DATE_LABEL_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)

data class SteppyUiState(
    /** False until the settings have been read from storage; nothing is shown or saved before. */
    val isLoaded: Boolean = false,
    val isOnboardingCompleted: Boolean = false,
    val username: String = "Walker",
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
    /** The last day a streak was lost (see StreakState.streakLostOn), or null if it never happened. */
    val streakLostOn: LocalDate? = null,
    val baseXP: Int = 0,
    /** The days of this week before today, read from the daily history. */
    val earlierDaysThisWeek: List<DayProgress> = emptyList(),
    /** Steps of every day before today in the daily history. */
    val stepsBeforeToday: Int = 0,
    /** Days before today with the goal met, from the daily history. */
    val activeDaysBeforeToday: Int = 0,
    val isManualMode: Boolean = false,
    val remindersEnabled: Boolean = true,
    val statusBannerMessage: String? = null,
    val challenges: List<ChallengeUiItem> = catalogueChallenges(dailyGoal, activityLevel)
) {
    val dateLabel: String
        get() = todayDate?.format(DATE_LABEL_FORMAT) ?: ""

    /** Monday to Sunday of this week; days after today are empty. */
    val weeklyBars: List<DayBarUi>
        get() = weekBars(todayDate ?: LocalDate.now(), earlierDaysThisWeek, todaySteps, dailyGoal)

    /** Steps walked this week, today included. */
    val weekSteps: Int
        get() = weeklyBars.sumOf { it.steps }

    /** Days this week with the goal met, today included. */
    val weeklyActiveDays: Int
        get() = weeklyBars.count { it.goalMet }

    /** Steps walked since the user started, today included. */
    val totalHistoricalSteps: Int
        get() = stepsBeforeToday + todaySteps

    /** Days with the goal met since the user started, today included. */
    val totalActiveDays: Int
        get() = activeDaysBeforeToday + if (isTodayGoalMet) 1 else 0

    /** Nothing walked yet: Today and Progress show their first-day message. */
    val hasNoStepsYet: Boolean
        get() = totalHistoricalSteps == 0

    /**
     * The streak was lost in the last week and no new one has started: Today explains what
     * happened. It goes away once today's goal is met, or a week after.
     */
    val showStreakLost: Boolean
        get() {
            val lostOn = streakLostOn ?: return false
            val today = todayDate ?: return false
            return currentStreak == 0 && !lostOn.isBefore(today.minusDays(7))
        }

    /** Roughly how far the user walked today, such as "3.8 km". */
    val todayDistanceLabel: String
        get() = Distance.label(todaySteps)

    val stepProgressFraction: Float
        get() = if (dailyGoal > 0) (todaySteps.toFloat() / dailyGoal).coerceIn(0f, 1f) else 0f

    val stepsRemaining: Int
        get() = (dailyGoal - todaySteps).coerceAtLeast(0)

    val isTodayGoalMet: Boolean
        get() = todaySteps >= dailyGoal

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
    remindersEnabled = remindersEnabled
)

fun SteppyUiState.withSettings(settings: UserSettings): SteppyUiState = copy(
    isOnboardingCompleted = settings.isOnboardingCompleted,
    username = settings.username,
    selectedMascot = settings.mascot,
    motivation = settings.mainGoal,
    activityLevel = settings.activityLevel,
    dailyGoal = settings.dailyGoal,
    isManualMode = settings.isManualMode,
    remindersEnabled = settings.remindersEnabled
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
        challenges = challenges
    )
}

/**
 * Monday to Sunday of the week of [today]. Earlier days come from [earlierDays] (0 steps when
 * missing), today from [todaySteps], and later days are empty.
 */
fun weekBars(
    today: LocalDate,
    earlierDays: List<DayProgress>,
    todaySteps: Int,
    todayGoal: Int
): List<DayBarUi> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val byDate = earlierDays.associateBy { it.date }
    val bars = ArrayList<DayBarUi>()
    for (offset in 0L..6L) {
        val date = monday.plusDays(offset)
        val shortName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        val fullName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val bar = when {
            date == today -> DayBarUi(shortName, fullName, todaySteps, todayGoal, isToday = true)
            date.isAfter(today) -> DayBarUi(shortName, fullName, 0, todayGoal, isFuture = true)
            else -> {
                val day = byDate[date]
                DayBarUi(shortName, fullName, day?.steps ?: 0, day?.goal ?: todayGoal)
            }
        }
        bars.add(bar)
    }
    return bars
}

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
 * @param lastBackedUpAt the last successful upload from this phone
 * @param signInError the message to show in the sign-in dialog, which stays open until sign-in works
 */
data class CloudBackupUiState(
    val isAvailable: Boolean = false,
    val account: CloudAccount? = null,
    val isBusy: Boolean = false,
    /** When this phone last uploaded a backup ("Last backed up …"); null when it hasn't yet. */
    val lastBackedUpAt: Instant? = null,
    /** Why the last sign-in or sign-up failed, shown in the sign-in dialog; null when none. */
    val signInError: String? = null
)
