# Qore Health

> **Track. Understand. Improve.**

An open-source, privacy-first fitness companion application for the **Pebble Qore (`PFB94`)** fitness band, built with Jetpack Compose (Android) over clean, **KMP-ready pure-Kotlin core modules** (`:core:domain`, `:core:protocol`, `:core:data`).

## Project Structure

```text
QoreHealth/
├── core/
│   ├── domain/       # Pure Kotlin models, repository contracts, insight use case
│   ├── protocol/     # Pure Kotlin BLE transport contract, raw GATT capture, unverified PFB94 decoder + tests
│   └── data/         # SQLDelight local DB schema, offline-first repository, CSV/JSON export, demo fixtures + tests
├── androidApp/       # Jetpack Compose Material 3 app (Home, Activity, Heart Health, Sleep, Device, More)
│   ├── ble/          # Real Android BluetoothLeScanner & BluetoothGatt inspector (no fake connections)
│   ├── data/         # Local-only prefs, Health Connect status bridge, FileProvider CSV/JSON/GATT share
│   ├── di/           # Koin dependency injection
│   └── ui/           # Design system (light & dark), custom charts/rings, MVVM ViewModel, screens
├── docs/
│   └── PROTOCOL_INVESTIGATION.md
└── tools/ble_probe/  # Read-only Python BLE scanner + pure-stdlib Android btsnoop_hci.log parser
```

## Key Engineering & Privacy Guarantees

- **No fake Bluetooth connectivity** — The Device screen runs real Android BLE scanning and GATT discovery and clearly displays `PFB94 Protocol Verification: NOT VERIFIED` until real hardware captures are verified.
- **No fabricated data in production** — First launch starts clean with empty states. Turn on **Demo Preview Mode** in *More* (or via the Home CTA) to explore labeled sample fixtures (`DataSource.DEMO_FIXTURE`).
- **No medical diagnoses** — Heart Health & Sleep screens present informational wellness data only.
- **No manufactured sleep stages** — Stage breakdowns and Sleep Score appear only when provided by the data source.
- **Privacy first** — No account, no mandatory cloud service, no analytics, automatic Android cloud backup disabled, CSV/JSON export, and one-tap local data deletion.

## Running Core Tests

```powershell
gradle :core:domain:test :core:protocol:test :core:data:test
```
(Or use the Gradle Wrapper after generating `gradlew.bat` or opening the project in Android Studio.)

## Building & Running on Android Virtual Device (AVD)

1. Open this folder (`d:\Personal Projects\Fitness app`) in **Android Studio**.
2. If prompted that the Android SDK is missing, install **Android SDK Platform 35**, **Build-Tools**, **Platform-Tools**, and **Android Emulator** via *Tools → SDK Manager*.
3. Create a virtual device in *Tools → Device Manager* (e.g., Pixel 8, API 35).
4. Press **Run (`androidApp`)**.

### Note on Bluetooth inside Emulators
Standard Android emulators do not pass through a physical Bluetooth radio for real PFB94 BLE scanning. Use the **Demo Preview Mode** toggle to inspect every screen, chart, dark theme, goal editor, and CSV/JSON export on the virtual device, and run live BLE scanning/GATT inspection on a physical Android phone.

## Protocol Investigation Status

See [docs/PROTOCOL_INVESTIGATION.md](docs/PROTOCOL_INVESTIGATION.md) and [tools/ble_probe/README.md](tools/ble_probe/README.md) for the Milestone 1 BLE findings and capture instructions.
