<p align="center">
  <img src="docs/assets/banner.jpg" alt="Qore Health banner" width="100%" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android_8.0%2B-5B32FF?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Design-Material_3_Expressive-7B4DFF?style=flat-square" alt="Material 3 Expressive" />
  <img src="https://img.shields.io/badge/Font-Roboto_Flex-2E1A6B?style=flat-square" alt="Roboto Flex" />
  <img src="https://img.shields.io/badge/Privacy-Offline_First-009B6B?style=flat-square" alt="Offline First" />
  <a href="https://github.com/1amkrs/qore-health/releases/latest">
    <img src="https://img.shields.io/github/v/release/1amkrs/qore-health?style=flat-square&color=5B32FF" alt="Latest Release" />
  </a>
</p>

<p align="center">
  <strong>Track. Understand. Improve.</strong><br />
  An open-source, privacy-first Android fitness companion built with Jetpack Compose and Material 3 Expressive.
</p>

<p align="center">
  <a href="https://github.com/1amkrs/qore-health/releases/latest">Download Latest APK</a> •
  <a href="CHANGELOG.md">Changelog</a> •
  <a href="docs/PROTOCOL_INVESTIGATION.md">BLE Protocol Notes</a>
</p>

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/onboarding-dark.png" alt="Onboarding screen" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/home-dark.png" alt="Home dashboard with round nav pill" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/nav-menu-dark.png" alt="Expandable right-side navigation pill menu" width="30%" />
</p>

<sub><em>Captured directly from the v0.4.0 Android build (dark theme). Stale demo-banner screenshots were removed; Light Mode, Activity, and live Workout Mode captures are coming next.</em></sub>

---

## Features

### Live Workout Mode (`v0.4.0`)
- **Full-screen live tracker**: Expanded **Roboto Flex** titles, oversized tabular timer, optional 3-2-1 countdown (skippable), screen-lock toggle, manual laps, and morphing **Pause / Resume** plus **Hold to Finish** controls.
- **Outdoor GPS route tracking (no map SDKs)**: Uses Android's built-in `LocationManager` with accuracy, drift, and teleport filtering, rolling and average pace, automatic 1 km splits, and a pure Compose `Canvas` route polyline preview on the summary and history detail sheets.
- **Phone step counter & foreground service**: Optional hardware `TYPE_STEP_COUNTER` delta tracking (never double-counted with Health Connect), ongoing notification with **Pause / Resume** and **Finish** actions, and Android 14+ safe foreground permission handling.
- **Crash-safe recovery & mini-pill**: Active drafts persist locally across process restarts. Minimizing a running workout reveals a compact floating mini-pill between bottom corner controls while you browse other tabs.
- **Honest summary & history details**: Shows only metrics actually captured, leaves calories as optional manual input (zero guesses), guards against double-saves, stores splits and routes in SQLDelight `workout_detail`, and opens a detail sheet when tapping any workout row.

### Navigation & Design System
- **Expandable round pill navbar**: Compact bottom-right round trigger button showing the active section icon that expands smoothly into a floating stack listing **Home**, **Activity**, **Sleep**, **Device**, and **Settings** (dismisses on outside tap, Back, or selection).
- **Material 3 Expressive**: Android 12+ wallpaper-matched Dynamic Colour (luminance-guarded Light and Dark modes), layered tonal containers, scalloped hero badges, wavy progress indicators, calm motion tokens, and 100% **Roboto Flex** typography with expanded titles.
- **M3 Expressive toasts & onboarding**: Floating tonal pill notifications with scalloped badges, plus a 4-page onboarding flow covering privacy, name, step goal, and sleep target.

### Health Tracking & Insights
- **Home**: Daily step centerpiece with wavy progress ring, heart rate, distance, active/total calories, sleep summary, weekly bar chart, wellness highlights, and subtle streak badges.
- **Activity & manual logging**: Day, week, and month views, fixed 2-hour buckets, range-aware distance/calories/active time, daily goal progress with personal best, workout history, and a bottom-left `+` FAB to start a live workout or log past workouts and steps (`DataSource.MANUAL`).
- **Sleep**: Total sleep duration, start and wake times, merged real stage breakdowns (Deep, Light, REM, Awake) only when reported by your source, sleep score (when reported), and trends.
- **Heart Health**: Heart rate curve, resting/min/avg/max HR, HRV, SpO2, and stress summaries (informational wellness tracking only, never medical diagnoses).
- **Streaks & Personal Best**: Grace-day consecutive step and sleep goal streaks shown quietly as compact pills when `>= 2` days.

### Widgets, Reminders & Updates
- **Home Screen Widget**: Native 4x2 Material 3 Expressive widget displaying today's steps, progress bar, heart rate, and last night's sleep with Android 12+ dynamic light/dark colours.
- **Daily Reminders**: Optional, off-by-default morning sleep check-in and evening step check-in scheduled via `WorkManager` with simple time presets and quiet Android 13+ notification permission handling.
- **Inbuilt APK Updater**: Checks GitHub Releases on demand, downloads the APK directly inside the app with live progress, and launches Android's native installer without opening an external browser.

### On-Device Google Health Connect Sync
- **Serialized atomic sync**: `Mutex`-protected, single-transaction DB swaps keep screens flicker-free during sync.
- **Health Connect Manager sheet**: Live sync stage readout, granular permission status chips, **Grant missing**, and system settings shortcut.
- **Source app picker & unit safety**: Discovers contributing apps with real Android labels, lets you pin one source or auto-deduplicate across all apps, offers **Auto / Active / Total** calories mode and **7d / 14d / 30d** sync windows, and auto-corrects third-party `kcal`/`cal`, `km`/`m`, SpO2 fraction, and HRV second unit mistakes.
- **Clean sleep & heart curves**: Ignores `< 20 min` glitch sleep fragments when a real night exists, merges overlapping stage intervals, and downsamples dense HR streams into 1-minute averages.

### Universal Bluetooth LE Support
- Real Android BLE scanning (`BluetoothLeScanner`) and GATT inspection (`BluetoothGatt`) with battery and device info reading (`0x2A19` / `0x2A26`).
- Brand-neutral before connecting so it works with supported wearables without hardcoding vendor names.

---

## Privacy & Honesty Principles

- **No account or cloud required**: All records stay locally on your phone in an offline-first SQLDelight database. Android cloud backup is disabled (`allowBackup="false"`).
- **No analytics or background pings**: Network access is used strictly when you tap **Check for updates**.
- **Full data ownership**: Export your history as **JSON** or **CSV**, or delete everything permanently in one tap.
- **No fake data or fake connections**: Empty states stay honest until real device, Health Connect, or manual workout data exists.

---

## Architecture

Qore Health is structured around clean, **KMP-ready pure-Kotlin core modules**:

```text
qore-health/
├── core/
│   ├── domain/       # Pure Kotlin models, workout/health math, insight & version logic + unit tests
│   ├── protocol/     # Pure Kotlin BLE transport interface, raw GATT capture & decoder + unit tests
│   └── data/         # SQLDelight schema (v2 migration), offline-first repo, CSV/JSON export + unit tests
├── androidApp/       # Jetpack Compose Material 3 Expressive Android app
│   ├── ble/          # Real BluetoothLeScanner & BluetoothGatt inspector
│   ├── data/         # Health Connect sync bridge, WorkManager reminders, inbuilt updater, prefs
│   ├── di/           # Koin dependency injection
│   ├── widget/       # Native 4x2 RemoteViews home screen widget
│   ├── workout/      # LiveWorkoutController & WorkoutTrackingService foreground service
│   └── ui/           # Roboto Flex theme, M3E components, motion tokens, ViewModel, screens
├── docs/
│   ├── assets/       # README banner
│   ├── screenshots/  # Live app screenshots
│   └── PROTOCOL_INVESTIGATION.md
└── tools/ble_probe/  # Read-only Python BLE scanner & Android btsnoop_hci.log parser
```

---

## Tech Stack

- **Kotlin** & **Jetpack Compose** (Material 3 Expressive)
- **Roboto Flex** variable font (bundled offline, zero Play Services dependency)
- **SQLDelight** local database (`v2` schema with migration) + Kotlin Coroutines & Flow
- **Koin** dependency injection & **WorkManager**
- **Android BLE** (`BluetoothLeScanner` / `BluetoothGatt`) & **LocationManager** / hardware step counter
- **Android Health Connect** (`androidx.health.connect:connect-client:1.1.0`)
- **Clean Architecture + MVVM**

---

## Building From Source

### Prerequisites
- Android Studio (Ladybug or newer) with JDK 17+
- Android SDK Platform 36 and Build-Tools 36

### Build & Run Tests

```powershell
# Run core unit tests (26 tests) and assemble debug APK
.\gradlew.bat :core:domain:test :core:protocol:test :core:data:test :androidApp:assembleDebug
```

The built APK is output to:

```text
androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

You can also grab the latest prebuilt APK directly from [Releases](https://github.com/1amkrs/qore-health/releases/latest).

---

## Protocol Investigation

If you own a **Pebble Qore (`PFB94`)** or another wearable and want to help verify its Bluetooth protocol, see [docs/PROTOCOL_INVESTIGATION.md](docs/PROTOCOL_INVESTIGATION.md) and [tools/ble_probe/README.md](tools/ble_probe/README.md) for safe, read-only capture tools.

---

## Contributing

Issues, protocol findings, device compatibility reports, and pull requests are welcome. Please keep user-facing copy clear and free of unnecessary jargon, and never introduce fabricated sensor data or fake device states.
