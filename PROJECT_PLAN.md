# Project Plan — Steppy

> A "Duolingo-style" motivation system for walking: set a daily step goal, keep your streak alive, complete achievable challenges, and level up.

Course: *Introduction to Mobile Systems — Mobile for Social Good*

**Team:** Rubén Blanco · Aitor Ruiz · Nicholas Antunes

---

## 1. Problem definition

**Social problem:** According to the World Health Organization (WHO), obesity is a chronic disease that has become a major global public health challenge. One important contributing factor is **physical inactivity**, which is increasingly common due to modern lifestyles: prolonged screen time, desk-based jobs, and the widespread use of cars and other forms of transportation. The WHO reports that **31% of adults and 80% of adolescents do not meet the recommended levels of physical activity** (WHO, *Global status report on physical activity 2022*).

Our app addresses the physical-inactivity side of this problem by motivating people to **walk every day**.

**Target user group (specific):**
> Desk-bound students and professionals whose main task is incorporating short, regular walks into their sedentary daily routine.

Students are the easiest part of this group to reach for the Week 12 usability sessions (classmates are allowed); ideally at least one session is with someone who works at a desk.

### Key barriers

- **Mental fatigue and high friction:** after long study or work sessions, mental exhaustion reduces willpower, and traditional fitness routines feel overwhelming.
- **Passive engagement:** existing apps (e.g. Google Fit) act as passive mirrors — they show data but do not nudge or motivate the user to act.

### Evidence vs. assumptions

| Type | Statement | Source / how to verify |
|---|---|---|
| Evidence | 31% of adults and 80% of adolescents do not meet recommended physical activity levels | WHO. *Global status report on physical activity 2022*. Geneva: WHO; 2022. https://www.who.int/publications/i/item/9789240059153 |
| Evidence | Obesity is a chronic disease and a major global public health challenge | WHO Obesity and overweight fact sheet (cite properly) |
| Evidence | Physical inactivity is a contributing factor to obesity | WHO Guidelines on Physical Activity and Sedentary Behaviour (cite properly) |
| Evidence | Relation between daily step counts and health outcomes | Published studies — cite real papers, do not invent numbers |
| Assumption | Desk-bound users prefer short (~5-minute) walking breaks over structured exercise, which lowers the effort needed to start moving | To be observed in Week 12 usability sessions |
| Assumption | Instant XP and bite-sized daily challenges generate more engagement than passive fitness data | To be observed in Week 12 usability sessions |
| Assumption | Streaks motivate users to keep a daily habit | To be observed in Week 12 usability sessions |

### Existing solutions

| App | What it does | Our difference |
|---|---|---|
| Google Fit | Tracks steps and physical activity; only lets users set goals and monitor progress | Ours focuses on **motivating** users to walk every day through a streak system and achievable challenges |
| Samsung Health | Full health dashboard | Ours is lightweight, no hardware ecosystem needed |
| Pacer / StepsApp | Step counting, challenges | Ours uses a Duolingo-style streak + level loop |
| Sweatcoin | Rewards steps with currency | Ours rewards with streaks/levels, no monetisation |

### Competitive edge (from the M1 presentation)

| Standard apps | Steppy | Implemented by |
|---|---|---|
| Passive data mirrors | **Proactive nudging** before users lose momentum | Evening reminder notification (MVP) |
| Raw clinical metrics (distance, calories) | **Habit building** through streaks and gamification | Streak, hearts, XP, levels |
| Delayed health insights | **Immediate gratification** for micro-walks | XP per day, challenge XP, "Goal reached" screen |
| Built for self-motivated athletes | **Built for the sedentary** | Low presets (3,000 steps), small challenges |

### Ethical considerations

- **Streak anxiety:** losing a long streak can be discouraging → hearts act as *streak freezes*.
- **Inclusivity:** step counting excludes wheelchair users → documented as a known limitation.
- **No shaming:** messages are encouraging, never negative.
- **No weight stigma:** the MVP never asks for weight or BMI and never mentions body size — it only talks about walking. If weight/BMI are added later, they will be optional and never presented in a judgmental way.

---

## 2. MVP scope

### Main user journey

> **Set goal (Setup) → see steps & streak (Today) → reach goal → streak +1, XP (Goal reached) → pick challenges (Challenges)**

### Measurable task criterion

> **A first-time user can complete setup and find today's steps and current streak in under 60 seconds, without help.**

This criterion is reused as the task in the Week 12 usability sessions.

### Screens

**Onboarding flow**
1. **Welcome** — app name, "Get started", and "I already use Steppy" (→ sign in to restore a cloud backup, or scan a transfer QR code).
2. **Setup** — username (nickname), main goal (Move more / Build a streak / Stay healthy), activity level, daily step goal (presets: 3,000 / 6,000 / 10,000 / 15,000).
3. **Choose mascot** — Sloth, Puppy, Ostrich, Iguana.
4. **Step permission** — explains why steps are needed; "Allow access" or "Not now" (→ manual step entry).
5. **Reminder** — "Want a daily nudge?" with a reminder time; "Allow notifications" or "Not now".

**Main screens (bottom navigation)**
6. **Today** — today's steps vs. goal, estimated distance ("≈ 5.2 km"), current streak, hearts (streak freezes), weekly active days, XP and level.
7. **Progress** — level/XP, active days, streak, weekly / 3-month / 6-month step chart.
8. **Challenges** — active challenges with progress, available challenges to activate. Each challenge shows its tier (e.g. "10K Steps · Tier 2").
9. **Profile** — change mascot, daily step goal, reminder time, permissions, **account** (sign in / sign out / delete account), transfer to a new phone (QR code, no account), help & support, delete my data.

**Feedback states**
10. **Goal reached** — "Goal reached! 🔥 streak +1, +50 XP".
11. **Streak lost** — shown when a day is missed and no hearts are left.
12. **Empty state** — new user with 0 steps and no history on Today and Progress.

### Use of "Main goal"

The options chosen in Setup (main goal, activity level, daily goal) shape the challenges:
- **Order:** the main goal orders the suggested challenges (e.g. "Build a streak" → streak challenges first; "Move more" → step challenges first).
- **Difficulty:** step targets are calculated from the user's daily goal and activity level instead of being fixed (see *Adaptive challenges* in §5), so a "Just starting" user with a 3,000-step goal is not offered 10,000 steps on day one.

The streak, hearts and XP rules are the same for every user.

### Scope summary

Added on 8 Dec 2026: adaptive challenges, estimated distance, optional accounts and cloud backup. Accounts and cloud backup are **P2 (stretch)**: they are built last and dropped if they are not working end to end by the go/no-go date in §9.

| ✅ In the MVP | 🆕 Added (8 Dec) | ⏳ Later | ❌ Out of scope |
|---|---|---|---|
| Daily goal (presets) | Adaptive challenges (targets from Setup options, tiers that get harder) | Weight | Chat |
| Step tracking + streak | Estimated distance from steps (steps × stride length) | BMI | GPS / maps / measured distance |
| Hearts = streak freezes | Optional account (sign in) — *stretch* | | Calories |
| XP & levels | Cloud backup of the user's data — *stretch* | | Sharing with friends |
| Challenges | | | Friend leaderboard |
| Daily reminder notification | | | CSV export |
| QR code transfer to a new phone (single code, last 6 months) | | | Wearables, iOS, AI features |
| JSON backup / restore (file, full history) | | | Distance-based daily goal (the goal stays in steps) |

### User stories and acceptance criteria

**US1 — Set a goal**
*As someone who sits most of the day, I want to set a daily step goal so that I have a clear, achievable target.*
- The user selects one of four presets (3,000 / 6,000 / 10,000 / 15,000); "Continue" is disabled until a goal is selected.
- The suggested preset matches the chosen activity level (e.g. "Somewhat active" → 6,000).
- The goal is still shown after closing and reopening the app, and can be changed in Profile.

**US2 — Track progress and streak**
*As someone who sits most of the day, I want to see today's steps and my streak so that I know how close I am to my goal.*
- While the app is open, the step count refreshes within 10 seconds of walking.
- The streak increases by 1 only on days where steps ≥ goal.
- Missing a day uses 1 heart (streak freeze); with 0 hearts the streak resets to 0. One heart is earned per 7-day streak, maximum 2.

**US3 — Complete achievable challenges**
*As someone who sits most of the day, I want to pick challenges so that walking feels rewarding even when the full goal feels hard.*
- Tapping "Activate" moves a challenge to Active; at most 3 challenges can be active at once.
- Each active challenge shows a progress bar with current / target (e.g. 7,842 / 10,000 steps).
- On completion, the challenge's XP is added exactly once; failing a challenge never affects the streak.

**US4 — Challenges that grow with me** *(added 8 Dec)*
*As someone who is just starting to walk more, I want challenges that match my level and get harder as I improve, so that they never feel impossible or too easy.*
- Step targets come from the user's daily goal and activity level (e.g. a 3,000-step user gets "Reach 4,000 steps in a day", not 10,000).
- Completing a challenge unlocks its next tier with a higher target and more XP; each tier's XP is awarded once.
- A challenge's target is fixed when it is activated: changing the goal later does not move the target of an active challenge.

**US5 — See how far I walked** *(added 8 Dec)*
*As someone who sits most of the day, I want to see roughly how far I walked so that my steps feel concrete.*
- Today shows an estimated distance next to the steps (e.g. "3.8 km"), clearly marked as an estimate.
- It uses a fixed step of 0.75 m (no height is asked for).

**US6 — Keep my progress safe online** *(added 8 Dec, stretch)*
*As a user who may change or lose my phone, I want to sign in and back up my progress online so that I don't lose my streak.*
- The app works fully without an account; signing in is optional and offered in Profile and on Welcome.
- After signing in on a new phone, the user is asked "Replace your current progress?" before the cloud backup is restored.
- In airplane mode the app works the same; the backup is uploaded when the connection returns.
- "Delete account" removes the account and all cloud data.

---

## 3. Course requirements mapping

| Requirement | Feature in our app |
|---|---|
| ViewModel / app state (W5) | `TodayViewModel` exposing `StateFlow<TodayUiState>` |
| Local persistence (W6) | **Room** for daily records and challenges, **DataStore** for goal, nickname, main goal, mascot and settings |
| Networking (W7) | Separate networking exercise (Walk Weather, see section 4). With the stretch goal, Steppy itself also uses the network for **optional sign-in and cloud backup** |
| Device capability (W8) | **Step counter sensor** (`TYPE_STEP_COUNTER`) + `ACTIVITY_RECOGNITION` permission |
| Permission fallback (W8) | Permission denied / no sensor → **manual step entry** (days marked as "manual") |
| Notifications (MVP) | Evening reminder: "1,200 steps left to keep your 12-day streak" — `POST_NOTIFICATIONS` on Android 13+; if denied, the app works normally without reminders |
| Automated tests (W5–W11) | Written alongside each feature from Week 5, completed in Week 11: streak + hearts calculator, XP/level calculator, challenge completion, day-rollover logic, backup encode/decode |

---

## 4. Networking — decision

**Original decision (Weeks 4–9): Steppy runs completely locally**, with no backend and no `INTERNET` permission. The Week 7 requirement is covered by a **separate small networking exercise** (Walk Weather, in `:network-exercise`), as the course allows.

**Updated 8 Dec 2026: local-first, with an optional cloud backup (stretch, built).**
- **The phone stays the source of truth.** Room and DataStore hold all data; every screen works without an account and without a connection.
- **Signing in is optional** (Firebase Auth, email + password). A signed-in user's backup (the same content as the JSON file backup) is copied to Cloud Firestore; nothing else is sent. This is why the app now has the `INTERNET` permission.
- **Airplane mode still changes nothing** for the user: uploads wait in WorkManager (network constraint) and run when the connection returns.
- **QR transfer without an account** (Aitor, Dec 2026): *Transfer to a new phone* uploads the backup to Firestore (`transfers/{id}`, no sign-in) and shows a QR code with its link; the new phone downloads it. The copy can be read for 24 hours and is deleted once it is restored. It is the option for users who don't want an account.
- The challenge catalogue (and the adaptive targets) stay **built into the app**, so challenges always work offline.
- Sharing and the friend leaderboard stay out of scope: the cloud data is private to each user.
- **If the cloud backup is not working end to end by the go/no-go date (§9), it is dropped**, the `INTERNET` permission is removed again, and the original decision stands.

---

## 5. Technical design

### Stack

- Kotlin + Jetpack Compose
- Navigation Compose
- Room (daily records, progress baseline)
- DataStore (goal, nickname, main goal, mascot, settings)
- SharedPreferences (today's progress: steps, streak, XP, challenge tiers — see *Data model*)
- WorkManager (periodic step snapshots, daily reminder)
- kotlinx.serialization (backup file, QR payload)
- ZXing `core` (QR generation and scanning)
- *Stretch:* Firebase Authentication (email + password) and Cloud Firestore (cloud backup), Firestore region in the EU (`europe-central2`)
- Manual dependency injection (no Hilt, to keep it simple)

### Architecture

```
UI (Compose screens)
   ↓ observes StateFlow / sends events
ViewModels (TodayViewModel, ProgressViewModel, ChallengesViewModel, ...)
   ↓
Repositories (StepRepository, SettingsRepository, ChallengeRepository, BackupRepository)
   ↓
Data sources (Room DAO, DataStore, SensorManager, built-in challenge list, *stretch:* Firebase Auth + Firestore)
```

Cloud backup (stretch) sits **beside** Room, not in front of it: an `AccountRepository` wraps Firebase Auth, and a `CloudBackupRepository` uploads the same data as the JSON backup (`BackupCodec`) from a WorkManager job. Screens never read from Firestore directly.

Domain logic (streak, hearts, XP, level, challenge completion, backup encoding) lives in **pure Kotlin functions** so it can be unit-tested without Android.

### Data model

```kotlin
@Entity
data class DailyRecord(
    @PrimaryKey val date: LocalDate,   // stored as ISO string
    val steps: Int,
    val stepsBeforeNoon: Int?,         // saved by the snapshot worker; used by "Morning Mover"
    val goal: Int,                     // goal *on that day* — changing the goal must not rewrite history
    val source: StepSource             // SENSOR or MANUAL
)

@Entity(primaryKeys = ["challengeId", "tier"])   // changed 8 Dec: one row per tier
data class UserChallenge(
    val challengeId: String,
    val tier: Int,                     // 1, 2, 3, ... — each tier is completed (and awards XP) once
    val target: Int,                   // frozen at activation (adaptive target); a later goal change does not move it
    val xpReward: Int,                 // frozen at activation
    val activatedOn: LocalDate,
    val completedOn: LocalDate?        // null while active; XP is awarded once when set
)

@Entity
data class ProgressBaseline(
    @PrimaryKey val id: Int = 0,       // single row
    val asOf: LocalDate,               // first day covered by DailyRecord rows
    val xpBefore: Int,                 // XP earned before asOf
    val streakBefore: Int,             // streak length on the day before asOf
    val heartsBefore: Int,             // hearts available on the day before asOf
    val activeDaysBefore: Int          // goal-met days before asOf ("Active days" counter)
)
```

Streak, hearts, XP, and level are **derived** rather than stored, to keep them consistent and testable:

> **value = `ProgressBaseline` + calculation over `DailyRecord` rows from `asOf` onwards**

A new user has a baseline of all zeros (`asOf` = install date), so the logic is the same for new and transferred users. The baseline only becomes non-zero after a QR transfer, which sends a limited history window (see *Data backup and transfer*).

**Where challenge state is kept (as built, Dec 2026):** the `user_challenges` table above still exists in Room, but it is **not** where the app keeps challenge progress. Each challenge's tier, whether it is active, and the target and XP fixed when it was activated are saved with today's progress (`SavedChallenge` in `LocalSteppyRepository`, SharedPreferences file `steppy_local_db`, together with today's steps, streak and the XP earned so far). So the adaptive challenges needed **no Room migration**: `UserChallenge` has no `tier`, `target` or `xpReward` column. Challenges saved before tiers existed are converted when read (completed → tier 2; active → tier 1 with its old fixed target and XP). The backup (`BackupCodec` format version 2 and later, used by the QR transfer and the cloud backup) carries the tiers, and version 1 backups are still read.

### Step sensor notes

- `TYPE_STEP_COUNTER` returns the total steps **since the last device reboot**, not today's steps.
  → Store a baseline at the start of each day: `todaySteps = current - baseline`.
- After a reboot, the counter resets to 0 → detect `current < baseline` and handle it.
- The sensor keeps counting in hardware while the app is closed, so **we do not ask for unrestricted battery access during onboarding**. A WorkManager job every 15 minutes saves a snapshot so the day closes correctly even if the app was not opened.
- If testing on a specific phone shows lost steps (some manufacturers kill background work aggressively), the "Keep Your Streak Alive" explanation is available under **Profile → Permissions** as an optional step, not as a required onboarding screen.
- **The emulator has no real step sensor** → add a debug-only "simulate +500 steps" button; test the real sensor on a physical phone (Android 10+).
- Alternative: **Health Connect** (reads steps from all apps), but it requires more setup. We use the sensor unless there is a strong reason to switch.

### Gamification rules

- **XP per day** = `steps / 100`, plus a **+50 bonus** if the goal is met.
- **Challenge XP:** a reward per challenge and tier (tier 1: +100 to +250), awarded once when that tier is completed. It grows with the tier and is capped at **5 × the tier-1 reward** (see *Adaptive challenges*).
- **Level** = `floor(sqrt(totalXP / 50)) + 1`, so level 1 starts at 0 XP, level 2 at 50, level 3 at 200, level 4 at 450 (level *n* needs `(n − 1)² × 50` XP). In `XpCalculator`.
- **Level rewards** (the presentation mentions "Next reward unlocked at Level 5"): *to confirm* — proposal: extra mascots or mascot outfits unlocked at levels 5 and 10. If not implemented, remove the "rewards/achievements" wording from the slides and the Today screen.
- **Hearts (streak freezes):** earn 1 for every 7-day streak, holding at most 2. A missed day uses 1 heart instead of resetting the streak.
- **Challenges:** step-based only (the app cannot detect separate "walks"); at most 3 active at once. The built-in catalogue (`ChallengeCatalogue`), with tier-1 values for a 10,000-step goal:
  - *Big Day* (was *10K Steps Challenge*) — reach 13,000 steps in one day (+100 XP)
  - *Streak Builder* (was *7-Day Streak*) — keep the streak for 7 days (+150 XP)
  - *Weekend Walker* — walk 20,000 steps over Saturday and Sunday (+100 XP) *(reworded from "Complete 3 walks", which cannot be detected)*
  - *Weekly Total* (was *50K This Week*) — reach 50,000 steps in one week (+250 XP)
  - *Morning Mover* — take 2,500 steps before noon (+120 XP), based on `stepsBeforeNoon` (accuracy ±15 minutes)

  The names no longer contain numbers, because the targets are calculated (see *Adaptive challenges*). The ids (`c1`–`c5`) did not change, so saved progress still matches.

### Adaptive challenges

Pure Kotlin in `domain/ChallengeTargets.kt`, with the per-challenge numbers in `ChallengeCatalogue`.

- **Tier-1 target from the Setup options.** Step targets are a multiple of the daily goal, rounded to the nearest 500 steps, with a minimum:

  | Challenge | Tier-1 target | Minimum | 3,000 goal | 6,000 goal | 10,000 goal |
  |---|---|---|---|---|---|
  | Big Day | 1.3 × goal | 1,000 | 4,000 | 8,000 | 13,000 |
  | Weekend Walker | 2 × goal over Sat + Sun | 2,000 | 6,000 | 12,000 | 20,000 |
  | Weekly Total | 5 × goal in a week | 5,000 | 15,000 | 30,000 | 50,000 |
  | Morning Mover | 0.25 × goal before noon | 1,000 | 1,000 | 1,500 | 2,500 |

  *Streak Builder* starts at a length set by the **activity level**: Just starting → 3 days, Somewhat active → 5, Very active → 7.
- **Tiers that get harder.** Completing tier *n* awards its XP once and offers tier *n + 1*: step targets × 1.25 (rounded to 500), streak + 3 days, XP × 1.25 (rounded to 5).
- **Caps.** A step target never goes above 3 × the daily goal per day it covers (Big Day 3 ×, Weekend Walker 6 ×, Weekly Total 21 ×; Morning Mover never more than the whole goal). XP stops growing at **5 × the tier-1 XP** (reached at tier 9), so challenges cannot outweigh daily XP.
- **Fixed once active.** The target and XP are fixed when the challenge is activated, so a later goal change only moves the targets of challenges that are not active.
- **Never easier after a bad week.** The tier only goes up after a completion; failing or ignoring a challenge never lowers it and never affects the streak.
- The multipliers are a first guess, to tune after trying them on a phone and in the usability sessions.

  The numbers above are the tier-1 targets for a 10,000-step goal. From 8 Dec they are calculated (see *Adaptive challenges*).

### Estimated distance

- Today and Progress show an estimate, not a measurement: **distance = steps × 0.75 m** (a typical adult step), shown as "3.8 km" (one decimal). Pure function in `domain/Distance.kt`.
- No height is asked for (decided 16 Dec: the optional height setting from X5 was dropped in favour of the fixed step, to keep less personal data).
- It is display only: goals, streak, XP and challenges are still in steps. No GPS and no location permission.

### Data backup and transfer

There are two ways to move progress to a new phone. Both send the same `BackupCodec` JSON (settings, progress, challenge tiers and the full step history), validate it on the new phone and ask "Replace your current progress?" before anything is replaced.

| | QR transfer | Cloud backup |
|---|---|---|
| Account | None | Email + password (optional) |
| Use case | Old and new phone side by side | Old phone lost/broken, reinstall, long-term backup |
| Copy online | 24 hours, deleted once restored | Until the user deletes it |
| Needs | Both phones working, a connection | A connection when backing up and restoring |

**1. QR transfer, no account (built by Aitor, Dec 2026)**
- Old phone: *Profile → Transfer to a new phone* uploads the backup to Firestore (`transfers/{id}`, a long random id) through `FirestoreTransferService` and shows a QR code with its link.
- New phone: scanning the code (ZXing; a picture of the code also works through `QrImageDecoder`) downloads the backup, validates it and asks before replacing anything. The server copy is deleted once the restore is confirmed.
- Security rules: a transfer can only be read by its id and only for 24 hours; it can't be listed or changed. The payload is capped at 500,000 characters.
- The earlier offline QR code (`SessionQrCodec`, 6 months in one code) and the JSON file backup were removed from the app in December.

**3. Cloud backup with an account (added 8 Dec, stretch)**
- Optional Firebase Auth account (email + password, `AccountRepository`); no feature needs it. **Profile → Cloud backup (optional)** explains what is uploaded and why, then offers *Sign in / create account* (an email + password dialog with a masked password; its buttons are enabled once `CloudCredentials` accepts the fields, the same rules the account repository checks again). The dialog stays open until sign-in works: a wrong password or no connection is shown inside it, with what the user typed still there. Signed in, the card shows the account email, a **"Last backed up …"** line ("today at 14:32", "yesterday at …", "on 12 Dec at …", or "Not backed up from this phone yet"; the time of this phone's last successful upload), *Back up now*, *Restore from cloud*, *Sign out* and *Delete account* (behind a confirmation that the cloud copy is deleted too), with a progress bar while a cloud call runs.
- **What is uploaded:** the same content as the JSON backup (`BackupCodec` JSON with settings, progress and the full history), stored in Firestore at `users/{uid}` with exactly four fields: `uid`, `backupJson`, `formatVersion` (the `BackupCodec` version) and `updatedAt` (server time).
- **Validation:** `CloudBackupRepository` checks the JSON with `BackupCodec.decode` before uploading and again after downloading, so a damaged or edited cloud copy is refused before anything uses it. Uploads are capped at 900,000 characters, under Firestore's 1 MiB document limit.
- **When:** `CloudBackupWorker`, a one-time WorkManager job with a `CONNECTED` network constraint (like `StepSnapshotWorker`), builds the backup from the saved data and uploads it; a newer request replaces a waiting one. Signed out, or before onboarding is finished (`NothingToUpload`), it sends nothing (so a fresh install never overwrites a good cloud copy with empty data). No connection or a busy server → retry with backoff. It is enqueued automatically each time the app goes to the background while signed in (`MainActivity.onStop`), and by *Back up now*; signing out cancels a waiting upload. Each successful upload stores its time on the phone for the "Last backed up …" line; sign-out and "Delete my data" clear it.
- **New phone first:** no upload runs for an account until this phone has offered that account's cloud backup for restore. After sign-in (or at app start, if a check failed offline) the app downloads it: a valid backup opens the same "Replace your current progress?" confirmation as a file restore, over whichever screen is open (onboarding included); restoring or declining it allows uploads. No backup, or one that can't be read (the reason is shown), allows uploads straight away. The account this was decided for is stored on the phone (`CloudRestoreCheckStore`, SharedPreferences `steppy_cloud`) and checked by the uploader itself, so a waiting job can't bypass it. It is device state, not in the file backup, and is cleared on sign-out and by "Delete my data".
- **Local copy:** Firestore runs with an in-memory cache only, so it keeps no second copy of the step history on the phone that "Delete my data" would miss. A download always reads from the server.
- **Security rules** (`firestore.rules`): each signed-in user can read, write and delete only their own document; the fields, types and sizes above are enforced; everything else is denied.
- **Restoring:** *Restore from cloud* downloads the backup (always from the server) and uses the same validation, confirmation and error messages as a file restore. No backup, an invalid one, no connection or being signed out each show a message and change nothing.
- **Deleting:** "Delete my data" deletes the local data at once and, when signed in, the cloud document too. **The user stays signed in**: signing out is a separate choice, so someone who wants a fresh start can keep their account and back up again. Deleting in the cloud needs a connection: offline the local data is still deleted, the phone remembers the pending delete (`steppy_cloud`) and `CloudDeleteWorker` (WorkManager, `CONNECTED` constraint, retry with backoff) deletes the cloud copy as soon as there is a connection. Until then that copy is never offered for restore, and an upload deletes it first before sending the new backup. If the user signs out first, the delete waits and restarts at the next sign-in to that account. "Delete account" deletes the Firestore document first, then the Firebase account; offline nothing is deleted. If Firebase asks for a recent sign-in, the document is already gone, the user is signed out and asked to sign in again and repeat it. Signing out keeps all data on the phone. The `CloudBackupService` holds these rules; the Profile buttons above only call it.
- **Conflicts:** no live sync between two phones. The cloud copy is a backup; restoring replaces local data, after confirmation.

**Both imports** validate the data first (version, checksum, value ranges); invalid, corrupted or empty data shows an error and leaves existing data unchanged. They always ask for confirmation ("This will replace your current progress") before overwriting.

### Edge cases to test

- Goal changed in the middle of the day
- Missed day with 2, 1 and 0 hearts
- Device reboot in the middle of the day
- Crossing midnight
- Timezone change
- No records (new user) — empty states on Today and Progress
- Challenge completed on the same day it was activated
- Trying to activate a 4th challenge
- Importing an invalid, corrupted or empty JSON file (existing data must stay unchanged)
- Export → import round trip restores the same streak, XP and history
- QR transfer round trip: streak, XP, level, hearts, active days and active challenges match exactly on the new phone
- QR transfer with a streak longer than 6 months (must come from the baseline, not the records)
- QR transfer on a day with partial steps (today's steps are kept)
- QR import with wrong version or checksum, or a non-Steppy QR code
- 6 months of realistic test data fits in one QR code (size check)
- A completed challenge is offered at its next tier after transfer, not at tier 1
- Notification permission denied → app works without reminders
- Adaptive targets for each preset (3,000 / 6,000 / 10,000 / 15,000) and the minimums
- Daily goal changed while a challenge is active → its target does not move
- Completing tier 1 unlocks tier 2 with a higher target; XP awarded once per tier
- Old install with completed challenges → migrated to tier 1 completed, tier 2 available
- Distance: 0 steps shows "0.0 km"; 5,000 steps shows "3.8 km"
- *Stretch:* airplane mode while signed in → app works, backup waits, uploads after reconnecting
- *Stretch:* sign in on a new phone → restore asks for confirmation; wrong password and no connection show clear errors
- *Stretch:* delete account removes the cloud data; sign out keeps local data

---

## 6. Accessibility requirements

From the M1 presentation:

1. **AR1 — Minimum touch target of 48 × 48 dp** for all interactive elements.
   *For:* users with larger fingers, older adults with lower fine motor precision, people using the app while walking, people with motor diseases (e.g. Parkinson's).
2. **AR2 — Text and icon of key components are combined** into one accessibility node (Compose `Modifier.semantics(mergeDescendants = true)`), so TalkBack does not read the screen in fragments
   (e.g. "Today's steps: 7,842 of 10,000, 78 percent", "2 streak freezes left").
   *For:* blind users and people with visual impairments who use TalkBack.
3. **AR3 — Colour-independent statuses:** goal met vs. missed (Progress chart), level-up badges and hearts also use a shape, icon or text label, never colour alone.
   *For:* colour-blind users, people viewing the screen in direct sunlight, people with cognitive disabilities.

Additional check (mentioned on the "Mobile for Social Good" slide):

4. **Readable enlarged text:** the app remains usable at **200% font size** (no clipped or overlapping text, including next to the mascot images).

---

## 7. Privacy

- Data collected: daily step counts (total and before noon), goal, username, main goal, activity level, mascot choice, reminder time, challenge progress.
- No full names, location, weight, or other health data in the MVP.
- An email address is collected **only if the user creates an account** (stretch).
- All data is stored locally (Room/DataStore). Without an account, the app sends data over the network only when the user starts a QR transfer.
- **With an account (stretch):** the user's backup (settings, progress and full step history, the same content as the QR transfer) is copied to Firestore at `users/{uid}` in an EU region (`europe-central2`), readable only by that user (security rules). Step history is health-related personal data under the GDPR, so: sign-in is optional, the sign-in area in Profile says exactly what is uploaded and why before the account is created, the data is used for nothing else, Firestore keeps no copy on the phone (in-memory cache only), and "Delete account" removes it from the server. "Delete my data" also deletes the cloud copy when signed in, and the user stays signed in unless they choose to sign out; offline, the cloud copy is deleted automatically once the phone is back online (and is never offered for restore in the meantime). "Delete account" needs a connection and says so when offline. No upload replaces an account's cloud backup on a new phone before the user was offered to restore it.
- Permissions: `ACTIVITY_RECOGNITION`, `POST_NOTIFICATIONS`, `CAMERA` (QR scanner), and `INTERNET` (only used for the QR transfer and the optional account and cloud backup).
- The QR transfer and the cloud restore validate the data first and ask for confirmation before replacing existing data.
- The QR transfer uploads the user's full backup without an account: the QR code holds only a long random link, the copy can be read for 24 hours (`firestore.rules`) and is deleted once restored.
- A "Delete my data" option in Profile removes all local data and, when signed in, the cloud backup. It doesn't sign the user out: staying signed in only keeps the email on the phone (Firebase Auth), and *Sign out* or *Delete account* remove that when the user chooses to.
- Demonstration data uses fictional usernames and is labelled as test data.
- If weight/BMI are added later, they count as sensitive health data and must be optional, stored only locally, and included in the deletion option.

---

## 8. Prototype (Canva) — fixes needed

Found when comparing the "Mobile System" mockup with this plan:

| Screen | Issue | Fix |
|---|---|---|
| Step permission | Only "Allow access" — no denial path | Add "Not now" (→ manual step entry) |
| Battery ("Keep Your Streak Alive") | Required onboarding step | Move to Profile → Permissions as optional |
| Setup | "Intenso (10,000 pasos)" | "Intense (10,000 steps)" |
| Progress | Friday's bar is marked by orange colour only (breaks AR3) | Add an icon or label for goal met / missed |
| All main screens | Bottom navigation always highlights "Today" | Highlight the current tab |
| Today / Progress | Mixed number formats ("7.842" vs "10,000") | Use one format consistently |
| Challenges | "Weekend Walker — Complete 3 walks" | "Walk 15,000 steps this weekend" |
| Profile | "Export to CSV" | Replace with "Transfer to a new phone (QR)", "Backup / restore from file", reminder time, "Delete my data" |
| Missing | Reminder, Streak lost and Empty state screens | Add them to the prototype |
| Today | "Next reward unlocked at Level 5" | Keep only if level rewards are confirmed |

---

## 9. Week-by-week plan

| Week | Focus | Concrete output |
|---|---|---|
| 1 | Setup | Compose starter app runs; GitHub repo + README with team and idea |
| 2 | Brief | User group, competitor comparison, 3 user stories, MVP + out-of-scope lists |
| 3 | Prototype | Canva screens incl. feedback states; accessibility requirements; peer test with another team |
| 4 | **M1** | Presentation; confirm networking approach |
| 5 | User journey | Setup → Today → Challenges with fake in-memory steps + ViewModels; streak/hearts, XP/level and challenge logic **with unit tests**; first `AI_USE.md` entry |
| 6 | Local storage | Room + DataStore; data survives restart and rotation; JSON backup / restore; DAO, goal-change and backup round-trip tests |
| 7 | Networking | Separate small networking exercise (outside the app); built-in challenge catalogue in the app |
| 8 | Sensor & notifications | Real step counter + permission + manual-entry fallback; daily reminder + denial path; tested on a physical phone; reboot and day-rollover tests |
| 9 | **M2** ✅ delivered | Demo including denied permission and airplane mode (app works fully offline) |
| 10 | Privacy & security | Data checklist; "Delete my data"; repository and permissions review; QR transfer + payload size check |
| 11 | Testing | Fill gaps in the unit tests written since Week 5 (edge cases from §5, QR encode/decode); manual checklist; test summary; one documented bug fix |
| 12 | Usability | 2 anonymised sessions — task: "complete setup and find today's steps and streak" (60 s criterion) |
| 13 | Refinement | Fixes from usability testing; WorkManager/battery check; feature freeze |
| 14 | Release | Teammate builds from README; source ZIP; complete `AI_USE.md` and test summary |
| 15 | **M3** (Fri 18 Dec) | Demo day and reflection |

### Schedule to M3 on Friday 18 Dec 2026 (added 8 Dec)

M2 has been delivered. The team plans to deliver **M3 on 18 Dec**, so Weeks 10–14 above are compressed into these 10 days. The order puts what M3 needs first and the stretch goal last.

| Dates | Focus | Concrete output |
|---|---|---|
| Tue 8 – Wed 9 Dec | **Adaptive challenges + distance** | `ChallengeTargets` + tiers with unit tests; `UserChallenge` migration; distance on Today; height in Profile. Quick UI fixes (hard-coded date, "Share streak", "Log out" wording). Roles (§10) and `AI_USE.md` started |
| Thu 10 – Fri 11 Dec | **Accounts + cloud backup (stretch)** | Firebase project (EU region), sign in / sign out, upload of the backup, restore with confirmation, security rules |
| **Fri 11 Dec, evening** | **Go/no-go for the cloud backup** | If sign-in → upload → restore on a second phone does not work end to end, the stretch is **dropped**: remove the code and `INTERNET`, and record why in the reflection |
| Sat 12 – Mon 14 Dec | **Gaps + testing** | Missing screens (Reminder onboarding, Streak lost, Empty state, real Progress chart); QR encode/decode and payload-size tests; phone tests (rollover, reboot, reminder, background snapshots, backup/restore); test summary; one documented bug fix |
| Mon 14 – Tue 15 Dec | **Usability + privacy** | 2 anonymised usability sessions (60 s criterion); privacy and permissions review (§7); accessibility pass (48 dp, TalkBack, 200% font) |
| **Wed 16 Dec** | **Feature freeze** | Only fixes from the usability sessions after this point |
| Thu 17 Dec | **Release** | A teammate builds from the README; release build on a phone; source ZIP; `AI_USE.md` and test summary complete; demo rehearsed twice |
| **Fri 18 Dec** | **M3** | Demo and reflection; submit the source ZIP |

---

## 10. Team responsibilities

| Role | Responsibilities | Member |
|---|---|---|
| **A — UI/UX & Accessibility** | Compose screens, navigation, prototype, accessibility requirements, usability sessions | *to assign* |
| **B — Data & Logic** | Room, DataStore, streak/hearts/XP/challenge logic, backup format, unit tests | *to assign* |
| **C — Platform & Network** | Step sensor, permissions, WorkManager, notifications, networking exercise, QR transfer | *to assign* |

Every member should contribute to every layer at least once, because the individual code defence covers the whole project.

---

## 11. Main risks

| # | Risk | Mitigation |
|---|---|---|
| RS1 | Losing a long streak after an off day demotivates users | Hearts / streak freezes (1 per 7-day streak, max 2) |
| RS2 | Data lost when switching phones, uninstalling or clearing app data (no server) | QR code transfer between phones (progress + last 6 months); JSON file backup / restore (full history) |
| RS3 | The sensor returns steps since the last reboot, not daily steps | Daily baseline: `todaySteps = current - baseline`; reboot detection |
| RS4 | The OS kills background work or the device reboots, so steps for the day may be lost | Hardware sensor keeps counting; 15-minute snapshots; optional battery explanation in Profile → Permissions if testing shows it is needed |
| RS5 | QR payload too large or hard to scan | Only 6 months of history + a progress baseline, compressed; reduce to 3 months if needed; JSON file as fallback |
| RS6 | Transferred streak/XP wrong because old records are missing | `ProgressBaseline` carries XP, streak, hearts and active days from before the window; round-trip unit tests |
| — | Scope creep (social features, extra screens) | Sharing and leaderboard explicitly out of scope |
| — | Emulator cannot count steps | Debug "simulate steps" button + one physical Android 10+ phone |
| — | Day-boundary / reboot bugs | Pure-function logic with unit tests from Week 5, written alongside each feature |
| — | Week 7 networking requirement not met by a local-only app | Separate small networking exercise, as the course allows |
| — | Overclaiming social impact | Claim "motivates users to build a daily walking habit", not "reduces obesity" or "reduces sedentary behaviour" |
| RS7 | Accounts + cloud backup don't fit in the 10 days before 18 Dec and push out testing and usability | Built last, as a stretch, behind a go/no-go on 11 Dec; the app never depends on it |
| RS8 | Cloud backup adds GDPR obligations (email, health-related step data on a server) | Optional sign-in, EU region, per-user security rules, clear notice before sign-up, "Delete account" removes server data |
| RS9 | Adaptive challenges become too hard or too easy | Targets from the daily goal with minimums and a per-day cap (3 × goal); difficulty only rises after a completion; tune multipliers in the usability sessions |
| RS10 | The distance estimate is read as a precise measurement | Always shown as "≈", explained in Help; goals stay in steps |

---

## 12. Bibliography

- World Health Organization. *Global status report on physical activity 2022*. Geneva: World Health Organization; 2022. https://www.who.int/publications/i/item/9789240059153
