# Changelog

## v0.6.0 (2026-12-25)

### Workouts Power Upgrade
- **897 Offline Exercises (Public Domain):** Bundled `yuhonas/free-exercise-db` (Unlicense) locally inside `assets/exercises.json` with full multi-step instructions, muscle mappings, equipment types, difficulty levels (`Beginner`, `Intermediate`, `Expert`), and zero runtime network calls. Preserves starter routine IDs and enriches cues. See `CREDITS.md`.
- **Direct Tap-to-Type Entry + `kg` / `lb` Switch + Plate Calculator:** Internal storage stays canonical `kg`, header switches between `KG` and `LB` cleanly, tapping reps or weight opens direct numeric input, and Barbell sessions include a visual **Plate Calculator** showing exact plates per side.
- **Deeper Set Logging & Supersets:** Added `Rest-Pause` and `Cluster` set types (6 total), optional **RPE** cycling chip (`6`..`10`), and **Superset pairing** that links consecutive exercises and auto-advances between them.
- **True Background Rest Timer (`AlarmManager`):** Schedules `setAndAllowWhileIdle` alarms via `RestTimerReceiver` with sound and vibration alerts so locked or Dozing phones never miss rest completion, plus exact elapsed recomputation on resume.
- **Full Routine Editor & Rotation Mode:** Create or edit routines, reorder exercises up/down, customize sets/reps/rest seconds per exercise, and toggle between **Fixed week** (`Mon`..`Sun`) and automatic **Rotation** cycle.
- **Progression Hints, Strength Curve & Recovery Map:** Added deterministic **Next Target** progression cards, pure-Compose **Est. 1RM Strength Curve** chart + full session history in Exercise Detail, **Equipment Places** filter (`All kit`, `Gym`, `Home DB`, `Bodyweight`), and a **`Trained (7d)` recovery heat mode** on the Muscle Map.
- **Full Gym Export:** JSON and CSV exports now include complete `gymSessions` and `gym_set` rows with weight, reps, set type, RPE, and PR flags.

## v0.5.0 (2026-12-25)

### Standalone Workouts Hub (M3 Expressive)
- **Dedicated `Workouts` page in menu:** Added `Workouts` right inside the expandable bottom-right round pill menu (`Home`, `Activity`, `Workouts`, `Sleep`, `Device`, `Settings`).
- **Activity FAB reverted:** Restored `ActivityScreen`'s bottom-left `+` FAB directly back to manual workout and quick step logging.
- **Train tab & interactive Muscle Map:** Today's routine hero card, weekly training dots strip (`M`..`S`), original geometric Compose **Front / Back interactive Muscle Map** (`11` muscle groups) for building balanced focus sessions, Warm-up & Cardio/GPS quick tiles, and real weekly Volume/Sets/Sessions/PRs.
- **Live Strength Session & Auto Rest Timer (`GymSessionScreen`):** Elapsed monotonic timer, exercise strip, same-muscle Swap modal, last performed sets line, set type cycling (`Working`, `Warm-up`, `Drop`, `Failure`), weight/rep steppers, live Epley 1RM PR detection, automatic vibrating rest timer countdown (`-15s`/`+15s`/`60s`/`90s`/`120s`/`Skip`), crash-safe draft recovery, and active mini-pill across tabs.
- **Routines & Weekly Planner:** Starter templates (`Push`, `Pull`, `Legs`, `Full Body`), custom routine builder, delete support, and `Mon`..`Sun` weekly plan assignment.
- **Offline Exercise Library & Progress History:** ~50 built-in exercises across all 11 muscle groups with search, muscle filters, favourites, custom exercises, form cues, Epley 1RM stats, 10-week consistency heatmap, and detailed session breakdown sheets backed by SQLDelight `v3` migration (`2.sqm`).
- **One-Time Tutorial Toasts:** Concise M3 Expressive floating pill tips shown once per core screen on first visit (`Home`, `Activity`, `Workouts`, `Gym Session`, `Active Workout`, `Sleep`, `Device`, `Settings`), lingering slightly longer (`4.2s`) and resetting when replaying onboarding.

## v0.4.0 (2026-12-25)

### Live Workout Mode (Phase 1 & 2)
- **Live workout tracking (`ActiveWorkoutScreen`):** Full-screen Material 3 Expressive workout flow with expanded Roboto Flex titles, oversized tabular timer, optional 3-2-1 countdown, adaptive metric tiles (only active sensors shown), screen lock toggle, manual laps, and morphing Pause/Resume + Hold-to-Finish controls.
- **Outdoor GPS & phone step tracking (`LiveWorkoutController` + `WorkoutTrackingService`):** Privacy-first on-device `LocationManager` GPS route recording with accuracy and teleport filtering, rolling/average pace, auto 1 km splits, hardware `TYPE_STEP_COUNTER` delta tracking (no double-counting with Health Connect), and ongoing foreground notification controls (`Pause`/`Resume`/`Finish`) with Android 14+ safe permission gating.
- **Crash-safe recovery & Active Workout mini-pill:** Persists active workout drafts locally across process restarts and shows a compact floating mini-pill between bottom corner controls when you minimize to browse other tabs.
- **Workout Summary & Detail sheet:** Pure Compose `Canvas` route polyline preview (zero map SDKs), splits breakdown, optional editable title and calories (never guessed), SQLDelight `workout_detail` schema migration (`v1 -> v2`), and tappable workout rows in Activity history.
- **Workout setup (`WorkoutSetupSheet`):** Activity type chips (`Walk`, `Run`, `Cycle`, `Hike`, `Strength`, `Yoga`, `HIIT`, `Swim`, `Workout`), optional Time/Distance goals, sensor toggles, and direct link to log a past workout.

## v0.3.0 (2026-12-25)

### New Features
- **Material 3 Expressive Home Screen Widget:** Clean 4x2 widget showing today's steps, goal progress bar, heart rate, and last night's sleep with Android 12+ Material You light/dark dynamic colours. Auto-refreshes after sync, manual logs, and goal updates.
- **Streaks & Personal Best:** Grace-day step and sleep streak counters plus personal best steps, shown subtly as clean pills on Home, Activity, and Sleep only when meaningful (`>= 2d streak`).
- **Daily Reminders (WorkManager):** Optional, off-by-default morning sleep check-in and evening step check-in with simple time presets and Android 13+ notification permission handling.
- **Manual Workout & Quick Step Log:** Tactile M3 Expressive `+` FAB on Activity opening a clean sheet to log workouts or add steps directly into local storage (`DataSource.MANUAL`), merged seamlessly with Health Connect totals.
- **Expandable Round Pill Navigation:** Replaced the full-width bottom bar with a compact bottom-right round pill trigger that opens into a floating stack listing `Home`, `Activity`, `Sleep`, `Device`, and `Settings` (with outside-tap and Back dismissal). Moved the Activity `+` FAB to the bottom-left corner so both controls stay clear.

### Google Health Connect Overhaul
- **Serialized, atomic sync engine:** Added `Mutex` concurrency protection and a single-transaction `replaceHealthConnectSnapshot` DB swap so UI screens never flicker empty or land in a half-written state during sync.
- **Health Connect Manager sheet:** Tap **Settings > Health Connect** to view last sync time, live stage progress (`Reading steps`, `Reading workouts`, `Comparing source apps`, etc.), granular permission status chips, **Grant missing**, and **System settings** shortcut.
- **Preferred source app picker:** Discovers all contributing apps with real Android app labels, previews today's steps/distance/sleep per app, flags apps reporting 1,000x off-scale energy, and lets you switch between `All apps (auto deduplicated)` or pinning a single source across every metric.
- **Explicit Calories Metric picker (`Auto` / `Active` / `Total`):** Persists user preference and labels Home and Activity clearly as **`Active kcal`** or **`Total kcal`**.
- **Sync window selector (`7d` / `14d` / `30d`):** Lets users choose how much history to pull.
- **Real workout metrics:** Aggregates per-session distance, calories, and average heart rate scoped to each workout's source app (newest 20 workouts) and shows avg HR in Activity.
- **Merged sleep stage intervals & 1-min HR downsampling:** Properly merges overlapping sleep stage intervals before summing, ignores `< 20 min` glitch records when a real night exists, and buckets dense HR streams into 1-minute averages so recent curves never truncate.

## v0.2.7 (2026-12-25)

### Proactive Unit & Integrity Audit Fixes
- **Distance, SpO2, and HRV unit guards:** Added `normalizeDistanceMeters` (km vs m), `normalizeSpo2Percent` (`0.98` fraction vs `98%`), and `normalizeHrvMillis` (seconds vs ms) to catch third-party Health Connect writer unit mistakes automatically.
- **Sleep overlap cap:** Clamped stage sums and asleep duration to the recorded session span so overlapping stage intervals inside a single session never inflate sleep duration.
- **BLE Battery parsing fix:** Fixed multi-byte hex parsing (`formatBytesHex` outputs unspaced hex, so `split(" ")` previously failed on 2+ byte payloads). Also cleared BLE error state on unpair.
- **CSV locale safety:** Removed locale-dependent `"%.0f".format(...)` in CSV export.
- **Expanded kcal goal slider:** Raised the daily kcal goal slider ceiling from `1,200` to `4,000 kcal` with thousands formatting so both Active and Total calorie users can set realistic targets.

## v0.2.6 (2026-12-25)

### Fixes
- **Fixed 1,000x kcal vs cal mismatch:** Added `HealthMath.normalizeEnergyToKcal` (with unit tests) to correct Health Connect records from companion apps that confuse `Energy.calories` and `Energy.kilocalories` (e.g. `0.35` kcal -> `350 kcal`, or `350,000` kcal -> `350 kcal`).
- **Formatted calorie numbers:** Applied thousands separators to calorie readouts on Home and Activity.

## v0.2.5 (2026-12-25)

### Second-Pass Bug Audit Fixes (18 fixes)
- **Unblocked `WEEK` / `MONTH` history:** Activity, Heart Health, and Sleep no longer lock users out of `WEEK` and `MONTH` trends when the single selected day has no record.
- **Range-aware sub-tiles & workout dates:** Activity Distance/Calories/Active and Heart Health Resting/Max/HRV/SpO2/Stress now reflect the selected `WEEK`/`MONTH`, and workouts now show their local date.
- **Health Connect accuracy upgrades:** Added missing-permission detection so upgrades prompt cleanly for newly added permissions (`Grant` vs `Sync`), stopped short staged sleep fragments from beating full unstaged nights, kept Total Calories when Active Calories covers under half of recorded days, and collected `dataOrigins` across all aggregates.
- **Midnight rollover & `ON_RESUME` refresh:** Made `todayDate` reactive via `StateFlow` so heart rate samples roll over at midnight, and refreshed Bluetooth/Health Connect status on resume with a 5-minute cooldown.
- **BLE & Updater hardening:** Marked `activeGatt`/`negotiatedMtu` as `@Volatile`, prevented `drainNextRead` from stalling on rejected reads, skipped redundant permission dialogs on Device, renamed `"Band Details"` to `"Device Details"`, added share failure feedback, made the Goals sheet scrollable with `imePadding`, replaced fake checking/`50%` progress bars with honest indeterminate indicators, and toasted when cancelling downloads on swipe-dismiss.
- **Polish:** Removed dead `barGrow` animation state and matched the onboarding Sleep moon badge to lavender/sleep tokens.

## v0.2.4 (2026-12-25)

### Bug Audit Fixes (17 fixes)
- **Activity hourly alignment:** Fixed sparse hourly step buckets being packed sequentially into wrong time slots (e.g. morning steps plotted at `12A`). Now aligned onto fixed 2-hour bins across 0..23.
- **Home pinned to today:** Home now reads strictly today's records so browsing past dates on Activity no longer shows old stats as "steps today".
- **Calendar-aligned `WEEK` / `MONTH` windows:** Fixed `Home`, `Activity`, `Heart Health`, and `Sleep` to bucket across real calendar days (filling gaps with 0), matching headline totals and chart bars 1:1.
- **Heart Health timestamps & range stats:** Labelled `DAY` curves with real sample times and computed real `Min`/`Avg`/`Max` across `WEEK` and `MONTH`.
- **Sleep ranges & percentages:** Displayed range average asleep duration for `WEEK`/`MONTH`, fixed month x-axis labels, and computed stage `%` against total time in bed so percentages never exceed 100%.
- **Strict "yesterday" insight check:** Matched `today - 1 day` explicitly instead of comparing against `recentActivities[1]`.
- **Health Connect fail-safe & calories:** Aborted before clearing saved data if queries fail, stopped mixing Active and Total (BMR) calories in the same series, switched `readAllRecords` to newest-first (`ascendingOrder = false`), and added contributing app source names to sync status.
- **State persistence:** Fixed `Auto Sync` launch race by reading preferences directly and persisted `Dynamic Colour` toggle.
- **BLE & utilities:** Parsed standard SIG Battery (`0x2A19`) and Firmware (`0x2A26`) into device info, switched GATT maps to `ConcurrentHashMap`, fixed `closeGatt` cleanup on revoked permission, fixed relative HTTP redirects in the inbuilt updater, made `NumberFormat` thread-safe, wrapped file sharing with error handling, and routed error messages to error-toned toasts.

## v0.2.3 (2026-12-25)

### Fixes
- **Accurate Health Connect sync:** Switched from raw record summing to Health Connect's official deduplicating aggregation APIs (`aggregateGroupByPeriod` and `aggregateGroupByDuration`) aligned to local midnight, so overlapping apps (Google Fit, Fitbit, Samsung Health, phone sensors) are no longer double-counted.
- **No more resting BMR inflation:** Added `READ_ACTIVE_CALORIES_BURNED` and now prefer active calories over total calories when available.
- **Full pagination & stale row cleanup:** Added `pageToken` pagination across record reads, median daily filtering for resting HR / SpO2 / HRV, actual asleep-time calculation excluding awake stages, and clean replacement of previous `HEALTH_CONNECT` rows on re-sync.
- **Strict date matching:** Removed silent fallback to another day's activity, vitals, or sleep when viewing an empty date.

## v0.2.2 (2026-12-25)

### Highlights
- **Material 3 Expressive floating toasts:** Replaced boxy snackbars with tactile tonal pill toasts featuring scalloped tone badges (info, success, error), spring entrance animations, auto-dismiss, and tap-to-dismiss.
- **On-device Health Connect sync:** Restored optional Google Health Connect integration (no login or cloud account needed) to sync real steps, distance, calories, workouts, heart rate, resting heart rate, HRV, SpO2, and sleep locally from apps like Google Fit, Fitbit, and Samsung Health.
- **Kept v0.2.1 improvements:** Retains the inbuilt in-app APK updater and stays free of sample data toggles.
- **Calmer motion & refreshed README:** Toned down springs, rotations, and screen transitions for a more relaxed feel, and added a new GitHub banner, screenshots, and full documentation.

## v0.2.1 (2026-12-25)

### Highlights
- **Inbuilt in-app updater:** Check for updates, download the APK directly inside Qore Health with live progress, and launch Android's native installer without opening an external browser.
- **Removed Health Connect:** Kept Qore Health simpler and fully focused on direct device tracking and local storage.
- **Removed Sample Data:** Stripped out preview/sample data toggles and banners so every screen reflects only real data from your device.

## v0.2.0 (2026-12-25)

### Highlights
- **Expanded Roboto Flex typography:** Full variable-font type scale using expanded widths on display, headline, and title styles, paired with clean Roboto Flex body text.
- **Light Mode fix:** Added a luminance guard for wallpaper Dynamic Colour and synced edge-to-edge system bar contrast so Light Mode stays reliably light.
- **Redesigned floating navigation bar:** Equal-width slots, spring-animated pill indicator behind the active icon, and crisp single-line labels.
- **Universal device wording:** Removed brand names before a device is connected so Qore Health works cleanly for any supported health band, watch, or ring.
- **Cleaner UX writing:** Shorter, clearer copy across onboarding, insights, empty states, and Bluetooth messages, with no em dashes.
- **Streamlined Settings:** Trimmed verbose subtitles, updated badges, and tightened section rows.
- **Refreshed onboarding hero:** New first-slide collage with a rotating scalloped badge, pulse wave, and staggered floating icon badges.
