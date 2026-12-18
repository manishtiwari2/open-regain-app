# OpenStudy Focus

**An original, offline-first Android focus timer for students preparing for exams — written in Kotlin with Jetpack Compose.**

OpenStudy Focus gives you 25/50/90-minute and custom focus timers, optional app blocking through a transparent Accessibility Service, a voluntary Strict Mode with a visible 30-second exit delay, local study statistics with streaks, and an exam countdown. No accounts, no backend, no ads, no analytics, no internet permission — everything stays on your device.

Licensed under the [MIT License](LICENSE).

---

## Table of contents

1. [Features](#features)
2. [Privacy](#privacy)
3. [Honest limitations of app blocking](#honest-limitations-of-app-blocking)
4. [Streak and statistics rules](#streak-and-statistics-rules)
5. [Toolchain and versions](#toolchain-and-versions)
6. [Opening the project in Android Studio](#opening-the-project-in-android-studio)
7. [Building and installing the debug APK (command line)](#building-and-installing-the-debug-apk-command-line)
8. [Enabling the Accessibility Service manually](#enabling-the-accessibility-service-manually)
9. [Selecting apps and testing a focus session](#selecting-apps-and-testing-a-focus-session)
10. [Running the tests](#running-the-tests)
11. [Creating the source ZIP](#creating-the-source-zip)
12. [Creating a GitHub repository and uploading the source](#creating-a-github-repository-and-uploading-the-source)
13. [Project structure](#project-structure)
14. [Publishing on Google Play (policy note)](#publishing-on-google-play-policy-note)
15. [License](#license)

---

## Features

| Feature | Details |
| --- | --- |
| **Focus timer** | Presets of 25, 50 and 90 minutes plus a custom duration of 1–180 minutes. Countdown shows `MM:SS` (or `H:MM:SS` past an hour). Start, pause/resume and stop are available in normal mode. |
| **Survives process death** | The session stores an *absolute end timestamp* in local preferences, so the countdown is still correct after the app is killed, the phone reboots mid-session (app data intact), or you switch away and back. |
| **Strict Mode** | A voluntary commitment: no pause button, and an early exit starts a **visible, cancellable 30-second countdown** while apps stay blocked. When it finishes, the session is recorded as *interrupted*. |
| **Transparent app blocking** | An `AccessibilityService` that listens only to window-state (app-switch) events and reads only the foreground **package name**. `canRetrieveWindowContent="false"` — no screen text, no screenshots, no keystrokes, no input injection. |
| **App picker** | Searchable list of installed, launchable, **non-system** apps (via package-visibility `<queries>` — *not* `QUERY_ALL_PACKAGES`). The launcher, Settings and OpenStudy Focus itself are excluded. |
| **Statistics** | Weekly total focus time, completed-session count, a Monday–Sunday day-by-day chart, and a focus streak — all computed locally with Room. |
| **Exam countdown** | Set or edit one exam name + date; the home screen shows days remaining and handles “today” and past dates gracefully. |
| **Onboarding disclosure** | Before you are sent to Android Settings, the app explains exactly what the service reads, that you must enable it manually, and that blocking stops if it is disabled. |
| **Theme** | Material 3 light/dark/system theme with dynamic color on Android 12+. |
| **Privacy** | No `INTERNET` permission, no accounts, no telemetry, cloud backup disabled (`android:allowBackup="false"`). |

---

## Privacy

See [PRIVACY.md](PRIVACY.md) for the full statement. In short:

- All data (session history, exam date, settings, blocked-app selection) is stored **only on the device** (Room database + `SharedPreferences`).
- The app declares **no `android.permission.INTERNET`** permission — it cannot make network requests.
- The Accessibility Service reads **only the package name of the foreground app**, only while a focus session is active, and never transmits anything.
- You can wipe everything from **Settings → Clear all local data**.

---

## Honest limitations of app blocking

OpenStudy Focus is a **focus aid, not a kiosk lock**. Be aware:

- The user (you) can disable the Accessibility Service at any time in Android Settings; blocking stops immediately.
- Android system controls are never blocked: Settings, the force-stop screen, and uninstall are always available.
- A user can force-stop or uninstall OpenStudy Focus itself.
- The blocker uses a Home-screen redirect (plus an in-app “App blocked during focus” screen when the platform allows starting activities from the background). Some manufacturers restrict background activity starts; the redirect still degrades gracefully to Home.
- Redirect loops are prevented with a short per-package cooldown, but rapid OEM-specific event patterns may occasionally let an app flash on screen for a moment.
- Nothing here is tamper-proof, and the app never claims to be.

These limits are also stated in the app UI (onboarding, blocked screen, settings).

---

## Streak and statistics rules

Documented here and shown in the app:

- **Day attribution:** a session's time is counted on the local calendar date of its **start** time (device timezone).
- **Qualifying day:** a calendar day qualifies when the sum of recorded focus time that day is **≥ 25 minutes**.
- **Interrupted sessions** count with the time actually focused; **paused time never counts** (pause pushes the absolute end time forward, so elapsed time excludes it).
- **Streak:** consecutive qualifying days counting back from today. If *today* is not yet qualified but *yesterday* was, the streak is still alive and reported from yesterday. A day below the threshold breaks the streak.
- Sessions are recorded **at most once** (Room primary key + idempotent state transitions), so process death or double observation by the UI and the service can never double-count.
- The weekly total runs Monday 00:00 → next Monday 00:00 in the device timezone.

---

## Toolchain and versions

All versions are pinned (no alpha/beta/snapshot/`+`):

| Component | Version |
| --- | --- |
| Gradle | 8.9 (wrapper included) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 (+ Compose Compiler Gradle plugin) |
| KSP | 2.0.21-1.0.28 |
| Compose BOM | 2024.09.03 (Material 3) |
| Room | 2.6.1 |
| Navigation Compose | 2.8.2 |
| Lifecycle | 2.8.6 |
| compileSdk / targetSdk | 35 |
| minSdk | 26 (Android 8.0) |
| Java compatibility | 17 (build with JDK 17 or newer) |
| Unit tests | JUnit 4.13.2 |

---

## Opening the project in Android Studio

1. Download and install the latest stable **Android Studio** (Ladybug or newer) from <https://developer.android.com/studio>. During setup, accept the SDK components it offers.
2. Clone or download this repository, then in Android Studio choose **File → Open** and select the `open-study-focus` folder (the one containing `settings.gradle.kts`).
3. Wait for **Gradle sync** to finish. Android Studio will download the pinned Gradle distribution and all dependencies automatically (an internet connection is needed *for this step only*).
4. If asked, accept the suggested SDK (API 35) and build-tools installations.
5. Done — the project is ready to run. The app itself never uses the network.

> **JDK note:** Android Studio ships its own JDK (JBR 17/21), so no extra install is needed when using the IDE. For command-line builds you need a **full JDK 17+** (including `jlink`; a JRE-only install is not enough).

### Command-line build steps

Windows (PowerShell) — use `gradlew.bat`:

```powershell
cd open-study-focus
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat lintDebug
```

macOS / Linux:

```bash
cd open-study-focus
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew lintDebug
```

Notes:

- First run downloads Gradle 8.9 and dependencies; subsequent runs are fast.
- The debug APK appears at `app/build/outputs/apk/debug/app-debug.apk`.
- If Gradle reports that `jlink does not exist`, install a full JDK (e.g. `apt install openjdk-17-jdk` or Temurin JDK 17/21) and set `JAVA_HOME` to it.
- If memory is tight (2 GB machines), the included `gradle.properties` already runs the Kotlin compiler in-process with a capped heap to keep peak usage low.

### Install and run on a device/emulator

```bash
# With a device connected (enable USB debugging) or an emulator running:
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.openstudy.focus/.MainActivity
```

Or simply press **Run ▶** in Android Studio.

---

## Enabling the Accessibility Service manually

Android does not allow apps to enable Accessibility Services themselves — you must do it:

1. Open **OpenStudy Focus → the onboarding screen** (or **Settings**) and tap **Open Accessibility Settings**. The app opens the system Accessibility page directly.
2. In the list, find **OpenStudy Focus app blocker**. *Label positions vary by manufacturer:* on many phones it is under **Installed apps** / **Downloaded services** / **Installed services**.
3. Tap it and switch the toggle **on**. Android shows a standard system warning describing what accessibility services can do — review it and confirm.
4. Return to OpenStudy Focus; the status card now shows **“App blocking active.”**

You can turn the service off at any time; blocking stops immediately and the timer keeps working.

---

## Selecting apps and testing a focus session

1. Open the **Apps** tab and pick the apps you want unavailable while studying (search, “Select all shown”, “Clear selection”).
2. On the **Focus** tab, choose **25 / 50 / 90 minutes** or drag the **custom slider (1–180 min)**.
3. Optionally enable **Strict Mode** (no pause; early exit = visible 30-second countdown you can cancel).
4. Tap **Start focus session**.
5. Try opening a blocked app — you should be sent to the Home screen and see the in-app **“App blocked during focus”** screen (when the platform permits launching it).
6. Let the timer run out to see the completion message, or use **Stop** / **Exit early** and check the **Stats** tab afterwards.
7. Set your exam under **Exam countdown → Set exam** and return to the home screen to see the days remaining.

---

## Running the tests

```bash
./gradlew testDebugUnitTest        # macOS/Linux
.\gradlew.bat testDebugUnitTest    # Windows
```

The suite covers the four required areas with plain JVM tests (no emulator needed):

- `TimerMathTest` — formatting, remaining/elapsed time, expiry, Strict exit countdown, custom-duration clamping (12 tests).
- `BlockerPolicyTest` — when the service does and does not redirect (own package, unselected apps, no session, expired session, pause behaviour, redirect-loop cooldown) (11 tests).
- `ExamCountdownTest` — today / future / past dates, epoch-day conversion, year boundary (7 tests).
- `StreakStatsTest` — week windows, the 25-minute threshold, streak carry-over and breaks, timezone-aware day attribution, completed counts (13 tests).

Reports are written to `app/build/reports/tests/testDebugUnitTest/index.html`.

Android Lint:

```bash
./gradlew lintDebug
```

---

## Creating the source ZIP

**macOS / Linux:**

```bash
./scripts/package-source.sh            # creates dist/open-study-focus-source-1.0.0.zip
./scripts/package-source.sh 1.2.0      # custom version
```

**Windows (PowerShell):**

```powershell
powershell -ExecutionPolicy Bypass -File scripts\package-source.ps1
```

Both scripts exclude `.git`, `.gradle`, `build/`, `dist/`, `local.properties`, IDE files, keystores and the ZIP itself, then **verify** that required files are present and forbidden files are absent. Output: `dist/open-study-focus-source-<version>.zip`.

---

## Creating a GitHub repository and uploading the source

1. Create the ZIP first (above) **or** keep the project folder — both work.
2. Go to <https://github.com/new> and create a repository, e.g. `open-study-focus` (Public, with a README if you like).
3. **Option A — GitHub's web UI (simplest):** on the repository page choose *Add file → Upload files*, drag in the contents of the ZIP (unzip it first), and commit.
4. **Option B — Git from your machine:**

   ```bash
   cd open-study-focus
   git init
   git add .
   git commit -m "OpenStudy Focus 1.0.0"
   git branch -M main
   git remote add origin https://github.com/<your-username>/open-study-focus.git
   git push -u origin main
   ```

   The included `.gitignore` already keeps `build/`, `.gradle/`, `local.properties`, keys and `dist/` out of the repository.

5. Optional: add the `LICENSE` detection (GitHub recognizes the `LICENSE` file automatically) and paste the README sections into your repository description.

---

## Project structure

```
open-study-focus/
├── app/src/main/java/org/openstudy/focus/
│   ├── MainActivity.kt              # Compose entry point
│   ├── OpenStudyApp.kt              # manual DI container
│   ├── domain/                      # pure Kotlin logic (fully unit-tested)
│   │   ├── SessionModels.kt         # session state machine
│   │   ├── TimerMath.kt             # countdown formatting & maths
│   │   ├── BlockerPolicy.kt         # redirect decisions
│   │   ├── ExamCountdown.kt         # days-remaining logic
│   │   └── StreakStats.kt           # week/streak/statistics rules
│   ├── data/
│   │   ├── db/                      # Room: focus_sessions + exam tables
│   │   ├── prefs/                   # SessionStateStore (service-readable) + settings
│   │   └── repo/                    # SessionRepository (single source of truth)
│   ├── service/
│   │   └── FocusAccessibilityService.kt   # package-name-only blocker
│   └── ui/                          # Compose screens (home, apps, stats, settings,
│                                    # onboarding, blocked) + Material 3 theme
├── app/src/test/                    # 43 JVM unit tests
├── scripts/package-source.{sh,ps1}  # cross-platform ZIP packaging
├── README.md  PRIVACY.md  LICENSE  .gitignore
└── gradlew  gradlew.bat  gradle/wrapper/
```

Architecture: **UI (Compose) → ViewModel (MVVM) → Repository → Room / SessionStateStore**, with the Accessibility Service reading only the synchronous `SessionStateStore` (never the database on its event thread).

---

## Publishing on Google Play (policy note)

OpenStudy Focus uses the Accessibility API for app blocking. **Google Play requires a separate Accessibility API declaration and manual review** for apps that use it outside the core accessibility use case; distribution through the Play Store may be rejected or delayed without an approved declaration. Publishing the source on GitHub or sideloading the APK has no such requirement. Also note Play's Developer Distribution Agreement and local laws that may restrict app-blocking functionality in your region.

---

## License

[MIT](LICENSE) — Copyright (c) 2026 OpenStudy Focus contributors. Original code, design and icon assets; no affiliation with any other app.
