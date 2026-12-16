package com.steppy.app.ui

import com.steppy.app.data.backup.HistoryData
import com.steppy.app.data.local.DailyRecord
import com.steppy.app.data.local.ProgressBaseline
import com.steppy.app.data.local.StepSource
import com.steppy.app.data.local.mergedWith
import com.steppy.app.data.repository.DailyHistoryRepository
import com.steppy.app.data.repository.SteppyRepository
import com.steppy.app.data.repository.replayStreakBefore
import com.steppy.app.data.settings.SettingsRepository
import com.steppy.app.data.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** This week's days, the totals and the lost streak, read from the daily history for Today and Progress. */
@OptIn(ExperimentalCoroutinesApi::class)
class SteppyViewModelWeekTest {

    private class FakeHistory : DailyHistoryRepository {
        val records = mutableMapOf<LocalDate, DailyRecord>()
        var baseline: ProgressBaseline? = null
        override suspend fun saveDay(
            date: LocalDate,
            steps: Int,
            goal: Int,
            source: StepSource,
            stepsBeforeNoon: Int?
        ) {
            if (baseline == null) baseline = ProgressBaseline.newUser(date)
            records[date] = DailyRecord(date, steps, stepsBeforeNoon, goal, source).mergedWith(records[date])
        }
        override suspend fun getDay(date: LocalDate) = records[date]
        override suspend fun clearAll() { records.clear(); baseline = null }
        override suspend fun exportAll() =
            HistoryData(baseline, records.values.sortedBy { it.date }, emptyList())
        override suspend fun replaceAll(data: HistoryData) = Unit
        override suspend fun streakBefore(date: LocalDate) =
            replayStreakBefore(baseline, records.values.sortedBy { it.date }, date)
    }

    private class FakeProgress(var saved: SteppyUiState) : SteppyRepository {
        override fun loadInitialState(): SteppyUiState = saved
        override fun saveState(state: SteppyUiState) { saved = state }
        override fun clearAllData() { saved = SteppyUiState() }
    }

    private class FakeSettingsRepository(var settings: UserSettings) : SettingsRepository {
        override suspend fun load() = settings
        override suspend fun save(settings: UserSettings) { this.settings = settings }
        override suspend fun clear() { settings = UserSettings() }
    }

    // Monday 7 December 2026
    private val lastSunday = LocalDate.of(2026, 12, 6)
    private val monday = LocalDate.of(2026, 12, 7)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)
    private val thursday = monday.plusDays(3)

    private var clock = thursday
    private val history = FakeHistory()

    private fun record(date: LocalDate, steps: Int, goal: Int = 6000) {
        history.records[date] = DailyRecord(date, steps, null, goal, StepSource.SENSOR)
    }

    private fun viewModel(todayDate: LocalDate, todaySteps: Int = 0): SteppyViewModel {
        val state = SteppyUiState(
            isOnboardingCompleted = true,
            todayDate = todayDate,
            todaySteps = todaySteps,
            dailyGoal = 6000
        )
        return SteppyViewModel(
            FakeProgress(state),
            FakeSettingsRepository(state.settings()),
            history,
            timeOfDay = { LocalTime.of(15, 0) }
        ) { clock }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        history.baseline = ProgressBaseline.newUser(lastSunday)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun week_andTotals_comeFromTheHistory() {
        record(lastSunday, 8000)
        record(monday, 7000)
        record(tuesday, 3000)
        record(wednesday, 6500)

        val state = viewModel(thursday, todaySteps = 1000).uiState.value

        assertEquals(listOf(7000, 3000, 6500, 1000, 0, 0, 0), state.weeklyBars.map { it.steps })
        assertEquals(17500, state.weekSteps)
        assertEquals("Monday and Wednesday", 2, state.weeklyActiveDays)
        assertEquals("Last week's Sunday counts in the totals", 25500, state.totalHistoricalSteps)
        assertEquals(3, state.totalActiveDays)
        assertFalse(state.hasNoStepsYet)
    }

    @Test
    fun newUser_hasNoStepsYet() {
        history.baseline = null
        val state = viewModel(thursday).uiState.value
        assertTrue(state.hasNoStepsYet)
        assertEquals(0, state.weekSteps)
        assertFalse(state.showStreakLost)
    }

    @Test
    fun aNewDay_addsTheDayThatEnded_toTheWeek() {
        record(monday, 7000)
        clock = tuesday
        val vm = viewModel(monday, todaySteps = 7000)
        clock = wednesday
        vm.checkDayRollover()

        val state = vm.uiState.value
        assertEquals(listOf(7000, 0, 0, 0, 0, 0, 0), state.weeklyBars.map { it.steps })
        assertEquals(1, state.totalActiveDays)
        assertEquals(wednesday, state.todayDate)
    }

    @Test
    fun missedDay_withoutHearts_showsTheStreakLost() {
        record(monday, 7000)
        record(tuesday, 6500)
        // Wednesday missed, no hearts left

        val state = viewModel(thursday).uiState.value

        assertEquals(0, state.currentStreak)
        assertEquals(wednesday, state.streakLostOn)
        assertTrue(state.showStreakLost)
    }

    @Test
    fun reachingTheGoalAgain_hidesTheStreakLost() {
        record(monday, 7000)
        record(tuesday, 6500)
        val vm = viewModel(thursday)

        vm.addSteps(6000)

        assertEquals(1, vm.uiState.value.currentStreak)
        assertFalse(vm.uiState.value.showStreakLost)
    }

    @Test
    fun streakLostMoreThanAWeekAgo_isNotShownAnyMore() {
        record(monday, 7000)
        clock = monday.plusDays(10)
        val state = viewModel(clock).uiState.value
        assertEquals(tuesday, state.streakLostOn)
        assertFalse(state.showStreakLost)
    }
}
