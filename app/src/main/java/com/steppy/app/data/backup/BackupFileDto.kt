package com.steppy.app.data.backup

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

// The backup file as it is written. Dates are ISO strings (yyyy-MM-dd) and enums are their names,
// so the file stays readable and doesn't change when Room or the UI classes change.
// Change a field only together with BackupCodec.VERSION.

@Serializable
internal data class BackupFileDto(
    val format: String,
    val version: Int,
    /** CRC32 of [data], as 8 hex digits. */
    val checksum: String,
    val data: BackupDataDto
)

@Serializable
internal data class BackupDataDto(
    val createdOn: String,
    val settings: SettingsDto,
    val progress: ProgressDto,
    val baseline: BaselineDto? = null,
    val days: List<DayDto> = emptyList(),
    val challenges: List<UserChallengeDto> = emptyList()
)

@Serializable
internal data class SettingsDto(
    val onboarded: Boolean,
    val username: String,
    val mascot: String,
    val mainGoal: String,
    val activityLevel: String,
    val dailyGoal: Int,
    val manualMode: Boolean,
    val reminders: Boolean,
    /**
     * Version 3: optional height in cm. Left out of the JSON when null, so version 1 and 2
     * files still have the same checksum when they are read.
     */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val heightCm: Int? = null
)

@Serializable
internal data class ProgressDto(
    val todayDate: String? = null,
    val todaySteps: Int,
    val streak: Int,
    val xp: Int,
    /** Version 1 only: ids of the active challenges. */
    val activeChallenges: List<String> = emptyList(),
    /** Version 1 only: ids of the completed challenges. */
    val completedChallenges: List<String> = emptyList(),
    /**
     * Version 2: tier, and the fixed target and XP of active challenges. Left out of the JSON when
     * null, so a version 1 file still has the same checksum when it is read.
     */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val challenges: List<SavedChallengeDto>? = null
)

@Serializable
internal data class SavedChallengeDto(
    val id: String,
    val tier: Int,
    val active: Boolean,
    val target: Int = 0,
    val xpReward: Int = 0
)

@Serializable
internal data class BaselineDto(
    val asOf: String,
    val xpBefore: Int,
    val streakBefore: Int,
    val heartsBefore: Int,
    val activeDaysBefore: Int
)

@Serializable
internal data class DayDto(
    val date: String,
    val steps: Int,
    val stepsBeforeNoon: Int? = null,
    val goal: Int,
    val source: String
)

@Serializable
internal data class UserChallengeDto(
    val id: String,
    val activatedOn: String,
    val completedOn: String? = null
)
