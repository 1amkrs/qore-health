# Qore Health — BLE Investigation Tools (`tools/ble_probe`)

Read-only BLE discovery, GATT enumeration, notification recording, and Android `btsnoop_hci.log` packet inspection tools for verifying the **Pebble Qore PFB94** protocol before building the companion app.

> These tools **never** send guessed commands, write to unknown characteristics, or simulate sensor data.

---

## Quick Start

### Option A — Parse an Android HCI Snoop Log (Recommended, zero dependencies)

`parse_btsnoop.py` uses only the Python standard library.

1. On your Android phone, confirm which official app pairs with your **PFB94**:
   - Play Store package: `qore.pebble.smart.band` (or note if another package such as `com.pebble.plus` is installed).
   - Record the app version number.
2. Disconnect/close the app and force-stop it briefly.
3. Enable **Developer Options → Enable Bluetooth HCI snoop log** (set to *Enabled* or *Filtered* off if your OEM offers levels).
4. Toggle Bluetooth **Off → On** so Android starts a fresh log file.
5. Open the official **Pebble Qore** app and perform a clean, timestamped sequence (write down the exact time and numbers shown in the app!):
   - Connect to the PFB94
   - Wait 10 seconds for initial sync
   - Note battery %, steps, HR, sleep duration shown
   - Trigger a manual **One-Key Health Measurement** (HR / SpO2 / Stress)
   - Wait for completion
   - Close/disconnect
6. Collect the log:
   - **Via ADB (preferred):**
     ```powershell
     adb bugreport bugreport_qore.zip
     ```
     Extract `FS/data/misc/bluetooth/logs/btsnoop_hci.log` (path varies by Android vendor; search inside the zip for `btsnoop`).
   - On some phones, it may also appear directly via `adb pull /sdcard/btsnoop_hci.log` or inside *Developer Options → Get Bluetooth HCI snoop log*.
7. Inspect ATT/GATT traffic:
   ```powershell
   python tools/ble_probe/parse_btsnoop.py path\to\btsnoop_hci.log --json-out capture_att.json
   ```
   To filter to a single device address once identified:
   ```powershell
   python tools/ble_probe/parse_btsnoop.py path\to\btsnoop_hci.log --addr AA:BB:CC:DD:EE:FF --json-out capture_att.json
   ```

---

### Option B — Live BLE Scan & GATT Dump (`probe.py`, requires `bleak`)

Make sure the official Pebble Qore app is **closed** (force-stopped) so the band is free to advertise and accept a connection.

```powershell
python -m venv tools\ble_probe\.venv
tools\ble_probe\.venv\Scripts\Activate.ps1
pip install -r tools\ble_probe\requirements.txt
```

1. **Passive BLE scan (10 seconds, saves JSONL):**
   ```powershell
   python tools/ble_probe/probe.py scan --timeout 10 --out scan_results.jsonl
   ```
   Optional name filter (case-insensitive substring):
   ```powershell
   python tools/ble_probe/probe.py scan --timeout 15 --filter qore --out scan_qore.jsonl
   ```

2. **Connect and dump full GATT table (read-only discovery):**
   ```powershell
   python tools/ble_probe/probe.py gatt --addr AA:BB:CC:DD:EE:FF --read --out gatt_dump.json
   ```
   Omit `--read` if you want pure metadata discovery without reading readable characteristics.

3. **Subscribe to all notifiable/indicatable characteristics and record raw packets:**
   ```powershell
   python tools/ble_probe/probe.py listen --addr AA:BB:CC:DD:EE:FF --duration 30 --out notifications.jsonl
   ```
   This reveals whether the band pushes data automatically upon subscription or stays silent until a command is written.

---

### Option C — nRF Connect for Mobile (Android / iOS)

If you don't have a PC BLE adapter near the band:
1. Install **nRF Connect for Mobile** (Nordic Semiconductor).
2. Force-stop the official Pebble Qore app.
3. Scan for the band, screenshot/export the raw advertisement data.
4. Connect → tap **⋮ → Export** (or copy log) to save the complete GATT services, characteristics, properties, and descriptors.
5. Note whether Android prompts to **Pair / Bond** during connection or when reading/enabling notifications.

---

## Ground-Truth Sheet to Record Alongside Any Capture

Please save a short text note next to your capture with:
- Exact band model printed on box/back (confirm `PFB94` vs. `PFB21` / other)
- Official app package name + version
- Date, local time, timezone
- Phone OS + version
- Battery % shown in official app
- Steps, distance, calories, last HR, SpO2, HRV, stress, and sleep start/end shown during the capture
- Whether the band stayed connected when the official app was force-stopped

## Running Tool Unit Tests

```powershell
python -m unittest discover -s tools/ble_probe -p "test_*.py" -v
```
