# M3 Task Board — Steppy

**M3 is on Friday 18 Dec 2026.** M2 has been delivered. This board lists everything left for M3 and who does it. The design behind each task is in [PROJECT_PLAN.md](PROJECT_PLAN.md) (§2 scope, §5 design, §7 privacy, §9 schedule).

**Owners** are proposed from who built what so far. Confirm or swap them at the start (T1):
- **Rubén — A, UI/UX & Accessibility:** screens, navigation, QR transfer UI
- **Aitor — C, Platform & Network:** step sensor, permissions, phone setup, accounts (stretch)
- **Nicholas — B, Data & Logic:** game rules, Room/DataStore, backup, workers, tests

**Priority:** **P0** needed for M3 · **P1** should do · **P2** stretch (dropped if not working by the go/no-go)
**Status:** ✅ done · 🟡 partly done · ⬜ not started

Update your rows as you go (status + a short note), so everyone can see where we are.

---

## Key dates

| Date | What |
|---|---|
| Wed 9 – Thu 10 Dec | New features: adaptive challenges, estimated distance; UI gaps |
| Thu 10 – Fri 11 Dec | Accounts + cloud backup (stretch) |
| **Fri 11 Dec, evening** | **Go/no-go for the cloud backup** (T4) |
| Sat 12 – Mon 14 Dec | Missing screens, tests, phone checks |
| Mon 14 – Tue 15 Dec | Usability sessions, privacy and accessibility review |
| **Wed 16 Dec** | **Feature freeze:** only bug fixes after this |
| Thu 17 Dec | Release build, README, rehearsal |
| **Fri 18 Dec** | **M3** |

---

## Team (everyone)

| ID | Task | Prio | Status | Notes |
|---|---|---|---|---|
| T1 | Confirm the owners above and fill PROJECT_PLAN §10 | P0 | ⬜ | Also agree: one branch + PR per task, someone else reviews |
| T2 | Create `AI_USE.md`; each person adds their own entries | P0 | ⬜ | Required by the course and still missing. What AI was used for, what was checked or changed by hand |
| T3 | Decide on level rewards: build them, or remove "Next reward unlocked…" from Today | P0 | ⬜ | Open since M1 |
| T4 | **Go/no-go for accounts + cloud backup (Fri 11 Dec)** | P0 | ⬜ | Sign-in → upload → restore on a second phone must work. If not: remove it and the `INTERNET` permission, and note why in the reflection |
| T5 | 2 anonymised usability sessions (60 s criterion: setup → find steps and streak) | P0 | ⬜ | Ideally one with someone who works at a desk. Also ask whether challenge targets feel achievable |
| T6 | Fix what the usability sessions find | P0 | ⬜ | Before the freeze where possible |
| T7 | Rehearse the M3 demo twice, timed | P0 | ⬜ | Thu 17 Dec |
| T8 | Source ZIP + check that a teammate can build from the README | P0 | ⬜ | Thu 17 Dec |
| T9 | Each person reads the code they didn't write | P0 | ⬜ | The individual code defence covers the whole project |
| T10 | Reflection for M3 | P0 | ⬜ | |

## Rubén — UI/UX & Accessibility (A)

| ID | Task | Prio | Status | Notes |
|---|---|---|---|---|
| A1 | Today: real date (not "Tuesday, May 21"), remove "Share streak" (out of scope), merged TalkBack semantics (AR2) | P0 | ⬜ | `SteppyUiState.dateLabel`, `TodayScreen` |
| A2 | Onboarding Reminder screen: "Want a daily nudge?", Allow / Not now | P0 | ⬜ | The reminder logic exists; this is the missing screen (PROJECT_PLAN §2, screen 5) |
| A3 | Streak lost and Empty state screens | P0 | ⬜ | `StreakCalculator` already returns `streakLostOn` |
| A4 | Progress chart with real history and English day letters ("M T W…") | P1 | ⬜ | Read the daily history from Room instead of placeholder bars |
| A5 | Profile: replace "Log out / Reset app" (there are no accounts) and add a reminder time picker | P1 | ⬜ | The reminder is fixed at 7 pm today |
| A6 | Show the estimated distance on Today ("≈ 5.2 km") and height in Profile | P0 | ⬜ | With Nicholas (B2), who writes the calculation |
| A7 | QR transfer: decide which scanner stays and update PROJECT_PLAN §5 | P0 | ⬜ | The code uses CameraX + ML Kit (`CAMERA` permission); the plan says Google Code Scanner (no permission) |
| A8 | Accessibility pass: 48 dp touch targets everywhere, TalkBack on Today, 200% font size | P1 | ⬜ | 48 dp is only on Profile so far |
| A9 | Sign-in / sign-out / delete account screens | P2 | ⬜ | With Aitor (C3). Only if T4 is a go |

## Aitor — Platform & Network (C)

| ID | Task | Prio | Status | Notes |
|---|---|---|---|---|
| C1 | Demo phone with screen mirroring (`scrcpy`) + emulator as backup | P0 | ⬜ | The emulator needs the **debug** build for simulated steps |
| C2 | Phone check: real sensor updates within 10 s while the app is open (US2) | P0 | ⬜ | Never checked on a phone |
| C3 | Firebase project (EU region), Auth (email + password), Firestore security rules | P2 | ⬜ | Each user reads and writes only `users/{uid}`. With Rubén (A9) and Nicholas (B4) |
| C4 | Background snapshots: if they stay empty on the phone, add a short foreground service | P1 | ⬜ | Depends on Nicholas's check (B7) |
| C5 | Permissions review: only what we use (`ACTIVITY_RECOGNITION`, `POST_NOTIFICATIONS`, `CAMERA`, `INTERNET` only if T4 is a go) | P0 | ⬜ | PROJECT_PLAN §7 |
| C6 | Battery check: WorkManager jobs on a real phone over a day | P1 | ⬜ | Week 13 item |

## Nicholas — Data & Logic (B)

| ID | Task | Prio | Status | Notes |
|---|---|---|---|---|
| B1 | Adaptive challenges: targets from the daily goal and activity level, tiers that get harder | P0 | 🟡 | Code + tests done on the `adaptive-challenges` branch; PR next. Needs a check on the phone |
| B2 | Estimated distance: `steps × stride`, optional height saved, in backup and "Delete my data" | P0 | ⬜ | Rubén shows it (A6) |
| B3 | Update PROJECT_PLAN §5 to match the code | P0 | ⬜ | Level formula, where challenge progress is stored, XP cap, renamed challenges |
| B4 | Cloud backup: upload/restore the backup file through Firestore, restore asks for confirmation | P2 | ⬜ | Only if T4 is a go |
| B5 | Run the instrumented tests on a phone (`connectedDebugAndroidTest`) | P0 | ⬜ | Never run so far |
| B6 | Phone checks: midnight rollover, reboot, permission denied, 7 pm reminder, backup/restore | P0 | ⬜ | |
| B7 | Phone check: background step snapshots every 15 min | P0 | ⬜ | If empty → C4 |
| B8 | QR payload size check with 6 months of data | P0 | ⬜ | Encode/decode tests are in `SessionQrCodecTest` |
| B9 | Missing edge-case tests (timezone change, long streak through a transfer, partial day restore) | P1 | ⬜ | PROJECT_PLAN §5 "Edge cases to test" |
| B10 | Test summary + one documented bug fix | P0 | ⬜ | The midnight rollover fix is a good candidate |
| B11 | Walk Weather: airplane-mode check + Network Inspector screenshot; ask the instructor about Open-Meteo | P0 | ⬜ | For the networking part of the report |
| B12 | README: user stories, Canva link, build instructions | P0 | ⬜ | Including the JDK 25 requirement |
| B13 | Privacy check: "Delete my data" removes everything (Room, DataStore, SharedPreferences) | P0 | ⬜ | PROJECT_PLAN §7 |
