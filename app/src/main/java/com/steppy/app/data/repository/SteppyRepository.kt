package com.steppy.app.data.repository

import android.content.Context
import com.steppy.app.domain.ChallengeCatalogue
import com.steppy.app.ui.SteppyUiState
import com.steppy.app.ui.progressSnapshot
import com.steppy.app.ui.withProgress
import java.time.LocalDate

/**
 * Loads and saves today's progress (steps, streak, XP, challenges), so storage can change
 * without touching any Compose screen. Settings are kept apart, in
 * [com.steppy.app.data.settings.SettingsRepository].
 */
interface SteppyRepository {
    /** Today's progress. Settings fields keep their defaults; the ViewModel fills them in. */
    fun loadInitialState(): SteppyUiState
    fun saveState(state: SteppyUiState)
    fun clearAllData()
}

/** Today's progress as it is stored: what [SteppyRepository] saves and a backup contains. */
data class ProgressSnapshot(
    /** The day [todaySteps] belongs to. Null in data saved before dates were stored. */
    val todayDate: LocalDate?,
    val todaySteps: Int,
    val streak: Int,
    /** XP from past days and completed challenges; today's step XP is added on top. */
    val baseXp: Int,
    /** Challenges with a tier above 1 or in progress. Others are at tier 1 and not active. */
    val challenges: List<SavedChallenge> = emptyList()
) {
    companion object {
        /** Highest tier accepted when reading saved or transferred data. */
        const val MAX_TIER = 1000
    }
}

/**
 * The user's progress on one challenge.
 *
 * @param tier the tier offered or in progress; tiers 1 to tier - 1 are completed
 * @param target the target fixed when the challenge was activated; unused when not active
 * @param xpReward the XP fixed when the challenge was activated; unused when not active
 */
data class SavedChallenge(
    val id: String,
    val tier: Int,
    val isActive: Boolean,
    val target: Int = 0,
    val xpReward: Int = 0
) {
    /** Text form for storage: `id|tier|active|target|xp`. */
    fun encode(): String = listOf(id, tier, if (isActive) 1 else 0, target, xpReward).joinToString("|")

    /** Whether the values are in range and the id is in the catalogue. */
    fun isValid(): Boolean =
        ChallengeCatalogue.byId(id) != null &&
            tier in 1..ProgressSnapshot.MAX_TIER &&
            (!isActive || (target > 0 && xpReward >= 0))

    companion object {
        /** Reads [encode]'s text; null if it is not valid. */
        fun decode(text: String): SavedChallenge? {
            val parts = text.split("|")
            if (parts.size != 5) return null
            val active = when (parts[2]) {
                "1" -> true
                "0" -> false
                else -> return null
            }
            return SavedChallenge(
                id = parts[0],
                tier = parts[1].toIntOrNull() ?: return null,
                isActive = active,
                target = parts[3].toIntOrNull() ?: return null,
                xpReward = parts[4].toIntOrNull() ?: return null
            ).takeIf { it.isValid() }
        }

        /**
         * Converts challenges saved before tiers existed: a completed challenge moves to tier 2,
         * an active one stays at tier 1 with the fixed target and XP it was activated with.
         * Unknown ids are dropped.
         */
        fun fromLegacy(active: Collection<String>, completed: Collection<String>): List<SavedChallenge> =
            (active + completed).distinct().sorted().mapNotNull { id ->
                val definition = ChallengeCatalogue.byId(id) ?: return@mapNotNull null
                if (id in completed) {
                    SavedChallenge(id, tier = 2, isActive = false)
                } else {
                    SavedChallenge(id, 1, true, definition.legacyTarget, definition.legacyXpReward)
                }
            }
    }
}

/**
 * Local implementation backed by SharedPreferences: the data survives an app restart.
 * The settings that used to be in this file are moved to DataStore on first launch.
 */
class LocalSteppyRepository(context: Context) : SteppyRepository {
    private val prefs = context.getSharedPreferences("steppy_local_db", Context.MODE_PRIVATE)

    override fun loadInitialState(): SteppyUiState {
        val snapshot = ProgressSnapshot(
            todayDate = prefs.getString("today_date", null)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            todaySteps = prefs.getInt("today_steps", 0),
            streak = prefs.getInt("streak", 0),
            baseXp = prefs.getInt("base_xp", 0),
            challenges = loadChallenges()
        )
        return SteppyUiState().withProgress(snapshot)
    }

    override fun saveState(state: SteppyUiState) {
        val snapshot = state.progressSnapshot()
        prefs.edit()
            // Never write the settings keys here: the DataStore migration would copy them again
            .putInt("today_steps", snapshot.todaySteps)
            .putString("today_date", snapshot.todayDate?.toString())
            .putInt("streak", snapshot.streak)
            .putInt("base_xp", snapshot.baseXp)
            .putStringSet(CHALLENGES, snapshot.challenges.map { it.encode() }.toSet())
            .remove(LEGACY_ACTIVE)
            .remove(LEGACY_COMPLETED)
            .apply()
    }

    /** Before tiers, only the ids of active and completed challenges were saved. */
    private fun loadChallenges(): List<SavedChallenge> {
        val saved = prefs.getStringSet(CHALLENGES, null)
        if (saved != null) return saved.mapNotNull { SavedChallenge.decode(it) }.sortedBy { it.id }
        return SavedChallenge.fromLegacy(
            active = prefs.getStringSet(LEGACY_ACTIVE, null).orEmpty(),
            completed = prefs.getStringSet(LEGACY_COMPLETED, null).orEmpty()
        )
    }

    private companion object {
        const val CHALLENGES = "challenges"
        const val LEGACY_ACTIVE = "active_challenges"
        const val LEGACY_COMPLETED = "completed_challenges"
    }

    override fun clearAllData() {
        prefs.edit().clear().apply()
    }
}