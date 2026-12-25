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
  An open-source, privacy-first Android fitness and strength companion built with Jetpack Compose and Material 3 Expressive.
</p>

<p align="center">
  <a href="https://github.com/1amkrs/qore-health/releases/latest">Download Latest APK</a> •
  <a href="CHANGELOG.md">Changelog</a> •
  <a href="CREDITS.md">Credits</a> •
  <a href="docs/PROTOCOL_INVESTIGATION.md">BLE Protocol Notes</a>
</p>

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/onboarding-dark.png" alt="Onboarding screen" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/home-dark.png" alt="Home dashboard with round nav pill" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/nav-menu-dark.png" alt="Expandable 6-item navigation pill menu" width="30%" />
</p>

<p align="center">
  <img src="docs/screenshots/workouts-train-dark.png" alt="Workouts Train tab and muscle map" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/workouts-routines-dark.png" alt="Workouts Routines and weekly planner" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/workouts-exercises-dark.png" alt="932 offline exercises library" width="30%" />
</p>

<p align="center">
  <img src="docs/screenshots/gym-session-rest-dark.png" alt="Live strength session with wavy rest timer" width="30%" />
</p>

<sub><em>Captured directly from the v0.6.0 Android build on Pixel 10 Pro (dark theme).</em></sub>

---

## Features

### Standalone Workouts Hub (`v0.6.0`)
- **932 offline exercises**: Bundles public-domain `yuhonas/free-exercise-db` (Unlicense, credited in [CREDITS.md](CREDITS.md)) merged with enriched starter templates, complete with multi-step form instructions, muscle groups, equipment types, difficulty levels (`Beginner`, `Intermediate`, `Expert`), search, favourites, and custom exercise creation.
- **Interactive Muscle Map (`Select` & `Trained 7d`)**: Original geometric Compose front/back body map for building balanced muscle-focus sessions or viewing completed working-set heat load from the last 7 days.
- **Live Strength Session (`GymSessionScreen`)**: Monotonic timer, exercise strip, same-muscle Swap modal, `kg`/`lb` toggle (canonical `kg` storage), tap-to-type numeric entry, visual per-side barbell **Plate Calculator**, **6 set types** (`Working`, `Warm-up`, `Drop`, `Failure`, `Rest-Pause`, `Cluster`), optional **RPE** cycling (`6`..`10`), **Superset pairing**, and live Epley 1RM PR detection.
- **True Background Rest Timer (`AlarmManager`)**: Wavy M3 Expressive countdown (`-15s`, `+15s`, `60s`, `90s`, `120s`, `180s`, `Skip`) backed by `setAndAllowWhileIdle` alarms so sound and vibration still alert you when your phone is locked.
- **Routine Editor & Rotation Mode**: Edit existing routines, reorder exercises up/down, customize sets/reps/rest seconds per exercise, and toggle between **Fixed week** (`Mon`..`Sun`) and automatic **Rotation**.
- **Progression Hints, Strength Curve & Equipment Places**: Deterministic **Next target** hints, pure-Compose **Est. 1RM Strength Curve** chart, full per-exercise history, 10-week consistency heatmap, and **Places** filter (`All kit`, `Gym`, `Home DB`, `Bodyweight`).
- **Live Cardio & GPS Workout Mode**: Full-screen timer, optional 3-2-1 countdown, `LocationManager` GPS route tracking (zero map SDKs), rolling/average pace, auto 1 km splits, hardware `TYPE_STEP_COUNTER` deltas, screen lock, hold-to-finish, ongoing foreground notification controls, and Compose `Canvas` route polyline previews.

### Navigation, Onboarding & Design System
- **Expandable 6-item round pill navbar**: Compact bottom-right round trigger button expanding cleanly into a floating stack listing **Home**, **Activity**, **Workouts**, **Sleep**, **Device**, and **Settings**.
- **Material 3 Expressive**: Android 12+ wallpaper-matched Dynamic Colour (luminance-guarded Light and Dark modes), layered tonal containers, scalloped badges, wavy progress indicators, calm motion tokens, and 100% **Roboto Flex** typography with expanded titles.
- **One-time tutorial toasts & 4-page onboarding**: Concise, dismissible M3 Expressive first-visit tips across all core screens (reset when replaying onboarding).

### Daily Health, Widgets & Sync
- **Home, Activity, Sleep & Heart Health**: Step centerpiece with wavy progress ring, 2-hour step buckets, bottom-left `+` FAB on Activity for manual workouts/steps (`DataSource.MANUAL`), real sleep stage breakdowns (only when reported), heart rate/HRV/SpO2/stress summaries (wellness info only, never medical diagnoses), and grace-day streaks with personal bests.
- **On-Device Google Health Connect Sync**: `Mutex`-serialized atomic DB swaps, source app picker with real Android labels, **Auto / Active / Total** calories mode, `7d`/`14d`/`30d` window, automatic unit guards (`kcal`/`cal`, `km`/`m`, SpO2, HRV), merged sleep stages, and 1-minute HR downsampling.
- **Home Screen Widget & Optional Daily Reminders**: Native 4x2 M3 Expressive widget with Android 12+ dynamic colours, plus optional off-by-default morning sleep and evening step check-ins via `WorkManager`.
- **Universal BLE & Inbuilt APK Updater**: Real Android BLE scanning and GATT inspection (`0x2A19` / `0x2A26`, brand-neutral before connect), plus direct in-app GitHub Releases APK downloads and native install.

---

## Privacy & Data Ownership

- **No account or cloud required**: All records stay locally on your phone in an offline-first SQLDelight database (`v3` schema with migrations). Android cloud backup is disabled (`allowBackup="false"`).
- **No analytics or background pings**: Network access is used strictly when you tap **Check for updates**.
- **Complete export & wipe**: Export everything (including full `gymSessions` and `gym_set` rows with weight, reps, set type, RPE, and PR flags) as **JSON** or **CSV**, or delete all data in one tap.

---

## Architecture

```text
qore-health/
├── core/
│   ├── domain/       # Pure Kotlin models, workout/gym/health math, insight & version logic + unit tests
│   ├── protocol/     # Pure Kotlin BLE transport interface, raw GATT capture & decoder + unit tests
│   └── data/         # SQLDelight schema (v3 migrations), offline-first repos, CSV/JSON export + unit tests
├── androidApp/       # Jetpack Compose Material 3 Expressive Android app
│   ├── assets/       # 897-exercise public-domain JSON library (loaded offline)
│   ├── ble/          # Real BluetoothLeScanner & BluetoothGatt inspector
│   ├── data/         # Health Connect sync bridge, WorkManager reminders, inbuilt updater, prefs
│   ├── di/           # Koin dependency injection
│   ├── widget/       # Native 4x2 RemoteViews home screen widget
│   ├── workout/      # LiveWorkoutController, LiveGymController, WorkoutTrackingService, RestTimerReceiver
│   └── ui/           # Roboto Flex theme, M3E components, MuscleMapCanvas, StrengthCurveCanvas, screens
├── docs/
│   ├── assets/       # README banner
│   ├── screenshots/  # Live v0.6.0 screenshots
│   └── PROTOCOL_INVESTIGATION.md
└── tools/ble_probe/  # Read-only Python BLE scanner & Android btsnoop_hci.log parser
```

---

## Building From Source

```powershell
# Run core unit tests (33 tests) and assemble debug APK
.\gradlew.bat :core:domain:test :core:protocol:test :core:data:test :androidApp:assembleDebug
```

Output APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`

Prebuilt APKs are published under [Releases](https://github.com/1amkrs/qore-health/releases/latest).

---

## Contributing

Issues, protocol findings, device compatibility reports, and pull requests are welcome. Please keep copy clear and free of unnecessary jargon, and never introduce fabricated sensor data or fake device states.
