# Pebble Qore PFB94 Bluetooth Protocol Findings

Status: **PARTIALLY VERIFIED** against real hardware (`OnePlus A6013`, Android 17 / API 37, connected directly to `PBL Qore_4A07`).

No UUIDs, packet formats, commands, or sensor values in this document are guessed or fabricated.

## 1. Hardware identity (VERIFIED)
- Advertising / GAP Name: `PBL Qore_4A07`
- Address: `31:31:47:35:4A:07` (public LE, bonded with 16-byte LE encryption key)
- Appearance (`0x2A01`): `0x410c`
- Hardware Revision (`0x2A27`): `HS05PQA_V2.0`
- Firmware / Software Revision (`0x2A26`): `HS05PQA_2.00.00_260311`
- System ID (`0x2A23`): `0x074a350000473131`
- Negotiated defaults: `MTU = 23`, `tx_octets: 27 -> 251`
- Standard SIG Battery Service (`0x180F`): **NOT exposed**
- Standard SIG Heart Rate Service (`0x180D`): **NOT exposed**

## 2. Discovered GATT table (VERIFIED)

| Service UUID | Label | Characteristics | Properties |
| :--- | :--- | :--- | :--- |
| `00001801-0000-1000-8000-00805f9b34fb` | Generic Attribute (SIG) | `00002a05-...` | `INDICATE` |
| `00001800-0000-1000-8000-00805f9b34fb` | Generic Access (SIG) | `2a00`, `2a01`, `2a04`, `2aa6` | `READ` |
| `0000180a-0000-1000-8000-00805f9b34fb` | Device Information (SIG) | `2a25`, `2a27`, `2a26`, `2a23` | `READ` |
| `6e40fff0-b5a3-f393-e0a9-e50e24dcca9e` | Command Channel (NUS-variant) | `6e400002-b5a3-f393-e0a9-e50e24dcca9e` | `WRITE, WRITE_NO_RSP` |
|  |  | `6e400003-b5a3-f393-e0a9-e50e24dcca9e` | `NOTIFY` (CCCD `0x2902`) |
| `de5bf728-d711-4e47-af26-65e3012a5dc7` | Bulk Data Channel | `de5bf72a-d711-4e47-af26-65e3012a5dc7` | `WRITE, WRITE_NO_RSP` |
|  |  | `de5bf729-d711-4e47-af26-65e3012a5dc7` | `NOTIFY` (CCCD `0x2902`) |
| `0000fee7-0000-1000-8000-00805f9b34fb` | Legacy Stub | (3 chars, read/notify/indicate) | Legacy companion stub |

## 3. Command channel framing & checksum (VERIFIED)
- Fixed **16-byte frames** over `6e400002` (write) and `6e400003` (notify).
- Byte `0`: command ID.
- Bytes `1..14`: payload (zero-padded).
- Byte `15`: **`sum(bytes[0..14]) and 0xFF`** (modulo 256, NOT 255). Proven by live response `43 ff 00..00 42` (`(0x43 + 0xFF) & 0xFF = 0x42`).

## 4. Captured live frames (VERIFIED)

| Feature | TX / RX | Hex (16 bytes) | Confidence & Meaning |
| :--- | :--- | :--- | :--- |
| Battery / State (`0x03`) | TX | `03000000000000000000000000000003` | VERIFIED request |
| Battery / State (`0x03`) | RX | `03640000000000000000000000000067` | VERIFIED: `byte[1]=0x64` (`100%`), `byte[2]=0x00` (not charging) |
| Activity Day 0 Full (`0x43`) | TX | `43000f005f01000000000000000000b2` | VERIFIED from `com.pebble.ring.app` HCI snoop: `interval=15m`, `start=0`, `end=95 (0x5F)`, `flag=1` (calories in `0.01 kcal` = 10 cal units) |
| Activity Header (`0x43 0xF0`) | RX | `43f0090100000000000000000000003d` | VERIFIED: `byte[1]=0xF0`, `byte[2]=count` (`9` slot packets follow) |
| Activity Slot (`0x43`, `flag=1`) | RX | `4326122600000937045301da00000013` | VERIFIED (`2026-12-26 00:00`, slot `0`, pkt `0/9`): `cal10=1079` (`10.79 kcal`), `steps=339`, `dist=218m` |
| Activity Slot (`0x43`, `flag=0`) | RX | `43261226000001262a5301da00000020` | VERIFIED (`flag=0` returns only 1st slot, `cal=10790` = `10.79 kcal`, `steps=339`, `dist=218m`) |
| Activity Day No-Data (`0x43`) | RX | `43ff0000000000000000000000000042` | VERIFIED no-data / end marker (`0xFF`) |
| Today Live Totals (`0x48`) | TX / RX | `4800...48` / `4800072400000000dd6800047f002e69` | VERIFIED: `steps=u16BE(2..3)=1828`, `cal=u24BE(7..9)=56680` (`56.68 kcal`), `dist=u24BE(10..12)=1151m` (matches sum of 9 `0x43` slots exactly) |
| Heart Rate Log (`0x15`) | TX / RX | `155419306b...1d` / `15001805...32` + `1501..1517` | VERIFIED from snoop: 24 pkts, 5-min slots (`0..287`), local epoch LE32. Firmware quirk: yesterday's `15 01` checksum covered `bytes[0..5]` only |
| Stress Log (`0x37`) | TX / RX | `3700...37` / `3700051e...5a` + `3701..3704` | VERIFIED from snoop: 5 pkts, 30-min slots (`0..47`), 21 values (`25..65`) |
| HRV Log (`0x39`) | TX / RX | `3900...39` / `3900051e...5c` + `3901..3904` | VERIFIED from snoop: 5 pkts, 30-min slots (`0..47`), 10 values (`35..50 ms`) |
| Big Data SpO2 (`0xBC 0x2A`) | TX / RX | `bc2a0100ff00ff` / `bc2a62001e26...` | VERIFIED from snoop: `len=98`, `CRC16/MODBUS=0x261E`, `payload[0..1]=01 00`, values in `70..100` (`96%..99%`) |
| Unsolicited Event (`0x73`) | RX | `73010000000000000000000000000074` | CAPTURED: valid checksum, exact event meaning pending |
| Unsolicited Event (`0x73`) | RX | `732c000000000000000000000000009f` | CAPTURED: valid checksum (`0x73 + 0x2C = 0x9F`), exact meaning pending |
| Big Data Sleep (`0xBC 0x27`) | TX | `bc270200c0700001` / `bc2702008180ff01` | VERIFIED exact requests from `com.pebble.ring.app` (`day=0` and `all=0xFF`, mode `0x01`, `CRC16/MODBUS`) |
| Big Data Sleep Empty (`0xBC 0x27`) | RX | `bc270100bf4000` | VERIFIED on `de5bf729` even for `com.pebble.ring.app`: `len=1`, `CRC16/MODBUS([0x00])=0x40BF`, `payload=[0x00]` (`0` sleep nights stored) |
| Big Data Nap/Sleep Extra (`0xBC 0x3E`) | RX | `bc3e0100bf4000` | VERIFIED on `de5bf729`: band also replies `0` entries alongside `BC 27` |
| Live Heart Rate Start (`0x69`) | TX | `6901010000000000000000000000006b` | VERIFIED request (`type=0x01`, `action=0x01`) |
| Live Heart Rate Warmup (`0x69`) | RX | `690100000000d8020000000000000044` | VERIFIED: `byte[2]=0` (ok), `byte[3]=0` (still measuring; `bytes[6..7]` vary while sampling, ~25s to lock) |
| Live Heart Rate Result (`0x69`) | RX | `690100650000160200000000000000e7` | VERIFIED: `byte[2]=0`, `byte[3]=0x65` (`101 bpm`) |
| Live Heart Rate Stop (`0x6A`) | TX | `6a01000000000000000000000000006b` | VERIFIED stop request |
| Live Heart Rate Stop ACK (`0x6A`) | RX | `6a0165000000000000000000000000d0` | VERIFIED stop ACK echoing final BPM in `byte[2]` (`0x65` = `101`) |
| Live SpO2 Start (`0x69`) | TX | `6903010000000000000000000000006d` | VERIFIED request (`type=0x03`, `action=0x01`) |
| Live SpO2 Result (`0x69`) | RX | `690300600100000000000000000000cd` | VERIFIED: `byte[2]=0`, `byte[3]=0x60` (`96%`), `byte[4]=0x01` (~26s to lock) |
| Live SpO2 Stop (`0x6A`) | TX | `6a03000000000000000000000000006d` | VERIFIED stop request |
| Live SpO2 Stop ACK (`0x6A`) | RX | `6a0360000000000000000000000000cd` | VERIFIED stop ACK echoing final SpO2% in `byte[2]` (`0x60` = `96`) |

## 5. Pending verification (NOT YET DECODED)
- Non-empty `de5bf728` Bulk Data `0xBC 0x27` sleep payload (even `com.pebble.ring.app` received `payload=[0x00]` on all 3 syncs on `2026-12-26`; check whether the official app displayed cached/cloud sleep or requires another night after pairing reset).
- Exact slot-timestamp offset inside `0xBC 0x2A` SpO2 payload (values `96%..99%` are decoded cleanly; timestamp mapping awaits correlation with a full night).
- Exact event meanings of unsolicited `0x73` packets (`0x01`, `0x2C`).
- Firmware / OTA writes are intentionally **never** attempted.
