# Steppy — Introduction to Mobile Systems (Group A)

A lightweight, Duolingo-style motivation app for walking: set a daily step goal, keep your streak alive, complete adaptive challenges, and level up.

**Course:** *Introduction to Mobile Systems — Mobile for Social Good* 
**Team:**
- **Rubén Blanco** — UI/UX & Accessibility (Role A)
- **Nicholas Antunes** — Data & Logic (Role B)
- **Aitor Ruiz** — Platform & Network (Role C)

---

## Problem & Motivation

According to the World Health Organization (WHO), obesity is a chronic disease and a major global public health challenge, driven in large part by physical inactivity from prolonged screen time, desk-based work, and motorized transport. The WHO reports that **31% of adults and 80% of adolescents** do not meet recommended levels of physical activity (*Global status report on physical activity 2022*).

- **Target audience:** Desk-bound students and working adults who spend most of the day sitting and want a low-effort nudge to walk daily.
- **How Steppy differs:** Passive trackers such as Google Fit focus on dashboards and raw logs. Steppy emphasizes daily habit-building through streaks, streak-freeze hearts, instant XP, adaptive bite-sized challenges, and a proactive 7:00 pm reminder.

**Early MVP prototype (Canva):** https://canva.link/5gt2xbfyp9ic53v 
**Demo video:** https://drive.google.com/file/d/1iyQtteLmuAW-sPxnQykNKR5iODssgIfG/view?usp=drivesdk 

---

## Core User Stories

- **UH1 — Daily step goal:** As a user who sits most of the day, I want to set a daily step goal so that I have a clear, achievable target.
  - Goal must be between `500` and `50,000` steps.
  - The goal is preserved after closing and reopening the app.
- **UH2 — Progress & streak tracking:** As someone who sits most of the day, I want to see today's steps and my streak so that I know how close I am to my goal.
  - The app counts the user's steps (via the hardware sensor or manual logging fallback).
  - The app shows the remaining steps needed to reach the daily goal and tracks active streaks.
- **UH3 — Rewarding challenges:** As a user, I want small challenges so that walking feels rewarding.
  - The app recommends adaptive challenges to earn XP.
  - Active and completed challenges are saved and preserved after closing and reopening the app.

---

## Features Implemented

- **5-screen Jetpack Compose flow:** *Onboarding*, *Today*, *Progress*, *Challenges*, and *Profile* with persistent bottom-tab navigation.
- **Step tracking with fallback:** Uses Android's `TYPE_STEP_COUNTER` sensor (handling device reboots and day rollovers) and automatically falls back to manual logging (`+ Log steps`) if permission is denied or the device lacks a step sensor.
- **Gamification loop:** Daily streaks, streak-freeze hearts, XP and levels, estimated distance (fixed `0.75 m` stride), and adaptive challenges with increasing tiers.
- **Daily reminder:** Optional 7:00 pm notification via `WorkManager` sent only if today's goal has not been reached yet.
- **Local-first storage:** Room (`SteppyDatabase`) for daily history and challenges, Jetpack DataStore for user preferences, and `SharedPreferences` for sensor baselines. Android Auto Backup is disabled (`android:allowBackup="false"`).
- **Optional cloud backup:** Opt-in email/password account via Firebase Auth and private owner-only storage (`users/{uid}`) on Firebase project `steppy-2a220` (`europe-central2`).
- **No-account QR device transfer:** Generates a ZXing QR link pointing to a temporary Firestore document (`transfers/{id}`) with 24-hour expiry and automatic deletion after download. Live camera scanning and gallery image import are both supported.
- **Full data control & accessibility:** Confirmation dialogs before overwriting or deleting data, `Delete all my data` (local + cloud wipe), `48 × 48 dp` minimum touch targets, TalkBack semantics, and color-independent status indicators.

---

## Project Structure

| Layer / Path | Contents |
|---|---|
| `app/src/main/java/com/steppy/app/ui/` | Jetpack Compose screens, reusable components, navigation, theme, `SteppyUiState`, and `SteppyViewModel` |
| `app/src/main/java/com/steppy/app/domain/` | Pure domain logic: streaks, XP, adaptive challenges, distance, daily step calculation, morning steps, and reminders |
| `app/src/main/java/com/steppy/app/data/` | Room database (`local/`), DataStore (`settings/`), repositories (`repository/`), backup/QR codec (`backup/`), optional Firebase cloud backup (`cloud/`), and Firestore QR transfer (`transfer/`) |
| `app/src/main/java/com/steppy/app/platform/` | Step sensor, permissions, notifications, `WorkManager` jobs (`CloudBackupWorker`, `DailyReminderWorker`, `StepSnapshotWorker`), and debug step simulator |
| `app/src/test/` & `app/src/androidTest/` | Unit tests (domain, ViewModel, cloud, backup, QR transfer, storage) and instrumented database/DataStore tests |
| `firestore.rules` | Firestore security rules covering `users/{uid}` and `transfers/{id}` in `steppy-2a220` |

---

## Build, Run & Tests

### Prerequisites
- Android Studio (with Gradle sync enabled) and an Android emulator or device.
- **Firebase configuration:** `app/google-services.json` is not committed in the repository. To build with live Firebase cloud backup and QR transfer enabled, download `google-services.json` from Firebase project `steppy-2a220` and place it inside `app/`.

### Common Commands

```bash
# Build the debug APK (output: app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug

# Run all unit tests (Windows: gradlew.bat testDebugUnitTest)
./gradlew testDebugUnitTest
```

Latest verified unit test run (16 Dec 2026, commit `5184e20`): **303 tests, 303 passed, 0 failed, 0 skipped** (full report generated locally at `app/build/reports/tests/testDebugUnitTest/index.html`).

### Quick 5-Minute Demo Path
1. Complete **Onboarding** (set a daily step goal, pick a mascot, and optionally enable the 7:00 pm reminder).
2. On **Today**, walk with a physical device or tap **`+ Log steps`** to watch the ring, remaining steps, distance, and streak update.
3. Open **Challenges** to accept/complete a challenge and earn XP; check **Progress** for weekly history bars.
4. Open **Profile** to edit profile/goal, trigger a test reminder (debug builds), try **Transfer to a new phone** / **Scan transfer code** (QR), or test the optional **Cloud backup** account.
5. Tap **Delete all my data** to confirm full reset back to onboarding.

---

## Documentation

- [Project Plan](PROJECT_PLAN.md)
- [M3 Tasks](M3_TASKS.md)
- [Test Evidence](TEST_EVIDENCE.md)
- [Usability Sessions](USABILITY_SESSIONS.md)
- [Accessibility and Data/Risk Notes](ACCESSIBILITY_AND_DATA-RISK_NOTES.md)
- [Known Limitations](KNOWN_LIMITATIONS.md)
- [AI Use Disclosure](AI_USE.md)
- [Firestore Security Rules](firestore.rules)

