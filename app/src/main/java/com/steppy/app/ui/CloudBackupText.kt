package com.steppy.app.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Texts of the cloud backup card in Profile, as pure functions so they can be unit tested. */
object CloudBackupText {

    /**
     * The "Last backed up …" line (PROJECT_PLAN §5 "Cloud backup with an account"):
     * "Last backed up today at 14:32", "… yesterday at 09:05", "… on 12 Dec at 18:40",
     * or "Not backed up from this phone yet" when [lastBackedUpAt] is null.
     */
    fun lastBackedUpLabel(lastBackedUpAt: Instant?, now: Instant, zone: ZoneId, locale: Locale): String {
        if (lastBackedUpAt == null) return "Not backed up from this phone yet"
        val time = lastBackedUpAt.atZone(zone)
        val today = now.atZone(zone).toLocalDate()
        val clock = time.format(DateTimeFormatter.ofPattern("HH:mm", locale))
        return when (time.toLocalDate()) {
            today -> "Last backed up today at $clock"
            today.minusDays(1) -> "Last backed up yesterday at $clock"
            else -> "Last backed up on ${time.format(DateTimeFormatter.ofPattern("d MMM", locale))} at $clock"
        }
    }
}
