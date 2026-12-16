package com.steppy.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class CloudBackupTextTest {

    private val zone: ZoneId = ZoneId.of("Europe/Madrid")
    private val now: Instant = Instant.parse("2026-12-16T17:00:00Z") // 18:00 in Madrid

    private fun label(time: Instant?) = CloudBackupText.lastBackedUpLabel(time, now, zone, Locale.ENGLISH)

    @Test
    fun noBackupYet() {
        assertEquals("Not backed up from this phone yet", label(null))
    }

    @Test
    fun today_showsTheLocalTime() {
        assertEquals("Last backed up today at 15:32", label(Instant.parse("2026-12-16T14:32:00Z")))
    }

    @Test
    fun yesterday() {
        assertEquals("Last backed up yesterday at 09:05", label(Instant.parse("2026-12-15T08:05:00Z")))
    }

    @Test
    fun earlier_showsTheDate() {
        assertEquals("Last backed up on 12 Dec at 19:40", label(Instant.parse("2026-12-12T18:40:00Z")))
    }

    @Test
    fun theDayFollowsTheLocalZone_notUtc() {
        // 23:30 UTC on the 15th is already the 16th in Madrid
        assertEquals("Last backed up today at 00:30", label(Instant.parse("2026-12-15T23:30:00Z")))
    }
}
