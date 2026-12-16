package com.steppy.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.steppy.app.data.backup.Backup
import com.steppy.app.data.backup.BackupCodec
import com.steppy.app.data.backup.BackupReadResult
import com.steppy.app.data.cloud.AccountActionResult
import com.steppy.app.data.cloud.AuthResult
import com.steppy.app.data.cloud.CloudBackupService
import com.steppy.app.data.cloud.CloudDownloadResult
import com.steppy.app.data.cloud.CloudUploadResult
import com.steppy.app.data.local.StepSource
import com.steppy.app.data.local.toDayProgress
import com.steppy.app.data.repository.DailyHistoryRepository
import com.steppy.app.data.repository.SteppyRepository
import com.steppy.app.data.settings.SettingsRepository
import com.steppy.app.data.settings.UserSettings
import com.steppy.app.domain.ActivationResult
import com.steppy.app.domain.ActivityLevel
import com.steppy.app.domain.ChallengeCatalogue
import com.steppy.app.domain.ChallengeEvaluation
import com.steppy.app.domain.ChallengeEvaluator
import com.steppy.app.domain.ChallengeProgressInputs
import com.steppy.app.domain.DayProgress
import com.steppy.app.domain.MainMotivation
import com.steppy.app.domain.MorningSteps
import com.steppy.app.domain.StreakCalculator
import com.steppy.app.domain.StreakState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import com.steppy.app.data.transfer.TransferResult
import com.steppy.app.data.transfer.TransferService

/** The QR transfer, as the Profile screen shows it. */
sealed interface TransferUiState {
    data object Idle : TransferUiState

    /** Old phone: uploading the backup before the QR code can be shown. */
    data object Uploading : TransferUiState

    /** Old phone: the QR code to scan, holding [link]. */
    data class Ready(val link: String) : TransferUiState

    /** New phone: downloading the data behind a scanned QR code. */
    data object Downloading : TransferUiState
}

class SteppyViewModel(
    private val repository: SteppyRepository,
    private val settingsRepository: SettingsRepository,
    private val history: DailyHistoryRepository,
    /** Null when the transfer is not available (tests that don't need it). */
    private val transferService: TransferService? = null,
    /** The optional account and cloud backup; null runs the app without them. */
    private val cloud: CloudBackupService? = null,
    private val timeOfDay: () -> LocalTime = { LocalTime.now() },
    private val today: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(repository.loadInitialState())
    val uiState: StateFlow<SteppyUiState> = _uiState.asStateFlow()

    /** Runs history writes one at a time, in order, so an older value never overwrites a newer one. */
    private val historyLock = Mutex()

    /** Runs settings writes one at a time, in order. */
    private val settingsLock = Mutex()

    /** The settings last read or written, so unchanged settings are not written again. */
    private var savedSettings: UserSettings? = null

    private val _pendingRestore = MutableStateFlow<Backup?>(null)

    /** A valid backup received through a QR transfer, waiting for the user to confirm the restore. */
    val pendingRestore: StateFlow<Backup?> = _pendingRestore.asStateFlow()

    private val _transferState = MutableStateFlow<TransferUiState>(TransferUiState.Idle)
    val transferState: StateFlow<TransferUiState> = _transferState.asStateFlow()

    /** The link of the downloaded backup; its server copy is deleted once the restore is confirmed. */
    private var pendingTransferLink: String? = null
    /** The account whose cloud backup waits in [pendingRestore]; null for a file or QR restore. */
    private var pendingCloudUid: String? = null

    private val _cloudState = MutableStateFlow(
        CloudBackupUiState(isAvailable = cloud != null, account = cloud?.currentAccount?.value)
    )

    /** The optional account and cloud backup (PROJECT_PLAN §5 "Cloud backup with an account"). */
    val cloudState: StateFlow<CloudBackupUiState> = _cloudState.asStateFlow()

    /** Cloud calls still running; the cloud state is busy while it is above 0. */
    private var cloudCallsRunning = 0

    /** The account whose cloud backup is being downloaded, so it is checked once at a time. */
    private var checkingUid: String? = null

    /** Streak and hearts at the end of the day before [StreakBase.date], read from the history. */
    private data class StreakBase(val date: LocalDate, val state: StreakState)

    /** Null until the history has been read for the current day. */
    private var streakBase: StreakBase? = null

    /** The last state reported by the step sensor, or null before the first report. */
    private var sensorTracking: Boolean? = null

    init {
        viewModelScope.launch {
            val settings = settingsRepository.load()
            savedSettings = settings
            _uiState.update { it.withSettings(settings).copy(isLoaded = true) }
            rollOverIfNewDay()
            applySensorTracking()
            refreshStreak()
            observeCloudAccount()
        }
    }

    /**
     * The streak before today. Until the history has been read, it is worked out from the
     * saved streak, which already includes today if today's goal is met.
     */
    private fun streakBefore(state: SteppyUiState): StreakState =
        streakBase?.takeIf { it.date == state.todayDate }?.state
            ?: StreakState(
                streak = (state.currentStreak - if (state.isTodayGoalMet) 1 else 0).coerceAtLeast(0),
                hearts = state.streakFreezes
            )

    /** Streak and hearts once today's [steps] and [goal] are added to [before]. */
    private fun SteppyUiState.withStreak(before: StreakState, steps: Int, goal: Int): SteppyUiState {
        val now = StreakCalculator.withToday(before, DayProgress(todayDate ?: today(), steps, goal))
        return copy(currentStreak = now.streak, streakFreezes = now.hearts)
    }

    /**
     * Reads from the daily history:
     * - the streak and hearts, so a missed day resets the streak (or uses a heart)
     * - today's steps before noon, which the snapshot worker may have saved while the app was closed
     * - this week's earlier days and the totals, for Today and Progress
     * Then checks the challenges again with them. Queued behind earlier history writes,
     * such as yesterday's final record.
     */
    private fun refreshStreak() {
        val date = _uiState.value.todayDate ?: return
        viewModelScope.launch {
            val (before, todayRecord, days) = historyLock.withLock {
                Triple(history.streakBefore(date), history.getDay(date), history.exportAll().days)
            }
            // The day changed meanwhile; the refresh for the new day sets it
            if (_uiState.value.todayDate != date) return@launch
            before?.let { streakBase = StreakBase(date, it) }
            val earlierDays = days.filter { it.date.isBefore(date) }.map { it.toDayProgress() }
            val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            updateAndPersist { state ->
                val withHistory = state.copy(
                    earlierDaysThisWeek = earlierDays.filter { !it.date.isBefore(monday) },
                    stepsBeforeToday = earlierDays.sumOf { it.steps },
                    activeDaysBeforeToday = earlierDays.count { it.goalMet },
                    streakLostOn = before?.streakLostOn ?: state.streakLostOn
                )
                val refreshed = (before?.let { withHistory.withStreak(it, state.todaySteps, state.dailyGoal) } ?: withHistory)
                    .copy(stepsBeforeNoon = maxOf(state.stepsBeforeNoon, todayRecord?.stepsBeforeNoon ?: 0))
                val (evaluated, evaluation) = evaluateChallenges(refreshed)
                evaluated.copy(
                    statusBannerMessage = completionMessage(refreshed, evaluation) ?: refreshed.statusBannerMessage
                )
            }
        }
    }

    /** Reads every challenge's progress from [state] and adds the XP of newly completed ones. */
    private fun evaluateChallenges(state: SteppyUiState): Pair<SteppyUiState, ChallengeEvaluation> {
        val inputs = ChallengeProgressInputs.forToday(
            date = state.todayDate ?: today(),
            todaySteps = state.todaySteps,
            streak = state.currentStreak,
            weekSteps = state.weekSteps,
            stepsBeforeNoon = state.stepsBeforeNoon
        )
        val evaluation = ChallengeEvaluator.evaluate(
            state.challenges.map { it.toChallengeState() },
            ChallengeCatalogue.progressById(inputs)
        )
        val evaluated = state.copy(
            baseXP = state.baseXP + evaluation.xpAwarded,
            challenges = state.challenges.withChallengeStates(evaluation.challenges)
        )
        return evaluated to evaluation
    }

    /** Today's steps by noon if it is still morning on [date]; null once noon has passed. */
    private fun stepsBeforeNoonNow(date: LocalDate, todaySteps: Int): Int? =
        if (date == today()) MorningSteps.stepsBeforeNoon(timeOfDay(), todaySteps) else null

    /** @param source how the steps in this update were counted; null when no steps were added */
    private fun updateAndPersist(
        source: StepSource? = null,
        transform: (SteppyUiState) -> SteppyUiState
    ) {
        // Saving before the settings are read would overwrite them with the defaults
        if (!_uiState.value.isLoaded) return
        // Completed challenges move to their next tier; available ones follow the goal and level
        val updated = _uiState.updateAndGet { transform(it).withChallengeTiers() }
        repository.saveState(updated)
        saveSettingsIfChanged(updated.settings())
        saveTodayRecord(updated, source)
    }

    private fun saveSettingsIfChanged(settings: UserSettings) {
        if (settings == savedSettings) return
        savedSettings = settings
        viewModelScope.launch {
            settingsLock.withLock { settingsRepository.save(settings) }
        }
    }

    /**
     * MANUAL when [added] steps were entered by hand, or when the sensor isn't counting.
     * The history keeps a day MANUAL once it was, so a later SENSOR save doesn't undo it.
     */
    private fun stepSource(state: SteppyUiState, added: StepSource? = null): StepSource =
        if (added == StepSource.MANUAL || state.isManualMode) StepSource.MANUAL else StepSource.SENSOR

    /** Saves today's steps with today's goal, so a later goal change never rewrites past days. */
    private fun saveTodayRecord(state: SteppyUiState, added: StepSource? = null) {
        val date = state.todayDate ?: return
        if (!state.isOnboardingCompleted) return
        saveRecord(
            date,
            state.todaySteps,
            state.dailyGoal,
            stepSource(state, added),
            stepsBeforeNoonNow(date, state.todaySteps)
        )
    }

    private fun saveRecord(
        date: LocalDate,
        steps: Int,
        goal: Int,
        source: StepSource,
        stepsBeforeNoon: Int? = null
    ) {
        viewModelScope.launch {
            historyLock.withLock { history.saveDay(date, steps, goal, source, stepsBeforeNoon) }
        }
    }

    /**
     * Starts a new day if the date changed since the steps were last counted: yesterday's
     * record is saved with its final steps and goal, and today starts at 0.
     * The streak is then read again from the history, so a missed day resets it.
     * Called at startup, when the app comes back to the screen, and before every step update.
     */
    fun checkDayRollover() {
        if (rollOverIfNewDay()) refreshStreak()
    }

    /** The day change itself; returns true if a new day started. */
    private fun rollOverIfNewDay(): Boolean {
        val now = today()
        val state = _uiState.value
        // Runs again once loading ends
        if (!state.isLoaded) return false
        val countedDate = state.todayDate

        if (countedDate == null) {
            // Data saved before dates were stored: assume the steps are today's
            updateAndPersist { it.copy(todayDate = now) }
            return false
        }
        // Same day, or the clock moved back: keep counting on the current day
        if (!now.isAfter(countedDate)) return false

        if (state.isOnboardingCompleted) {
            saveRecord(countedDate, state.todaySteps, state.dailyGoal, stepSource(state))
        }
        updateAndPersist {
            // The day that ended counts as an earlier day until the history is read again
            val ended = DayProgress(countedDate, it.todaySteps, it.dailyGoal)
            it.copy(
                todayDate = now,
                todaySteps = 0,
                stepsBeforeNoon = 0,
                earlierDaysThisWeek = it.earlierDaysThisWeek + ended,
                stepsBeforeToday = it.stepsBeforeToday + ended.steps,
                activeDaysBeforeToday = it.activeDaysBeforeToday + if (ended.goalMet) 1 else 0,
                statusBannerMessage = null
            )
        }
        return true
    }

    fun saveProfileSetup(
        username: String,
        motivation: MainMotivation,
        activityLevel: ActivityLevel,
        dailyGoal: Int
    ) {
        val cleanName = username.trim().ifEmpty { "Walker" }
        updateAndPersist { state ->
            state.copy(
                username = cleanName,
                motivation = motivation,
                activityLevel = activityLevel,
                dailyGoal = dailyGoal.coerceIn(500, 50000)
            )
        }
    }

    fun selectMascot(mascot: Mascot) {
        updateAndPersist { it.copy(selectedMascot = mascot) }
    }

    fun completeOnboarding(manualFallbackMode: Boolean) {
        updateAndPersist {
            it.copy(
                isOnboardingCompleted = true,
                isManualMode = manualFallbackMode
            )
        }
    }

    /** Steps the user entered by hand ("+ Log steps"); the day is saved as MANUAL. */
    fun addSteps(stepsToAdd: Int) {
        addSteps(stepsToAdd, StepSource.MANUAL)
    }

    private fun addSteps(stepsToAdd: Int, source: StepSource) {
        if (stepsToAdd <= 0 || !_uiState.value.isLoaded) return
        checkDayRollover()
        updateAndPersist(source) { state ->
            val wasGoalMet = state.isTodayGoalMet
            val newSteps = (state.todaySteps + stepsToAdd).coerceAtMost(200000)
            val isNowGoalMet = newSteps >= state.dailyGoal
            val date = state.todayDate ?: today()

            val stepped = state.withStreak(streakBefore(state), newSteps, state.dailyGoal).copy(
                todaySteps = newSteps,
                stepsBeforeNoon = stepsBeforeNoonNow(date, newSteps) ?: state.stepsBeforeNoon
            )
            val (evaluated, evaluation) = evaluateChallenges(stepped)

            val goalMessage = if (!wasGoalMet && isNowGoalMet) {
                "Daily goal reached! Streak +1 and +50 bonus XP!"
            } else null

            evaluated.copy(
                statusBannerMessage = listOfNotNull(goalMessage, completionMessage(state, evaluation))
                    .joinToString(" ")
                    .ifEmpty { null }
            )
        }
    }

    fun onSensorStepsUpdated(totalTodayStepsFromSensor: Int) {
        // Before loading ends the sensor value is dropped; the sensor sends it again
        if (totalTodayStepsFromSensor < 0 || !_uiState.value.isLoaded) return
        // On a new day the sensor count drops back to a low value; start today at 0 first
        checkDayRollover()
        val diff = totalTodayStepsFromSensor - _uiState.value.todaySteps
        if (diff > 0) addSteps(diff, StepSource.SENSOR)
    }

    /**
     * Whether the step sensor is counting. When it isn't (no sensor, or the permission is
     * denied), manual mode turns on, so Today offers manual entry and the day is saved as MANUAL.
     * When the permission is granted later, manual mode turns off again.
     */
    fun onStepTrackingChanged(isTracking: Boolean) {
        sensorTracking = isTracking
        applySensorTracking()
    }

    private fun applySensorTracking() {
        val isTracking = sensorTracking ?: return
        val state = _uiState.value
        // Before onboarding ends, the choice made there decides
        if (!state.isLoaded || !state.isOnboardingCompleted) return
        if (state.isManualMode != !isTracking) {
            updateAndPersist { it.copy(isManualMode = !isTracking) }
        }
    }

    fun activateChallenge(challengeId: String) {
        updateAndPersist { state ->
            val states = state.challenges.map { it.toChallengeState() }
            when (val result = ChallengeEvaluator.activate(states, challengeId)) {
                ActivationResult.LimitReached -> state.copy(
                    statusBannerMessage = "You can have a maximum of ${ChallengeEvaluator.MAX_ACTIVE} active challenges at once."
                )
                ActivationResult.NotAvailable -> state
                is ActivationResult.Activated -> {
                    // The target may already be reached today, so it can complete right away
                    val evaluation = ChallengeEvaluator.evaluate(result.challenges)
                    state.copy(
                        baseXP = state.baseXP + evaluation.xpAwarded,
                        challenges = state.challenges.withChallengeStates(evaluation.challenges),
                        statusBannerMessage = completionMessage(state, evaluation) ?: "Challenge activated!"
                    )
                }
            }
        }
    }

    private fun completionMessage(state: SteppyUiState, evaluation: ChallengeEvaluation): String? {
        if (evaluation.newlyCompleted.isEmpty()) return null
        val titles = state.challenges
            .filter { it.id in evaluation.newlyCompleted }
            .joinToString(", ") { it.title }
        val next = if (evaluation.newlyCompleted.size == 1) "Next tier unlocked." else "Next tiers unlocked."
        return "Challenge completed: $titles! +${evaluation.xpAwarded} XP. $next"
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun updateDailyGoal(newGoal: Int) {
        val validGoal = newGoal.coerceIn(500, 50000)
        checkDayRollover()
        updateAndPersist { state ->
            // A new goal can meet (or un-meet) today's goal, which changes today's streak
            state.withStreak(streakBefore(state), state.todaySteps, validGoal).copy(
                dailyGoal = validGoal,
                statusBannerMessage = "Daily goal updated to $validGoal steps."
            )
        }
    }

    fun updateUsernameAndMascot(newName: String, newMascot: Mascot) {
        val clean = newName.trim().ifEmpty { "Walker" }
        updateAndPersist {
            it.copy(
                username = clean,
                selectedMascot = newMascot,
                statusBannerMessage = "Profile updated."
            )
        }
    }

    fun toggleReminders(enabled: Boolean) {
        updateAndPersist { it.copy(remindersEnabled = enabled) }
    }

    /** The notification permission was denied: reminders stay off, everything else works. */
    fun onNotificationsDenied() {
        updateAndPersist {
            it.copy(
                remindersEnabled = false,
                statusBannerMessage = "Notifications are off, so there are no reminders. Steppy works the same without them."
            )
        }
    }

    /**
     * Deletes all local data. Signed in, the cloud backup is deleted too and the user stays
     * signed in (signing out is a separate choice). Deleting in the cloud needs a connection:
     * offline the local data is still deleted at once, and a background job deletes the cloud
     * copy as soon as the phone is online; it is never offered for restore in the meantime.
     */
    fun resetAllData() {
        repository.clearAllData()
        _uiState.value = SteppyUiState(isLoaded = true, todayDate = today())
        streakBase = StreakBase(today(), StreakState())
        savedSettings = UserSettings()
        viewModelScope.launch {
            settingsLock.withLock { settingsRepository.clear() }
        }
        viewModelScope.launch {
            historyLock.withLock { history.clearAll() }
        }
        cloud?.let { deleteCloudBackup(it) }
    }

    /**
     * The backup's text: settings, today's progress and the full history. It is what the
     * QR transfer uploads. Waits for earlier history writes, so today's latest steps are included.
     */
    suspend fun createBackupJson(): String {
        val history = historyLock.withLock { history.exportAll() }
        val state = _uiState.value
        return BackupCodec.encode(
            Backup(
                createdOn = today(),
                settings = state.settings(),
                progress = state.progressSnapshot(),
                history = history
            )
        )
    }

    /**
     * Checks a received backup. A valid backup waits in [pendingRestore] for the
     * user to confirm; nothing is replaced yet.
     */
    fun onBackupReceived(text: String) {
        when (val result = BackupCodec.decode(text)) {
            is BackupReadResult.Invalid -> showMessage("${result.reason} Nothing was changed.")
            is BackupReadResult.Valid -> offerRestore(result.backup)
        }
    }

    /** Waits in [pendingRestore] for the user to confirm. [cloudUid] is set for a cloud backup. */
    private fun offerRestore(backup: Backup, cloudUid: String? = null) {
        pendingCloudUid = cloudUid
        _pendingRestore.value = backup
    }

    /** Old phone: uploads the backup and then shows the QR code with its link. */
    fun startTransfer() {
        val service: TransferService = transferService ?: run {
            showMessage("QR transfer isn't available.")
            return
        }
        // A second tap while uploading does nothing
        if (_transferState.value != TransferUiState.Idle) return
        _transferState.value = TransferUiState.Uploading

        viewModelScope.launch {
            val json: String = createBackupJson()
            when (val result: TransferResult<String> = service.upload(json)) {
                is TransferResult.Success -> _transferState.value = TransferUiState.Ready(result.value)
                is TransferResult.Failure -> {
                    _transferState.value = TransferUiState.Idle
                    showMessage(result.message)
                }
            }
        }
    }

    /** Closes the QR code dialog. The copy on the server stays until it is used or expires. */
    fun closeTransfer() {
        if (_transferState.value is TransferUiState.Ready) {
            _transferState.value = TransferUiState.Idle
        }
    }

    /** New phone: downloads the data behind the scanned QR code and asks before restoring it. */
    fun onQrScanned(rawText: String?) {
        if (rawText.isNullOrBlank()) {
            showMessage("No QR code found. Nothing was changed.")
            return
        }
        val service: TransferService = transferService ?: run {
            showMessage("QR transfer isn't available.")
            return
        }
        if (_transferState.value != TransferUiState.Idle) return
        _transferState.value = TransferUiState.Downloading

        viewModelScope.launch {
            val result: TransferResult<String> = service.download(rawText)
            _transferState.value = TransferUiState.Idle
            when (result) {
                is TransferResult.Success -> {
                    onBackupReceived(result.value)
                    if (_pendingRestore.value != null) {
                        pendingTransferLink = rawText
                    }
                }
                is TransferResult.Failure -> showMessage("${result.message} Nothing was changed.")
            }
        }
    }

    /** Keeps the current data. Declining a cloud backup lets the next upload replace it. */
    fun cancelRestore() {
        _pendingRestore.value = null
        // Not used: the code still works on this or another phone until it expires
        pendingTransferLink = null
        takePendingCloudUid()?.let { markCloudRestoreDecided(it) }
    }

    /** Replaces the settings, today's progress and the whole history with the pending backup. */
    fun confirmRestore() {
        val backup = _pendingRestore.value ?: return
        _pendingRestore.value = null
        takePendingCloudUid()?.let { markCloudRestoreDecided(it) }

        val restored = SteppyUiState(isLoaded = true)
            .withSettings(backup.settings)
            .withProgress(backup.progress)
            .copy(statusBannerMessage = "Backup restored.")
        _uiState.value = restored
        streakBase = null
        repository.saveState(restored)
        savedSettings = backup.settings
        viewModelScope.launch {
            settingsLock.withLock { settingsRepository.save(backup.settings) }
        }
        viewModelScope.launch {
            historyLock.withLock { history.replaceAll(backup.history) }
        }
        // A backup from an earlier day: close that day and start today at 0.
        // Its history write queues behind the restore above.
        rollOverIfNewDay()
        // The backup's manual mode came from the other phone; this phone's sensor decides
        applySensorTracking()
        // The streak comes from the restored history, read after the writes above
        refreshStreak()

        // A transfer code works once: remove the copy from the server
        val usedLink: String? = pendingTransferLink
        pendingTransferLink = null
        if (usedLink != null && transferService != null) {
            viewModelScope.launch { transferService.delete(usedLink) }
        }
    }

    private fun takePendingCloudUid(): String? = pendingCloudUid.also { pendingCloudUid = null }

    private fun markCloudRestoreDecided(uid: String) {
        val cloud = cloud ?: return
        viewModelScope.launch { cloud.onRestoreDecided(uid) }
    }

    /** Drops a cloud backup offer, when its account signs out or is deleted. */
    private fun dropCloudRestoreOffer() {
        if (takePendingCloudUid() != null) _pendingRestore.value = null
    }

    /**
     * Follows the signed-in account. When this phone hasn't offered the account's cloud backup
     * for restore yet (after sign-in on a new phone, or a check that failed offline), it is
     * offered now; uploads wait until the user has restored or declined it.
     */
    private fun observeCloudAccount() {
        val cloud = cloud ?: return
        viewModelScope.launch {
            cloud.lastBackedUpAt().collect { time -> _cloudState.update { it.copy(lastBackedUpAt = time) } }
        }
        viewModelScope.launch {
            cloud.currentAccount.collect { account ->
                _cloudState.update { it.copy(account = account) }
                if (account != null && !cloud.isRestoreDecided(account.uid)) {
                    offerCloudRestore(cloud, account.uid, isAutomatic = true)
                }
            }
        }
    }

    /**
     * Downloads [uid]'s cloud backup and offers it through the same confirmation as a file
     * restore; any problem leaves the data unchanged and says why.
     *
     * @param isAutomatic true for the check after sign-in: then "no backup" says nothing
     */
    private suspend fun offerCloudRestore(cloud: CloudBackupService, uid: String, isAutomatic: Boolean) {
        if (checkingUid == uid) return
        checkingUid = uid
        val result = try {
            whileCloudBusy { cloud.downloadForRestore(uid) }
        } finally {
            checkingUid = null
        }
        when (result) {
            is CloudDownloadResult.Found -> offerRestore(result.snapshot.backup, cloudUid = uid)
            CloudDownloadResult.NotFound -> if (!isAutomatic) {
                showMessage("There is no cloud backup for this account yet. Nothing was changed.")
            }
            is CloudDownloadResult.Invalid -> showMessage(
                "The cloud backup can't be restored: ${result.reason} Nothing was changed; the next backup replaces it."
            )
            is CloudDownloadResult.Error -> showMessage(
                if (isAutomatic) "Couldn't check for a cloud backup. ${result.message}"
                else "${result.message} Nothing was changed."
            )
        }
    }

    private suspend fun <T> whileCloudBusy(block: suspend () -> T): T {
        cloudCallsRunning++
        _cloudState.update { it.copy(isBusy = true) }
        try {
            return block()
        } finally {
            cloudCallsRunning--
            _cloudState.update { it.copy(isBusy = cloudCallsRunning > 0) }
        }
    }

    /** Creates an account; the email and password are checked by the account repository. */
    fun signUp(email: String, password: String) = authenticate { it.signUp(email, password) }

    /** Signs in; a cloud backup this phone hasn't offered yet is then offered for restore. */
    fun signIn(email: String, password: String) = authenticate { it.signIn(email, password) }

    /**
     * Runs a sign-in or sign-up. A failure is shown in the sign-in dialog ([CloudBackupUiState.signInError]),
     * which stays open with what the user typed, so they can correct it and try again.
     */
    private fun authenticate(action: suspend (CloudBackupService) -> AuthResult) {
        val cloud = cloud ?: return
        _cloudState.update { it.copy(signInError = null) }
        viewModelScope.launch {
            when (val result = whileCloudBusy { action(cloud) }) {
                is AuthResult.Success ->
                    showMessage("Signed in as ${result.account.email ?: "your account"}.")
                is AuthResult.Error -> _cloudState.update { it.copy(signInError = result.message) }
            }
        }
    }

    /** The sign-in dialog was closed: forget its error. */
    fun clearSignInError() {
        _cloudState.update { it.copy(signInError = null) }
    }

    /** Signs out; the data stays on this phone and a waiting upload is dropped. */
    fun signOut() {
        val cloud = cloud ?: return
        dropCloudRestoreOffer()
        viewModelScope.launch {
            cloud.signOut()
            showMessage("Signed out. Your data stays on this phone.")
        }
    }

    /** "Restore from cloud": the same confirm-then-replace path as a file restore. */
    fun restoreFromCloud() {
        val cloud = cloud ?: return
        val account = cloud.currentAccount.value
        if (account == null) {
            showMessage("Sign in to restore from the cloud. Nothing was changed.")
            return
        }
        viewModelScope.launch { offerCloudRestore(cloud, account.uid, isAutomatic = false) }
    }

    /**
     * "Back up now": uploads as soon as there is a connection. If this phone hasn't offered the
     * account's cloud backup for restore yet, that comes first and nothing is uploaded now.
     */
    fun backUpToCloud() {
        val cloud = cloud ?: return
        val account = cloud.currentAccount.value
        if (account == null) {
            showMessage("Sign in to back up to the cloud.")
            return
        }
        viewModelScope.launch {
            if (!cloud.isRestoreDecided(account.uid)) {
                offerCloudRestore(cloud, account.uid, isAutomatic = true)
                // A backup was found and is offered, or the check failed: no upload yet
                if (!cloud.isRestoreDecided(account.uid)) return@launch
            }
            if (cloud.scheduleUpload()) {
                showMessage("Cloud backup started. It finishes as soon as you're online.")
            }
        }
    }

    /**
     * The app went to the background: the automatic cloud upload, when signed in. The worker
     * sends nothing before onboarding ends or before the cloud backup was offered for restore.
     */
    fun onAppBackgrounded() {
        cloud?.scheduleUpload()
    }

    /** Deletes the cloud backup and the account; the data on this phone stays. */
    fun deleteAccount() {
        val cloud = cloud ?: return
        dropCloudRestoreOffer()
        viewModelScope.launch {
            when (val result = whileCloudBusy { cloud.deleteAccount() }) {
                AccountActionResult.Success ->
                    showMessage("Your account and its cloud backup were deleted. Your data stays on this phone.")
                is AccountActionResult.Error -> showMessage(result.message)
            }
        }
    }

    private fun deleteCloudBackup(cloud: CloudBackupService) {
        dropCloudRestoreOffer()
        viewModelScope.launch {
            when (val result = whileCloudBusy { cloud.deleteBackup() }) {
                CloudUploadResult.Success ->
                    showMessage("Your data was deleted from this phone and from the cloud. You are still signed in.")
                is CloudUploadResult.Error -> showMessage(
                    if (result.isRetryable) {
                        "Your data was deleted from this phone. The cloud copy will be deleted as soon as you're online."
                    } else {
                        "Your data was deleted from this phone, but not from the cloud. ${result.message}"
                    }
                )
                CloudUploadResult.SignedOut,
                CloudUploadResult.AwaitingRestoreDecision,
                CloudUploadResult.NothingToUpload -> Unit
            }
        }
    }

    private fun showMessage(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
    }

    class Factory(
        private val repository: SteppyRepository,
        private val settingsRepository: SettingsRepository,
        private val history: DailyHistoryRepository,
        private val transferService: TransferService,
        private val cloud: CloudBackupService?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SteppyViewModel(repository, settingsRepository, history, transferService, cloud) as T
        }
    }
}