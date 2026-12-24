# Changelog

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
