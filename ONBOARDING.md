# NRC / Strava Android Test App — Build Log & Architecture

> **Purpose:** Research PoC to validate fetching real running data from Nike Run Club and Strava APIs, as competitive analysis for an internal running app.
> **Date:** May 2026 | **Stack:** Kotlin · Jetpack Compose · MVVM

---

## 1. What We Set Out to Do

Build an Android app that:
- Authenticates against the **Nike Run Club (NRC) unofficial API** and the **Strava public API**
- Displays the user's full run history (distance, pace, duration, GPS route, HR)
- Syncs in the background silently via WorkManager
- Lets the user pick which platform to connect on launch

---

## 2. Tech Stack

| Layer | Library |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM (ViewModel + StateFlow) |
| Networking | Retrofit 2 + OkHttp 4 + Gson |
| Async | Kotlin Coroutines + ViewModelScope |
| Storage | DataStore (Preferences) |
| Navigation | Navigation Compose (single-activity) |
| Background sync | WorkManager (PeriodicWorkRequest) |
| OAuth (Strava) | Chrome Custom Tabs |

**Min SDK:** 26 (Android 8) · **Target SDK:** 36

---

## 3. Project Structure

```
app/src/main/java/com/example/runningapp/
├── RunningApp.kt                  ← Application class, holds all singletons + stravaAuthCode StateFlow
├── MainActivity.kt                ← Handles Strava OAuth deep link via onNewIntent
│
├── data/
│   ├── api/                       ← Nike: NrcApiService, NrcApiClient, AuthInterceptor
│   ├── auth/                      ← Nike: TokenManager, NikeRefreshClient, NikeRefreshApi
│   ├── model/                     ← Nike: ActivitySummary, ActivityDetail, Metric, MetricValue, Summary
│   ├── repository/                ← NrcRepository
│   ├── storage/                   ← TokenDataStore (Nike tokens)
│   └── strava/                    ← StravaApiService, StravaApiClient, StravaAuthApi,
│                                     StravaTokenManager, StravaTokenDataStore, StravaConfig,
│                                     StravaRepository, Strava data models
│
├── ui/
│   ├── login/                     ← Nike WebView login (WebViewLoginScreen + ViewModel)
│   ├── activities/                ← Nike run list (ActivityListScreen + ViewModel)
│   ├── detail/                    ← Nike run detail (ActivityDetailScreen + ViewModel)
│   ├── strava/                    ← Strava login, list, detail screens + ViewModels
│   ├── provider/                  ← ProviderSelectionScreen (Nike vs Strava picker)
│   └── components/                ← RunCard, RouteCanvas, HeartRateChart
│
├── navigation/AppNavGraph.kt
├── util/Formatters.kt
└── worker/NrcSyncWorker.kt
```

---

## 4. Nike Flow

### Authentication — Why It's Complex

Nike has **no public API**. The app uses a reverse-engineered REST API documented by the community ([nrc-exporter](https://github.com/yasoob/nrc-exporter)).

**Three approaches considered:**

| Option | Description | Decision |
|---|---|---|
| Manual Bearer paste | User copies token from browser DevTools | ✅ Built first (PoC) |
| WebView intercept | Embed nike.com, JS-inject to capture tokens | ✅ Current approach |
| Direct API auth | Reverse-engineer Nike's login endpoints | ❌ Too fragile, Nike breaks it |

### Token Lifecycle

Nike issues two tokens:
- **Access token** — expires in ~1 hour
- **Refresh token** — lasts weeks/months

```
App launch
└── TokenDataStore: has refresh token?
    ├── Yes → skip WebView → go to activity list
    └── No  → show WebViewLoginScreen (nike.com/login)
              └── JS injection wraps fetch + XHR (primary: shouldInterceptRequest on api.nike.com)
                  └── access_token + refresh_token captured
                      └── saved to DataStore → navigate to list
                          └── NrcSyncWorker scheduled (hourly)

Every API call
└── TokenManager.getValidAccessToken()
    ├── Token valid? → use it
    ├── Near expiry? → POST refresh_token to unite.nike.com → new access token
    └── Refresh also dead? → return null → user sees re-login WebView
```

### Token Capture — Two-Layer Strategy

The WebView uses two capture methods simultaneously:

1. **`shouldInterceptRequest` (primary)** — intercepts every outgoing HTTP request. When a request to `api.nike.com` carries an `Authorization: Bearer ...` header, the token is extracted immediately. Fires the moment Nike's SPA makes its first authenticated call after login.

2. **JS body injection (secondary)** — wraps `window.fetch` and `XMLHttpRequest.prototype.send` to read response bodies. If a response contains both `access_token` and `refresh_token`, both are saved (enabling silent refresh). This is the belt to the header interception's suspenders.

> **Note:** `unite.nike.com/s3/unite/mobile.html` is the documented refresh endpoint. Nike shifts this occasionally — verify in Logcat (`OkHttp` tag) if refresh stops working.

### Nike API Endpoints

```
Base: https://api.nike.com/

Activity list (paginated):
  GET plus/v3/activities/before_id/v3/{beforeId}
      ?limit=30&types=run,jogging&include_deleted=false
  First call: beforeId = "*"
  Next pages: beforeId = last activity's id
  Stop when: response.activities.size < 30

Activity detail:
  GET sport/v3/me/activity/{activityId}?metrics=ALL

Required headers on every call:
  Authorization: Bearer {token}
  appid: com.nike.sport.running.droid.3.8
```

### Distance Bug & Fix

All runs showed **0 km** initially. Root cause: Nike's API uses varying metric names across activity types. Fixed with cascading fallbacks in `ActivitySummary.distanceKm()`:

```kotlin
fun distanceKm(): Double {
    // 1. Exact km metric
    summaries.firstOrNull { it.metric == "distanceInKilometers" }?.value?.let { return it }
    // 2. Case-insensitive / alternate spellings
    summaries.firstOrNull { it.metric.equals("distanceinkilometers", ignoreCase = true) ||
                            it.metric.equals("distance_in_km", ignoreCase = true) }
        ?.value?.let { return it }
    // 3. Generic "distance" — heuristic: > 200 means meters
    summaries.firstOrNull { it.metric.equals("distance", ignoreCase = true) }
        ?.value?.let { v -> return if (v > 200) v / 1000.0 else v }
    // 4. Top-level distance field (spec says meters)
    val raw = distance ?: 0.0
    if (raw > 0) return raw / 1000.0
    return 0.0
}
```

### Background Sync (WorkManager)

`NrcSyncWorker` runs every hour, network-gated, with exponential backoff:

```kotlin
// Scheduled once after successful login
NrcSyncWorker.schedule(context)   // PeriodicWorkRequest, 1h interval
NrcSyncWorker.cancel(context)     // Called on logout

// Worker flow:
// 1. TokenManager.getValidAccessToken() — refreshes silently if needed
// 2. If null → Result.failure() (session dead, user must re-login)
// 3. repository.getActivities("*") → Result.success() or Result.retry()
// 4. dataStore.updateLastSync()
// TODO: persist activities to Room for challenge data
```

---

## 5. Strava Flow

### Why Chrome Custom Tabs (Not WebView)

The user logs into Strava with their **Google account**. Google has blocked OAuth flows inside Android WebViews since 2019 — it detects the embedded browser and shows "This browser or app may not be secure."

**Chrome Custom Tabs (CCT)** shares Chrome's real browser session, including the user's existing Google login. Result: user sees "Continue as [name]?" — one tap, no password.

### OAuth Flow (CCT + Deep Link)

```
User taps "Connect with Strava"
└── CustomTabsIntent opens https://www.strava.com/oauth/authorize?...
    └── Chrome recognises Google session → one-tap confirmation
        └── Strava redirects to myapp://strava-callback?code=xxx
            └── Android OS routes to MainActivity (launchMode=singleTop)
                └── onNewIntent → RunningApp.stravaAuthCode.value = code
                    └── StravaLoginViewModel collects via StateFlow.filterNotNull()
                        └── POST /oauth/token → access_token + refresh_token
                            └── saved to StravaTokenDataStore → navigate to list
```

**Key manifest settings:**
```xml
<activity android:launchMode="singleTop" ...>
    <intent-filter>
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data android:scheme="myapp" android:host="strava-callback" />
    </intent-filter>
</activity>
```

**Strava API registration:** "Authorization Callback Domain" = `strava-callback` (the host component of `myapp://strava-callback` — not a real domain).

### Strava API Endpoints

```
Base: https://www.strava.com/api/v3/

Athlete activities (paginated):
  GET /athlete/activities?page={n}&per_page=30

Activity detail:
  GET /activities/{id}

Token exchange (one-time after OAuth):
  POST /oauth/token
    client_id, client_secret, code, grant_type=authorization_code

Token refresh:
  POST /oauth/token
    client_id, client_secret, refresh_token, grant_type=refresh_token
```

Strava's access token expires every **6 hours**. `StravaTokenManager` handles silent refresh the same way as Nike's `TokenManager`.

### Known Blocker: Athlete Quota

New Strava API apps start with a quota of **0 connected athletes** until approved. Even the developer account hits the 403 immediately. Resolution: submit the access request form at [developers.strava.com](https://developers.strava.com) explaining it's a personal research PoC.

---

## 6. Key Decisions & Gotchas

### Edge-to-Edge (Android SDK 36)

Targeting SDK 36 enforces edge-to-edge by default — the Nike WebView content was drawing behind the status bar, making the Nike nav bar unreachable. **Fix:** wrap in `Scaffold` with `TopAppBar`, which applies status bar insets automatically.

### WebView User Agent

Both WebViews drop `"; wv"` from the user agent string to avoid sites blocking embedded browser requests:
```kotlin
userAgentString = settings.userAgentString.replace("; wv", "")
```

### DataStore Keys

| Store | Keys |
|---|---|
| `nrc_prefs` | `nrc_access_token`, `nrc_refresh_token`, `nrc_expires_at_ms`, `nrc_last_sync_ms` |
| `strava_prefs` | `strava_access_token`, `strava_refresh_token`, `strava_expires_at_ms` |

### No DI Framework

All dependencies are held as lazy singletons on `RunningApp`. ViewModels access them via `(application as RunningApp).whatever`. Intentional for PoC speed — swap for Hilt in production.

---

## 7. What Was Explored: How Strava Got Nike Data Automatically

The user observed that a fresh Strava install (Google login only, no explicit Nike connection) showed all their NRC run history immediately.

**Investigation (pending full analysis):** Three likely mechanisms:

1. **Health Connect sync** — Nike Run Club writes workouts to Android's Health Connect. Strava requests `READ_EXERCISE` permission from Health Connect. This is the most likely path — it's a first-party Android API, no token sharing needed.

2. **Google Fit (legacy)** — NRC historically synced to Google Fit. Strava could read from there. Less likely on fresh Android 13+ installs.

3. **Strava ↔ Nike partnership** — Strava has a documented official Nike+ integration in their app settings. If the user previously connected these (even years ago), the link persists server-side.

**Proposed approach for your app:** Request `READ_EXERCISE` from Health Connect — the original first iteration of this project already had this wired up. Limitation: Health Connect only gets what NRC chooses to write there (basic summaries, no GPS route, no splits).

---

## 8. Current State

| Feature | Status |
|---|---|
| Provider selection screen | ✅ |
| Nike WebView login (token intercept) | ✅ |
| Nike run list with pagination | ✅ |
| Nike run detail (stats + route canvas + HR chart) | ✅ |
| Nike silent token refresh | ✅ |
| Nike background sync (WorkManager) | ✅ |
| Strava CCT OAuth login | ✅ |
| Strava run list | ✅ |
| Strava run detail | ✅ |
| Strava silent token refresh | ✅ |
| Strava athlete quota unblocked | ⏳ Pending Strava approval |
| Challenge data persistence (Room) | 🔲 TODO |
| Health Connect integration | 🔲 TODO |

---

## 9. Next Steps

1. **Unblock Strava** — get athlete quota approved at [developers.strava.com](https://developers.strava.com)
2. **Add Room** — persist fetched activities for challenge data (the `NrcSyncWorker` has a `TODO` comment marking the exact insertion point)
3. **Verify Nike refresh endpoint** — if silent refresh fails, check Logcat (`OkHttp` tag) for the actual URL Nike's web app hits and update `NikeRefreshClient`
4. **Health Connect path** — re-enable the original Health Connect reader for a no-token fallback that works even when Nike tightens API access
5. **Production hardening** — move Strava `CLIENT_SECRET` to Android Keystore; add Hilt for DI; add unit tests for `TokenManager` and repository layers
