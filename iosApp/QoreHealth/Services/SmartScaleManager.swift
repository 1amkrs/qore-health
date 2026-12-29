import CoreBluetooth
import Foundation
import Observation

/// Independent, strictly read-only CoreBluetooth manager for smart bathroom scales
/// (verified Dr Trust SSW526 + Bluetooth SIG Weight Scale `0x181D` / `0x2A9D`),
/// keeping the primary wearable connection uninterrupted.
@MainActor
@Observable
final class SmartScaleManager: NSObject {
    var status: ScaleStatus = .idle
    var statusMessage: String?
    var latestReading: SmartScaleReading?
    var discoveredScales: [BleScanResult] = []
    var capturedPacketCount: Int = 0

    weak var store: QoreStore?

    private var centralManager: CBCentralManager?
    private var peripheralsById: [String: CBPeripheral] = [:]
    private var activePeripheral: CBPeripheral?
    private var writeChar: CBCharacteristic?
    private var configSent = false
    private var lastLiveKg: Double?
    private var stableRepeatCount = 0
    private var lockedWeightSaved = false
    private var lastImpedanceOhm: Int?
    private var scanStopTask: Task<Void, Never>?

    override init() {
        super.init()
        centralManager = CBCentralManager(delegate: self, queue: .main)
    }

    func startScanAndWeighIn() {
        guard let cm = centralManager else { return }
        guard cm.state == .poweredOn else {
            status = .error
            statusMessage = "Turn on Bluetooth in Settings to connect your scale."
            return
        }
        discoveredScales.removeAll()
        status = .scanning
        statusMessage = "Step barefoot on your scale to wake it…"
        resetWeighInSession()

        cm.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: true])

        scanStopTask?.cancel()
        scanStopTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 25_000_000_000)
            if self.status == .scanning {
                self.stopScan()
                self.status = .idle
                self.statusMessage = self.discoveredScales.isEmpty ? "No scale found nearby. Tap Scan & step on the scale." : nil
            }
        }
    }

    func stopScan() {
        scanStopTask?.cancel()
        centralManager?.stopScan()
    }

    func connect(to item: BleScanResult) {
        guard let cm = centralManager, let target = peripheralsById[item.id] else { return }
        stopScan()
        status = .connecting
        statusMessage = "Connecting to \(item.name ?? "Smart Scale")…"
        resetWeighInSession()
        activePeripheral = target
        target.delegate = self
        cm.connect(target, options: nil)
    }

    func disconnect() {
        stopScan()
        if let p = activePeripheral {
            centralManager?.cancelPeripheralConnection(p)
        }
        activePeripheral = nil
        writeChar = nil
        status = .disconnected
        statusMessage = nil
    }

    func forgetScale() {
        disconnect()
        store?.state.pairedScaleAddress = nil
        store?.state.pairedScaleName = nil
        store?.save()
        latestReading = nil
        status = .idle
    }

    private func resetWeighInSession() {
        configSent = false
        lastLiveKg = nil
        stableRepeatCount = 0
        lockedWeightSaved = false
        lastImpedanceOhm = nil
    }

    private func sendProfileConfigIfNeeded(on peripheral: CBPeripheral) {
        guard !configSent, let writeChar, let store else { return }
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
        Task { @MainActor in
            if central.state != .poweredOn && self.status != .idle {
                self.status = .disconnected
            }
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral, advertisementData: [String: Any], rssi RSSI: NSNumber) {
        let name = (advertisementData[CBAdvertisementDataLocalNameKey] as? String) ?? peripheral.name
        let svcs = (advertisementData[CBAdvertisementDataServiceUUIDsKey] as? [CBUUID])?.map { $0.uuidString.lowercased() } ?? []
        guard SmartScaleUuids.looksLikeSmartScale(name: name, serviceUuids: svcs) else { return }
        let id = peripheral.identifier.uuidString
        let rssiVal = RSSI.intValue

        Task { @MainActor in
            self.peripheralsById[id] = peripheral
            let item = BleScanResult(id: id, name: name ?? "Smart Scale", rssi: rssiVal, serviceUuids: svcs, lastSeenEpochMs: DateUtils.nowEpochMs(), isConnectable: true)
            if let idx = self.discoveredScales.firstIndex(where: { $0.id == id }) {
                self.discoveredScales[idx] = item
            } else {
                self.discoveredScales.append(item)
            }

            if self.status == .scanning, let saved = self.store?.state.pairedScaleAddress, saved == id {
                self.connect(to: item)
            }
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        Task { @MainActor in
            self.status = .connected
            self.statusMessage = "Connected · stand still barefoot"
            self.store?.state.pairedScaleAddress = peripheral.identifier.uuidString
            self.store?.state.pairedScaleName = peripheral.name ?? "Smart Scale"
            self.store?.save()
            peripheral.discoverServices(nil)
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        Task { @MainActor in
            self.activePeripheral = nil
            self.writeChar = nil
            self.status = .disconnected
            if self.lockedWeightSaved {
                self.statusMessage = "Weigh-in saved"
            }
        }
    }
}

extension SmartScaleManager: CBPeripheralDelegate {
    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        guard let services = peripheral.services else { return }
        for s in services {
            peripheral.discoverCharacteristics(nil, for: s)
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        guard let chars = service.characteristics else { return }
        Task { @MainActor in
            for ch in chars {
                let uuid = ch.uuid.uuidString.lowercased()
                if uuid == SmartScaleUuids.drTrustWriteChar {
                    self.writeChar = ch
                } else if uuid == SmartScaleUuids.drTrustNotifyChar || uuid == SmartScaleUuids.sigWeightMeasurementChar || uuid == SmartScaleUuids.sigBodyCompositionChar {
                    peripheral.setNotifyValue(true, for: ch)
                }
            }
            if self.writeChar != nil {
                self.sendProfileConfigIfNeeded(on: peripheral)
            }
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        guard error == nil, let data = characteristic.value else { return }
        let uuid = characteristic.uuid.uuidString.lowercased()
        let now = DateUtils.nowEpochMs()
        Task { @MainActor in
            self.capturedPacketCount += 1
            if uuid == SmartScaleUuids.sigWeightMeasurementChar {
                if let reading = SmartScaleUuids.parseSigWeightMeasurement(data, timestampEpochMs: now) {
                    self.latestReading = reading
                    self.store?.recordSmartScaleReading(reading)
                    self.lockedWeightSaved = true
                    self.statusMessage = String(format: "Saved %.2f kg", reading.weightKg)
                }
                return
            }
            if uuid == SmartScaleUuids.drTrustNotifyChar {
                if let reading = SmartScaleUuids.parseDrTrustSsw526Frame(data, timestampEpochMs: now) {
                    if let prev = self.lastLiveKg, abs(prev - reading.weightKg) < 0.01 {
                        self.stableRepeatCount += 1
                    } else {
                        self.lastLiveKg = reading.weightKg
                        self.stableRepeatCount = 1
                    }
                    let merged = SmartScaleReading(
                        weightKg: reading.weightKg,
                        impedanceOhm: self.lastImpedanceOhm,
                        isStabilized: reading.isStabilized || self.stableRepeatCount >= 4,
                        timestampEpochMs: now,
                        sourceProtocol: reading.sourceProtocol,
                        rawHex: reading.rawHex
                    )
                    self.latestReading = merged
                    if merged.isStabilized && !self.lockedWeightSaved {
                        self.lockedWeightSaved = true
                        self.store?.recordSmartScaleReading(merged)
                        self.statusMessage = String(format: "Locked %.2f kg", merged.weightKg)
                        Haptics.success()
                    }
                } else if let currentKg = self.lastLiveKg, let imp = SmartScaleUuids.parseDrTrustSsw526ImpedanceFrame(data, currentWeightKg: currentKg) {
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
                    self.store?.recordSmartScaleReading(merged)
                    self.statusMessage = String(format: "Saved %.2f kg · %d Ω", currentKg, imp)
                    Haptics.success()
                }
            }
        }
    }
}
