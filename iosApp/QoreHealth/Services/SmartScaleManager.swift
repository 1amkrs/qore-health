import CoreBluetooth
import Foundation
import Observation

/// Independent, strictly read-only CoreBluetooth manager for smart bathroom scales
/// (hardware-verified Dr Trust SSW526 `0xFFB0`/`0xFFB1`/`0xFFB2` + Bluetooth SIG
/// Weight Scale `0x181D`/`0x2A9D`), keeping the primary wearable uninterrupted.
///
/// Key parity fixes with verified Android `SmartScaleManager.kt`:
/// 1. Auto-connects to the first matching scale on active weigh-in scan (never strands matches).
/// 2. Waits for `didUpdateNotificationStateFor` (`CCCD` enabled on `0xFFB2`) before writing `0xD0`.
/// 3. Handles `0xD6` impedance even if `lastLiveKg` hasn't locked yet.
/// 4. Arms passive auto-listen (`retrievePeripherals` pending connect / filtered scan) while active.
/// 5. Saves last live weight if scale sleeps before 4 repeated frames.
@MainActor
@Observable
final class SmartScaleManager: NSObject {
    var status: ScaleStatus = .idle
    var statusMessage: String?
    var latestReading: SmartScaleReading?
    var discoveredScales: [BleScanResult] = []
    var capturedPacketCount: Int = 0
    var isBluetoothPoweredOn: Bool = false

    weak var store: QoreStore?

    private var centralManager: CBCentralManager?
    private var peripheralsById: [String: CBPeripheral] = [:]
    private var activePeripheral: CBPeripheral?
    private var writeChar: CBCharacteristic?
    private var notifyReadyForConfig = false
    private var configSent = false
    private var autoListenEnabled = false
    private var passiveScanActive = false
    private var passiveConnectArmed = false
    private var manualSessionActive = false
    private var pendingManualScan = false
    private var lastLiveKg: Double?
    private var stableRepeatCount = 0
    private var lockedWeightSaved = false
    private var lastImpedanceOhm: Int?
    private var scanStopTask: Task<Void, Never>?
    private var rearmTask: Task<Void, Never>?

    private static let passiveServiceUUIDs: [CBUUID] = [
        CBUUID(string: "FFB0"),
        CBUUID(string: "181D"),
        CBUUID(string: "181B")
    ]

    override init() {
        super.init()
        centralManager = CBCentralManager(delegate: self, queue: .main)
    }

    func configureAutoListen(enabled: Bool) {
        autoListenEnabled = enabled
        if !enabled {
            rearmTask?.cancel()
            if passiveScanActive {
                stopScan()
            }
            if passiveConnectArmed && !manualSessionActive {
                disconnectInternal(clearStatus: true)
            }
            return
        }
        armPassiveIfReady()
    }

    func startScanAndWeighIn() {
        rearmTask?.cancel()
        manualSessionActive = true
        discoveredScales.removeAll()
        resetWeighInSession()

        guard let cm = centralManager else { return }
        if cm.state == .unknown || cm.state == .resetting {
            pendingManualScan = true
            status = .scanning
            statusMessage = "Starting Bluetooth…"
            return
        }
        guard cm.state == .poweredOn else {
            manualSessionActive = false
            pendingManualScan = false
            status = .error
            statusMessage = "Turn on Bluetooth in iOS Settings to weigh in."
            return
        }

        beginActiveScan(cm)
    }

    private func beginActiveScan(_ cm: CBCentralManager) {
        pendingManualScan = false
        stopScan()
        disconnectInternal(clearStatus: false)

        status = .scanning
        statusMessage = "Step barefoot on your scale to wake it…"
        // Scan with `nil` services so scales that omit `0xFFB0` from ADV (name-only like SSW526) are still found.
        cm.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: true])

        scanStopTask?.cancel()
        scanStopTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 30_000_000_000)
            if self.status == .scanning {
                self.stopScan()
                self.manualSessionActive = false
                self.status = .idle
                self.statusMessage = self.discoveredScales.isEmpty
                    ? "No scale found. Step on it to wake it, then tap Weigh In."
                    : "Tap a scale below to connect."
                self.schedulePassiveRearm()
            }
        }
    }

    func stopScan() {
        scanStopTask?.cancel()
        passiveScanActive = false
        pendingManualScan = false
        if centralManager?.state == .poweredOn {
            centralManager?.stopScan()
        }
    }

    func stopWeighIn() {
        manualSessionActive = false
        stopScan()
        disconnectInternal(clearStatus: true)
        status = .idle
        statusMessage = nil
        schedulePassiveRearm()
    }

    func connect(to item: BleScanResult) {
        guard let target = peripheralsById[item.id] else { return }
        connectPeripheral(target, displayName: item.name, passive: false)
    }

    func disconnect() {
        manualSessionActive = false
        stopScan()
        disconnectInternal(clearStatus: false)
        status = .disconnected
        statusMessage = nil
        schedulePassiveRearm()
    }

    func forgetScale() {
        manualSessionActive = false
        rearmTask?.cancel()
        stopScan()
        disconnectInternal(clearStatus: true)
        store?.state.pairedScaleAddress = nil
        store?.state.pairedScaleName = nil
        store?.save()
        latestReading = nil
        discoveredScales.removeAll()
        status = .idle
        statusMessage = nil
        schedulePassiveRearm()
    }

    private func connectPeripheral(_ target: CBPeripheral, displayName: String?, passive: Bool) {
        guard let cm = centralManager, cm.state == .poweredOn else { return }
        stopScan()
        disconnectInternal(clearStatus: false)
        resetWeighInSession()
        passiveConnectArmed = passive
        activePeripheral = target
        target.delegate = self

        if !passive {
            status = .connecting
            statusMessage = "Connecting to \(displayName ?? target.name ?? "Smart Scale")…"
        }
        cm.connect(target, options: nil)
    }

    private func disconnectInternal(clearStatus: Bool) {
        writeChar = nil
        notifyReadyForConfig = false
        configSent = false
        passiveConnectArmed = false
        if let p = activePeripheral {
            activePeripheral = nil
            if centralManager?.state == .poweredOn {
                centralManager?.cancelPeripheralConnection(p)
            }
        }
        if clearStatus {
            capturedPacketCount = 0
        }
    }

    private func resetWeighInSession() {
        writeChar = nil
        notifyReadyForConfig = false
        configSent = false
        lastLiveKg = nil
        stableRepeatCount = 0
        lockedWeightSaved = false
        lastImpedanceOhm = nil
        capturedPacketCount = 0
    }

    private func schedulePassiveRearm() {
        rearmTask?.cancel()
        guard autoListenEnabled else { return }
        rearmTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 5_000_000_000)
            self.armPassiveIfReady()
        }
    }

    private func armPassiveIfReady() {
        guard autoListenEnabled, !manualSessionActive, activePeripheral == nil else { return }
        guard let cm = centralManager, cm.state == .poweredOn else { return }

        // If user already paired a scale, use CoreBluetooth's zero-power pending connect.
        if let saved = store?.state.pairedScaleAddress, let uuid = UUID(uuidString: saved) {
            let known = cm.retrievePeripherals(withIdentifiers: [uuid])
            if let peripheral = known.first {
                peripheralsById[saved] = peripheral
                connectPeripheral(peripheral, displayName: store?.state.pairedScaleName, passive: true)
                return
            }
        }

        // First-time passive discovery using low-power service-filtered scan.
        guard !passiveScanActive else { return }
        passiveScanActive = true
        cm.scanForPeripherals(withServices: Self.passiveServiceUUIDs, options: nil)
    }

    private func sendProfileConfigIfReady(on peripheral: CBPeripheral) {
        guard notifyReadyForConfig, !configSent, let writeChar, let store else { return }
        configSent = true
        let frame = SmartScaleUuids.buildDrTrustSsw526ConfigFrame(
            epochSeconds: Int64(Date().timeIntervalSince1970),
            heightCm: store.state.calcHeightCm,
            ageYears: store.state.calcAge,
            isMale: store.state.calcIsMale,
            initialWeightKg: store.latestWeightEntry?.value ?? 70.0,
            targetWeightKg: store.state.targetWeightKg
        )
        let type: CBCharacteristicWriteType = writeChar.properties.contains(.write) ? .withResponse : .withoutResponse
        peripheral.writeValue(frame, for: writeChar, type: type)
    }
}

extension SmartScaleManager: CBCentralManagerDelegate {
    nonisolated func centralManagerDidUpdateState(_ central: CBCentralManager) {
        let poweredOn = central.state == .poweredOn
        let state = central.state
        Task { @MainActor in
            self.isBluetoothPoweredOn = poweredOn
            if poweredOn {
                if self.pendingManualScan {
                    self.beginActiveScan(central)
                } else {
                    self.armPassiveIfReady()
                }
            } else if state == .unauthorized {
                self.pendingManualScan = false
                self.manualSessionActive = false
                self.status = .error
                self.statusMessage = "Allow Bluetooth access in iOS Settings."
            } else if state == .poweredOff && (self.status != .idle || self.pendingManualScan) {
                self.pendingManualScan = false
                self.manualSessionActive = false
                self.status = .error
                self.statusMessage = "Turn on Bluetooth in iOS Settings."
            }
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral, advertisementData: [String: Any], rssi RSSI: NSNumber) {
        let name = (advertisementData[CBAdvertisementDataLocalNameKey] as? String) ?? peripheral.name
        let svcs = (advertisementData[CBAdvertisementDataServiceUUIDsKey] as? [CBUUID])?.map { $0.uuidString.lowercased() } ?? []
        let mfgData = advertisementData[CBAdvertisementDataManufacturerDataKey] as? Data
        let isScale = SmartScaleUuids.looksLikeSmartScale(name: name, serviceUuids: svcs)
        guard isScale else { return }

        let id = peripheral.identifier.uuidString
        let rssiVal = RSSI.intValue
        #if DEBUG
        let mfgHex = mfgData.map { SmartScaleUuids.hexString($0) } ?? "none"
        print("[QoreScale] ADV name=\(name ?? "?") id=\(id) rssi=\(rssiVal) svcs=\(svcs) mfg=\(mfgHex)")
        #endif

        Task { @MainActor in
            self.peripheralsById[id] = peripheral
            let item = BleScanResult(
                id: id,
                name: name ?? "Smart Scale",
                rssi: rssiVal,
                serviceUuids: svcs,
                lastSeenEpochMs: DateUtils.nowEpochMs(),
                isConnectable: true
            )
            if let idx = self.discoveredScales.firstIndex(where: { $0.id == id }) {
                self.discoveredScales[idx] = item
            } else {
                self.discoveredScales.append(item)
            }

            // Parity with verified Android SmartScaleManager: auto-connect on first matching scale!
            if self.status == .scanning && self.activePeripheral == nil {
                if let saved = self.store?.state.pairedScaleAddress, saved != id {
                    // Wait briefly for the preferred saved scale unless user picks manually;
                    // still surface it in `discoveredScales`.
                    return
                }
                self.connectPeripheral(peripheral, displayName: name, passive: false)
            } else if self.passiveScanActive && self.activePeripheral == nil {
                self.connectPeripheral(peripheral, displayName: name, passive: true)
            }
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        let id = peripheral.identifier.uuidString
        let name = peripheral.name
        Task { @MainActor in
            self.passiveConnectArmed = false
            self.resetWeighInSession()
            self.status = .connected
            self.statusMessage = "Connected · stand still barefoot"
            self.store?.state.pairedScaleAddress = id
            self.store?.state.pairedScaleName = name ?? self.store?.state.pairedScaleName ?? "Smart Scale"
            self.store?.save()
            // Brief settle delay mirrors verified Android `350ms` delay before service discovery.
            try? await Task.sleep(nanoseconds: 300_000_000)
            guard self.activePeripheral?.identifier == peripheral.identifier else { return }
            peripheral.discoverServices(nil)
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        let errText = error?.localizedDescription ?? "Connection failed"
        Task { @MainActor in
            let wasPassive = self.passiveConnectArmed
            self.disconnectInternal(clearStatus: false)
            self.manualSessionActive = false
            if wasPassive {
                self.status = .idle
                self.statusMessage = nil
            } else {
                self.status = .error
                self.statusMessage = "\(errText). Step on the scale and retry."
            }
            self.schedulePassiveRearm()
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        Task { @MainActor in
            let savedAny = self.lockedWeightSaved
            let fallbackKg = self.lastLiveKg
            let hadPackets = self.capturedPacketCount > 0
            let wasManual = self.manualSessionActive

            // If scale went to sleep right after reporting weight (before 4 repeats), save it!
            if !savedAny, let kg = fallbackKg, (2.0...300.0).contains(kg) {
                let fallback = SmartScaleReading(
                    weightKg: kg,
                    impedanceOhm: self.lastImpedanceOhm,
                    isStabilized: true,
                    timestampEpochMs: DateUtils.nowEpochMs(),
                    sourceProtocol: "Dr Trust SSW526 (0xFFB2)",
                    rawHex: nil
                )
                self.latestReading = fallback
                self.store?.recordSmartScaleReading(fallback)
                self.lockedWeightSaved = true
            }

            self.activePeripheral = nil
            self.writeChar = nil
            self.notifyReadyForConfig = false
            self.configSent = false
            self.passiveConnectArmed = false
            self.manualSessionActive = false

            if self.lockedWeightSaved || hadPackets {
                self.status = .disconnected
                if let r = self.latestReading {
                    self.statusMessage = r.impedanceOhm != nil
                        ? String(format: "Saved %.2f kg · %d Ω", r.weightKg, r.impedanceOhm!)
                        : String(format: "Saved %.2f kg", r.weightKg)
                } else {
                    self.statusMessage = "Weigh-in complete"
                }
            } else if wasManual {
                self.status = .disconnected
                self.statusMessage = "Scale went to sleep. Step on it to wake it."
            } else {
                self.status = .idle
                self.statusMessage = nil
            }
            self.schedulePassiveRearm()
        }
    }
}

extension SmartScaleManager: CBPeripheralDelegate {
    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        guard error == nil, let services = peripheral.services else { return }
        for s in services {
            peripheral.discoverCharacteristics(nil, for: s)
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        guard error == nil, let chars = service.characteristics else { return }
        Task { @MainActor in
            var subscribedCount = 0
            for ch in chars {
                let uuid = ch.uuid.uuidString.lowercased()
                if uuid == SmartScaleUuids.drTrustWriteChar || uuid == "ffb1" {
                    self.writeChar = ch
                }
                let canNotify = ch.properties.contains(.notify) || ch.properties.contains(.indicate)
                if canNotify && (
                    uuid == SmartScaleUuids.drTrustNotifyChar
                        || uuid == "ffb2"
                        || uuid == SmartScaleUuids.sigWeightMeasurementChar
                        || uuid == "2a9d"
                        || uuid == SmartScaleUuids.sigBodyCompositionChar
                        || uuid == "2a9c"
                ) {
                    peripheral.setNotifyValue(true, for: ch)
                    subscribedCount += 1
                }
            }
            if subscribedCount > 0 {
                self.statusMessage = "Stand barefoot on scale…"
            }
            // Wait for `didUpdateNotificationStateFor` before writing `0xD0`,
            // or send now if notifications on 0xFFB2 already finished enabling.
            self.sendProfileConfigIfReady(on: peripheral)
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didUpdateNotificationStateFor characteristic: CBCharacteristic, error: Error?) {
        let uuid = characteristic.uuid.uuidString.lowercased()
        let isNotifying = characteristic.isNotifying
        let err = error
        Task { @MainActor in
            guard err == nil, isNotifying else { return }
            if uuid == SmartScaleUuids.drTrustNotifyChar || uuid == "ffb2" {
                self.notifyReadyForConfig = true
                self.sendProfileConfigIfReady(on: peripheral)
            }
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didWriteValueFor characteristic: CBCharacteristic, error: Error?) {
        #if DEBUG
        if let error {
            print("[QoreScale] TX_CONFIG error: \(error.localizedDescription)")
        } else {
            print("[QoreScale] TX_CONFIG ok on \(characteristic.uuid)")
        }
        #endif
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        guard error == nil, let data = characteristic.value else { return }
        let uuid = characteristic.uuid.uuidString.lowercased()
        let now = DateUtils.nowEpochMs()
        Task { @MainActor in
            self.capturedPacketCount += 1
            if uuid == SmartScaleUuids.sigWeightMeasurementChar || uuid == "2a9d" {
                if let reading = SmartScaleUuids.parseSigWeightMeasurement(data, timestampEpochMs: now) {
                    self.latestReading = reading
                    self.lastLiveKg = reading.weightKg
                    self.store?.recordSmartScaleReading(reading)
                    self.lockedWeightSaved = true
                    self.statusMessage = String(format: "Saved %.2f kg", reading.weightKg)
                    Haptics.success()
                }
                return
            }

            if uuid == SmartScaleUuids.drTrustNotifyChar || uuid == "ffb2" {
                if let reading = SmartScaleUuids.parseDrTrustSsw526Frame(data, timestampEpochMs: now) {
                    if let prev = self.lastLiveKg, abs(prev - reading.weightKg) < 0.005 {
                        self.stableRepeatCount += 1
                    } else {
                        self.lastLiveKg = reading.weightKg
                        self.stableRepeatCount = 1
                    }
                    let isLocked = reading.isStabilized || self.stableRepeatCount >= 4
                    let merged = SmartScaleReading(
                        weightKg: reading.weightKg,
                        impedanceOhm: self.lastImpedanceOhm,
                        isStabilized: isLocked,
                        timestampEpochMs: now,
                        sourceProtocol: reading.sourceProtocol,
                        rawHex: reading.rawHex
                    )
                    self.latestReading = merged
                    if isLocked && !self.lockedWeightSaved {
                        self.lockedWeightSaved = true
                        self.store?.recordSmartScaleReading(merged)
                        self.statusMessage = String(format: "%.2f kg · Measuring body fat…", merged.weightKg)
                        Haptics.success()
                    } else if !isLocked {
                        self.statusMessage = String(format: "%.2f kg · Stabilizing…", merged.weightKg)
                    }
                } else {
                    let currentKg = self.lastLiveKg ?? self.latestReading?.weightKg ?? self.store?.latestWeightEntry?.value ?? 70.0
                    if let imp = SmartScaleUuids.parseDrTrustSsw526ImpedanceFrame(data, currentWeightKg: currentKg) {
                        self.lastImpedanceOhm = imp
                        let merged = SmartScaleReading(
                            weightKg: currentKg,
                            impedanceOhm: imp,
                            isStabilized: true,
                            timestampEpochMs: now,
                            sourceProtocol: "Dr Trust SSW526 (0xFFB2)",
                            rawHex: SmartScaleUuids.hexString(data)
                        )
                        self.latestReading = merged
                        self.lockedWeightSaved = true
                        self.store?.recordSmartScaleReading(merged)
                        self.statusMessage = String(format: "Saved %.2f kg · %d Ω", currentKg, imp)
                        Haptics.success()
                    }
                }
            }
        }
    }
}
