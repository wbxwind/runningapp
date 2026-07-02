# Meeting Summary — Running App Project
**Date:** May 2026

---

## Executive Summary

The team aligned on the core purpose of the app: an **internal company challenge platform** for employees, built around running (with potential expansion to other sports). The session covered product definition, technical architecture choices, UX friction reduction, a gamification vision, and open questions that need resolution before development begins in earnest. Several immediate blockers were surfaced (GitHub access, suspended email account). The first vertical slice and platform strategy remain to be formally decided.

---

## Action Items

| # | Action | Owner |
|---|---|---|
| 1 | Check GitHub access | Rafael |
| 2 | Resolve suspended enterprise email (Angel created, shared usage triggered suspension) | Angel / TBD |
| 3 | Define first vertical slice | Team |
| 4 | Decide mobile-first vs web-first | Team |
| 5 | Draft Nike & Strava consent documentation for API compliance | TBD |

---

## 1. Product Vision

- **Goal:** Community engagement platform for company employees
- **Core loop:** Employees participate in running challenges → earn recognition → company rewards top performers
- **Not** a fitness tracking clone — positioned as a challenge management layer on top of existing apps (Nike, Strava)
- **Pain point solved:** Currently, Victorino has to manually identify top performers; Angel searches participant data by hand to award prizes (t-shirts, caps, etc.)

---

## 2. Core Features

### Challenge Management
- **Admin:** create, manage, open, close, schedule challenges
- **User:** browse & join challenges, view leaderboard, track progress

### User Profiles
- Two roles: **Admin** and **User**
- Admin has full CRUD over challenges and participant management

### Gamification System
- Medals & achievements
- In-app currency
- Active trackers / streaks
- Rewards: external (t-shirts, caps) + explore internal (payments, memberships, in-app perks)
- Leaderboards to surface top participants automatically

### Notifications
- Push notifications for challenge start/end, leaderboard changes, reward milestones

### Manual Session Upload
- Allow users to log runs manually (with some form of proof)
- ⚠️ **Open question:** how to verify manual submissions to prevent fraud

---

## 3. Technical Decisions (Open / Under Discussion)

### Platform
| Option | Notes |
|---|---|
| Native Android (current PoC) | Already in progress |
| Kotlin Multiplatform (KMP) | Evaluate — share business logic across Android/iOS |
| Web app + WebView in mobile | Explored — assess whether both are needed or one can serve both |
| Web only | Lower friction for initial rollout? |

**Key question:** Mobile first or web first?

### Data Fetching — Running Sessions
- **Primary:** Nike Run Club API (Bearer token via WebView interception) ✅ Built
- **Primary:** Strava API (OAuth 2.0 via Chrome Custom Tabs) ✅ Built
- **To explore:** Are there other ways to fetch data beyond APIs? (Health Connect, partner integrations, export files)
- **Consent requirement:** Must clearly communicate to Nike & Strava that this is a community engagement app, not a clone, to satisfy API terms of service

### Other Considerations
- **Widget** support (home screen widget showing current challenge / rank)
- **Animations** to enhance UX polish
- **Resistance to change:** minimise friction — SSO / social login (Google, Apple) as primary auth, traditional username/password as fallback
- **Manual upload:** needs a verification mechanism

---

## 4. Scope Expansion (Future)

- **Multi-sport:** currently tracking km run only; would need different ranking systems for padel, football, etc.
- **Benefic causes:** link challenge participation to charitable goals
- **Generic platform:** design architecture to be sport-agnostic from the start vs. build for running and refactor later

---

## 5. Open Questions

1. Web app + WebView, or purely native mobile?
2. Kotlin Multiplatform vs native Android vs cross-platform (Flutter, React Native)?
3. What is the first vertical slice to ship?
4. How do we verify manual run submissions?
5. What does the consent flow look like for Nike/Strava API access?
6. Internal rewards (payments, memberships) — legal/financial feasibility?
7. Do we build for generic sports now or only running for v1?

---

## Lucidspark Board Structure

> Copy each section below as a **swimlane** or **sticky cluster** in Lucidspark.

```
┌─────────────────────────────────────────────────────────────────────────┐
│  BLOCKERS / ACTION ITEMS                                                 │
│  🔴 GitHub access (Rafael)                                               │
│  🔴 Suspended email (Angel)                                              │
│  🟡 First vertical slice (Team)                                          │
│  🟡 Mobile vs Web decision (Team)                                        │
│  🟡 API consent docs (TBD)                                               │
└─────────────────────────────────────────────────────────────────────────┘

┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐
│  PRODUCT VISION  │  │  CORE FEATURES   │  │  TECH STACK      │
│                  │  │                  │  │                  │
│ Company challenge│  │ Challenge CRUD   │  │ Native Android ✅│
│ platform         │  │ Leaderboard      │  │ KMP? (evaluate)  │
│                  │  │ Gamification     │  │ Web + WebView?   │
│ Not a fitness    │  │ Medals / XP      │  │ Nike API ✅       │
│ app clone        │  │ Push notifs      │  │ Strava API ✅     │
│                  │  │ Admin + User     │  │ Health Connect?  │
│ Internal reward  │  │ Manual upload    │  │ Widget           │
│ system           │  │ (+ verification) │  │                  │
└──────────────────┘  └──────────────────┘  └──────────────────┘

┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐
│  UX / ONBOARD    │  │  FUTURE SCOPE    │  │  OPEN QUESTIONS  │
│                  │  │                  │  │                  │
│ Low friction     │  │ Multi-sport      │  │ Mobile or web    │
│ Google / Apple   │  │ (padel, soccer)  │  │ first?           │
│ SSO              │  │                  │  │                  │
│                  │  │ Benefic causes   │  │ Manual upload    │
│ Download → login │  │                  │  │ verification?    │
│ → go             │  │ Internal rewards │  │                  │
│                  │  │ (payments, etc.) │  │ Generic sports   │
│ Animations       │  │                  │  │ from v1?         │
└──────────────────┘  └──────────────────┘  └──────────────────┘
```

---

*Generated from meeting notes — May 2026*
