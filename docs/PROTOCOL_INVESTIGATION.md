# Pebble Qore (PFB94) — Technical Feasibility & BLE Protocol Investigation

**Status:** BLOCKED ON PHYSICAL DEVICE CAPTURE (Milestone 1 — Gate Not Yet Passed)  
**Date:** 2026-12-25  
**Target Hardware:** Pebble Qore Smart Fitness Band (Model: `PFB94`)  
**Companion App:** Pebble Qore (Android / iOS, published by SRK Powertech Private Limited)

> **Engineering Gate:** In accordance with project requirements, **no app dashboard, fake Bluetooth connection, guessed UUIDs, invented commands, or fabricated sensor data have been implemented.** Full application development (Milestones 2–8) is gated on obtaining verified BLE advertisements, GATT tables, and packet captures from a physical PFB94 unit.

---

## 1. Executive Summary

| Question | Finding | Confidence |
| --- | --- | --- |
| Is Pebble Qore PFB94 related to the original US Pebble smartwatch (PebbleOS)? | **No.** PFB94 is marketed by **Pebble India (SRK Powertech Pvt. Ltd.)** and is a screenless BLE fitness/wellness band imported from China, unrelated to Pebble Technology Corp. / PebbleOS. | **VERIFIED** |
| Is there an official public SDK or documented BLE protocol for PFB94? | **No.** No public SDK, GATT specification, or open-source protocol implementation for `PFB94` / `Pebble Qore` was found in official docs, GitHub, or Gadgetbridge. | **VERIFIED** |
| Can a custom companion app likely talk to it over BLE once captured? | **Probably yes**, subject to pairing/encryption/app-level authentication checks on the physical device. Screenless BLE wellness bands in this class typically use standard BLE + vendor GATT characteristics (and sometimes bonding or packet checksums). | **PROBABLE** (unconfirmed on PFB94) |
| Do we currently have verified PFB94 advertising names, MAC prefixes, GATT UUIDs, or packet formats? | **No.** No physical PFB94 was connected or available in Bluetooth range during this investigation. | **UNKNOWN** |
| Is this workstation ready for Android / iOS development? | **Partially.** Windows 11 Pro with JDK 21, Git, Android Studio, and a BLE adapter are present. `ANDROID_HOME` / SDK path is unconfigured, no Android phone is attached via ADB, `bleak` and Wireshark are not installed, and iOS builds require macOS + Xcode. | **VERIFIED** |

---

## 2. Verified Device & Ecosystem Facts

Public product listings, retail specifications, app store entries, and user reports establish the following baseline:

| Attribute | Value | Source Type | Confidence |
| --- | --- | --- | --- |
| Brand / Importer | Pebble India — **SRK Powertech Private Limited** | Official product listing / Play Store | **VERIFIED** |
| Model Number | `PFB94` (distinct from **Pebble Qore 2**, model `PFB21`) | Retail / manual listings | **VERIFIED** |
| Country of Origin | China (ODM/white-label hardware) | Retail / Pebble listing | **VERIFIED** |
| Form Factor | Screenless fitness / wellness band, polycarbonate body, 20 mm nylon velcro strap | Retail / reviews | **VERIFIED** |
| Radio | Bluetooth 5.2 (LE) | Retail specs | **VERIFIED** |
| Battery | 150 mAh, wired charging (~120 min), marketed up to 45 days | Retail specs | **VERIFIED** |
| Water Resistance | 1 ATM (splash resistant) | Retail specs | **VERIFIED** |
| Advertised Capabilities | HR, SpO2, HRV, stress, sleep tracking, steps, 100+ sports modes, one-key health measurement, vibration alerts (calls/SMS/apps) | Retail specs | **VERIFIED** (actual packet exposure **UNKNOWN**) |
| Official Android App (Google Play) | **Pebble Qore** — `qore.pebble.smart.band` (SRK Powertech Pvt. Ltd.) | Google Play | **VERIFIED** |
| Alternate / Related Android Package Listings | `com.pebble.plus` (listed on APKPure as "Pebble Qore", Android 7.0+ / `arm64-v8a`); `halo.pebble.smart.ring` ("Pebble Halo" on Google Play) | APKPure / Google Play | **PROBABLE** (verify which exact package pairs with PFB94) |
| Official iOS App | **Pebble Qore** on Apple App Store | App Store | **VERIFIED** |
| Companion App Pairing Flow | Paired from *inside* the companion app ("My Device" / "Connect Device"), not directly from OS Bluetooth settings first | User manual snippets (Qore series) | **PROBABLE** (verify on PFB94) |
| Known Firmware / Sleep Constraints | Community reports mention night-only sleep detection and limited hourly HR granularity in the stock app (possibly firmware-side or app-side; **must be tested against raw packets**) | Reddit community reports | **UNVERIFIED** |

> **Important Distinction:** Do not confuse **PFB94** (Pebble Qore) with **PFB21** (Pebble Qore 2), **Qore View**, **Qore Ultra**, **Qore Vox**, or **Pebble Halo** smart rings. Different generations or models from the same importer frequently use different ODM factories and incompatible BLE protocols.

---

## 3. Unverified OEM / Protocol Leads (DO NOT IMPLEMENT YET)

Public community discussions (`r/smartwatch`) note that some Pebble Qore–class screenless bands resemble white-label ODM hardware manufactured by **Joint Chinese / JointCorp / J-Style** (commonly referenced as the `2208` / `2208A` / `JCVital` / `JCHealth` family).

- **Status:** **UNVERIFIED HYPOTHESIS.**
- **Do NOT assume** that `PFB94` uses any J-Style / JointCorp GATT service, characteristic, frame length, checksum, or command set.
- **How to confirm or falsify:** Compare the actual GATT dump and HCI snoop capture from your physical `PFB94` against standard SIG services and any custom 16-bit/128-bit vendor services. If it *does* match a known OEM stack, document the exact observed UUIDs and packets first, and verify every command individually. If it uses a different stack (e.g., Realtek, Jieli, Nordic, Goodix, Bluetrum, Dialog, or encrypted protocol), document that instead.

---

## 4. BLE Protocol Investigation Matrix (Checklist)

| # | Investigation Task | Status | Evidence Required | Confidence |
| --- | --- | --- | --- | --- |
| 1 | Discover device via BLE scan | **NOT STARTED (no hardware in range)** | Raw scan output JSONL from `tools/ble_probe/probe.py` or nRF Connect screenshot/export | UNKNOWN |
| 2 | Advertising name, address type, service UUIDs, manufacturer data | **NOT STARTED** | Advertisement payload bytes + RSSI + connectability | UNKNOWN |
| 3 | GATT services & characteristics discovery | **NOT STARTED** | Full GATT table (service UUIDs, characteristic UUIDs, handles, descriptors incl. CCCD `0x2902`) | UNKNOWN |
| 4 | Identify Readable / Writable / Notifiable / Indicatable properties | **NOT STARTED** | Property flags per characteristic (`read`, `write`, `write-without-response`, `notify`, `indicate`) | UNKNOWN |
| 5 | Record raw BLE advertisements & official app packets | **NOT STARTED** | Android `btsnoop_hci.log` captured while opening Pebble Qore app, connecting, syncing, and triggering measurements | UNKNOWN |
| 6 | Pairing, bonding & encryption requirements | **NOT STARTED** | Observe SMP pairing requests, Security Mode/Level, Link Key / LTK requirement, or app-level handshake bytes | UNKNOWN |
| 7 | Auto-push vs. command-response transfer | **NOT STARTED** | Compare idle CCCD subscription vs. explicit Write Request/Command sequences from `btsnoop_hci.log` | UNKNOWN |
| 8 | Packet framing, checksums & measurement encoding | **NOT STARTED** | Verified multi-sample byte dumps correlated with known real values (time, battery %, steps, HR, SpO2, HRV, sleep) | UNKNOWN |
| 9 | Official Pebble Qore app interoperability check | **NOT STARTED** | Confirm exact Android package installed (`qore.pebble.smart.band` vs. `com.pebble.plus`), version, and whether disconnecting allows custom client connection | UNKNOWN |
| 10 | Document verified findings & unsupported metrics | **IN PROGRESS (this file)** | Populate verified tables below after Tasks 1–9 | — |

---

## 5. Placeholder Tables (To Be Filled Only From Captured Evidence)

### 5.1 Discovered Advertising Data
*No capture recorded yet.*

### 5.2 Verified GATT Table
*No capture recorded yet. No UUIDs are listed here intentionally.*

### 5.3 Verified Packet / Command Map
*No capture recorded yet. No opcodes or byte offsets are listed here intentionally.*

### 5.4 Verified Capability Support Matrix
| Metric / Feature | Exposed Over BLE? | Real-Time or Historical? | Confidence | Notes |
| --- | --- | --- | --- | --- |
| Battery level | UNKNOWN | UNKNOWN | UNKNOWN | Check SIG `0x180F` or vendor telemetry |
| Device / Firmware info | UNKNOWN | UNKNOWN | UNKNOWN | Check SIG `0x180A` or vendor telemetry |
| Steps / Distance / Calories | UNKNOWN | UNKNOWN | UNKNOWN | Verify whether computed on-band or in-app |
| Heart Rate (HR) | UNKNOWN | UNKNOWN | UNKNOWN | Verify sampling interval & resting HR source |
| HRV | UNKNOWN | UNKNOWN | UNKNOWN | Verify raw RR intervals vs. summary value |
| SpO2 | UNKNOWN | UNKNOWN | UNKNOWN | Verify automatic vs. on-demand |
| Stress | UNKNOWN | UNKNOWN | UNKNOWN | Verify whether on-band or app-computed |
| Sleep stages (Deep / Light / REM / Awake) | UNKNOWN | UNKNOWN | UNKNOWN | **Do not manufacture stages if not transmitted** |
| Sleep score | UNKNOWN | UNKNOWN | UNKNOWN | **Do not fabricate if device does not provide** |
| Workout history | UNKNOWN | UNKNOWN | UNKNOWN | Verify whether stored on-band or phone-only |

---

## 6. Local Environment Readiness Report

Inspected on **2026-12-25**:

| Component | Detected State | Impact |
| --- | --- | --- |
| OS | Microsoft Windows 11 Pro | Ready for KMP shared + Android work; **cannot build/sign iOS targets** (requires macOS + Xcode) |
| JDK | OpenJDK `21.0.13.1` LTS | Ready for Gradle / Android / KMP |
| Android Studio | Installed (`C:\Program Files\Android\Android Studio`) | Ready |
| Android SDK | `ANDROID_HOME` and `ANDROID_SDK_ROOT` unset; `%LOCALAPPDATA%\Android\Sdk` not found | Configure SDK path in Android Studio before building Android app |
| ADB | `1.0.32` — **no device attached** | Connect Android test phone via USB with USB Debugging enabled to pull `btsnoop_hci.log` and test APK |
| Git | `2.56.0.windows.4` | Ready |
| Python | `3.14.10` (`bleak` not installed) | Install `bleak` in a venv to run `tools/ble_probe/probe.py` |
| Wireshark / `tshark` | Not found at `C:\Program Files\Wireshark` | Optional — `tools/ble_probe/parse_btsnoop.py` works with pure Python stdlib |
| PC Bluetooth | MediaTek Bluetooth Adapter + MS Bluetooth LE Enumerator | No Pebble Qore / PFB94 paired or cached in Windows PnP devices |

---

## 7. Next Actions Required to Unblock Milestone 2

To prove communication with a real **Pebble Qore PFB94**, follow the playbook in [tools/ble_probe/README.md](../tools/ble_probe/README.md):

1. Capture the **BLE advertisement and GATT table** (via `tools/ble_probe/probe.py` on Windows/macOS/Linux **or** nRF Connect on Android/iOS).
2. Capture an **Android Bluetooth HCI snoop log** (`btsnoop_hci.log`) while performing a clean session in the official Pebble Qore app (connect → sync → battery check → trigger one-key HR/SpO2 measurement → disconnect).
3. Record ground-truth values observed in the official app during the capture (timestamp, timezone, battery %, steps, HR, SpO2, sleep start/end if synced).
4. Run `python tools/ble_probe/parse_btsnoop.py btsnoop_hci.log` to extract ATT/GATT traffic.
5. Update Sections 4 and 5 of this file with verified UUIDs, pairing requirements, and packet structures — **only then** begin Milestone 2 (Kotlin Multiplatform `device-core` + verified BLE communication module).

### Stop Condition
If the PFB94 turns out to require **unextractable cryptographic mutual authentication** or **cannot be accessed by a third-party BLE client**, stop direct BLE integration, document the exact SMP/ATT error codes in this report, and evaluate alternative legal interoperability paths (e.g., Health Connect / HealthKit export if supported by the official app) before writing any production UI.
