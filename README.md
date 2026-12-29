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
  <img src="docs/screenshots/device-dark.png" alt="Device screen with adapter capabilities" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/heart-dark.png" alt="Heart Health trends" width="30%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/tools-dark.png" alt="Workout Tools hub" width="30%" />
</p>

<sub><em>Live dark-mode captures from the v0.7.6 OnePlus 6T build alongside v0.6.0 Workouts library previews.</em></sub>

---

## Features

### Standalone Workouts & Tools (`v0.7.10`)
- **Expressive Body Composition Redesign & Segal (1988) BIA Engine (`v0.7.10`)**: Switched impedance-based body fat estimation to the peer-reviewed four-equation Segal et al. (1988) model with smooth 5% transition blending (`17.45%` vs Dr Trust `17.74%` reference on `SSW526` `532 Ω`, eliminating the previous `+7.8%` overestimate) and ignored stale `"BIA from ..."` derived entries. Rebuilt **Body** to match Home's Material 3 Expressive bento palette: balanced single-row hero card with scalloped Body Score ring, color-blocked **Body fat / Muscle / Water** tiles opening clean detail sheets, smooth real weight history curve, unified **Split** bar, high-contrast workout link card, and warm amber fuel strip.
- **Smart Scale Auto Weigh-in (`v0.7.9`)**: Automatic step-on BLE recording saves the scale's Bluetooth address locally after the first connection and uses low-power `autoConnect = true` (plus `LOW_POWER` service-filtered scan fallback before first pairing) with a 6-second re-arm cooldown, background save notification, and editable **Target weight** sent directly in the `SSW526` `0xD0` handshake.
- **Goal-Matched Workouts & Strict Equipment Filtering (`v0.7.9`)**: Seamless two-way link between **Body Composition** and **Workouts**. Includes a persisted **Goal selector** (`Auto goal`, `Fat loss`, `Build muscle`, `Lean & tone`, `Stay balanced`) on the Train tab, strict `Home DB` (`Dumbbell + Bodyweight`) and `Bodyweight` (`Bodyweight` only) filtering across Train, Routines, Focus lifts, and Programs, fixed `Bodyweight Essentials`, `Calisthenics PPL`, and `Express 30-Minute` templates, and zero silent fallbacks to gym equipment.
- **Expanded Exercise Illustration Coverage (`v0.7.9`)**: Grew offline monochrome vector coverage from **641/897 (71.5%)** to **677/897 (75.5%)**, with **554** `.txt` files and **0** broken refs, completing **100% of Barbell (179), Dumbbell (123), Cable (81), and Machine (69)** exercises.
- **Dr Trust `SSW526` Smart Scale & Body Composition (`v0.7.8`)**: Independent concurrent BLE weigh-in flow (`0xFFB0` / `0xFFB1` / `0xFFB2`) verified live on `SSW526` hardware (`0xD0` user-profile handshake, `0xD5` 18-bit gram weight + `0x80` hardware lock flag, `0xD6` real impedance, `sum[2..18] & 0x1F` checksum), paired with peer-reviewed standing foot-to-foot DXA BIA math.
- **Live Workout Heart Rate & Refreshed Active UI (`v0.7.8`)**: Automatic live heart rate monitoring across both cardio workouts and strength sessions (`0x2A37` continuous stream or polite 15s Oudmon/Pebble Qore `0x69` polling), pulsing heart card with training zones (`Z1`-`Z5`), smooth cubic Bezier curve, `Avg`/`Max`, mini-pill BPM badge, ongoing notification BPM, session HR summary curve, and 2-column landscape layout.
- **Dedicated Tools Page & Clean Preferences**: **Tools** now sits right next to **Workouts** in the expandable floating navigation menu as a full-screen categorized hub (**Programs**, **Circuits**, **Calculators**, **Places**, **Recovery**, **Body**, **Photos**, **Journal**, **Awards**, **Preferences**, **Backup**). Removed **Gym Pass** and renamed **Pro prefs** to plain-English **Preferences / Workout settings** (**Effort tracking**, **Lighter week weights**, **Voice rest timer**, **Rest alarm sound**).
- **14 Program Templates, 12 Calculators & Extras**: Smart auto-fill from real logged measurements and best working sets, saved Height/Age/Sex profile, custom Gym Places with plate inventory, HIIT/EMOM Circuits, Recovery protocols, Body measurements, Progress Photos, Journal, Gym Pass (QR/barcode), Nutrition (Beta), and ZIP/CSV Backup & Importers.
- **3D Extruded Achievement Medals**: Interactive 360-degree spin medals with watertight milled scalloped rim, specular lighting, raised emboss parallax, and matching 1080x1080 PNG share cards.
- **932 offline exercises**: Bundles public-domain `yuhonas/free-exercise-db` (Unlicense, credited in [CREDITS.md](CREDITS.md)) merged with enriched starter templates, complete with multi-step form instructions, muscle groups, equipment types, difficulty levels (`Beginner`, `Intermediate`, `Expert`), search, favourites, and custom exercise creation.
- **Interactive Muscle Map (`Select` & `Trained 7d`)**: Original geometric Compose front/back body map for building balanced muscle-focus sessions or viewing completed working-set heat load from the last 7 days.
- **Live Strength Session (`GymSessionScreen`)**: Monotonic timer, exercise strip, same-muscle Swap modal, `kg`/`lb` toggle (canonical `kg` storage), tap-to-type numeric entry, visual per-side barbell **Plate Calculator**, **6 set types** (`Working`, `Warm-up`, `Drop`, `Failure`, `Rest-Pause`, `Cluster`), optional **RPE** cycling (`6`..`10`), **Superset pairing**, and live Epley 1RM PR detection.
- **True Background Rest Timer (`AlarmManager`)**: Wavy M3 Expressive countdown (`-15s`, `+15s`, `60s`, `90s`, `120s`, `180s`, `Skip`) backed by `setAndAllowWhileIdle` alarms so sound and vibration still alert you when your phone is locked.
- **Routine Editor & Rotation Mode**: Edit existing routines, reorder exercises up/down, customize sets/reps/rest seconds per exercise, and toggle between **Fixed week** (`Mon`..`Sun`) and automatic **Rotation**.
- **Progression Hints, Strength Curve & Equipment Places**: Deterministic **Next target** hints, pure-Compose **Est. 1RM Strength Curve** chart, full per-exercise history, 10-week consistency heatmap, and **Places** filter (`All kit`, `Gym`, `Home DB`, `Bodyweight`).
- **Live Cardio & GPS Workout Mode**: Full-screen timer, optional 3-2-1 countdown, `LocationManager` GPS route tracking (zero map SDKs), rolling/average pace, auto 1 km splits, hardware `TYPE_STEP_COUNTER` deltas, screen lock, hold-to-finish, ongoing foreground notification controls, and Compose `Canvas` route polyline previews.

### Navigation, Onboarding & Design System
- **Expandable 7-item round pill navbar & Landscape Layouts**: Compact bottom-right round trigger button expanding cleanly into a floating stack listing **Home**, **Activity**, **Workouts**, **Tools**, **Sleep**, **Device**, and **Settings** (switches to a compact scrollable 2-column grid in landscape). Added adaptive 2-column landscape layouts for **Home** and **Device**, 3-column **Tools** grid, centered **Activity** view, and horizontal display-cutout insets.
- **Material 3 Expressive**: Android 12+ wallpaper-matched Dynamic Colour (luminance-guarded Light and Dark modes), layered tonal containers, scalloped badges, wavy progress indicators, calm motion tokens, and 100% **Roboto Flex** typography with expanded titles.
- **One-time tutorial toasts & 4-page onboarding**: Concise, dismissible M3 Expressive first-visit tips across all core screens (reset when replaying onboarding).

### Daily Health, Widgets & Sync
- **Home, Activity, Sleep & Heart Health**: Step centerpiece with wavy progress ring, interactive tap/drag chart scrubbers across Activity, Sleep, and Heart Health, 4-metric vitals trends (`HR`, `SpO2`, `HRV`, `Stress`), real resting HR estimation from sleep-window/quiet samples, manual workout and step logging (`DataSource.MANUAL`), real sleep stage breakdowns (only when reported), and grace-day streaks with personal bests.
- **Pluggable Wearable Adapters & Standard Bluetooth SIG Sensors**: Modular `WearableProtocolAdapter` + `WearableProtocolRegistry` architecture supporting **Pebble Qore / QRing** (`oudmon-qring`) alongside standard Bluetooth SIG sensors: Heart Rate (`0x2A37` with RR-interval RMSSD HRV), Pulse Oximeter (`0x2A5E`/`0x2A5F` SpO₂), Running Speed & Cadence (`0x2A53`), Cycling Speed & Cadence (`0x2A5B`), and Battery (`0x2A19`), plus live sensor telemetry inside **Cardio & GPS** workouts.
- **Direct Pebble Qore BLE Sync (Offline-First)**: Auto-reconnects paired bands, syncs 7-day activity (`0x43`/`0x48`), 7-day HR (`0x15`, replacing stale per-day log slots transactionally), 7-day stress (`0x37`), 7-day HRV (`0x39`), isolated multi-day 49-byte SpO₂ (`BC 2A`), sleep stages (`BC 27`), saved daytime naps (`BC 3E`), live HR/SpO₂ checks (`0x69`/`0x6A` on Heart Health), and `0x73` band events. Clean consumer-friendly Device screen with real drain-based battery time remaining (tappable details sheet), pulsing radar `Find Devices` sheet, tiered low battery alerts, and real periodic `Auto Sync` (`WorkManager`).
- **Home Screen Widget & Optional Daily Reminders**: Native 4x2 M3 Expressive widget with Android 12+ dynamic colours, live device battery badge (taps straight to Device), and optional off-by-default morning sleep and evening step check-ins.
- **Inbuilt APK Updater**: Direct in-app GitHub Releases downloads and native install.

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
│   ├── assets/       # Offline exercise JSON library + 518 monochrome vector drawings
│   ├── ble/          # Real Android BLE transport & Pebble Qore read-only sync
│   ├── data/         # WorkManager Auto Sync & reminders, inbuilt updater, backups, prefs
│   ├── di/           # Koin dependency injection
│   ├── widget/       # Native 4x2 RemoteViews home screen widget (steps, HR, sleep, battery)
│   ├── workout/      # LiveWorkoutController, LiveGymController, WorkoutTrackingService, RestTimerReceiver
│   └── ui/           # Roboto Flex theme, M3E components, Medal3D, MuscleMapCanvas, screens
├── docs/
│   ├── assets/       # README banner
│   ├── screenshots/  # Live v0.7.6 & v0.6.0 screenshots
│   └── PROTOCOL_INVESTIGATION.md
└── tools/ble_probe/  # Read-only Python BLE scanner & Android btsnoop_hci.log parser
```

---

## Building From Source

```powershell
# Run core unit tests (53 tests) and assemble debug APK
.\gradlew.bat :core:domain:test :core:protocol:test :core:data:test :androidApp:assembleDebug
```

Output APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`

Prebuilt APKs are published under [Releases](https://github.com/1amkrs/qore-health/releases/latest).

---

## Contributing

Issues, protocol findings, device compatibility reports, and pull requests are welcome. Please keep copy clear and free of unnecessary jargon, and never introduce fabricated sensor data or fake device states.
