package com.steppy.app.di

import android.app.Activity
import android.content.Context
import com.google.firebase.FirebaseApp
import com.steppy.app.data.cloud.AccountRepository
import com.steppy.app.data.cloud.CloudBackupRepository
import com.steppy.app.data.cloud.CloudBackupService
import com.steppy.app.data.cloud.CloudBackupUploader
import com.steppy.app.data.cloud.FirebaseAccountRepository
import com.steppy.app.data.cloud.FirestoreBackupDocumentStore
import com.steppy.app.data.cloud.FirestoreCloudBackupRepository
import com.steppy.app.data.cloud.SharedPreferencesCloudRestoreCheckStore
import com.steppy.app.data.local.SteppyDatabase
import com.steppy.app.data.repository.DailyHistoryRepository
import com.steppy.app.data.repository.LocalSteppyRepository
import com.steppy.app.data.repository.RoomDailyHistoryRepository
import com.steppy.app.data.repository.SensorStepRepository
import com.steppy.app.data.repository.StepRepository
import com.steppy.app.data.repository.SteppyRepository
import com.steppy.app.data.settings.DataStoreSettingsRepository
import com.steppy.app.data.settings.SettingsRepository
import com.steppy.app.data.transfer.FirestoreTransferService
import com.steppy.app.data.transfer.TransferConfig
import com.steppy.app.data.transfer.TransferService
import com.steppy.app.platform.PlatformPreferences
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import com.steppy.app.platform.debug.DebugFlags
import com.steppy.app.platform.debug.SimulatedStepCounter
import com.steppy.app.platform.sensor.StepCounterSource
import com.steppy.app.platform.sensor.StepSensorDataSource
import com.steppy.app.platform.work.CloudBackupWorker

/**
 * Manual dependency injection: creates every app-wide dependency once.
 * Lives in [com.steppy.app.SteppyApplication], so it survives screen rotation.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    /** Today's progress (steps, streak, XP, challenges). */
    val steppyRepository: SteppyRepository = LocalSteppyRepository(appContext)

    /** Goal, nickname, main goal, mascot and settings. Only one DataStore may use the file. */
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository.create(appContext)

    /** Daily history, activated challenges and the progress baseline. Opened on first use. */
    val database: SteppyDatabase by lazy { SteppyDatabase.build(appContext) }

    val dailyHistoryRepository: DailyHistoryRepository by lazy { RoomDailyHistoryRepository(database) }

    /** Optional Firebase Auth account (email/password). Created lazily on first use. */
    val accountRepository: AccountRepository by lazy { FirebaseAccountRepository() }

    /** Optional Cloud Firestore backup at `users/{uid}`. Created lazily on first use. */
    val cloudBackupRepository: CloudBackupRepository by lazy {
        FirestoreCloudBackupRepository(FirestoreBackupDocumentStore.create())
    }

    /** For which account the cloud backup was already offered for restore on this phone. */
    private val cloudRestoreCheck = SharedPreferencesCloudRestoreCheckStore(appContext)

    /** Builds the backup from the saved data and uploads it; run by the cloud backup worker. */
    val cloudBackupUploader: CloudBackupUploader by lazy {
        CloudBackupUploader(
            accountRepository = accountRepository,
            cloudBackupRepository = cloudBackupRepository,
            settingsRepository = settingsRepository,
            steppyRepository = steppyRepository,
            historyRepository = dailyHistoryRepository,
            restoreCheck = cloudRestoreCheck
        )
    }

    /**
     * True when the build had `app/google-services.json`, so Firebase was set up at start-up.
     * Without it the app still builds and runs, only without the optional account and cloud backup.
     */
    val isCloudAvailable: Boolean by lazy { FirebaseApp.getApps(appContext).isNotEmpty() }

    /**
     * Sign-in, cloud restore, upload scheduling and cloud deletion, used by the ViewModel.
     * Null when Firebase is not set up ([isCloudAvailable]); Profile then hides the cloud card.
     */
    val cloudBackupService: CloudBackupService? by lazy {
        if (!isCloudAvailable) return@lazy null
        CloudBackupService(
            accounts = accountRepository,
            backups = cloudBackupRepository,
            restoreCheck = cloudRestoreCheck,
            uploads = CloudBackupWorker.Scheduler(appContext)
        )
    }

    val platformPreferences: PlatformPreferences = PlatformPreferences(appContext)

    /** QR transfer to a new phone: the only part of the app that uses the network. */
    val transferService: TransferService = FirestoreTransferService(
        client = OkHttpClient.Builder()
            .callTimeout(20, TimeUnit.SECONDS)
            .build(),
        projectId = TransferConfig.FIREBASE_PROJECT_ID
    )

    /** The phone's real step counter; also read by the snapshot worker (never simulated). */
    val stepSensor: StepCounterSource = StepSensorDataSource(appContext)

    /** Not null only when the phone has no step sensor and simulation is turned on. */
    val simulatedCounter: SimulatedStepCounter? =
        if (DebugFlags.SIMULATE_STEP_SENSOR_WHEN_MISSING && !stepSensor.isAvailable()) {
            SimulatedStepCounter()
        } else null

    private val counterSource: StepCounterSource = simulatedCounter ?: stepSensor

    /** Needs the Activity to check the runtime permission, so it is created per Activity. */
    fun createStepRepository(activity: Activity): StepRepository =
        SensorStepRepository(
            activity = activity,
            sensor = counterSource,
            preferences = platformPreferences
        )
}
