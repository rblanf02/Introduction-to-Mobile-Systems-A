package com.steppy.app.data.backup

import com.steppy.app.data.local.DailyRecord
import com.steppy.app.data.local.ProgressBaseline
import com.steppy.app.data.local.StepSource
import com.steppy.app.data.local.UserChallenge
import com.steppy.app.data.repository.ProgressSnapshot
import com.steppy.app.data.repository.SavedChallenge
import com.steppy.app.data.settings.UserSettings
import com.steppy.app.domain.ActivityLevel
import com.steppy.app.domain.ChallengeCatalogue
import com.steppy.app.domain.ChallengeEvaluator
import com.steppy.app.domain.MainMotivation
import com.steppy.app.ui.Mascot
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.zip.CRC32

/**
 * Encodes and decodes a compact (~80-110 byte) QR payload containing the user's
 * current session state and a CRC32 checksum, completely offline.
 *
 * Format:
 * SQ2|nickname|mascotIdx|baseXp|streak|todaySteps|activeDays|dailyGoal|activityIdx|mainGoalIdx|challenges|date|crc32
 *
 * challenges is `-` or comma-separated `id:tier:active:target:xp` ([SavedChallenge]).
 * SQ1 codes (before tiers) are still read: there, challenges are `id:0` (active) or `id:1` (completed).
 */
object SessionQrCodec {

    private const val PREFIX = "SQ2"
    private const val LEGACY_PREFIX = "SQ1"
    private const val EXPECTED_PARTS = 13

    fun encode(
        today: LocalDate,
        settings: UserSettings,
        progress: ProgressSnapshot,
        totalActiveDays: Int
    ): String {
        val safeName = settings.username
            .replace("|", " ")
            .replace("\n", " ")
            .trim()
            .ifEmpty { "Walker" }
            .take(BackupCodec.MAX_USERNAME_LENGTH)

        val challengeTokens = progress.challenges
            .sortedBy { it.id }
            .map { it.encode().replace("|", ":") }
        val challengesField = if (challengeTokens.isEmpty()) "-" else challengeTokens.joinToString(",")

        val body = listOf(
            PREFIX,
            safeName,
            settings.mascot.ordinal.toString(),
            progress.baseXp.coerceAtLeast(0).toString(),
            progress.streak.coerceAtLeast(0).toString(),
            progress.todaySteps.coerceIn(0, BackupCodec.MAX_STEPS).toString(),
            totalActiveDays.coerceAtLeast(0).toString(),
            settings.dailyGoal.coerceIn(BackupCodec.GOAL_RANGE).toString(),
            settings.activityLevel.ordinal.toString(),
            settings.mainGoal.ordinal.toString(),
            challengesField,
            (progress.todayDate ?: today).toString()
        ).joinToString("|")

        return "$body|${crc32Hex(body)}"
    }

    fun decode(raw: String): BackupReadResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return BackupReadResult.Invalid("The QR code is empty.")

        val parts = trimmed.split("|")
        if (parts.size != EXPECTED_PARTS || (parts[0] != PREFIX && parts[0] != LEGACY_PREFIX)) {
            return BackupReadResult.Invalid("This isn't a Steppy session QR code.")
        }

        val body = parts.subList(0, EXPECTED_PARTS - 1).joinToString("|")
        val expectedCrc = parts.last().lowercase()
        if (crc32Hex(body) != expectedCrc) {
            return BackupReadResult.Invalid("The QR code is damaged or incomplete.")
        }

        return try {
            val nickname = parts[1].trim()
            check(nickname.isNotEmpty() && nickname.length <= BackupCodec.MAX_USERNAME_LENGTH) {
                "The nickname in the QR code isn't valid."
            }

            val mascot = Mascot.entries.getOrNull(parts[2].toInt())
                ?: throw IllegalArgumentException("Invalid mascot.")
            val baseXp = parts[3].toInt().also { check(it >= 0) { "Invalid XP." } }
            val streak = parts[4].toInt().also { check(it >= 0) { "Invalid streak." } }
            val todaySteps = parts[5].toInt().also { check(it in 0..BackupCodec.MAX_STEPS) { "Invalid steps." } }
            val activeDays = parts[6].toInt().also { check(it >= 0) { "Invalid active days." } }
            val dailyGoal = parts[7].toInt().also { check(it in BackupCodec.GOAL_RANGE) { "Invalid daily goal." } }
            val activityLevel = ActivityLevel.entries.getOrNull(parts[8].toInt())
                ?: throw IllegalArgumentException("Invalid activity level.")
            val mainGoal = MainMotivation.entries.getOrNull(parts[9].toInt())
                ?: throw IllegalArgumentException("Invalid main goal.")

            val tokens = if (parts[10] == "-") emptyList() else parts[10].split(",")
            val challenges = if (parts[0] == LEGACY_PREFIX) {
                legacyChallenges(tokens)
            } else {
                tokens.map { token ->
                    val fields = token.split(":")
                    check(fields.size == 5) { "Invalid challenge format." }
                    check(ChallengeCatalogue.byId(fields[0]) != null) { "Unknown challenge in QR code." }
                    SavedChallenge.decode(fields.joinToString("|"))
                        ?: throw IllegalArgumentException("Invalid challenge in QR code.")
                }
            }
            check(challenges.map { it.id }.toSet().size == challenges.size) { "Invalid challenge format." }
            check(challenges.count { it.isActive } <= ChallengeEvaluator.MAX_ACTIVE) { "Too many active challenges." }

            val date = LocalDate.parse(parts[11])

            val settings = UserSettings(
                isOnboardingCompleted = true,
                username = nickname,
                mascot = mascot,
                mainGoal = mainGoal,
                activityLevel = activityLevel,
                dailyGoal = dailyGoal,
                isManualMode = false,
                remindersEnabled = true
            )

            val progress = ProgressSnapshot(
                todayDate = date,
                todaySteps = todaySteps,
                streak = streak,
                baseXp = baseXp,
                challenges = challenges
            )

            // Preserve streak & active days in Room baseline so refreshStreak() keeps them intact
            val streakBefore = (streak - if (todaySteps >= dailyGoal) 1 else 0).coerceAtLeast(0)
            val activeDaysBefore = (activeDays - if (todaySteps > 0) 1 else 0).coerceAtLeast(0)

            val history = HistoryData(
                baseline = ProgressBaseline(
                    asOf = date,
                    xpBefore = baseXp,
                    streakBefore = streakBefore,
                    heartsBefore = 0,
                    activeDaysBefore = activeDaysBefore
                ),
                days = if (todaySteps > 0) {
                    listOf(
                        DailyRecord(
                            date = date,
                            steps = todaySteps,
                            stepsBeforeNoon = null,
                            goal = dailyGoal,
                            source = StepSource.MANUAL
                        )
                    )
                } else {
                    emptyList()
                },
                challenges = challenges.filter { it.isActive }.map {
                    UserChallenge(challengeId = it.id, activatedOn = date, completedOn = null)
                }
            )

            BackupReadResult.Valid(
                Backup(
                    createdOn = date,
                    settings = settings,
                    progress = progress,
                    history = history
                )
            )
        } catch (e: DateTimeParseException) {
            BackupReadResult.Invalid("The QR code contains an invalid date.")
        } catch (e: IllegalArgumentException) {
            BackupReadResult.Invalid(e.message ?: "The QR code data isn't valid.")
        } catch (e: IllegalStateException) {
            BackupReadResult.Invalid(e.message ?: "The QR code data isn't valid.")
        }
    }

    /** SQ1 tokens: `id:0` active, `id:1` completed. */
    private fun legacyChallenges(tokens: List<String>): List<SavedChallenge> {
        val active = mutableListOf<String>()
        val completed = mutableListOf<String>()
        for (token in tokens) {
            val kv = token.split(":")
            check(kv.size == 2) { "Invalid challenge format." }
            check(ChallengeCatalogue.byId(kv[0]) != null) { "Unknown challenge in QR code." }
            when (kv[1]) {
                "0" -> active += kv[0]
                "1" -> completed += kv[0]
                else -> throw IllegalArgumentException("Invalid challenge status.")
            }
        }
        return SavedChallenge.fromLegacy(active, completed)
    }

    private fun crc32Hex(text: String): String {
        val crc = CRC32()
        crc.update(text.toByteArray(Charsets.UTF_8))
        return "%08x".format(crc.value)
    }
}