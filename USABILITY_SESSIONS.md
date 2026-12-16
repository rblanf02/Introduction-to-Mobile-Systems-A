# Usability sessions — Steppy

**Task:** "Complete setup and find today's steps and streak."
**Success criterion:** done in ≤ 60 s without help.
**Setup:** Both sessions were run and noted by Aitor (role C), on real Android phones: P1 on their own older phone, P2 on a newer one. Both builds were local development builds that included work not yet committed to `main`:
- **Session 1 (14 Dec):** a build with the new QR link transfer and the cloud backup. They were committed to `main` on 16 Dec (`333a99c`, `1c0501b`).
- **Session 2 (15 Dec):** a later local build that already included the fix for finding F1. It was committed on 16 Dec (`4226d2e`).
Participants are anonymised: no names or identifying details are recorded.

## Session 1
- **Date:** 14 Dec 2026
- **Participant:** P1 — university student, uses an older Android phone. The session ran on the participant's own phone.
- **Result:** completed in about 15 s without help (criterion: ≤ 60 s)
- **What went smoothly:** The onboarding questions caused no problems. The participant found the app quite intuitive overall and did the rest of the task without help.
- **Positive reaction:** Being able to choose a mascot got them excited: "Anda, cómo mola" ("Oh, that's so cool").
- **Where they hesitated or got stuck:** On Today, they pointed out a message that repeated the daily steps. They found it unnecessary, because the steps are already shown on the same screen below it.
- **Challenge targets achievable?** Yes, they found the challenges achievable.

## Session 2
- **Date:** 15 Dec 2026
- **Participant:** P2 — working adult, not a student; Spanish speaker. Device: a newer Android phone.
- **Result:** completed in 28 s (criterion: ≤ 60 s). Only help given: translating the English text into Spanish.
- **What went smoothly:** They found the app well organised and quite intuitive. They liked that it is easy to use, since it counts the steps by itself and they hardly have to do anything. Beyond the task, they also found it easy to add challenges and to use the QR transfer.
- **Positive reaction:** They found the mascot funny and liked being able to choose it.
- **Where they hesitated or got stuck:** Only the language: the app is in English and they needed the text translated into Spanish.
- **Challenge targets achievable?** Yes, they found the challenges reasonable.

## Findings and changes
| # | Finding | Seen in | Change made | Commit |
|---|---|---|---|---|
| F1 | A message on Today repeated the daily steps that the screen already shows below it: redundant information | P1 | Removed: the step sensor card is now hidden when the sensor works, since Today already shows the steps. Tested in session 2 before it was committed | `4226d2e` (16 Dec) |
| F2 | The app is only in English, so a Spanish speaker needed the text translated | P2 | Not changed | — |
| F3 | Both participants liked choosing the mascot, and both found the app intuitive and the challenge targets achievable | P1, P2 | No change needed: confirms the onboarding and the challenge difficulty | — |