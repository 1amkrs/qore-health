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
  <img src="docs/screenshots/home-dark.png" alt="Home dashboard (dark mode)" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/home-light.png" alt="Home dashboard (light mode)" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/activity-light.png" alt="Activity screen (light mode)" width="30%" />
</p>

<sub><em>Visual preview captures from earlier builds. Light Mode, expanded Roboto Flex titles, floating pill navbar, M3 Expressive toasts, and removal of sample banners reflect the latest release.</em></sub>

---

## Features

- **Material 3 Expressive Design**: Dynamic wallpaper-matched colours (with luminance-guarded Light and Dark modes), layered tonal cards, scalloped hero badges, and 100% **Roboto Flex** variable typography with expanded display titles.
- **Calm, Subtle Motion**: Smooth cross-fades, gently damped press feedback, and restrained animations that stay out of your way.
- **Five Core Sections**:
  - **Home**: Daily step centerpiece with wavy progress ring, heart rate, distance, calories, sleep summary, weekly bar chart, and wellness highlights.
  - **Activity**: Day, week, and month views, hourly step breakdown, distance, calories, active time, daily goal progress, and workout history.
  - **Sleep**: Total sleep duration, start and wake times, real stage breakdown (when reported by your device or Health Connect), and trends.
  - **Device**: Real Android Bluetooth Low Energy (BLE) scanning, device pairing, battery and device details, and raw GATT inspection. Works with any supported health band, watch, or ring without hardcoding brand names before connecting.
  - **Settings & Heart Health**: Heart rate range, resting HR, HRV, SpO2, stress summaries, profile & goal sliders, theme picker, backups, and updates.
- **On-Device Health Connect Sync**: Optional local sync with Google Health Connect (no login or cloud account required) to pull steps, distance, calories, workouts, heart rate, resting HR, SpO2, HRV, and sleep from apps like Google Fit, Fitbit, and Samsung Health.
- **Inbuilt In-App Updater**: Check GitHub Releases on demand, download the APK directly inside the app with live progress, and launch Android's native installer without leaving for an external browser.
- **Material 3 Expressive Toasts**: Floating tonal pill notifications with scalloped tone badges, auto-dismiss, and tap-to-dismiss.
- **4-Page Onboarding**: Friendly setup flow for privacy expectations, name, step goal, and sleep target.

---

## Privacy & Honesty Principles

- **No account or cloud required**: All health records stay locally on your phone in an offline-first SQLDelight database. Android cloud backup is disabled (`allowBackup="false"`).
- **No analytics or background pings**: Network access is used strictly when you tap **Check for updates**.
- **Full data ownership**: Export your history as **JSON** or **CSV**, or delete everything permanently in one tap.
- **No fake data or fake connections**: Empty states stay honest until real device or Health Connect data is synced. Readings are for everyday wellness only and never presented as medical diagnoses. Sleep scores and stage breakdowns appear only when reported by the source.

---

## Architecture

Qore Health is structured around clean, **KMP-ready pure-Kotlin core modules**:

```text
qore-health/
├── core/
│   ├── domain/       # Pure Kotlin models, repository contracts, insight & version logic + unit tests
│   ├── protocol/     # Pure Kotlin BLE transport interface, raw GATT capture & decoder + unit tests
│   └── data/         # SQLDelight schema, offline-first repository, CSV/JSON export + unit tests
├── androidApp/       # Jetpack Compose Material 3 Expressive Android app
│   ├── ble/          # Real BluetoothLeScanner & BluetoothGatt inspector
│   ├── data/         # Health Connect sync bridge, inbuilt APK updater, local prefs, share helper
│   ├── di/           # Koin dependency injection
│   └── ui/           # Theme (Roboto Flex), M3E components, motion tokens, ViewModel, screens
├── docs/
│   ├── assets/       # README banner
│   ├── screenshots/  # App screenshots
│   └── PROTOCOL_INVESTIGATION.md
└── tools/ble_probe/  # Read-only Python BLE scanner & Android btsnoop_hci.log parser
```

---

## Tech Stack

- **Kotlin** & **Jetpack Compose** (Material 3 Expressive)
- **Roboto Flex** variable font (bundled offline, zero Play Services dependency)
- **SQLDelight** local database + Kotlin Coroutines & Flow
- **Koin** dependency injection
- **Android BLE** (`BluetoothLeScanner` / `BluetoothGatt`)
- **Android Health Connect** (`androidx.health.connect:connect-client:1.1.0`)
- **Clean Architecture + MVVM**

---

## Building From Source

### Prerequisites
- Android Studio (Ladybug or newer) with JDK 17+
- Android SDK Platform 36 and Build-Tools 36

### Build & Run Tests

```powershell
# Run core unit tests and assemble debug APK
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
