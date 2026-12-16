# Test evidence — Steppy

## 1. Unit tests
- **How to run:** `./gradlew testDebugUnitTest` (Windows: `gradlew.bat testDebugUnitTest`)
- **Result:** 303 tests, 303 passed, 0 failed, 0 skipped. Run on 16 Dec 2026 on commit `5184e20`.
- **Report:** `app/build/reports/tests/testDebugUnitTest/index.html`

| Area | Tests | What they cover |
|---|---|---|
| Domain logic | 83 | Streak and hearts, XP and levels, adaptive challenges, daily steps from the sensor counter (baseline, reboot, new day), morning steps, distance, reminder |
| UI state (ViewModel) | 92 | Settings, weekly bars, history, backup/restore and cloud states |
| Cloud backup | 75 | Upload, restore, offline delete retry, validation, email and password rules |
| Backup format and QR | 20 | Backup encode/decode, reading the QR image |
| QR transfer (Firestore) | 11 | Upload, download, expired code, wrong link, no connection (MockWebServer) |
| Storage | 15 | Room entities, DataStore settings |
| Other | 7 | Saved challenges, background work policy, debug flags |

## 2. Manual tests on a real phone
Phone: Google Pixel 10a, Android 17 · Debug build

| # | Test | Expected | Result |
|---|---|---|---|
| M1 | Walk with Today open | Steps update within 10 s | Pass |
| M2 | Day change | New day starts at 0, yesterday is kept in Progress | Pass |
| M3 | Phone restart | Today's steps are kept | Pass |
| M4 | Test reminder | Notification appears | Pass |
| M5 | Deny the activity permission | App falls back to manual mode / points to Settings | Pass |
| M6 | QR transfer between two phones | Data appears on the new phone | Pass |
| M7 | Delete all my data | Back to onboarding, everything at 0 | Pass |

## 3. Documented bug fix
- **Bug:** Tapping the bell in the top bar opened Profile, and after that the user could not go back to Today properly: the app stayed stuck on Profile.
- **How we found it:** Testing on the phone.
- **Cause:** The bell opened Profile from outside the bottom navigation bar, which conflicted with the way the bottom tabs save and restore their state.
- **Fix:** Removed the bell, so Profile is only opened from the bottom bar. Commit `e29986b`.
- **Check:** Retested on the phone: moving between all tabs works.
