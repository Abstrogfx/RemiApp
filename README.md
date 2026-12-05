# Remi — Minimalist, Un-Ignorable Android Reminder App

**Remi** is a 100% free, offline-first, ultra-minimalist native Android reminder application (`Android 10+`, API 29–35). It pairs a calm, clutter-free pastel card interface with a **ruthlessly reliable notification and alarm engine** engineered for real-world Android devices (including Xiaomi/MIUI/HyperOS, Samsung OneUI, Oppo/ColorOS, and Pixel).

---

## 1. What the Project Is About

Standard mobile reminder apps suffer from two common problems: bloated paywalled interfaces and standard notifications that are far too easy to swipe away and forget—or silently killed by aggressive OEM battery savers.

**Remi** solves both:
* **Zero Paywalls & 100% Offline-First:** Unlimited reminders, recurring schedules (Daily, Weekly, Monthly, and Custom Intervals), Light/Dark themes, all 6 pastel color palettes, and local `.json` backup/restore—completely free with zero accounts or cloud tracking.
* **Three Urgency Tiers:**
  1. **Gentle Mode:** High-importance heads-up banner with sound and vibration.
  2. **Persistent / Nagging Mode:** Ongoing sticky notification (`setOngoing(true)`) that automatically re-pings every `X` minutes (configurable: `5m`, `10m`, `15m`, `30m`) until explicitly marked **Done** or **Snoozed**.
  3. **Full-Screen Alarm Mode:** Wakes the screen directly over the lock screen (`setFullScreenIntent`) with continuous alarm audio, a strong waveform vibration pattern, and large **Complete** and **Snooze** buttons.
* **Instant Inline Notification Actions:** Every notification includes **`✓ Done`**, **`+15m`** (customizable Preset 1), and **`+1h`** (customizable Preset 2) action buttons handled directly in the background without opening the app.
* **Bulletproof Device Reliability:** Uses `AlarmManager.setExactAndAllowWhileIdle()` (never delayed by Doze mode like `WorkManager`), automatic reboot rescheduling via `BootReceiver`, and a live in-app **Reliability Check** in Settings for Notification permission, Exact Alarm permission, and Battery Optimization exemption.

---

## 2. Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & JDK** | Kotlin `2.0.21`, JDK `17` |
| **Android SDK** | `minSdk = 29` (Android 10), `compileSdk = 35`, `targetSdk = 35` (Android 15) |
| **UI Framework** | Jetpack Compose (`BOM 2024.12.01`), Material 3, Custom Pastel Token System |
| **Typography** | Bundled `Plus Jakarta Sans` (`Regular`, `Medium`, `SemiBold`, `Bold` in `res/font`) |
| **Local Database** | Room `2.6.1` (`SQLite` + Kotlin Coroutines `Flow` + KSP) |
| **Preferences** | Jetpack DataStore (`datastore-preferences 1.1.1`) |
| **Scheduling & Alerts** | `AlarmManager` (`RTC_WAKEUP` exact alarms), `BroadcastReceiver`, `MediaPlayer`, `Vibrator` |
| **Backup Format** | Kotlinx Serialization JSON (`kotlinx-serialization-json 1.7.3`) + Storage Access Framework |
| **Build & CI/CD** | Gradle `8.9` Kotlin DSL + GitHub Actions automated `.apk` build workflow |

---

## 3. Summary of Everything Implemented (Phases 1–5)

### Phase 1 — Project Scaffold & Automated CI/CD
* Initialized the complete native Android Kotlin + Jetpack Compose project structure (`settings.gradle.kts`, top-level `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, and `app/proguard-rules.pro`).
* Included the official SHA-256-verified **Gradle 8.9 Wrapper** (`gradlew` with Unix LF line endings, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`) alongside `.gitignore` and `.gitattributes`.
* Configured `AndroidManifest.xml` with all 8 required permissions (`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `VIBRATE`, `USE_FULL_SCREEN_INTENT`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) and custom minimalist vector adaptive launcher icons.
* Added `.github/workflows/build-apk.yml` to compile `./gradlew assembleDebug` automatically on GitHub Actions (`ubuntu-latest`, Temurin JDK 17) and publish `Remi-App-APK` as a downloadable artifact.

### Phase 2 — Room Database, DataStore & Pastel Design System
* **Room Database (`com.remi.app.data`):**
  * `ReminderEntity.kt` — Defines the `reminders` table (`id`, `title`, `triggerTimeMillis`, `colorHex`, `urgencyMode`, `repeatRule`, `isCompleted`, `completedAtMillis`, `createdAtMillis`), plus `UrgencyMode` and `RepeatRule` (supporting `Once`, `Daily`, `Weekly`, `Monthly`, and `Custom Interval` calendar-aware next-trigger calculation).
  * `ReminderDao.kt` — Reactive `Flow` streams for active and completed lists, snapshot queries for boot rescheduling and JSON backup, and `suspend` mutations for create, update, complete, restore, snooze, and clear-all.
  * `RemiDatabase.kt` — Thread-safe Room singleton (`remi_database`).
* **Preferences DataStore (`PreferencesManager.kt`):**
  * Reactive persistence for `AppThemeMode` (`System`, `Light`, `Dark`), customizable notification snooze buttons (`Preset 1` default `15 min`, `Preset 2` default `1 hour`), and `Persistent` nagging interval (`5m`, `10m`, `15m`, `30m`).
* **Light/Dark Theme & Pastel Palette (`com.remi.app.ui.theme`):**
  * `Color.kt` — Exact Light & Dark surface/neutral tokens (`#F6F6F8` / `#0F0F12` canvas, `#FFFFFF` / `#1A1A1F` cards, `#111114` / `#F5F5F7` primary text & nav pills) and all 6 selectable task palettes (`Lavender Purple`, `Blossom Pink`, `Mint Teal`, `Leaf Green`, `Warm Amber`, `Coral Red`) with Light & Dark pastel pill backgrounds.
  * `Type.kt` & `Theme.kt` — Bundled `Plus Jakarta Sans` font family, semantic typography styles (`28sp` Bold tight screen titles, `18sp` SemiBold card titles, `12sp` status & pill badges), `24.dp`/`20.dp`/`50%` shapes, and adaptive system bar styling.

### Phase 3 — Minimalist Core UI & Smooth Compose Animations
* **`HomeScreen.kt` & `ReminderCard.kt`:**
  * Displays active reminders sorted chronologically with live-updating relative countdowns (`"In 45 mins"`, `"Tomorrow"`, `"Time is up"`, `"Overdue by 10m"` in subtle coral), pastel date/time pills, recurring indicator badge, and a `52.dp` (`3.5.dp` stroke) accent ring button that triggers haptic feedback and a smooth fade-out completion animation.
* **`FloatingNavBar.kt`:**
  * Centered floating pill bar with animated active pill expansion (`Reminders` & `Completed` tabs) paired with a separate `56.dp` solid circular `+` FAB.
* **`QuickAddSheet.kt`:**
  * Under-5-second `ModalBottomSheet` for creating, editing, and restoring tasks—featuring an auto-focused title field, quick schedule chips (`+15 min`, `+1 hour`, `Tonight (8 PM)`, `Tomorrow (9 AM)`, `Custom Date/Time` with Material 3 `DatePickerDialog` & `TimePicker`), 6-dot accent picker, 3-pill urgency selector, repeat/custom interval picker, and full-width accent-colored pill save button.
* **`CompletedScreen.kt`:**
  * Compact `20.dp` rounded cards with formatted completion timestamps (`"At 4:38 PM, Sat, May 2, 2026"`), `"Clear all"` outlined pill action, swipe-left-to-delete (`SwipeToDismissBox`), and tap-to-restore/reschedule.
* **`SettingsScreen.kt`, `RemiViewModel.kt` & `MainActivity.kt`:**
  * Connects Room + DataStore state flows with animated horizontal/vertical screen transitions, back-press handling, runtime notification permission prompting, and pill-shaped snackbars.

### Phase 4 — Notification & Alarm Engine
* **`AlarmScheduler.kt`:** Wrapper around `AlarmManager.setExactAndAllowWhileIdle()` handling primary triggers, persistent nagging follow-up scheduling, cancellation, and batch reboot/restore rescheduling.
* **`NotificationHelper.kt` & `ic_stat_remi_bell.xml`:** Manages `Gentle`, `Persistent`, and `Alarm` notification channels and constructs actionable notifications with `✓ Done`, `+15m` (Preset 1), and `+1h` (Preset 2) broadcast actions.
* **`AlarmReceiver.kt`:** Background `BroadcastReceiver` (`goAsync()` + safety partial `WakeLock`) executing trigger dispatch, persistent re-ping scheduling, inline completion (with automatic recurring advancement), and inline snoozing.
* **`AlarmActivity.kt` & `AlarmAlertController.kt`:** Lock-screen wake-up Compose UI (`setShowWhenLocked(true)`, `setTurnScreenOn(true)`) with pulsing concentric rings, continuous `USAGE_ALARM` audio playback, strong waveform vibration, and **Complete** / **Snooze** buttons.
* **`BootReceiver.kt`:** Listens for `BOOT_COMPLETED`, `QUICKBOOT_POWERON`, app updates, and clock/timezone changes to reschedule all active reminders automatically.

### Phase 5 — Settings Reliability Check & JSON Backup/Restore
* **`ReliabilityHelper.kt` & Settings Reliability Check:** Live `ON_RESUME`-refreshed Green/Red status badges in `SettingsScreen` for **Notification Permission**, **Exact Alarm Permission**, and **Battery Optimization Disabled**, launching the corresponding Android system permission/exemption screens on tap.
* **`BackupManager.kt`:** Pretty-printed `.json` export and idempotent `.json` import via Android's Storage Access Framework (`CreateDocument` / `OpenDocument`), automatically scheduling active restored reminders with `AlarmManager`.
* **Unit Tests (`ExampleUnitTest.kt`):** Verifies accent palette hex resolution, urgency/repeat rule calculation, snooze/relative timestamp formatting, reliability state logic, and JSON backup round-trip serialization.

---

## 4. Project Folder Structure

```text
RemiApp/
├── .github/workflows/
│   └── build-apk.yml                     # Automated GitHub Actions Debug APK pipeline
├── app/
│   ├── build.gradle.kts                  # App module Gradle configuration (SDK 29–35, Compose, Room, KSP)
│   ├── proguard-rules.pro                # Room & Kotlinx Serialization keep rules
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml       # Permissions, MainActivity, AlarmActivity, Receivers
│       │   ├── java/com/remi/app/
│       │   │   ├── MainActivity.kt       # Root Compose host, navigation & permission launcher
│       │   │   ├── AlarmActivity.kt      # Full-screen lock-screen wake-up alarm UI
│       │   │   ├── data/
│       │   │   │   ├── ReminderEntity.kt     # Room entity + UrgencyMode & RepeatRule
│       │   │   │   ├── ReminderDao.kt        # Room DAO queries & suspend mutations
│       │   │   │   ├── RemiDatabase.kt       # Room database singleton
│       │   │   │   ├── PreferencesManager.kt # DataStore for Theme, Snooze & Nag interval
│       │   │   │   └── BackupManager.kt      # Local .json export & import manager
│       │   │   ├── alarm/
│       │   │   │   ├── AlarmScheduler.kt       # Exact AlarmManager wrapper
│       │   │   │   ├── AlarmReceiver.kt        # Trigger, Nag, Done & Snooze BroadcastReceiver
│       │   │   │   ├── AlarmAlertController.kt # Continuous alarm audio & vibration controller
│       │   │   │   ├── BootReceiver.kt         # Reboot & time-change alarm rescheduler
│       │   │   │   ├── NotificationHelper.kt   # Channels & Gentle/Persistent/Alarm builders
│       │   │   │   └── ReliabilityHelper.kt    # Live permission & battery optimization checks
│       │   │   └── ui/
│       │   │       ├── RemiViewModel.kt        # UI state holder & coordinator
│       │   │       ├── theme/                  # Color.kt, Type.kt, Theme.kt
│       │   │       ├── components/             # ReminderCard.kt, FloatingNavBar.kt, QuickAddSheet.kt
│       │   │       └── screens/                # HomeScreen.kt, CompletedScreen.kt, SettingsScreen.kt
│       │   └── res/                      # Plus Jakarta Sans fonts, vector icons, themes & XML rules
│       ├── test/                         # JVM unit tests (ExampleUnitTest.kt)
│       └── androidTest/                  # Instrumented test scaffold
├── gradle/
│   ├── libs.versions.toml                # Centralized Gradle Version Catalog
│   └── wrapper/                          # Official Gradle 8.9 wrapper JAR & properties
├── build.gradle.kts                      # Root Gradle plugin configuration
├── settings.gradle.kts                   # Repository & module settings
├── gradle.properties                     # JVM, AndroidX & KSP settings
├── gradlew / gradlew.bat                 # POSIX & Windows Gradle wrapper scripts
├── remi_android_app_specification.md     # Original master product & architecture specification
└── README.md                             # Project overview & implementation summary
```

---

## 5. How to Build & Download the `.apk` (via GitHub Actions)

No local Android Studio installation is required:

1. Initialize Git and push this folder to the `main` branch of a GitHub repository:
   ```bash
   git init
   git branch -M main
   git add .
   git commit -m "Complete Remi Android app (Phases 1-5)"
   git remote add origin https://github.com/<your-username>/<your-repo>.git
   git push -u origin main
   ```
2. Open your repository on GitHub and click the **Actions** tab.
3. Select the **Build Remi Android APK** workflow run.
4. Once completed, download **`Remi-App-APK`** (`app-debug.apk`) from the **Artifacts** section and install it on your Android device.
