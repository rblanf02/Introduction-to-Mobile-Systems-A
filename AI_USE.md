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

*To be written by Rubén.*

---

## Nicholas Antunes — Data & Logic (role B)

*To be written by Nicholas.*