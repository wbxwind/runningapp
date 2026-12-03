# Run Data Core — Design

**Date:** 2026-12-03
**Status:** Draft, pending approval
**Scope:** The foundation of the employee running-challenge platform: getting every employee's runs into one backend, whichever app recorded them. Challenges, leaderboards, gamification and admin tooling are later projects that consume this data.

---

## 1. Intent

The product is an **internal company challenge platform** (see `docs/meeting-summary.md`, May 2026). Employees join running challenges, compete on leaderboards, and top performers get rewarded. Today that is tracked by hand.

The overriding UX goal is **zero friction for employees who already run with Nike Run Club (NRC), Strava, or another app**. Nobody should be forced to give up the app they use daily. Employees who use no running app need a way to record runs in ours.

This design answers the question "how do we consistently get run data?" and defines the data foundation everything else builds on.

## 2. Why this approach — research findings

Evidence gathered 2026-12-03 by static analysis (REA / JADX) of the shipped APKs in `exampleApps/` (NRC 4.80.1, Strava 491.10) plus current platform documentation.

| Finding | Evidence |
|---|---|
| NRC **writes** to Health Connect: exercise sessions, distance, speed, steps, heart rate, active calories. It declares **no** route-write permission and reads nothing from Health Connect. | NRC manifest permissions (`android.permission.health.WRITE_*`) |
| Strava **writes** exercise, distance and total calories to Health Connect; reads only weight. Strava does **not** read runs from Health Connect. | Strava base.apk manifest |
| The Nike → Strava bridge is **Nike's own server-side partner link**: NRC ships `com.nike.mpe.feature.stravaaccountlink` ("Connect your Strava account to your Nike account"), authorizing via `strava.com/oauth/mobile/authorize` and registering the link with a Nike backend ("PEIL"). One direction only: Nike → Strava. | NRC dex classes and strings |
| `ONBOARDING.md` §7 hypothesis "Strava got Nike data via Health Connect" is **wrong** given the above. | — |
| Strava API Agreement (Nov 2024): third-party apps may display a user's Strava data **only to that user**. Leaderboards/challenges showing it to colleagues are exactly the forbidden case. June 2026 update additionally blocks intermediary aggregators. New apps also need Strava approval to exceed one connected athlete. | Public reporting (DC Rainmaker, the5krunner, TechRepublic) |
| Health Connect: user-granted read access; 30 days of history by default, older with `READ_HEALTH_DATA_HISTORY`; reading other apps' routes needs a manual user grant; background reads need `READ_HEALTH_DATA_IN_BACKGROUND`. | developer.android.com |

## 3. Approaches considered

| | Approach | Trade-offs | Decision |
|---|---|---|---|
| **A** | **Health store import (Health Connect / Apple Health) + own GPS tracker** | No partner approval, no Nike/Strava ToS exposure, covers NRC, Strava, Garmin, Samsung, etc. at once; source app is tagged on every record. No routes from NRC/Strava; 30-day default backfill on Android; runs arrive after they finish, not live; two native health integrations. | **Chosen** |
| B | A + keep the reverse-engineered Nike API from the PoC | Adds Nike routes, splits, full history. Fragile, violates Nike ToS, WebView token capture reads as credential harvesting in a company security review. Adds nothing leaderboards need. | Rejected for core; possible future opt-in |
| C | Own tracker only | Simplest; forces employees off NRC/Strava — contradicts the core goal. | Rejected |
| — | Strava API | User does not want Strava's slow, limited approval process; display rule forbids colleague-facing leaderboards anyway. | Rejected |
| — | Aggregators (Terra etc.) | Strava blocks intermediaries since June 2026; paid. | Rejected |
| — | GPX/FIT file import | High manual friction. | Not in core; possible later fallback |

## 4. Goals, non-goals, anti-goals

**Goals**
1. An employee on **Android or iPhone** installs the app, signs in, grants health access once, and sees their recent runs — no other setup.
2. New runs recorded in any app that writes to the phone's health store appear in our backend automatically, without the employee opening our app every time.
3. Employees with no running app can record a run in ours (GPS distance, duration, pace, live stats).
4. Every run is stored in one normalized shape, deduplicated, with its source app recorded, ready for future challenges/leaderboards.
5. Android and iPhone ship **together** from the first release (user decision: very important to cover both platforms from the start).

**Non-goals (this project)**
- Challenges, leaderboards, medals, currency, rewards, admin tools, notifications, widgets.
- Web client features (the existing `wasmJs` target must keep compiling, nothing more).
- Live/real-time sync from other apps during a run.
- Pushing runs to Strava/NRC accounts directly. (Our tracker writes to the health store, which is as far as "export" goes.)
- Multi-sport. Runs only; data model leaves room for activity type.

**Anti-goals — failure even if it technically works**
- Any flow that requires an employee to stop using NRC or Strava.
- Asking employees for their Nike or Strava passwords/tokens.
- The employer collecting more personal/health data than challenges need (see §8 Privacy).
- An Android-only or iPhone-only first release.

## 5. Constraints

- **Codebase:** build on the existing KMP module `composeApp/` (Kotlin Multiplatform + Compose Multiplatform; targets Android, iOS, wasmJs; uses Ktor, kotlinx-serialization, kotlinx-datetime, multiplatform-settings). The old Android-only `:app` module stays untouched as reference.
- **No Strava API, no Nike API** in this project.
- **Personal effort, no company resources.** No company Apple/Google accounts, Mac, devices or budget. Everything below must be obtainable personally:
  - Apple Developer Program (personal, ~$99/yr), required for the HealthKit entitlement, background location and TestFlight.
  - Google Play Console (personal, one-time ~$25), required for Play testing tracks and the Health Connect permissions declaration.
  - A Mac with Xcode for iOS builds and signing. If none is available, use a hosted macOS CI runner (e.g. GitHub Actions macOS, Codemagic) for builds, but on-device HealthKit and background-location testing still needs a physical iPhone.
  - Test devices: one Android phone (Android 9+, ideally 14+) and one iPhone, each with NRC (and ideally Strava) installed.
  - Supabase free tier.
- **Employees use personal phones** (no device management/work profiles), so Health Connect and Apple Health see what NRC and Strava write. No work-profile handling needed.
- **iOS build** requires a Mac with Xcode and an Apple Developer account (HealthKit entitlement, background location mode).
- **Android Health Connect** is available Android 9+ (built into Android 14+, Play Store app below). Devices without it get the tracker only.
- **Distribution:** TestFlight (iOS) and a Play closed/internal testing track (Android). Both are free with the accounts above and avoid public store listings. Google Play requires the Health Connect permissions declaration to be approved even for testing tracks that use health permissions; Apple requires HealthKit usage strings and TestFlight beta review for external testers.
- **Final app identifier** (bundle id / applicationId) must be chosen before the first build that requests health permissions; changing it later loses users' granted permissions. Today it is the placeholder `com.example.runningapp.kmp`.

## 6. Design

### 6.1 Architecture

```
┌──────────────────────── composeApp (KMP) ────────────────────────┐
│ commonMain                                                         │
│   UI (Compose MP): onboarding, permission, run list, run detail,   │
│                    tracker screen                                  │
│   RunRepository ── local cache (SQLDelight) ── SyncEngine ──► API  │
│   Dedup + normalization (pure Kotlin, unit-tested)                 │
│   expect interfaces: HealthStoreReader, HealthStoreWriter,         │
│                      LocationTracker, BackgroundScheduler          │
├───────────────────────────────┬────────────────────────────────────┤
│ androidMain                   │ iosMain                            │
│  Health Connect client        │  HealthKit (HKHealthStore) interop │
│  FusedLocationProvider +      │  CLLocationManager + background    │
│   foreground service          │   location mode                    │
│  WorkManager periodic sync    │  HKObserverQuery + background      │
│                               │   delivery                         │
└───────────────────────────────┴────────────────────────────────────┘
                                │ HTTPS
                     ┌──────────▼──────────┐
                     │ Backend (Supabase)  │
                     │ Auth · Postgres     │
                     │ runs table + RLS    │
                     └─────────────────────┘
```

### 6.2 Common run record

One shape for every source, defined in `commonMain`:

| Field | Type | Notes |
|---|---|---|
| `id` | UUID | generated client-side |
| `userId` | UUID | backend user |
| `activityType` | enum | `RUN` only for now |
| `startTime`, `endTime` | Instant (UTC) + zone offset | |
| `distanceMeters` | Double | |
| `durationSeconds` | Long | active (moving) time when available, else elapsed |
| `avgPaceSecPerKm` | Double | derived |
| `avgHeartRate`, `maxHeartRate` | Int? | when the source provides it |
| `activeCalories` | Double? | |
| `source` | enum + raw id | `OWN_TRACKER`, `NIKE_RUN_CLUB`, `STRAVA`, `GARMIN`, `SAMSUNG`, `OTHER`; raw = Android package name / iOS bundle id (e.g. `com.nike.plusgps`, `com.strava`) |
| `sourceRecordId` | String | Health Connect record id / HealthKit UUID — idempotent upserts |
| `entryMethod` | enum | `AUTOMATIC`, `MANUAL`, `UNKNOWN` — from HC `recordingMethod` / HealthKit `HKMetadataKeyWasUserEntered` |
| `canonical` | Boolean | false for duplicates (see 6.5) |
| `hasRoute` | Boolean | route itself stays on device in v1 (§8) |

### 6.3 Path 1 — health store import

**Android (Health Connect)**
- Read permissions: `READ_EXERCISE`, `READ_DISTANCE`, `READ_SPEED`, `READ_HEART_RATE`, `READ_ACTIVE_CALORIES_BURNED`, `READ_HEALTH_DATA_IN_BACKGROUND`, and `READ_HEALTH_DATA_HISTORY`. **Challenges can count runs from before an employee installs the app** (user decision), so full-history backfill is a core requirement. Request the history permission in the same onboarding step. If the user denies it, the app still works with the default 30 days and shows a one-line notice that older runs won't count.
- First-sync backfill reads full history in time-windowed pages (e.g. month by month, newest first) so a multi-year history doesn't block the UI; the runs list fills progressively.
- Query `ExerciseSessionRecord` with exercise type running (and treadmill running); aggregate distance/HR/calories over each session's time range.
- First sync: everything readable. Afterwards: Health Connect **changes token** for incremental sync.
- Background: WorkManager periodic job (≥15 min interval, network-constrained), plus sync on app foreground.

**iOS (HealthKit)**
- Read: `HKWorkoutType` (running), distance walking/running, heart rate, active energy. HealthKit is not limited to 30 days, so first sync backfills full history using the same paged approach as Android.
- Incremental sync with `HKAnchoredObjectQuery`; `HKObserverQuery` + `enableBackgroundDelivery` to wake the app on new workouts.
- **To verify on device:** that NRC and Strava for iOS write running workouts to Apple Health with the source bundle ids we expect. Only the Android APKs were analysed.

### 6.4 Path 2 — own tracker

- Start / pause / resume / stop; live distance, duration, current and average pace; route drawn on a map during and after the run.
- Android: FusedLocationProvider in a foreground service (`FOREGROUND_SERVICE_LOCATION`) so tracking survives screen-off. iOS: `CLLocationManager` with background location updates and `allowsBackgroundLocationUpdates`.
- Basic GPS hygiene: drop fixes with poor accuracy and implausible speed jumps; auto-pause detection optional.
- On finish: save locally as a run record (`source = OWN_TRACKER`) **and write it to the health store** (Android: `WRITE_EXERCISE`, `WRITE_EXERCISE_ROUTE`, `WRITE_DISTANCE`; iOS: workout + route), so the employee's other apps see it.
- Our own writes must not be re-imported as a second run: skip records whose data origin is our own app.
- Map provider: **builder's call** (Google Maps SDK on Android / MapKit on iOS through platform views is the default expectation; a KMP map library is acceptable).

### 6.5 Deduplication

Same run can arrive twice (e.g. NRC writes it, and Nike also pushes it to Strava, which writes it again).
- Two records of the same user are duplicates if their time ranges overlap by ≥ 50 % of the shorter one and distances differ by ≤ 10 %.
- Keep all raw records; mark one `canonical = true`. Priority: `OWN_TRACKER` > `NIKE_RUN_CLUB` > `GARMIN` > `STRAVA` > others; tie-break on richer data (has HR), then earliest import.
- Runs in the client (for immediate UI) and is re-applied server-side (source of truth) so cross-device imports are also caught.

### 6.5a Edits and deletions in the source (my call)

- The backend **follows the source**. Health Connect changes tokens and HealthKit anchored queries report updates and deletions; the client forwards both.
- Edits overwrite the stored record (keyed by `source_raw` + `source_record_id`) and bump an `updated_at`.
- Deletions are **soft deletes** (`deleted_at`), never hard deletes, so a reward decision can still be audited later.
- If the canonical record of a duplicate group is deleted, the server re-picks the canonical record from the remaining ones using the 6.5 priority.
- Manual entries (`entryMethod = MANUAL`) go in the same table. Whether they count toward a challenge is a challenge-rule decision for the later project. This project only records the flag faithfully.

### 6.6 Backend

- **Supabase** (my call — Postgres makes later leaderboard aggregation plain SQL; `supabase-kt` is a native KMP client; managed, no servers to run).
- Auth: **any account works, no company-domain restriction** (user decision). Supabase Auth with **Google sign-in and Sign in with Apple** on both platforms (Apple sign-in is expected by App Review whenever Google sign-in is offered, and it's the lowest-friction option for iPhone users). Email magic-link as a fallback (my call). Proving someone is actually an employee (invite code or admin approval) belongs to the challenges project, not this one.
- `runs` table matching 6.2, unique on `(user_id, source_raw, source_record_id)` so re-syncs are idempotent upserts.
- Row-level security: a user reads/writes only their own runs in this project. (Leaderboard views over other users' data come with the challenges project.)
- Server-side dedup: a database function/trigger applying 6.5 on insert.

### 6.7 Offline & sync

- Local cache via **SQLDelight** (KMP). Everything is written locally first; `SyncEngine` uploads pending records with retry/backoff. App is fully usable offline; runs recorded offline upload later.

### 6.8 Screens (v1)

1. **Sign in** (Google).
2. **Connect your runs** — one screen explaining "we read your runs from Health Connect / Apple Health, so Nike Run Club, Strava, Garmin… keep working"; grant button; a "I don't use a running app — I'll record here" path.
3. **Runs list** — source badge per run (Nike/Strava/our logo/other), distance, duration, pace, date; pull-to-refresh triggers sync; last-sync time shown.
4. **Run detail** — stats; HR if available; map only for own-tracker runs.
5. **Record run** — tracker.

Reuse the run list/detail UI ideas and `Formatters` from the PoC. Remove the Nike WebView login, Strava OAuth, provider-selection screens and related clients/token code from `composeApp`.

## 7. Success criteria

- Fresh install → signed in → permissions granted → recent runs visible in under 2 minutes, on both a Pixel-class Android phone and an iPhone, with NRC installed.
- A run finished in NRC appears in the backend within ~1 hour without opening our app (Android WorkManager / iOS background delivery timing), and immediately when our app is opened.
- A run that exists in both NRC and Strava is stored once as canonical.
- A run recorded with our tracker is within ±3 % distance of NRC recorded simultaneously on the same phone/route, and appears in NRC/Strava-adjacent health views.
- Manual entries are imported but flagged `entryMethod = MANUAL`.

## 8. Privacy (employer collecting employee health data)

- Upload only what challenges need: the run summary fields in 6.2. **GPS routes stay on the device in v1** (my call — an employer holding employees' running routes reveals home locations; leaderboards don't need them).
- Heart rate is uploaded only as avg/max per run; no raw HR streams.
- Clear in-app consent text on the Connect screen; employee can disconnect and delete their data.
- Jurisdiction-specific requirements (e.g. GDPR if applicable) to be confirmed by the company — not designed here.

## 9. Decisions log

| Decision | Made by |
|---|---|
| Internal company platform, employees first | User |
| No Strava API / approval process | User |
| Approach A: health store + own tracker | User |
| Android + iPhone together via existing KMP module | User |
| Employees use personal phones | User |
| Any sign-in account, no domain restriction | User |
| Challenges may count runs from before install → full-history backfill required | User |
| Personal effort, no company resources | User |
| Supabase backend (free tier) | Claude (proposed, not objected to) |
| Develop against **local Supabase** (Docker); cloud free tier is full. Hosted backend needed before employee rollout | User (2026-12-03) |
| Google + Sign in with Apple + email magic-link fallback | Claude |
| TestFlight + Play testing track for distribution | Claude |
| Soft deletes; backend follows source edits/deletions | Claude |
| Dedup rule and source priority | Claude |
| Routes stay on device in v1 | Claude |
| SQLDelight local cache | Claude |
| Retire PoC Nike/Strava flows from `composeApp`, keep `:app` as reference | Claude |

## 10. Open / left to the builder

- **Prerequisites (user to obtain before iOS/health work can be verified):** Apple Developer account, Play Console account, Mac or hosted macOS CI, test iPhone + Android with NRC, final app identifier. The plan should put Android + shared code first so work can start while these are acquired, but **nothing ships until both platforms are ready** (goal 5).
- **Play Health Connect declaration approval** can take time; submit it as early as the first testing build.
- Map library choice (6.4).
- Exact WorkManager interval and iOS background-delivery frequency, within the ~1 h success target.
- Health Connect minimum OS handling (prompt to install Health Connect app on Android 9–13).
- Security hygiene carried from the PoC: the Strava `CLIENT_SECRET` committed in `app/.../StravaConfig.kt` should be rotated if the repo was ever pushed; Supabase keys must not be committed.
