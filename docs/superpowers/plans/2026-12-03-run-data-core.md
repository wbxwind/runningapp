# Run Data Core Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Get every employee's runs, from Health Connect / Apple Health or from our own GPS tracker, into one normalized, deduplicated Supabase table, on Android and iPhone together.

**Architecture:** All logic that can be shared lives in `composeApp/src/commonMain`: the run model, dedup, the local SQLDelight cache, the sync engine, tracker math and the UI. Platform code sits behind four small interfaces (`HealthStoreReader`, `HealthStoreWriter`, `LocationTracker`, `BackgroundScheduler`): Health Connect, FusedLocation and WorkManager in `androidMain`; HealthKit, CoreLocation and background delivery in `iosMain`. Supabase holds auth and the authoritative `runs` table, with row-level security and server-side dedup.

**Tech Stack:** Kotlin 2.1.0 Multiplatform, Compose Multiplatform 1.7.3, Ktor 3.0.3, kotlinx-datetime 0.6.1, multiplatform-settings 1.2.0, SQLDelight 2.0.2, supabase-kt 3.x (auth + postgrest), androidx.health.connect:connect-client 1.1.x, WorkManager 2.9, Play Services Location 21.x, HealthKit/CoreLocation through Kotlin/Native interop, Supabase CLI + pgTAP for database tests.

**Spec:** `docs/superpowers/specs/2026-12-03-run-data-core-design.md`

## Global Constraints

- Build on `composeApp/` (KMP). Do not modify the legacy `:app` module.
- No Strava API and no Nike API code anywhere in `composeApp`.
- Android and iPhone ship together; no release with only one platform working.
- The `wasmJs` target must keep compiling. Its platform actuals are no-op stubs.
- Upload only run summary fields. GPS routes never leave the device in v1. Heart rate goes up as avg/max only.
- Distances in meters (`Double`), durations in seconds (`Long`), times as `kotlinx.datetime.Instant` UTC plus an optional zone offset in seconds.
- Dedup: duplicates when time ranges overlap by **≥ 50 % of the shorter run** and distances differ by **≤ 10 %**. Source priority **OWN_TRACKER > NIKE_RUN_CLUB > GARMIN > STRAVA > SAMSUNG > OTHER**. Tie-break: has heart rate, then earliest `importedAt`.
- Deletions are soft (`deletedAt`). Edits overwrite by `(sourceRaw, sourceRecordId)`.
- Records written by our own app are never re-imported from the health store.
- Sign-in: Google, Sign in with Apple, email magic-link. No email-domain restriction.
- The full-history permission (`READ_HEALTH_DATA_HISTORY`) is requested during onboarding. If denied, the app runs on the 30-day window and shows a notice.
- Secrets (Supabase URL/anon key, OAuth client ids) are read from `local.properties` / an untracked `Secrets.xcconfig`. Never committed.
- iOS compilation and tests need macOS. On Windows, verify with `:composeApp:testDebugUnitTest`, `:composeApp:assembleDebug` and `:composeApp:compileKotlinWasmJs`. Run iOS steps on a Mac or macOS CI.

### Prerequisites (owner obtains, personal accounts; not code tasks)

P1 Apple Developer Program account · P2 Google Play Console account · P3 Mac with Xcode, or macOS CI · P4 Android test phone (9+, ideally 14+) and iPhone, each with NRC (and Strava if possible) · P5 final reverse-domain app identifier · P6 **Local Supabase** (owner decision 2026-12-03: the cloud free tier is full at 2 projects). It runs on the dev machine via the Supabase CLI (`npx supabase@latest …`, no global install) on Docker Desktop (installed, 29.2). **A hosted backend is still needed before employees can use the app** (free a cloud slot, upgrade, or self-host). The migrations in `supabase/migrations/` move over unchanged with `supabase db push`.

### Local backend rules

- `supabase start` exposes the API on `http://<host>:54321`. The app reads `SUPABASE_URL` / `SUPABASE_ANON_KEY` from `local.properties` (Android) / `Secrets.xcconfig` (iOS), filled from `npx supabase status` output. Never commit them.
- Android emulator uses `http://10.0.2.2:54321`; physical phones use the dev machine's LAN IP (same Wi-Fi). Allow cleartext HTTP **only in debug builds**: Android `network_security_config` under `src/androidDebug`, iOS ATS exception only in the Debug configuration.
- Sign-in locally: email magic links land in the local Mailpit inbox (`http://localhost:54324`), so this is the dev sign-in path. Google and Apple providers are configured in `supabase/config.toml` (`[auth.external.google]`, `[auth.external.apple]`) with secrets via `env(...)` from an untracked `supabase/.env`. Their OAuth redirect needs a URL reachable from the phone; if that blocks testing, verify Google/Apple sign-in on the hosted backend later and use magic link locally.
- Phones must be on the same network as the dev machine for sync to work. Background sync failing off that network is expected in dev, not a bug. Tasks 1–8 and 12 need none of these except P6 for Task 6. Tasks 9–11, 13, 14 and 16 need P1–P5.

## Review Focus

1. **The same record arrives twice** (re-sync, or a changes feed replaying): stored once. Pinned in Task 4 (`upsert_isIdempotentOnSourceKey`) and Task 6 (pgTAP unique-key test).
2. **A health-store session with no distance records** (treadmill, manual entry): imported with `distanceMeters = 0.0` and `avgPaceSecPerKm == null`, never a divide-by-zero crash. Pinned in Task 2 (`pace_isNullWhenDistanceZero`) and Task 9 (`mapsSessionWithoutDistance`).
3. **App killed mid-backfill of years of history:** backfill resumes from its saved cursor and doesn't restart or skip. Pinned in Task 5 (`backfill_resumesFromSavedCursor`).
4. **A run recorded offline, then the app is killed before upload:** it uploads on the next sync. Pinned in Task 4 (`pending_survivesNewStoreInstance`) and Task 7 (`uploadPending_retriesFailedBatchNextTime`).
5. **A run crossing midnight or recorded in another time zone:** start/end stay exact UTC instants and dedup compares instants, not local dates. Pinned in Task 3 (`overlap_acrossMidnightAndZones`).

---

### Task 1: Clean `composeApp` and add the build foundation

**Files:**
- Delete: `composeApp/src/commonMain/kotlin/com/example/runningapp/data/api/` (NrcApiClient, StravaApiClient), `data/auth/TokenManagers.kt`, `data/storage/TokenStorage.kt`, `data/strava/`, `data/model/Models.kt`, `data/repository/Repositories.kt`, `ui/login/NikeLoginScreen.kt`, `ui/login/NikeLoginViewModel.kt`, `ui/strava/`, `ui/provider/`
- Keep: `util/Formatters.kt`, `ui/login/PlatformExpects*.kt` only if still referenced (otherwise delete with its actuals), `data/auth/CurrentTime.*.kt` only if still referenced
- Modify: `composeApp/src/commonMain/kotlin/com/example/runningapp/navigation/AppNavGraph.kt` (single placeholder route `runs`)
- Modify: `composeApp/src/androidMain/AndroidManifest.xml` (remove the `myapp://strava-callback` intent filter)
- Modify: `gradle/libs.versions.toml`, `composeApp/build.gradle.kts`, `build.gradle.kts`
- Create: `composeApp/src/commonTest/kotlin/com/example/runningapp/SmokeTest.kt`

**Interfaces:**
- Produces: a `commonTest` source set with `kotlin("test")` and `kotlinx-coroutines-test`; the SQLDelight plugin configured with database `RunDatabase`, package `com.example.runningapp.db`; drivers `sqldelight-android-driver` (androidMain), `sqldelight-native-driver` (iosMain), `sqldelight-sqlite-driver` (androidUnitTest); supabase-kt `auth-kt` and `postgrest-kt` (commonMain); `connect-client` and `play-services-location` (androidMain). `wasmJs` gets no SQLDelight driver: database code is `expect`-ed per platform and wasm gets a stub that throws `UnsupportedOperationException("web not supported")`.

- [ ] **Step 1: Write the failing smoke test** `SmokeTest.smoke_runs()` asserting `assertEquals(4, 2 + 2)` in `commonTest`.
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest`. Expected: FAIL, because `commonTest` has no test dependencies yet.
- [ ] **Step 3: Delete the PoC files listed above. Add the version-catalog entries (`sqldelight = "2.0.2"`, `supabase = "3.0.3"` or the latest 3.x compatible with Kotlin 2.1/Ktor 3, `healthConnect = "1.1.0-rc01"` or latest 1.1.x, `playServicesLocation = "21.3.0"`, `coroutinesTest` = coroutines version) and wire the dependencies and SQLDelight plugin. Point `AppNavGraph` at one `Text("Runs")` route.**
- [ ] **Step 4: Run** `./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug :composeApp:compileKotlinWasmJs`. Expected: BUILD SUCCESSFUL and `SmokeTest` passes.
- [ ] **Step 5: Commit** `chore: strip Nike/Strava PoC from composeApp, add SQLDelight, Supabase, test deps`

---

### Task 2: Run domain model

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/run/RunRecord.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/run/RunSource.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/AppIds.kt`
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/run/RunRecordTest.kt`, `RunSourceTest.kt`

**Interfaces:**
- Produces:
```kotlin
enum class ActivityType { RUN }
enum class EntryMethod { AUTOMATIC, MANUAL, UNKNOWN }
enum class RunSource(val priority: Int) { OWN_TRACKER(0), NIKE_RUN_CLUB(1), GARMIN(2), STRAVA(3), SAMSUNG(4), OTHER(5) }
fun RunSource.Companion.fromRaw(raw: String): RunSource   // maps package / bundle ids

@Serializable data class RunRecord(
    val id: String, val activityType: ActivityType = ActivityType.RUN,
    val startTime: Instant, val endTime: Instant, val zoneOffsetSeconds: Int?,
    val distanceMeters: Double, val durationSeconds: Long,
    val avgHeartRate: Int?, val maxHeartRate: Int?, val activeCalories: Double?,
    val source: RunSource, val sourceRaw: String, val sourceRecordId: String,
    val entryMethod: EntryMethod, val canonical: Boolean = true, val hasRoute: Boolean = false,
    val importedAt: Instant, val updatedAt: Instant, val deletedAt: Instant? = null,
) { val avgPaceSecPerKm: Double? }
object AppIds { const val OWN_SOURCE_RAW: String }   // = final applicationId / bundle id (P5); placeholder "com.example.runningapp.kmp"
```
- `fromRaw` mapping: `com.nike.plusgps` → NIKE_RUN_CLUB (iOS: `com.nike.nikeplus-gps`); `com.strava` (iOS: `com.strava.stravaride`) → STRAVA; `com.garmin.android.apps.connectmobile` (iOS: `com.garmin.connect.mobile`) → GARMIN; `com.sec.android.app.shealth` → SAMSUNG; `AppIds.OWN_SOURCE_RAW` → OWN_TRACKER; anything else → OTHER. **The iOS bundle ids are unverified; Task 16 confirms them on a device.**

- [ ] **Step 1: Write failing tests**
```kotlin
@Test fun pace_isDurationPerKm() = assertEquals(300.0, run(distanceMeters = 10_000.0, durationSeconds = 3000).avgPaceSecPerKm)
@Test fun pace_isNullWhenDistanceZero() = assertNull(run(distanceMeters = 0.0, durationSeconds = 1800).avgPaceSecPerKm)
@Test fun fromRaw_mapsKnownApps() {
    assertEquals(RunSource.NIKE_RUN_CLUB, RunSource.fromRaw("com.nike.plusgps"))
    assertEquals(RunSource.STRAVA, RunSource.fromRaw("com.strava"))
    assertEquals(RunSource.OWN_TRACKER, RunSource.fromRaw(AppIds.OWN_SOURCE_RAW))
    assertEquals(RunSource.OTHER, RunSource.fromRaw("com.unknown.app"))
}
@Test fun record_roundTripsJson()   // encode + decode equals original
```
(`run(...)` is a test fixture builder in `commonTest/.../run/Fixtures.kt`, reused by later tasks.)
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*RunRecordTest*" --tests "*RunSourceTest*"`. Expected: FAIL, unresolved references.
- [ ] **Step 3: Implement the types above.**
- [ ] **Step 4: Run the same command.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: run domain model and source mapping`

---

### Task 3: Duplicate resolver

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/run/DuplicateResolver.kt`
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/run/DuplicateResolverTest.kt`

**Interfaces:**
- Consumes: `RunRecord`, `RunSource.priority` (Task 2)
- Produces: `object DuplicateResolver { fun resolve(records: List<RunRecord>): List<RunRecord> }`. It returns every input record with `canonical` recomputed. Deleted records (`deletedAt != null`) are never canonical and don't block others.

Algorithm: sort the non-deleted records by `startTime`, then group transitively. A record joins a group if it is a duplicate (overlap ≥ 50 % of the shorter duration AND `|d1 − d2| / max(d1, d2) ≤ 0.10`; two zero-distance records count as distance-equal) of any member. In each group, the canonical record is the minimum by `(source.priority, avgHeartRate == null, importedAt)`.

- [ ] **Step 1: Write failing tests**
  - `nikeAndStravaCopy_keepsNike`: Nike 07:00–07:50 10.0 km and Strava 07:00:30–07:50 9.8 km → Nike canonical, Strava not.
  - `ownTrackerBeatsNike`
  - `lowOverlap_notDuplicates`: 07:00–07:30 and 07:20–07:50 → both canonical.
  - `distanceDiffOver10pct_notDuplicates`: 10.0 vs 8.9 km, same times → both canonical.
  - `tieOnSource_prefersHeartRateThenEarliestImport`
  - `deletedCanonical_repicksRemaining`: Nike deleted → Strava canonical.
  - `overlap_acrossMidnightAndZones`: run A 23:40–00:30 UTC with offset +3600; run B the same instants with offset −18000 → duplicates.
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*DuplicateResolverTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement `resolve`.**
- [ ] **Step 4: Run the same command.** Expected: PASS (7 tests).
- [ ] **Step 5: Commit** `feat: duplicate run resolver`

---

### Task 4: Local run store (SQLDelight)

**Files:**
- Create: `composeApp/src/commonMain/sqldelight/com/example/runningapp/db/Run.sq`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/run/RunLocalStore.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/db/DriverFactory.kt` (`expect class DriverFactory { fun create(): SqlDriver }`), with actuals in `androidMain`, `iosMain` and `wasmJsMain` (the wasm one throws)
- Test: `composeApp/src/androidUnitTest/kotlin/com/example/runningapp/run/RunLocalStoreTest.kt` (uses `JdbcSqliteDriver(IN_MEMORY)`, or a temp file for the persistence test)

**Interfaces:**
- Consumes: `RunRecord`, `DuplicateResolver` (Tasks 2–3)
- Produces:
```kotlin
class RunLocalStore(driver: SqlDriver) {
    suspend fun upsert(records: List<RunRecord>)                 // key (sourceRaw, sourceRecordId); re-runs DuplicateResolver over overlapping rows
    suspend fun softDeleteByRecordId(sourceRecordIds: List<String>, at: Instant) // health stores report deletions by record id only
    suspend fun deleteAllLocal()                                 // used by "Delete my data"
    fun observeVisibleRuns(): Flow<List<RunRecord>>              // canonical && deletedAt == null, newest first
    suspend fun get(id: String): RunRecord?
    suspend fun pendingUpload(limit: Int = 200): List<RunRecord> // uploaded = 0, includes soft-deleted rows
    suspend fun markUploaded(ids: List<String>, updatedAtSnapshot: Map<String, Instant>) // only if updatedAt unchanged
}
```
Table `run`: all `RunRecord` columns plus `uploaded INTEGER NOT NULL DEFAULT 0` and `UNIQUE(sourceRaw, sourceRecordId)`. Any upsert or delete sets `uploaded = 0`.

- [ ] **Step 1: Write failing tests**
  - `upsert_isIdempotentOnSourceKey`: same record twice → one row.
  - `upsert_editOverwritesAndMarksPending`
  - `softDelete_hidesFromVisibleButStaysPending`
  - `observeVisibleRuns_appliesDedup`: the Nike + Strava pair from Task 3 → only Nike visible.
  - `pending_survivesNewStoreInstance`: file-backed driver, insert, new `RunLocalStore` on the same file → `pendingUpload()` has 1.
  - `markUploaded_skipsIfEditedSinceSnapshot`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*RunLocalStoreTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement the schema, queries and `RunLocalStore`.**
- [ ] **Step 4: Run the same command.** Expected: PASS (6 tests).
- [ ] **Step 5: Commit** `feat: SQLDelight local run store`

---

### Task 5: Health store reader contract + import sync engine

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/health/HealthStoreReader.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/sync/SyncStateStore.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/sync/HealthImportEngine.kt`
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/sync/HealthImportEngineTest.kt`, plus `FakeHealthStoreReader.kt` and an in-memory `RunLocalStore` fake behind an interface `RunStore` (extract the interface from Task 4's class)

**Interfaces:**
- Consumes: `RunRecord`, `RunStore` (= Task 4's public methods, as an interface), `AppIds.OWN_SOURCE_RAW`
- Produces:
```kotlin
interface HealthStoreReader {
    suspend fun availability(): HealthAvailability                 // AVAILABLE, NOT_INSTALLED, NOT_SUPPORTED
    suspend fun grantedAccess(): HealthAccess                       // data class(read: Boolean, history: Boolean, background: Boolean)
    suspend fun readRuns(from: Instant, to: Instant): List<RunRecord>
    suspend fun changesSince(token: String?): HealthChanges          // token == null → returns empty lists + a fresh token
}
data class HealthChanges(val upserts: List<RunRecord>, val deletedRecordIds: List<String>, val nextToken: String)
class SyncStateStore(settings: Settings) { var backfillCursor: Instant?; var backfillDone: Boolean; var changesToken: String?; var emptyMonthsInARow: Int; var lastImportAt: Instant? }
class HealthImportEngine(reader: HealthStoreReader, store: RunStore, state: SyncStateStore, clock: Clock) {
    suspend fun runOnce(maxBackfillPages: Int = 6): ImportResult    // data class(imported: Int, deleted: Int, backfillDone: Boolean)
}
```
Behavior of `runOnce`:
1. If `changesToken == null`, fetch and save a fresh token **before** backfilling, so nothing written during backfill is missed.
2. Apply `changesSince(token)`: upsert, soft-delete, save `nextToken`.
3. If backfill isn't done, read up to `maxBackfillPages` calendar-month windows going backwards from `backfillCursor ?: now`, saving the cursor after **each** page. Stop backfill after **12 consecutive empty months**.
4. Drop every record whose `sourceRaw == AppIds.OWN_SOURCE_RAW`.
5. Set `lastImportAt`.

- [ ] **Step 1: Write failing tests**
  - `firstRun_takesTokenBeforeBackfill`
  - `backfill_pagesMonthByMonthNewestFirst`
  - `backfill_resumesFromSavedCursor`: reader throws on page 3 → cursor equals the start of page 2; a new engine run continues at page 3.
  - `backfill_stopsAfter12EmptyMonths`
  - `changes_applyUpsertsAndDeletes`
  - `ownRecords_areSkipped`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*HealthImportEngineTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the same command.** Expected: PASS (6 tests).
- [ ] **Step 5: Commit** `feat: health store import engine with resumable backfill`

---

### Task 6: Supabase schema, RLS and server dedup

**Files:**
- Create: `supabase/config.toml` (via `npx supabase@latest init`; add `supabase/.env` and `supabase/.temp/` to `.gitignore`)
- Create: `supabase/migrations/20261203000000_runs.sql`
- Test: `supabase/tests/runs_test.sql` (pgTAP)

**Interfaces:**
- Produces: table `public.runs` with columns mirroring `RunRecord` in snake_case, plus `user_id uuid not null default auth.uid() references auth.users`, `created_at timestamptz default now()`, and `unique (user_id, source_raw, source_record_id)`. RLS is enabled with policies `select/insert/update using (user_id = auth.uid())`. There is **no delete policy**: clients soft-delete by setting `deleted_at`. Function `public.recompute_canonical(p_user uuid, p_from timestamptz, p_to timestamptz)` applies the same rule as Task 3. An `after insert or update` trigger calls it for the affected user and the row's time range. Clients may write `canonical`, but the trigger overrides it. RPC `public.delete_my_data()` (`security definer`) hard-deletes all of `auth.uid()`'s rows. This is the user's right to delete their data (spec §8), separate from the soft deletes used for sync.

- [ ] **Step 1: Write the failing pgTAP tests**
  - `has_table('public','runs')`
  - unique key: inserting the same `(user, source_raw, source_record_id)` twice through `insert ... on conflict do update` → `count = 1`
  - RLS: as user B, `select` of user A's rows → 0 rows
  - dedup: insert the Nike 10.0 km and Strava 9.8 km overlapping pair → only Nike has `canonical = true`
  - re-pick: `update` Nike to set `deleted_at = now()` → Strava has `canonical = true`
  - `delete_my_data()` as user A → A has 0 rows, B's rows untouched
- [ ] **Step 2: Run** `npx supabase@latest start && npx supabase@latest test db`. Expected: FAIL (table missing).
- [ ] **Step 3: Write the migration.**
- [ ] **Step 4: Run** `npx supabase@latest db reset && npx supabase@latest test db`. Expected: all pgTAP tests ok.
- [ ] **Step 5: Commit** `feat: supabase runs table with RLS and server-side dedup`

---

### Task 7: Upload to Supabase

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/sync/RemoteRunApi.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/sync/SupabaseRunApi.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/sync/UploadEngine.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/backend/SupabaseProvider.kt` (builds `SupabaseClient` from `BackendConfig(url, anonKey)`, injected per platform from `local.properties` / `Secrets.xcconfig`)
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/sync/UploadEngineTest.kt`

**Interfaces:**
- Consumes: `RunStore.pendingUpload/markUploaded` (Tasks 4–5), `RunRecord`
- Produces:
```kotlin
interface RemoteRunApi { suspend fun upsert(runs: List<RunRecord>) }   // throws on failure
class SupabaseRunApi(client: SupabaseClient) : RemoteRunApi            // postgrest upsert, onConflict = "user_id,source_raw,source_record_id"; serializes a RunRow DTO WITHOUT route data
class UploadEngine(store: RunStore, remote: RemoteRunApi) { suspend fun uploadPending(batchSize: Int = 200): UploadResult } // data class(uploaded: Int, failed: Boolean)
```

- [ ] **Step 1: Write failing tests**
  - `uploadPending_sendsBatchesAndMarksUploaded`
  - `uploadPending_retriesFailedBatchNextTime`: remote throws → nothing marked; the next call succeeds → marked.
  - `uploadPending_includesSoftDeletes`
  - `runRow_hasNoRouteFields`: serialized JSON keys don't contain `route`, `points`, `lat` or `lng`.
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*UploadEngineTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the same command.** Expected: PASS (4 tests).
- [ ] **Step 5: Commit** `feat: upload pending runs to supabase`

---

### Task 8: Authentication

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/auth/AuthRepository.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/auth/SupabaseAuthRepository.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/ui/signin/SignInScreen.kt`, `SignInViewModel.kt`
- Modify: the Android manifest and iOS `Info.plist` for the Supabase auth deep-link scheme (`<final-app-id>://login-callback`)
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/auth/SignInViewModelTest.kt`

**Interfaces:**
- Produces:
```kotlin
interface AuthRepository {
    val session: StateFlow<AuthState>                 // sealed: Loading, SignedOut, SignedIn(userId: String)
    suspend fun signInWithGoogle(); suspend fun signInWithApple(); suspend fun sendMagicLink(email: String)
    suspend fun signOut()
}
```
`SupabaseAuthRepository` uses supabase-kt Auth: Google and Apple through the OAuth flow (`signInWith(Google)` / `signInWith(Apple)`, with native Apple on iOS when available), and `signInWith(OTP)` for the magic link. There's no domain allow-list. Configure the Google and Apple providers in the Supabase dashboard (P1, P6).

- [ ] **Step 1: Write failing tests** with a `FakeAuthRepository`
  - `magicLink_rejectsBlankOrInvalidEmail`: no call made, error state shown.
  - `signedIn_emitsNavigateToRuns`
  - `signInFailure_showsRetryableError`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*SignInViewModelTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement the repository, view model and screen.** The screen has three buttons ("Continue with Google", "Continue with Apple", "Email me a link") and an email field.
- [ ] **Step 4: Run the same command.** Expected: PASS. Manual check: Android sign-in with Google reaches `SignedIn`.
- [ ] **Step 5: Commit** `feat: supabase auth with google, apple, magic link`

---

### Task 9: Android Health Connect reader

**Files:**
- Create: `composeApp/src/androidMain/kotlin/com/example/runningapp/health/HealthConnectReader.kt`
- Create: `composeApp/src/androidMain/kotlin/com/example/runningapp/health/HealthConnectMapper.kt`
- Modify: `composeApp/src/androidMain/AndroidManifest.xml`: add `<uses-permission>` for `android.permission.health.READ_EXERCISE`, `READ_DISTANCE`, `READ_SPEED`, `READ_HEART_RATE`, `READ_ACTIVE_CALORIES_BURNED`, `READ_HEALTH_DATA_IN_BACKGROUND`, `READ_HEALTH_DATA_HISTORY`; the `<queries>` entry for `com.google.android.apps.healthdata`; and the permissions-rationale activity alias (`androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE` / `VIEW_PERMISSION_USAGE`) pointing at a privacy-policy screen
- Test: `composeApp/src/androidUnitTest/kotlin/com/example/runningapp/health/HealthConnectMapperTest.kt`

**Interfaces:**
- Consumes: `HealthStoreReader`, `HealthChanges`, `RunRecord`, `RunSource.fromRaw` (Tasks 2, 5)
- Produces: `class HealthConnectReader(context: Context) : HealthStoreReader`, and
`object HealthConnectMapper { fun toRunRecord(session: ExerciseSessionRecord, distanceMeters: Double?, avgHr: Int?, maxHr: Int?, calories: Double?, now: Instant): RunRecord? }`. It returns null unless `exerciseType` is `EXERCISE_TYPE_RUNNING` or `EXERCISE_TYPE_RUNNING_TREADMILL`. Mapping:
  - `sourceRaw = session.metadata.dataOrigin.packageName`
  - `sourceRecordId = session.metadata.id`
  - `entryMethod` from `metadata.recordingMethod` (MANUAL_ENTRY → MANUAL; ACTIVELY/AUTOMATICALLY_RECORDED → AUTOMATIC; else UNKNOWN)
  - `durationSeconds = end − start`
  - `zoneOffsetSeconds = startZoneOffset?.totalSeconds`
- `readRuns` reads sessions in the window and aggregates distance, heart rate and calories per session with `aggregate(...)` over the session's time range, filtered to the session's data origin. `changesSince` uses `getChangesToken(ChangesTokenRequest(recordTypes = setOf(ExerciseSessionRecord::class)))` and `getChanges`; deletions come back as `DeletionChange.recordId` and go into `HealthChanges.deletedRecordIds`.

- [ ] **Step 1: Write failing tests** (Health Connect record classes can be built in JVM tests)
  - `mapsNrcRunningSession`: origin `com.nike.plusgps`, 10 000 m, HR 150/172 → source NIKE_RUN_CLUB, fields copied.
  - `ignoresNonRunning`: cycling → null.
  - `mapsSessionWithoutDistance`: distance null → `distanceMeters == 0.0`, pace null.
  - `manualEntry_flagged`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*HealthConnectMapperTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement the mapper, the reader and the manifest changes.**
- [ ] **Step 4: Run the same command.** Expected: PASS. Then `./gradlew :composeApp:assembleDebug` succeeds.
- [ ] **Step 5: Commit** `feat: android health connect reader`

---

### Task 10: Android permissions onboarding + background sync

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/sync/BackgroundScheduler.kt` (`expect`-free interface: `fun schedulePeriodic(); fun cancel()`)
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/sync/SyncCoordinator.kt`
- Create: `composeApp/src/androidMain/kotlin/com/example/runningapp/sync/RunSyncWorker.kt`, `WorkManagerScheduler.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/ui/connect/ConnectScreen.kt`, `ConnectViewModel.kt`
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/health/HealthPermissionRequester.kt` (interface `suspend fun request(): HealthAccess`); Android actual uses `PermissionController.createRequestPermissionResultContract()`
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/sync/SyncCoordinatorTest.kt`, `ui/connect/ConnectViewModelTest.kt`

**Interfaces:**
- Consumes: `HealthImportEngine.runOnce`, `UploadEngine.uploadPending`, `HealthStoreReader.availability/grantedAccess`
- Produces: `class SyncCoordinator(importer: HealthImportEngine, upload: UploadEngine, mutex: Mutex = Mutex()) { suspend fun syncNow(): SyncSummary }`. It imports, then uploads, and concurrent calls are serialized. `RunSyncWorker` calls `syncNow()` with a network constraint, every **1 hour** (unique periodic work `run-sync`, KEEP), and also runs on app foreground.

Connect screen copy (exact):
- Title: "Bring your runs"
- Body: "We read your runs from Health Connect, so Nike Run Club, Strava, Garmin and other apps keep working as usual. Only run summaries are shared — never your routes."
- Primary button: "Connect"
- Secondary: "I don't use a running app — I'll record here"
- Notice when history is denied: "Only runs from the last 30 days can be imported. Allow older data in Health Connect settings to include them."
- When Health Connect isn't installed: "Install Health Connect" button opening the Play Store.

- [ ] **Step 1: Write failing tests**
  - `syncNow_importsThenUploads`
  - `syncNow_concurrentCallsSerialize`
  - `connect_historyDenied_showsNotice`
  - `connect_notInstalled_showsInstallAction`
  - `connect_skip_navigatesToRecordWithoutRequest`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*SyncCoordinatorTest*" --tests "*ConnectViewModelTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the same command.** Expected: PASS. Then `assembleDebug` succeeds.
- [ ] **Step 5: Commit** `feat: connect onboarding and hourly background sync on android`

---

### Task 11: iOS HealthKit reader + background delivery (Mac required)

**Files:**
- Create: `composeApp/src/iosMain/kotlin/com/example/runningapp/health/HealthKitReader.kt`, `HealthKitMapper.kt`, `HealthKitPermissionRequester.kt`, `IosBackgroundScheduler.kt`
- Modify: `iosApp/iosApp/Info.plist` (`NSHealthShareUsageDescription`, `NSHealthUpdateUsageDescription`, `UIBackgroundModes: location, fetch`), `iosApp/iosApp.entitlements` (`com.apple.developer.healthkit`, `com.apple.developer.healthkit.background-delivery`), `iosApp/iosApp/iOSApp.swift` (register observer on launch)
- Test: `composeApp/src/iosTest/kotlin/com/example/runningapp/health/HealthKitMapperTest.kt`

**Interfaces:**
- Consumes: `HealthStoreReader`, `HealthPermissionRequester`, `BackgroundScheduler`, `SyncCoordinator`
- Produces:
  - `class HealthKitReader(store: HKHealthStore) : HealthStoreReader`.
    - `readRuns`: `HKSampleQuery` for `HKWorkoutType` with predicate `HKQuery.predicateForWorkoutsWithWorkoutActivityType(HKWorkoutActivityTypeRunning)`, plus statistics for heart rate.
    - `changesSince`: `HKAnchoredObjectQuery`. The token is `NSKeyedArchiver`-encoded `HKQueryAnchor` as base64. Deleted objects come back as their UUID strings.
  - `grantedAccess.history` is always `true` on iOS (no 30-day limit).
  - `IosBackgroundScheduler.schedulePeriodic()` calls `enableBackgroundDeliveryForType(workoutType, HKUpdateFrequencyHourly)` plus an `HKObserverQuery` whose handler calls `SyncCoordinator.syncNow()` and then the completion handler.
  - `HealthKitMapper.toRunRecord(...)`:
    - `sourceRaw = workout.sourceRevision.source.bundleIdentifier`
    - `sourceRecordId = workout.UUID.UUIDString`
    - `entryMethod = MANUAL` if metadata `HKMetadataKeyWasUserEntered == true`, otherwise AUTOMATIC
    - distance from `totalDistance` in meters, or 0.0 when absent
    - `zoneOffsetSeconds` from metadata `HKMetadataKeyTimeZone` if present

- [ ] **Step 1: Write failing mapper tests** (`HKWorkout` can be built in tests with `HKWorkout.workoutWithActivityType(...)`)
  - `mapsRunningWorkout`
  - `missingDistance_isZero`
  - `userEntered_flaggedManual`
- [ ] **Step 2: Run** `./gradlew :composeApp:iosSimulatorArm64Test` on a Mac. Expected: FAIL.
- [ ] **Step 3: Implement the reader, scheduler, plist and entitlements.**
- [ ] **Step 4: Run the same command.** Expected: PASS. Build `iosApp` in Xcode on a device. The Connect screen shows the HealthKit sheet, and NRC runs appear in the list.
- [ ] **Step 5: Commit** `feat: ios healthkit reader with background delivery`

---

### Task 12: Tracker core (shared)

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/tracker/TrackPoint.kt`, `TrackFilter.kt`, `TrackerSession.kt`, `LocationTracker.kt`, `HealthStoreWriter.kt`, `RouteStore.kt`
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/tracker/TrackFilterTest.kt`, `TrackerSessionTest.kt`

**Interfaces:**
- Produces:
```kotlin
data class TrackPoint(val lat: Double, val lng: Double, val accuracyMeters: Float, val time: Instant)
interface LocationTracker { fun start(): Flow<TrackPoint>; fun stop() }
interface HealthStoreWriter { suspend fun writeRun(run: RunRecord, route: List<TrackPoint>): Result<Unit> }
interface RouteStore { suspend fun save(runId: String, route: List<TrackPoint>); suspend fun load(runId: String): List<TrackPoint> } // device-only (SQLDelight table `route_point` added in this task)
object TrackFilter { fun accept(prev: TrackPoint?, next: TrackPoint): Boolean; fun haversineMeters(a: TrackPoint, b: TrackPoint): Double }
class TrackerSession(tracker: LocationTracker, clock: Clock, scope: CoroutineScope) {
    val state: StateFlow<TrackerState>   // Idle | Running(distanceMeters, movingSeconds, currentPaceSecPerKm?, route) | Paused(...) | Finished(RunRecord, route)
    fun start(); fun pause(); fun resume(); fun stop()
}
```
Filter rules: reject `accuracyMeters > 25`, and reject implied speed `> 12 m/s` from the previous accepted point. Paused time and distance aren't counted. Pausing then resuming doesn't draw a segment across the gap. The `stop()` result is a `RunRecord` with `source = OWN_TRACKER`, `sourceRaw = AppIds.OWN_SOURCE_RAW`, `sourceRecordId = id`, `entryMethod = AUTOMATIC`, `hasRoute = true`. A run under **100 m** or **60 s** goes to `Finished` with a `discardSuggested = true` flag.

- [ ] **Step 1: Write failing tests**
  - `haversine_knownDistance`: (0,0)→(0,0.001) ≈ 111.19 m ± 0.5.
  - `rejectsPoorAccuracy`
  - `rejectsTeleport`
  - `session_accumulatesDistanceExcludingPause`
  - `session_stopProducesOwnTrackerRecord`
  - `shortRun_suggestsDiscard`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*TrackFilterTest*" --tests "*TrackerSessionTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the same command.** Expected: PASS (6 tests).
- [ ] **Step 5: Commit** `feat: shared tracker session and gps filtering`

---

### Task 13: Android tracker platform (location service + Health Connect write)

**Files:**
- Create: `composeApp/src/androidMain/kotlin/com/example/runningapp/tracker/FusedLocationTracker.kt`, `TrackingForegroundService.kt`, `HealthConnectWriter.kt`
- Modify: the Android manifest: `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `health.WRITE_EXERCISE`, `health.WRITE_EXERCISE_ROUTE`, `health.WRITE_DISTANCE`; the service declaration with `foregroundServiceType="location"`
- Test: `composeApp/src/androidUnitTest/kotlin/com/example/runningapp/tracker/HealthConnectWriterTest.kt` (tests the pure `buildRecords(run, route)` function)

**Interfaces:**
- Consumes: `LocationTracker`, `HealthStoreWriter`, `TrackPoint`, `RunRecord`
- Produces:
  - `FusedLocationTracker`: high-accuracy, 1 s interval. It runs inside `TrackingForegroundService`, which shows an ongoing notification ("Recording run · 3.2 km · 18:04").
  - `HealthConnectWriter.buildRecords(run, route): List<Record>` returns an `ExerciseSessionRecord(EXERCISE_TYPE_RUNNING)` with an `ExerciseRoute` built from the points, plus one `DistanceRecord`. `writeRun` inserts them. A permission denial returns `Result.failure`, and the run is still saved locally.

- [ ] **Step 1: Write failing tests**
  - `buildRecords_sessionAndDistance`: 2 records, session type running, distance equals `run.distanceMeters`.
  - `buildRecords_routeMatchesPoints`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*HealthConnectWriterTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the same command.** Expected: PASS. Device check: a 1 km walk with the screen off records continuously, and the session appears in Health Connect's data view.
- [ ] **Step 5: Commit** `feat: android tracker service and health connect write`

---

### Task 14: iOS tracker platform (Mac required)

**Files:**
- Create: `composeApp/src/iosMain/kotlin/com/example/runningapp/tracker/CoreLocationTracker.kt`, `HealthKitWriter.kt`
- Modify: `Info.plist`: `NSLocationWhenInUseUsageDescription`, `NSLocationAlwaysAndWhenInUseUsageDescription`
- Test: `composeApp/src/iosTest/kotlin/com/example/runningapp/tracker/HealthKitWriterTest.kt` (tests the pure `buildWorkoutSpec(run)`)

**Interfaces:**
- Consumes: `LocationTracker`, `HealthStoreWriter`
- Produces:
  - `CoreLocationTracker`: `CLLocationManager` with `desiredAccuracy = kCLLocationAccuracyBest`, `allowsBackgroundLocationUpdates = true`, `activityType = CLActivityTypeFitness`.
  - `HealthKitWriter.writeRun`: an `HKWorkoutBuilder` (running) with a distance sample, then an `HKWorkoutRouteBuilder` with the `CLLocation`s, then finish.

- [ ] **Step 1: Write failing test** `buildWorkoutSpec_runningWithDistance`.
- [ ] **Step 2: Run** `./gradlew :composeApp:iosSimulatorArm64Test`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the same command.** Expected: PASS. Device check: a locked-screen 1 km walk records, and the workout and route appear in Apple Health.
- [ ] **Step 5: Commit** `feat: ios tracker and healthkit write`

---

### Task 15: Runs UI, run detail, record screen, navigation

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/example/runningapp/ui/runs/RunsScreen.kt`, `RunsViewModel.kt`
- Create: `.../ui/detail/RunDetailScreen.kt`, `RunDetailViewModel.kt`
- Create: `.../ui/record/RecordScreen.kt`, `RecordViewModel.kt`
- Create: `.../ui/components/RouteCanvas.kt` (Compose `Canvas` polyline of the route projected to the box; no map tiles in v1, the builder's map choice per spec §6.4)
- Create: `.../ui/components/SourceBadge.kt`
- Modify: `.../navigation/AppNavGraph.kt`, `App.kt`, `util/Formatters.kt` (add `formatDistanceKm(meters: Double): String` → `"10.02 km"`, and `formatPaceSecPerKm(sec: Double?): String` → `"5:00 /km"`, or `"—"` when null)
- Test: `composeApp/src/commonTest/kotlin/com/example/runningapp/ui/runs/RunsViewModelTest.kt`, `ui/record/RecordViewModelTest.kt`, `util/FormattersTest.kt`

**Interfaces:**
- Consumes: `RunStore.observeVisibleRuns/get`, `RouteStore`, `SyncCoordinator.syncNow`, `SyncStateStore.lastImportAt`, `TrackerSession`, `HealthStoreWriter`, `AuthRepository.session`
- Produces routes: `sign_in` → `connect` → `runs` ⇄ `run/{id}`, and `record`. Start destination comes from `AuthState` (SignedOut → `sign_in`; SignedIn with read access not yet requested → `connect`; otherwise `runs`).
  - Runs list rows: source badge (Nike / Strava / Garmin / Samsung / "Recorded here" / Other), date, distance, duration, pace. Pull-to-refresh calls `syncNow()`. The header shows "Last synced 5 min ago". A FAB opens `record`.
  - Detail: the stats, avg/max heart rate if present, and `RouteCanvas` only when `source == OWN_TRACKER && hasRoute`.
  - Runs overflow menu: "Sign out" and "Disconnect & delete my data". The second confirms, calls the `delete_my_data` RPC, then `RunStore.deleteAllLocal()`, `SyncStateStore` reset, `BackgroundScheduler.cancel()` and sign-out. Health-store access itself is revoked by the user in system settings, so show a one-line hint.
  - Record: big distance / time / pace, Start, Pause/Resume, Stop. On stop it saves locally (`RunStore.upsert` + `RouteStore.save`), calls `HealthStoreWriter.writeRun`, then `syncNow()`. If `discardSuggested`, ask "Very short run — save anyway?"

- [ ] **Step 1: Write failing tests**
  - `formatDistanceKm(10020.0) == "10.02 km"`, `formatPaceSecPerKm(300.0) == "5:00 /km"`, `formatPaceSecPerKm(null) == "—"`
  - `runs_refreshCallsSyncAndUpdatesLastSynced`
  - `record_stopSavesLocallyWritesHealthAndSyncs`
  - `record_healthWriteFailure_stillSavesLocally`
  - `record_shortRun_asksBeforeSaving`
  - `runs_deleteMyData_callsRpcClearsLocalCancelsSyncAndSignsOut`
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest --tests "*FormattersTest*" --tests "*RunsViewModelTest*" --tests "*RecordViewModelTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement the screens, view models and nav.** Wire dependencies by hand in an `AppGraph` object per platform (no DI framework, matching the PoC convention).
- [ ] **Step 4: Run the same command.** Expected: PASS. Then `assembleDebug` and `compileKotlinWasmJs` succeed.
- [ ] **Step 5: Commit** `feat: runs list, detail, record screens and navigation`

---

### Task 16: End-to-end verification on both platforms (needs P1–P6)

**Files:**
- Create: `docs/superpowers/verification/2026-run-data-core-checklist.md` (results recorded here)
- Modify: `RunSource.fromRaw` with the observed iOS bundle ids if they differ, plus the mapping test

- [ ] **Step 1: Set the final app id (P5)** in `applicationId`, the iOS bundle id and `AppIds.OWN_SOURCE_RAW`. Run all tests. Expected: PASS.
- [ ] **Step 2: Android, Pixel-class phone with NRC + Strava, NRC linked to Strava.** Fresh install → sign in → Connect → runs visible in **< 2 min**. A run that exists in both NRC and Strava shows **once** with the Nike badge. Older-than-30-days runs appear when history is allowed.
- [ ] **Step 3: iPhone with NRC + Strava.** Same checks. Record the actual `sourceRevision.source.bundleIdentifier` values for NRC and Strava. Update `fromRaw` and its test if they differ.
- [ ] **Step 4: Background.** Finish a short NRC run without opening our app, with the phone on the dev machine's Wi-Fi (local backend). The row appears in the Supabase `runs` table (Studio at `http://localhost:54323`) within **~1 h** on both platforms.
- [ ] **Step 5: Tracker accuracy.** Record the same ~5 km route with our tracker and NRC at the same time. Distance is within **±3 %**. Our run appears in Health Connect / Apple Health and does **not** appear twice in our list.
- [ ] **Step 6: Edits and deletes.** Delete a run in NRC → after sync it disappears from our list, and the Supabase row has `deleted_at` set. Add a manual run in Health Connect → imported with `entry_method = MANUAL`.
- [ ] **Step 7: Privacy.** Inspect the Supabase `runs` columns. There are no route or coordinate columns, and heart rate is avg/max only.
- [ ] **Step 8: Commit** `test: record end-to-end verification results`
