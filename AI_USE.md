# AI use — Steppy

How each of us used AI tools in this project, what the AI produced, and what we checked or changed ourselves.
Each person writes their own section.

---

## Aitor Ruiz — Platform & Network (role C)

**Tool:** Claude (Anthropic), through the Claude desktop app, used as a learning and consultation assistant to look up documentation, brainstorm approaches, and debug specific issues while coding in Android Studio.

### Weeks 8–9 (Nov 2026, before M2): step sensor and permissions

| What | What the AI did | What I did |
|---|---|---|
| Step sensor (`StepSensorDataSource`, `StepRepository`, `StepTrackingState`) | Explained how `TYPE_STEP_COUNTER` works (total since reboot) and suggested a step-by-step architecture with reference examples | Wrote and adapted the code myself in Android Studio, step by step, and committed it |
| Daily steps from the counter (`DailyStepCalculator` + tests) | Helped brainstorm the edge-case rules: first reading of the day is the baseline, a lower value means the phone rebooted | Designed and wrote the class and its unit tests myself, checking them in Android Studio |
| Activity recognition permission and the sensor card on Today | Explained the Android permission flow (ask, denied, denied for good → open Settings) | Implemented `ActivityRecognitionPermission`, `PlatformPreferences` and `StepTrackingSection` myself |

### Weeks 13–14 (14–16 Dec 2026, before M3)

In this phase I continued using Claude to clarify API behaviors, troubleshoot specific bugs, and discuss design trade-offs, while writing and integrating all the code myself in Android Studio:

| Feature / Task | What the AI did | What I did / checked |
|---|---|---|
| Clearing sensor records on data deletion | Pointed out that SharedPreferences also needed to be cleared alongside Room when resetting user data | Located the daily sensor record in SharedPreferences, implemented the cleanup logic myself, and committed it |
| Replacing ML Kit with ZXing and disabling Auto Backup | Explained why ML Kit injects the `INTERNET` permission into the merged manifest and pointed to ZXing and `android:allowBackup="false"` in the documentation | Inspected the merged manifest, migrated the QR scanner to ZXing, updated the manifest, and wrote 3 unit tests myself |
| Phone-to-phone transfer via QR link (`FirestoreTransferService`, `firestore.rules`) | Explained Firestore's REST/SDK upload-download flow and security rule syntax, and helped brainstorm how to structure temporary transfer documents | Agreed with the lecturer on using a QR link instead of raw data, created the Firebase project (Madrid region), wrote `FirestoreTransferService`, the screens, `firestore.rules` and 15 tests myself, and published/verified the rules in the Firebase console |
| Completing remaining M3 UI states (Today & Progress cards, 7 pm reminder onboarding step, delete confirmation) | Clarified Jetpack Compose state/chart patterns and helped brainstorm edge cases (first day, lost streak) | Took over these pending tasks, implemented the screens, Room queries, dialogs, and 15 unit tests myself, and verified them on the emulator and my Pixel 10a |
| Dead code cleanup and Windows DataStore test fix | Explained why Windows throws a file-locking error when renaming over an existing DataStore file during tests | Removed unused classes (`SessionQrCodec`), adapted the DataStore test to run in memory, and verified the fix |
| UI refinements (hiding redundant sensor card & fixing header bell navigation) | Helped trace why navigating from the top bell conflicted with bottom-tab state restoration in `SteppyNavigation` | Spotted both UX/navigation issues while testing on my Pixel 10a, removed the redundant sensor card, and fixed the navigation flow myself |
| Branch integration into `main` | Helped double-check conflict markers in `SteppyNavigation.kt` | Resolved the merge conflicts manually, built debug and release APKs, ran the test suite, and pushed to GitHub |

### What I checked myself

- Tested the full app flow on my Pixel 10a (Android 17): Today, Progress, onboarding from scratch, and verified there were no crashes.
- Configured and verified the Firebase project and security rules directly in the Firebase console.
- Reviewed every diff before committing and verified that all 173 unit tests pass.
- *To complete after testing:* verifying the physical step sensor updates within 10 s, and testing the QR transfer between two physical phones.

### Where the AI got things wrong or needed correcting

- When discussing the QR transfer architecture, it initially suggested encoding all data inside the QR code; I discarded that approach because the lecturer specifically asked for a link-based transfer instead.
- It suggested adding client-side encryption for the transfer payload; I decided against it after confirming with the lecturer that encryption was out of scope for this project, keeping the implementation simpler.
- During a consultation about Firestore rules, it assumed the rules would apply instantaneously after publishing, which caused a temporary 403 error during my manual testing until propagation completed a minute later.

---

## Rubén Blanco — UI/UX & Accessibility (role A)

**Tool:** Gemini (Google), used as a learning and consultation assistant to look up Jetpack Compose documentation, brainstorm accessible UI patterns, and improve the English phrasing of documentation and demo notes while developing in Android Studio.

### Weeks 7–10 (Nov 2026, M1–M2): Core UI screens, navigation, and accessibility

| What | What the AI did | What I did |
|---|---|---|
| Theme, reusable components, and 5-screen flow (`Theme.kt`, `Color.kt`, `Type.kt`, `SteppyComponents.kt`, `OnboardingScreen.kt`, `TodayScreen.kt`, `ProgressScreen.kt`, `ChallengesScreen.kt`, `ProfileScreen.kt`) | Clarified Material 3 theming conventions, card layout modifiers, and state-hoisting patterns in Jetpack Compose | Designed the visual hierarchy and color palette, wrote all five screens and shared components myself in Android Studio, and tested every screen transition |
| Bottom navigation & zero-initialized UI state (`SteppyNavigation.kt`, `SteppyUiState.kt`) | Explained how `NavHost` handles `saveState` / `restoreState` across bottom-bar destinations and how derived properties keep UI state consistent | Implemented the navigation graph, onboarding gating, and clean zero-initialized default state (`0` steps, `0` XP, `0` streak) myself |
| Accessibility compliance (AR1 touch targets, AR2 TalkBack semantics, AR3 non-color indicators) | Helped look up Compose `Modifier.semantics` (`mergeDescendants`, `Role`, `contentDescription`) and Android's `48 × 48 dp` minimum interactive target guidelines | Applied `defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)` across interactive controls, wrote grouped TalkBack descriptions for progress bars and weekly charts, added icons/checkmarks alongside color states, and verified them manually with TalkBack |

### Weeks 11–14 (Dec 2026, M2–M3): QR UI exploration, M3 screen integration, and documentation

| Feature / Task | What the AI did | What I did / checked |
|---|---|---|
| Early QR session transfer UI exploration (`qr` branch) & Profile dialogs | Helped brainstorm compact UI dialog flows for displaying and scanning a session QR code from `ProfileScreen` | Prototyped the QR dialog layout and image-import entry point in `ProfileScreen`, later aligning the UI with the final link-based QR transfer flow integrated by the team |
| UI integration for M3 cards & weekly visualization (`WeekBarsTest`, `SteppyViewModelWeekTest`, `SteppyViewModelSettingsTest`) | Clarified edge cases for empty weekly bar fill fractions and state updates when daily goals or profiles change | Adapted the UI state bindings for the integrated M3 features, verified layout spacing on different screen sizes, and ran the UI/ViewModel unit tests in Android Studio |
| Final presentation script & course documentation (`README.md`, `AI_USE.md`, peer-session & accessibility notes) | Helped refine English grammar, clarity, and structure for the non-code deliverables and live demo walkthrough | Drafted all project documentation, conducted the peer usability sessions, and checked that every technical claim matched the final repository |

### What I checked myself

- Tested all five screens, onboarding flow, profile editing, goal dialogs, and data reset flows end-to-end on the Android Studio emulator (`Medium Phone API 37.0`).
- Verified accessibility compliance manually using TalkBack navigation and layout bounds inspection (checking `48 × 48 dp` touch targets, grouped announcements, and color-independent checkmarks).
- Checked that no AI-generated boilerplate was pasted blindly into the repository; every composable, modifier chain, and UI state binding was written and verified by me.

### Where the AI got things wrong or needed correcting

- During early brainstorming for the QR transfer dialog, it suggested encoding raw user progress directly inside the QR payload; after discussing the scope with the team and lecturer, we discarded that design in favor of the link-based QR transfer (`FirestoreTransferService` + ZXing) used in the final build.
- On custom clickable rows in `ProfileScreen`, it initially suggested adding `.defaultMinSize(48.dp)` only to the inner `Icon` rather than the full interactive `Row`; I moved the minimum touch-target modifier and `Role.Button` semantics onto the full row container so TalkBack and touch input behave consistently.
- When discussing Compose navigation state, it initially overlooked that a top-bar shortcut to `Profile` would conflict with bottom-bar `restoreState`; we resolved this cleanly by keeping navigation scoped to the four bottom tabs.

---

## Nicholas Antunes — Data & Logic (role B)

**Tool:** Claude (Anthropic), used as a consultation, planning, and documentation assistant to brainstorm edge cases, plan unit test coverage, review code quality/design trade-offs, and structure task documentation based on the decisions made by me and the team.

### Weeks 5–9 (Oct–Nov 2026, before M2): Domain logic, local storage, background tasks, and planning docs

| What | What the AI did | What I did / checked |
|---|---|---|
| Domain logic & manual DI (`StreakCalculator`, `XpCalculator`, `ChallengeEvaluator`, `GoalPreset`, `AppContainer`) | Helped review class boundaries for pure Kotlin domain logic and brainstorm unit test cases (streak resets, hearts, XP/level thresholds, challenge ordering by main goal) | Decided the rules and formulas with the team, implemented the domain classes and unit tests, and verified all edge cases locally |
| Local persistence & file backup (Room daily history, DataStore settings migration, `BackupCodec`) | Helped plan test scenarios for Room queries, SharedPreferences-to-DataStore migration, and JSON backup validation/versioning, and reviewed code structure for maintainability | Designed the storage schema and JSON backup contract, implemented the DAOs, DataStore repository, and backup/restore flow, and verified backward-compatible restore tests |
| Daily lifecycle & platform features (midnight rollover, `MANUAL` fallback, 15-min `StepSnapshotWorker`, 7 pm reminder, debug-only controls) | Helped check Android WorkManager / notification permission edge cases and brainstorm test cases for missed days, sensor-off fallbacks, and before-noon step tracking | Implemented the midnight rollover fix, manual-entry fallback, WorkManager snapshot worker, 7 pm reminder, and debug-only controls; checked behavior and tests |
| Project plan & M2 task documentation (`PROJECT_PLAN.md`, `M2_TASKS.md`) | Helped draft, organize, and improve the English clarity of task breakdowns and plan updates from our team decisions (e.g., local-first M2 scope, target audience, QR transfer notes) | Made all scope and architecture decisions with the team and verified that every documented task and milestone matched the actual codebase |

### Weeks 12–14 (8–16 Dec 2026, before M3): Adaptive challenges, optional cloud backup, integration, and M3 docs

| Feature / Task | What the AI did | What I did / checked |
|---|---|---|
| M3 planning & task documentation (`PROJECT_PLAN.md`, `M3_TASKS.md`, `M3_MY_TASKS.md`) | Structured the M3 feature plan, schedule, and per-task checklists from the decisions I made with Aitor and Rubén, and refined phrasing for readability | Defined task priorities, owners, and go/no-go criteria with the team, and updated the docs whenever scope changed (e.g., dropping optional height X5 on merge) |
| Adaptive tiered challenges (`ChallengeCatalogue`, X1–X4) | Helped brainstorm scaling edge cases (daily-goal multipliers, XP cap, tier progression) and plan unit tests to cover them | Decided the tier multipliers, XP cap (`5×` tier 1), and SharedPreferences state storage; implemented the changes and verified all unit tests passed |
| Optional cloud backup, single Firebase setup & offline delete retry (`CloudBackupRepository`, `CloudBackupService`, `CloudBackupWorker`, `CloudDeleteWorker`, `firestore.rules`) | Suggested consolidating both cloud backup (`users/{uid}`) and QR transfer (`transfers/{id}`) into a **single Firebase project** instead of maintaining two separate Firebase projects as originally planned; helped plan the fake-based unit test matrix (offline uploads, restore validation, sign-in dialog error retention, pending offline cloud deletes, `"Last backed up"` formatting) and reviewed code quality and Firestore rule scoping | Agreed with the team on using one shared EU Firebase project (`steppy-2a220`), unified `firestore.rules` and `TransferService` onto it, kept cloud backup optional behind Firebase Auth reusing `BackupCodec`, implemented the flow and unit tests, and verified the rules |
| Branch integration into `main` (`plan-m3-features`, `cloud-backup`) | Helped check merge edge cases between cloud backup, adaptive challenges, and Aitor's QR transfer / fixed-stride `Distance` | Decided to keep `main`'s fixed `0.75 m` stride (dropping X5 height so backups stay v2) and conditional Firebase plugin loading; merged, built, and ran the full unit test suite |

### What I checked myself

- Ran the full debug unit test suite locally with JDK 25 (`JAVA_HOME=/home/nicholas-antunes/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2 bash ./gradlew --no-daemon testDebugUnitTest --rerun-tasks`): **303 unit tests passed** across 31 test classes (0 failed, 0 skipped).
- Tested the app end-to-end on the Android emulator: simulated steps, adaptive challenges, visual stability when exceeding the daily goal, notifications, and the full optional cloud account lifecycle (sign in, sign out, backup/restore from cloud, and deleting the account).
- Reviewed all code, diffs, and `PROJECT_PLAN.md` / `firestore.rules` changes before committing, and verified that the documented tasks and privacy notes match the final merged behavior on `main`.

### Where the AI got things wrong or needed correcting

- When planning the X5 distance feature, it proposed bumping the backup format to version 3 with an optional height field; during integration into `main`, I dropped height and kept backups at version 2 to match the team's simpler fixed `0.75 m` stride decision.
- During the initial cloud backup review, offline `"Delete my data"` only warned the user without retrying later; after reviewing privacy requirements with the team, I changed it to queue a `CloudDeleteWorker` retry once online and suppress restoring the stale cloud copy in the meantime.
