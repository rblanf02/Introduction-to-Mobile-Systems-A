# Accessibility and data/risk notes — Steppy

## 1. Accessibility

Accessibility requirements (**AR1–AR3**) are built into the Jetpack Compose UI and were verified manually with **TalkBack** and Android layout bounds inspection on the emulator (`Medium Phone API 37.0`) and physical Android devices.

| Area | Target / Standard | Implementation in Steppy |
|---|---|---|
| **Touch targets (AR1)** | Minimum `48 × 48 dp` interactive area | All buttons, text buttons, filter chips, switches, and dialogs enforce `.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)`. Full-width rows (`SettingsRow` in `ProfileScreen.kt`) apply `.defaultMinSize(minHeight = 56.dp)` and `.clickable(role = Role.Button)` on the entire row container rather than on the trailing chevron icon. |
| **Screen reader semantics (AR2)** | Clear roles, labels, and live announcements for TalkBack | Decorative icons set `contentDescription = null`; interactive controls expose explicit descriptions (e.g., `"Daily reminder at 7 pm"` on the reminder `Switch`, `"Transfer QR code for <username>"` on the QR `Image`, and progress descriptions on `LinearProgressIndicator`). Form validation and sign-in errors in `CloudSignInDialog` declare `LiveRegionMode.Polite` so TalkBack announces failures immediately without stealing focus. |
| **Color independence (AR3)** | Status never conveyed by color alone | Goal completion, streak freezes (hearts), and active/completed challenges combine color highlights with icons, checkmarks, numeric progress fractions, and text labels. |
| **Viewport & keyboard resilience** | Readable contrast and safe scrolling under font scaling | Screens wrap content in `verticalScroll(rememberScrollState())`, and `MainActivity` sets `android:windowSoftInputMode="adjustResize"` in `AndroidManifest.xml` so dialogs and text fields remain reachable when the soft keyboard opens. |

---

## 2. Data handling and privacy

### Local-first design and data minimization
- **Core app works offline without an account:** Step counting, XP, levels, streaks, streak freezes, adaptive challenges, and 7:00 pm reminders run locally with no registration.
- **Minimal personal data:** Steppy stores only user-chosen profile fields (display name, companion mascot, daily step goal, motivation, activity level, and optional height for distance estimation) plus daily step counts and challenge records. No weight, BMI, GPS location, contacts, or advertising IDs are collected.
- **Local storage separation:**
  - **Room (`SteppyDatabase`):** Daily step history, progress baselines, and saved/completed challenges.
  - **Jetpack DataStore (`SettingsRepository`):** User preferences, onboarding status, and cloud restore/delete state (`CloudRestoreCheckStore`).
  - **SharedPreferences (`PlatformPreferences`):** Hardware step-counter baseline and daily offset tracking.

### Disabled system backups
- `android:allowBackup="false"`, `android:dataExtractionRules="@xml/data_extraction_rules"`, and `android:fullBackupContent="@xml/backup_rules"` are set in `AndroidManifest.xml` to block silent Android Auto Backup and Android 12+ device-to-device cable/cloud transfers. User data leaves the device only through explicit user-triggered actions.

### Cloud and transfer architecture (`steppy-2a220`, EU `europe-central2`)
Both optional network features use Firebase project **`steppy-2a220`** hosted in the EU (`europe-central2`) and are governed by `firestore.rules`:

1. **Optional account cloud backup (`users/{uid}`):**
   - Uses Firebase Authentication with email and password (`FirebaseAccountRepository`, minimum password length enforced by `CloudCredentials`).
   - `ProfileScreen` displays a plain-language privacy notice (`CLOUD_BACKUP_EXPLANATION`) explaining what is uploaded before any account is created.
   - `firestore.rules` restricts `users/{userId}` strictly to the authenticated owner (`request.auth.uid == userId`), keeps `uid` immutable, forbids collection-wide queries, and validates schema fields (`uid`, `backupJson` ≤ `900,000` chars, `formatVersion` `1..10`, and server timestamp `updatedAt == request.time`).
   - On a new sign-in, `CloudBackupService` checks `isRestoreDecided(uid)` before scheduling uploads so an existing cloud backup is offered for restore rather than silently overwritten.
2. **No-account QR device transfer (`transfers/{transferId}`):**
   - `FirestoreTransferService` generates a 24-byte `SecureRandom` URL-safe Base64 document ID (32+ characters) and uploads a single temporary document containing only `payload` (`< 500,000` chars) and `expiresAt` (24 hours).
   - `firestore.rules` blocks listing and updates (`allow list, update: if false`), allows `get` only while `resource.data.expiresAt > request.time`, and deletes the document immediately after download (`FirestoreTransferService.delete`).
   - QR codes are generated (`QrCodeGenerator`) and scanned (`QrScannerDialog`, `QrImageDecoder`) locally using **ZXing**, avoiding third-party ML SDKs that add network telemetry or extra permissions.

### Runtime permissions and fallbacks

| Permission | Purpose | Behavior if denied or unavailable |
|---|---|---|
| `ACTIVITY_RECOGNITION` | Reads hardware `TYPE_STEP_COUNTER` events | App continues in manual mode (`+ Log steps` on *Today*) and offers a shortcut to system Settings. |
| `POST_NOTIFICATIONS` | Shows the 7:00 pm reminder (`DailyReminderWorker`) when today's goal is unmet | Reminders stay off; all step tracking, streaks, and challenges work identically. |
| `CAMERA` | Live QR scanning via ZXing (`QrScannerDialog`) | User can import a QR screenshot/photo from device storage (`QrImageDecoder`). |
| `INTERNET` | Used only for explicit QR transfer and opt-in cloud backup | All core features and local persistence operate offline. |

### User control and right to erasure
- **Overwrite confirmation:** Importing a QR transfer or restoring from cloud displays `RestoreConfirmDialog` with the backup date, active days, streak, and XP before replacing local data.
- **Complete local and cloud wipe:**
  - *"Delete all my data"* (after confirmation in `ProfileScreen`) wipes Room tables, DataStore settings, and `PlatformPreferences` sensor baselines, returning the app to onboarding. If signed in, it also deletes `users/{uid}`; if offline, `CloudBackupService` records `pendingDeleteUid` and schedules `CloudDeleteWorker` so the stale cloud backup is never re-offered and is deleted once connectivity returns.
  - *"Delete account"* deletes the `users/{uid}` Firestore document first and then deletes the Firebase Auth account (`CloudBackupService.deleteAccount`).

---

## 3. Risks and mitigations

| Risk | Potential impact | Mitigation in Steppy |
|---|---|---|
| **Phone reboot resets `TYPE_STEP_COUNTER`** | Android's cumulative step sensor resets to `0` on reboot, which could produce negative deltas or lose today's steps. | `DailyStepCalculator` detects readings lower than the stored baseline and treats post-reboot readings as additional steps for the current day. |
| **App closed across midnight or noon** | Missed day boundaries could break streak calculations or lose morning step progress (*Morning Mover* challenge). | `StepSnapshotWorker` (`WorkManager`) records periodic snapshots, and `SteppyViewModel.checkDayRollover()` reconciles date changes on launch, resume, and sensor updates. |
| **Corrupted, oversized, or tampered backup/QR payloads** | Malformed JSON or modified values could crash the app or inject invalid XP/step totals. | `BackupCodec` enforces a `5 MB` size limit, format/version checks, a `CRC32` checksum over canonical JSON, and domain bounds (`0..200,000` steps, `500..50,000` goal, valid challenge IDs), backed by field/size checks in `firestore.rules`. |
| **Unauthorized access to QR transfer links** | A transfer document in Firestore could be guessed or reused if left open. | Transfer IDs use 192 bits of `SecureRandom` entropy (32+ chars), collection listing is disabled (`allow list: if false`), documents expire after 24 hours, and the receiving phone deletes the document upon download. |
| **Offline cloud deletion or overwrite race** | Deleting data offline could leave an old cloud copy that later overwrites the reset phone. | `CloudBackupService` persists `pendingDeleteUid`, blocks restore prompts for that UID, cancels queued uploads, and runs `CloudDeleteWorker` once network connectivity is restored. |
| **Concurrent state updates (sensor + UI + workers)** | Simultaneous writes from sensor events, manual logging, and background workers could overwrite newer totals. | `SteppyViewModel` serializes persistence writes with Kotlin Coroutines `Mutex` locks and atomic `StateFlow` updates. |
| **Devices or emulators without step sensors or camera** | Hardware step sensor or live camera preview may be absent. | `AndroidManifest.xml` marks `hardware.camera` and `hardware.sensor.stepcounter` as `required="false"`; manual step entry, `SimulatedStepCounter`, and gallery QR image import preserve full usability. |
| **Accessibility and language boundaries** | Step-based tracking excludes wheelchair users, and the UI is currently English-only (observed in `USABILITY_SESSIONS.md`, finding F2). | Documented explicitly as known scope limitations for future iterations (adaptive activity/wheelchair modes and string localization). |

