package com.steppy.app.ui

import com.steppy.app.domain.DayProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeekBarsTest {

    private val monday = LocalDate.of(2026, 12, 14)
    private val wednesday = monday.plusDays(2)

    @Test
    fun alwaysMondayToSunday_inEnglish() {
        val bars = weekBars(wednesday, emptyList(), todaySteps = 0, todayGoal = 6000)
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), bars.map { it.dayLabel })
        assertEquals("Wednesday", bars[2].fullDayName)
    }

    @Test
    fun earlierDays_comeFromTheHistory_withTheirOwnGoal() {
        val bars = weekBars(
            wednesday,
            listOf(DayProgress(monday, 7000, 5000), DayProgress(monday.plusDays(1), 3000, 6000)),
            todaySteps = 2000,
            todayGoal = 6000
        )
        assertEquals(7000, bars[0].steps)
        assertEquals(5000, bars[0].goal)
        assertTrue(bars[0].goalMet)
        assertFalse(bars[1].goalMet)
        assertEquals(2000, bars[2].steps)
        assertTrue(bars[2].isToday)
    }

    @Test
    fun laterDays_areEmpty() {
        val bars = weekBars(wednesday, emptyList(), todaySteps = 9000, todayGoal = 6000)
        for (bar in bars.drop(3)) {
            assertTrue(bar.isFuture)
            assertEquals(0f, bar.fillFraction, 0f)
            assertFalse(bar.goalMet)
        }
    }

    @Test
    fun daysOfLastWeek_areLeftOut() {
        val lastSunday = monday.minusDays(1)
        val bars = weekBars(wednesday, listOf(DayProgress(lastSunday, 8000, 6000)), 0, 6000)
        assertEquals(0, bars.sumOf { it.steps })
    }

    @Test
    fun dayWithoutSteps_hasAnEmptyBar() {
        val bars = weekBars(wednesday, emptyList(), todaySteps = 0, todayGoal = 6000)
        assertEquals(0f, bars[0].fillFraction, 0f)
    }

    @Test
    fun dateLabel_isTheRealDate() {
        assertEquals("Wednesday, December 16", SteppyUiState(todayDate = wednesday).dateLabel)
    }
}
