# OpenStudy Focus — Privacy Statement

**Last updated: 2026-12-17**

OpenStudy Focus is designed to work fully **offline** and to keep your study
data **on your device only**. This document explains exactly what is stored,
what the Accessibility Service reads, and what never happens.

## Short version

- No accounts, no servers, no cloud sync.
- No ads, no analytics, no telemetry, no crash reporters.
- The app has **no `android.permission.INTERNET` permission** — the Android
  system would block it from making network connections anyway.
- Your data can be deleted at any time from **Settings → Clear all local
  data**, which wipes everything described below.

## What is stored locally

| Store | Contents | Where |
| --- | --- | --- |
| Room database `open-study-focus.db` | Focus session history: start/end time, focused duration, completed/interrupted status, Strict-Mode flag. Your exam name and date (single row). | App-private internal storage |
| `SharedPreferences` file `session_state` | The active session: id, status (running/paused/finished), absolute end timestamp, remaining time while paused, Strict-Mode flag, Strict exit-countdown end time, selected blocked package names, recorded-once flag. | App-private internal storage |
| `SharedPreferences` file `settings` | Onboarding-completed flag and theme mode (system/light/dark). | App-private internal storage |

Nothing else is persisted. There is no tracking identifier, no advertising ID
usage, no clipboard access, no contacts/location/media access.

## What the Accessibility Service reads

- **Only the package name** carried by `TYPE_WINDOW_STATE_CHANGED` events —
  i.e. which app came to the foreground.
- The service configuration sets `canRetrieveWindowContent="false"`: it
  cannot read window contents or screen text.
- It does **not** read keystrokes, clicks, gestures, notifications, or input
  of any kind; it captures no screenshots; it injects no input.
- It performs **no network I/O** and sends nothing anywhere — the package
  name is compared against your selected list in memory and the user is sent
  to the Home screen (plus the in-app blocked screen) if a match occurs.
- The service only does its blocking work while a focus session is active;
  database writes for session completion run on a background thread and are
  idempotent (recorded at most once).

## Backup

`android:allowBackup="false"` is set, so Android cloud backup and device-to-
device transfer do not include this app's data.

## Third parties

None. The project contains no SDKs that contact third parties.

## Changes

If the privacy behaviour ever changes, this file and the README will be
updated in the same commit. Because the app is open source (MIT), you can
verify every claim above by reading the code in `app/src/main/java/`.
