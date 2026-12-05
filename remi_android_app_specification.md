# Remi — Minimalist, Un-Ignorable Android Reminder App

> **Master Specification & Architecture Guide for Google Antigravity**
> **Target Platform:** Android (Native `.apk`, Android 10+ / API 29–35)
> **Tech Stack:** Kotlin, Jetpack Compose, Material 3, Room Database, AlarmManager
> **Build Pipeline:** Automated `.apk` generation via GitHub Actions

---

## 1. Product Vision & Core Philosophy

**Remi** is a free, offline-first, ultra-minimalist Android reminder app. It combines a calm, pastel-accented, clutter-free UI with a **ruthlessly effective notification engine**.

### Why Build This?
* **Zero Paywalls:** Unlimited reminders, custom recurring schedules, all color themes, and advanced alert modes—100% free.
* **No Useless Notifications:** Standard Android notifications are too easy to swipe away and forget. Remi introduces **3 Urgency Tiers** (Gentle, Sticky/Nagging, and Full-Screen Alarm) plus instant inline snooze/complete actions.
* **Built for Real Android Devices:** Engineered with `AlarmManager` exact alarms, reboot persistence, and a built-in Battery Optimization check (crucial for Xiaomi/MIUI/HyperOS, Samsung, and Oppo devices that aggressively kill background apps).

---

## 2. Visual Design System & UI Specification

The UI follows a soft, modern, minimalist card-based aesthetic with generous whitespace, pill-shaped badges, and distinct pastel color coding per reminder.

### 2.1 Color Palette

#### Surfaces & Neutrals
| Token | Light Mode | Dark Mode | Usage |
| :--- | :--- | :--- | :--- |
| `Background` | `#F6F6F8` | `#0F0F12` | Main screen canvas |
| `SurfaceCard` | `#FFFFFF` | `#1A1A1F` | Reminder cards, settings rows |
| `TextPrimary` | `#111114` | `#F5F5F7` | Headers, reminder titles |
| `TextSecondary` | `#7A7A85` | `#9A9AA6` | Timestamps, status labels |
| `NavPillBg` | `#111114` | `#F5F5F7` | Active bottom nav pill & FAB |
| `NavPillText` | `#FFFFFF` | `#111114` | Icon/text inside active pill & FAB |

#### Reminder Accent Colors (User-Selectable per Task)
Each reminder has a **Vibrant Ring/Icon Color** and a **Soft Pastel Pill Background**:
1. **Lavender Purple:** Accent `#7C4DFF` | Pill Bg `#EDE7F6` (Dark: `#2A1F4D`)
2. **Blossom Pink:** Accent `#E040FB` | Pill Bg `#FCE4EC` (Dark: `#4A1A3D`)
3. **Mint Teal:** Accent `#26C6DA` | Pill Bg `#E0F7FA` (Dark: `#153A42`)
4. **Leaf Green:** Accent `#43A047` | Pill Bg `#E8F5E9` (Dark: `#1B3B20`)
5. **Warm Amber:** Accent `#FFB300` | Pill Bg `#FFF8E1` (Dark: `#423315`)
6. **Coral Red (Urgent):** Accent `#FF5252` | Pill Bg `#FFEBEE` (Dark: `#4A1C1C`)

### 2.2 Typography & Shapes
* **Font Family:** Clean geometric sans-serif (`Plus Jakarta Sans` or `Inter` bundled in `res/font`, falling back to system sans-serif).
* **Screen Title:** `28sp`, Bold, tight letter-spacing (`-0.5sp`).
* **Card Title:** `18sp`, SemiBold, max 2 lines with ellipsis.
* **Status Label:** `12sp`, Medium (e.g., `"In 2h 15m"` or `"Overdue by 10m"` in subtle coral).
* **Pill Badges:** `12sp`, SemiBold, `RoundedCornerShape(50)`.
* **Cards:** `RoundedCornerShape(24.dp)`, `0.dp` border, very subtle shadow (`elevation = 2.dp` in light mode).

### 2.3 Screen Layouts

#### A. Active Reminders Screen (Home)
* **Top Bar:** Left-aligned `"Reminders"` title; right-aligned Settings gear icon button.
* **List of Cards:** Vertical `LazyColumn` with `12.dp` spacing and bottom padding so the last card scrolls cleanly above the floating nav bar.
* **Reminder Card Anatomy:**
  * **Left Column:**
    * Top: Dynamic status text (`"In 45 mins"`, `"Tomorrow"`, or `"Time is up"`).
    * Middle: Bold reminder title.
    * Bottom: Row of two pastel pill badges: `[ Tue, Oct 20 ]` `[ 9:57 PM ]` + optional tiny repeat icon if recurring.
  * **Right Side:**
    * Large `52.dp` circular progress/ring button (`3.5.dp` stroke width in the card's Accent Color) with a Bell icon (or Alarm/Repeat icon) in the center.
    * **Interaction:** Tapping the ring marks the reminder as **Completed** (with haptic feedback + smooth fade-out). Tapping the card body opens the **Edit Bottom Sheet**.
* **Floating Bottom Navigation:**
  * Centered floating white pill container (`RoundedCornerShape(50)`, soft shadow) holding two tabs:
    * **Reminders** (Bell icon + label when active inside black pill)
    * **Completed** (Check-circle icon + label when active inside black pill)
  * **Floating Action Button (FAB):** Separate `56.dp` solid black circle (`+` icon) positioned to the right of the floating nav pill.

#### B. Quick-Add / Edit Bottom Sheet
Triggered by tapping `+` or an existing card. Designed for **under-5-second input**:
1. **Title Input:** Auto-focused clean text field (`"What do you need to remember?"`).
2. **Quick Time Chips:** Horizontal scrollable row for instant scheduling:
   * `+15 min` | `+1 hour` | `Tonight (8 PM)` | `Tomorrow (9 AM)` | `Custom Date/Time`
3. **Color Picker Row:** 6 circular color dots (tap to select accent color).
4. **Urgency Mode Selector (3 Pills):**
   * `Gentle` (Standard notification)
   * `Persistent` (Sticky + Nags every 10m until done)
   * `Alarm` (Full-screen wake-up alert)
5. **Repeat Selector:** `Once`, `Daily`, `Weekly`, `Monthly`, `Custom Interval`.
6. **Save Button:** Full-width pill button in the selected accent color.

#### C. Completed Tasks Screen
* **Top Bar:** `"Completed"` title + `"Clear all"` outlined pill button + Settings icon.
* **Card Anatomy:** Compact white rounded cards (`RoundedCornerShape(20.dp)`):
  * Left: Colored Bell or Star icon.
  * Right: Gray timestamp (`"At 4:38 PM, Sat, May 2, 2026"`) above the bold task title.
  * **Interaction:** Swipe left to delete, or tap to **Restore / Reschedule**.

#### D. Settings Screen
Clean grouped white card rows:
* **Theme:** Dropdown (`System`, `Light`, `Dark`).
* **Default Snooze Options:** Customize the 2 quick-snooze buttons shown on notifications (default: `15 min` and `1 hour`).
* **Nagging Interval:** How often `Persistent` reminders re-ping (default: `10 min`, options: `5m`, `10m`, `15m`, `30m`).
* **Reliability Check (Critical for Android):**
  * Shows live green/red status badges for:
    1. `Notification Permission`
    2. `Exact Alarm Permission`
    3. `Battery Optimization Disabled` (tapping opens Android's battery settings for Remi so Xiaomi/Samsung won't kill alarms).
* **Backup & Restore:** Export/Import all reminders as a local `.json` file.

---

## 3. The "Un-Ignorable" Notification Engine

This is the core feature that makes Remi vastly better than standard reminder apps.

### 3.1 Three Urgency Modes
1. **Gentle Mode:**
   * High-importance `NotificationChannel` with sound & vibration.
   * Heads-up banner pops down at the top of the screen.
2. **Persistent / Nagging Mode (Default for Important Tasks):**
   * Sets `setOngoing(true)` so the user **cannot accidentally swipe it away**.
   * Automatically schedules a follow-up re-ping every `X` minutes (e.g., 10 mins) until the user taps **Done** or **Snooze**.
3. **Full-Screen Alarm Mode:**
   * Uses `setFullScreenIntent()` to wake the screen and display a clean, minimalist full-screen alert overlay (even on the lock screen) with an alarm sound, strong vibration pattern, and two big buttons: **Complete** and **Snooze**.

### 3.2 Actionable Notification Buttons
Every notification includes **3 direct action buttons** handled via a `BroadcastReceiver` (no need to open the app):
* **`✓ Done`**: Marks task complete in Room DB, cancels any nagging follow-ups, dismisses notification.
* **`+15m`**: Snoozes alarm by 15 minutes (or user's custom Preset 1).
* **`+1h`**: Snoozes alarm by 1 hour (or user's custom Preset 2).

### 3.3 Bulletproof Scheduling Architecture
* **Exact Timing:** Always use `AlarmManager.setExactAndAllowWhileIdle()` (never `WorkManager` for alarms, as `WorkManager` is delayed by Android Doze mode).
* **Reboot Persistence:** Register a `BootReceiver` listening for `android.intent.action.BOOT_COMPLETED` and `QUICKBOOT_POWERON`. When the phone restarts, query Room DB for all active future reminders and reschedule them with `AlarmManager`.

---

## 4. Technical Architecture & Project Structure

### 4.1 Required `AndroidManifest.xml` Permissions
```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />
<uses-permission android:name="android.permission.USE_EXACT_ALARM" />
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
<uses-permission android:name="android.permission.WAKE_LOCK" />
<uses-permission android:name="android.permission.VIBRATE" />
<uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />
<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
```

### 4.2 Data Model (Room Entity)
```kotlin
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val triggerTimeMillis: Long,
    val colorHex: String,          // e.g., "#7C4DFF"
    val urgencyMode: String,       // "GENTLE", "PERSISTENT", "ALARM"
    val repeatRule: String,        // "NONE", "DAILY", "WEEKLY", "MONTHLY"
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
```

### 4.3 Clean Folder Structure
```text
app/
├── src/main/
│   ├── AndroidManifest.xml
│   └── java/com/remi/app/
│       ├── MainActivity.kt
│       ├── AlarmActivity.kt              # Full-screen wake-up UI for Alarm Mode
│       ├── data/
│       │   ├── ReminderEntity.kt
│       │   ├── ReminderDao.kt
│       │   ├── RemiDatabase.kt
│       │   └── PreferencesManager.kt     # DataStore for Theme, Snooze, Nag interval
│       ├── alarm/
│       │   ├── AlarmScheduler.kt         # Wrapper for AlarmManager
│       │   ├── AlarmReceiver.kt          # Fires notifications & handles Done/Snooze actions
│       │   ├── BootReceiver.kt           # Reschedules alarms after phone reboot
│       │   └── NotificationHelper.kt     # Channels, Persistent & Full-Screen builders
│       └── ui/
│           ├── theme/                    # Color.kt, Theme.kt, Type.kt
│           ├── components/               # ReminderCard.kt, FloatingNavBar.kt, QuickAddSheet.kt
│           └── screens/                  # HomeScreen.kt, CompletedScreen.kt, SettingsScreen.kt
└── build.gradle.kts
```

---

## 5. Automated `.apk` Build Pipeline (GitHub Actions)

To avoid needing Android Studio locally, include `.github/workflows/build-apk.yml` in the repository. Every time code is pushed to `main`, GitHub will compile the project and provide a downloadable `.apk` file under the **Actions** tab.

```yaml
name: Build Remi Android APK

on:
  push:
    branches: [ "main" ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout code
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v3

      - name: Grant execute permission for gradlew
        run: chmod +x gradlew

      - name: Build Debug APK
        run: ./gradlew assembleDebug

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: Remi-App-APK
          path: app/build/outputs/apk/debug/app-debug.apk
```

---

## 6. Antigravity Implementation Roadmap

When building this project in Google Antigravity, execute in these exact phases to keep Gradle builds clean and error-free:

1. **Phase 1 — Project Scaffold & CI/CD:**
   * Initialize a clean Kotlin + Jetpack Compose + Material 3 Android project (Gradle Kotlin DSL, JDK 17, `compileSdk = 35`, `minSdk = 29`).
   * Include the Gradle Wrapper (`gradlew`, `gradle/wrapper/`) and `.github/workflows/build-apk.yml`.
2. **Phase 2 — Database & Theme:**
   * Implement Room Database (`ReminderEntity`, `ReminderDao`, `RemiDatabase`) and `PreferencesManager` (DataStore).
   * Implement the Light/Dark theme and exact pastel color palette tokens.
3. **Phase 3 — Core UI:**
   * Build `HomeScreen`, `CompletedScreen`, `SettingsScreen`, `FloatingNavBar`, and `QuickAddSheet` with smooth Compose animations.
4. **Phase 4 — Notification & Alarm Engine:**
   * Wire up `AlarmScheduler`, `AlarmReceiver` (with `Done`, `+15m`, `+1h` inline actions), `NotificationHelper` (Gentle, Persistent/Nagging, Full-Screen), `AlarmActivity`, and `BootReceiver`.
5. **Phase 5 — Polish & Reliability:**
   * Add the in-app Reliability Check in Settings (Notification permission, Exact Alarm permission, Battery Optimization prompt) and JSON backup/restore.