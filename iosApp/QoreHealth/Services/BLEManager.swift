import CoreBluetooth
import Foundation
import Observation

/// Real CoreBluetooth transport implementing the verified Pebble Qore PFB94
/// read-only protocol (`6e40fff0` + `de5bf728`) alongside universal Bluetooth SIG sensors.
/// Never fabricates sensor data or sends firmware/reset writes.
@MainActor
@Observable
final class BLEManager: NSObject {
    var connectionState: BleConnectionState = .disconnected
    var isBluetoothPoweredOn: Bool = false
    var scanResults: [BleScanResult] = []
    var connectedDevice: BleScanResult?
    var activeCapabilities: Set<WearableCapability> = []
    var batteryReading: QoreBatteryReading?
    var liveSensorStatus = LiveSensorStatus()
    var liveTelemetry = LiveFitnessTelemetry()
    var lastError: String?
    var lastSyncMessage: String?
    var isSyncing: Bool = false

    weak var store: QoreStore?

    private var centralManager: CBCentralManager?
    private var peripheralsById: [String: CBPeripheral] = [:]
    private var activePeripheral: CBPeripheral?
    private var commandWriteChar: CBCharacteristic?
    private var bigDataWriteChar: CBCharacteristic?
    private var discoveredServiceUuids: Set<String> = []

    private var pendingActivitySlots: [QoreActivitySlot] = []
    private var latestTodayTotal: QoreTodayTotal?
    private let hrAssembler = QoreHeartRateLogAssembler()
    private let stressAssembler = QoreHalfHourSeriesAssembler(commandId: QoreCommandFrames.cmdStressLog)
    private let hrvAssembler = QoreHalfHourSeriesAssembler(commandId: QoreCommandFrames.cmdHrvLog)
    private let bigDataAssembler = BigDataFrameAssembler()
    private var rrWindow: [Int] = []
    private var userInitiatedDisconnect = false
    private var syncFinishTask: Task<Void, Never>?

    override init() {
        super.init()
        centralManager = CBCentralManager(delegate: self, queue: .main)
    }

    func startScan() {
        guard let cm = centralManager else { return }
        guard cm.state == .poweredOn else {
            lastError = "Turn on Bluetooth in Settings to scan for wearables."
            return
        }
        lastError = nil
        scanResults.removeAll()
        connectionState = .scanning

        // Include already-connected peripherals (screenless bands stop advertising when paired).
        let knownServices = [
            CBUUID(string: QoreCommandFrames.commandServiceUUID),
            CBUUID(string: StandardSigParsers.svcHeartRate),
            CBUUID(string: StandardSigParsers.svcBattery),
            CBUUID(string: StandardSigParsers.svcPulseOx),
            CBUUID(string: StandardSigParsers.svcRunningSC),
            CBUUID(string: StandardSigParsers.svcCyclingSC)
        ]
        let connected = cm.retrieveConnectedPeripherals(withServices: knownServices)
        for p in connected {
            let id = p.identifier.uuidString
            peripheralsById[id] = p
            upsertScanResult(BleScanResult(
                id: id,
                name: p.name ?? "Connected Wearable",
                rssi: -45,
                serviceUuids: [],
                lastSeenEpochMs: DateUtils.nowEpochMs(),
                isConnectable: true
            ))
        }

        cm.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: false])
    }

    func stopScan() {
        centralManager?.stopScan()
        if connectionState == .scanning {
            connectionState = connectedDevice != nil ? .connected : .disconnected
        }
    }

    func connect(to result: BleScanResult) {
        guard let cm = centralManager else { return }
        stopScan()
        userInitiatedDisconnect = false
        lastError = nil
        connectionState = .connecting

        var peripheral = peripheralsById[result.id]
        if peripheral == nil, let uuid = UUID(uuidString: result.id) {
            peripheral = cm.retrievePeripherals(withIdentifiers: [uuid]).first
        }
        guard let target = peripheral else {
            connectionState = .error
            lastError = "Device is no longer available. Scan again."
            return
        }
        peripheralsById[result.id] = target
        activePeripheral = target
        target.delegate = self
        cm.connect(target, options: nil)
    }

    func reconnectSavedDevice() {
        guard let saved = store?.state.pairedDevice else { return }
        let stub = BleScanResult(
            id: saved.address,
            name: saved.name,
            rssi: -60,
            serviceUuids: [],
            lastSeenEpochMs: DateUtils.nowEpochMs(),
            isConnectable: true
        )
        connect(to: stub)
    }

    func disconnect() {
        userInitiatedDisconnect = true
        syncFinishTask?.cancel()
        if let p = activePeripheral {
            centralManager?.cancelPeripheralConnection(p)
        }
        resetSessionState()
        connectionState = .disconnected
    }

    func forgetPairedDevice() {
        disconnect()
        store?.state.pairedDevice = nil
        store?.save()
        lastError = nil
    }

    func syncNow() {
        guard let p = activePeripheral, let cmd = commandWriteChar else {
            lastError = "No compatible wearable command channel connected."
            return
        }
        isSyncing = true
        lastSyncMessage = "Syncing battery, activity & vitals…"
        pendingActivitySlots.removeAll()
        latestTodayTotal = nil
        hrAssembler.reset()
        stressAssembler.reset()
        hrvAssembler.reset()
        bigDataAssembler.reset()

        writeCommand(QoreCommandFrames.buildBatteryRequest(), to: cmd, on: p)
        writeCommand(QoreCommandFrames.buildTodayTotalRequest(), to: cmd, on: p)

        // Request last 3 days of 15-min activity slots and today's vitals.
        for day in 0...2 {
            writeCommand(QoreCommandFrames.buildActivityDayRequest(dayOffset: day), to: cmd, on: p)
        }
        let tzOffset = Int64(TimeZone.current.secondsFromGMT())
        let startOfTodayLocal = Int64(Calendar.current.startOfDay(for: Date()).timeIntervalSince1970) + tzOffset
        writeCommand(QoreCommandFrames.buildHeartRateLogRequest(localEpochSeconds: startOfTodayLocal), to: cmd, on: p)
        writeCommand(QoreCommandFrames.buildStressLogRequest(dayOffset: 0), to: cmd, on: p)
        writeCommand(QoreCommandFrames.buildHrvLogRequest(dayOffset: 0), to: cmd, on: p)

        if let big = bigDataWriteChar {
            writeCommand(QoreCommandFrames.buildSleepRequest(dayOffsetOrAll: 0xFF), to: big, on: p)
            writeCommand(QoreCommandFrames.buildSpo2HistoryRequest(), to: big, on: p)
        }

        syncFinishTask?.cancel()
        syncFinishTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 5_000_000_000)
            self.finishSyncCycle()
        }
    }

    func startLiveCheck(_ type: RealTimeReadingType) {
        guard let p = activePeripheral, let cmd = commandWriteChar else {
            liveSensorStatus.statusMessage = "Connect your Pebble Qore band first."
            return
        }
        liveSensorStatus.activeType = type
        liveSensorStatus.lastErrorCode = nil
        liveSensorStatus.statusMessage = "Measuring \(type.label) (keep still ~25s)…"
        writeCommand(QoreCommandFrames.buildStartRealTime(type), to: cmd, on: p)
    }

    func stopLiveCheck() {
        if let active = liveSensorStatus.activeType, let p = activePeripheral, let cmd = commandWriteChar {
            writeCommand(QoreCommandFrames.buildStopRealTime(active), to: cmd, on: p)
        }
        liveSensorStatus.activeType = nil
        liveSensorStatus.statusMessage = nil
    }

    private func writeCommand(_ data: Data, to char: CBCharacteristic, on peripheral: CBPeripheral) {
        let type: CBCharacteristicWriteType = char.properties.contains(.write) ? .withResponse : .withoutResponse
        peripheral.writeValue(data, for: char, type: type)
    }

    private func finishSyncCycle() {
        isSyncing = false
        store?.upsertBleActivitySlots(pendingActivitySlots, todayTotal: latestTodayTotal)
        if let addr = connectedDevice?.id {
            let now = DateUtils.nowEpochMs()
            store?.state.pairedDevice?.lastSyncEpochMs = now
            let checkpoint = SyncCheckpoint(
                deviceAddress: addr,
                lastSyncEpochMs: now,
                lastSyncTimeZoneId: TimeZone.current.identifier,
                recordsSynced: pendingActivitySlots.count,
                statusMessage: "Synced \(pendingActivitySlots.count) intervals"
            )
            store?.state.syncCheckpoints.removeAll { $0.deviceAddress == addr }
            store?.state.syncCheckpoints.insert(checkpoint, at: 0)
            store?.save()
        }
        lastSyncMessage = "Synced \(DateUtils.relativeTime(epochMs: DateUtils.nowEpochMs()))"
    }

    private func upsertScanResult(_ item: BleScanResult) {
        if let idx = scanResults.firstIndex(where: { $0.id == item.id }) {
            scanResults[idx] = item
        } else {
            scanResults.append(item)
        }
        scanResults.sort { lhs, rhs in
            let lNamed = !(lhs.name ?? "").isEmpty
            let rNamed = !(rhs.name ?? "").isEmpty
            if lNamed != rNamed { return lNamed }
            return lhs.rssi > rhs.rssi
        }
    }

    private func resetSessionState() {
        activePeripheral = nil
        commandWriteChar = nil
        bigDataWriteChar = nil
        discoveredServiceUuids.removeAll()
        connectedDevice = nil
        activeCapabilities.removeAll()
        liveSensorStatus.activeType = nil
        liveSensorStatus.statusMessage = nil
        isSyncing = false
    }
}

// MARK: - CBCentralManagerDelegate

extension BLEManager: CBCentralManagerDelegate {
    nonisolated func centralManagerDidUpdateState(_ central: CBCentralManager) {
        Task { @MainActor in
            self.isBluetoothPoweredOn = (central.state == .poweredOn)
            if central.state != .poweredOn {
                self.resetSessionState()
                self.connectionState = .disconnected
            }
        }
    }

    nonisolated func centralManager(
        _ central: CBCentralManager,
        didDiscover peripheral: CBPeripheral,
        advertisementData: [String: Any],
        rssi RSSI: NSNumber
    ) {
        let name = (advertisementData[CBAdvertisementDataLocalNameKey] as? String) ?? peripheral.name
        let svcUuids = (advertisementData[CBAdvertisementDataServiceUUIDsKey] as? [CBUUID])?.map { $0.uuidString.lowercased() } ?? []
        let connectable = (advertisementData[CBAdvertisementDataIsConnectable] as? Bool) ?? true
        let id = peripheral.identifier.uuidString
        let rssiVal = RSSI.intValue

        Task { @MainActor in
            self.peripheralsById[id] = peripheral
            self.upsertScanResult(BleScanResult(
                id: id,
                name: name,
                rssi: rssiVal,
                serviceUuids: svcUuids,
                lastSeenEpochMs: DateUtils.nowEpochMs(),
                isConnectable: connectable
            ))
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        Task { @MainActor in
            self.connectionState = .discoveringServices
            let item = self.scanResults.first { $0.id == peripheral.identifier.uuidString }
                ?? BleScanResult(id: peripheral.identifier.uuidString, name: peripheral.name, rssi: -50, serviceUuids: [], lastSeenEpochMs: DateUtils.nowEpochMs(), isConnectable: true)
            self.connectedDevice = item
            self.store?.state.pairedDevice = PairedDeviceInfo(
                name: item.name ?? "Wearable",
                address: item.id,
                protocolVerified: false
            )
            self.store?.save()
            peripheral.discoverServices(nil)
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        Task { @MainActor in
            self.connectionState = .error
            self.lastError = error?.localizedDescription ?? "Failed to connect."
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        Task { @MainActor in
            let wasUser = self.userInitiatedDisconnect
            self.resetSessionState()
            if wasUser {
                self.connectionState = .disconnected
            } else {
                self.connectionState = .disconnected
                self.lastError = error?.localizedDescription ?? "Device disconnected."
            }
        }
    }
}

// MARK: - CBPeripheralDelegate

extension BLEManager: CBPeripheralDelegate {
    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        Task { @MainActor in
            guard let services = peripheral.services else {
                self.connectionState = .connected
                return
            }
            for s in services {
                self.discoveredServiceUuids.insert(s.uuid.uuidString.lowercased())
                peripheral.discoverCharacteristics(nil, for: s)
            }
            self.activeCapabilities = StandardSigParsers.capabilities(for: self.discoveredServiceUuids)
            if self.discoveredServiceUuids.contains(QoreCommandFrames.commandServiceUUID) {
                self.store?.state.pairedDevice?.protocolVerified = true
                self.store?.save()
            }
            self.connectionState = .connected
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        Task { @MainActor in
            guard let chars = service.characteristics else { return }
            for ch in chars {
                let uuid = ch.uuid.uuidString.lowercased()
                switch uuid {
                case QoreCommandFrames.commandWriteCharUUID:
                    self.commandWriteChar = ch
                case QoreCommandFrames.commandNotifyCharUUID:
                    peripheral.setNotifyValue(true, for: ch)
                case QoreCommandFrames.bigDataWriteCharUUID:
                    self.bigDataWriteChar = ch
                case QoreCommandFrames.bigDataNotifyCharUUID:
                    peripheral.setNotifyValue(true, for: ch)
                case StandardSigParsers.chrBatteryLevel,
                     StandardSigParsers.chrFirmwareRev,
                     StandardSigParsers.chrHardwareRev,
                     StandardSigParsers.chrModelNumber:
                    peripheral.readValue(for: ch)
                case StandardSigParsers.chrHeartRateMeas,
                     StandardSigParsers.chrPlxContinuous,
                     StandardSigParsers.chrPlxSpotCheck,
                     StandardSigParsers.chrRscMeas:
                    if ch.properties.contains(.notify) || ch.properties.contains(.indicate) {
                        peripheral.setNotifyValue(true, for: ch)
                    }
                default:
                    break
                }
            }
            if self.commandWriteChar != nil && !self.isSyncing {
                self.syncNow()
            }
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        guard error == nil, let value = characteristic.value else { return }
        let uuid = characteristic.uuid.uuidString.lowercased()
        Task { @MainActor in
            self.handleIncomingValue(uuid: uuid, data: value)
        }
    }

    private func handleIncomingValue(uuid: String, data: Data) {
        switch uuid {
        case QoreCommandFrames.commandNotifyCharUUID:
            if let bat = QoreCommandFrames.parseBatteryResponse(data) {
                batteryReading = bat
                store?.recordBatteryReading(percent: bat.percent, isCharging: bat.isCharging)
            } else if let total = QoreCommandFrames.parseTodayTotal(data) {
                latestTodayTotal = total
                store?.upsertBleActivitySlots(pendingActivitySlots, todayTotal: total)
            } else if let slot = QoreCommandFrames.parseActivitySlot(data, calorieScaleMultiplier: 10) {
                pendingActivitySlots.removeAll { $0.dedupKey == slot.dedupKey }
                pendingActivitySlots.append(slot)
            } else if let rt = QoreCommandFrames.parseRealTimeResponse(data) {
                if rt.isValidValue {
                    let now = DateUtils.nowEpochMs()
                    switch rt.type {
                    case .heartRate:
                        liveSensorStatus.lastHrBpm = rt.value
                        liveSensorStatus.lastHrEpochMs = now
                        liveSensorStatus.statusMessage = "Heart Rate: \(rt.value) bpm"
                        store?.appendLiveHeartRateSample(bpm: rt.value, source: .deviceBLE)
                    case .spo2:
                        liveSensorStatus.lastSpo2Percent = rt.value
                        liveSensorStatus.lastSpo2EpochMs = now
                        liveSensorStatus.statusMessage = "SpO₂: \(rt.value)%"
                        if let iso = store?.todayIso {
                            store?.upsertBleVitalsSeries(dateIso: iso, hrvAvg: nil, stressAvg: nil, spo2Avg: rt.value)
                        }
                    }
                }
            } else if let hrBatch = hrAssembler.acceptBatch(data) {
                let dateIso = DateUtils.localEpochDateIso(hrBatch.localEpochSeconds)
                store?.upsertBleHeartRateLog(dateIso: dateIso, samplesByFiveMinSlot: hrBatch.samplesByFiveMinSlot)
            } else if let stressBatch = stressAssembler.acceptBatch(data) {
                if let iso = store.flatMap({ DateUtils.offsetIsoDate($0.todayIso, byDays: -stressBatch.dayOffset) }) {
                    let vals = Array(stressBatch.valuesByHalfHourSlot.values)
                    if !vals.isEmpty {
                        let avg = Int((Double(vals.reduce(0, +)) / Double(vals.count)).rounded())
                        store?.upsertBleVitalsSeries(dateIso: iso, hrvAvg: nil, stressAvg: avg, spo2Avg: nil)
                    }
                }
            } else if let hrvBatch = hrvAssembler.acceptBatch(data) {
                if let iso = store.flatMap({ DateUtils.offsetIsoDate($0.todayIso, byDays: -hrvBatch.dayOffset) }) {
                    let vals = Array(hrvBatch.valuesByHalfHourSlot.values)
                    if !vals.isEmpty {
                        let avg = Int((Double(vals.reduce(0, +)) / Double(vals.count)).rounded())
                        store?.upsertBleVitalsSeries(dateIso: iso, hrvAvg: avg, stressAvg: nil, spo2Avg: nil)
                    }
                }
            }

        case QoreCommandFrames.bigDataNotifyCharUUID:
            let frames = bigDataAssembler.append(data)
            for f in frames where f.crcValid {
                if f.dataId == QoreCommandFrames.bigDataIdSleep {
                    let nights = QoreCommandFrames.parseSleepBigDataPayload(f.payload)
                    if !nights.isEmpty, let today = store?.todayIso {
                        store?.recordSleepNights(nights, baseDateIso: today)
                    }
                } else if f.dataId == QoreCommandFrames.bigDataIdSpo2 {
                    let byDay = QoreCommandFrames.parseSpo2ByDaysAgo(f.payload)
                    if let today = store?.todayIso {
                        for (daysAgo, vals) in byDay {
                            guard let iso = DateUtils.offsetIsoDate(today, byDays: -daysAgo), !vals.isEmpty else { continue }
                            let avg = Int((Double(vals.reduce(0, +)) / Double(vals.count)).rounded())
                            store?.upsertBleVitalsSeries(dateIso: iso, hrvAvg: nil, stressAvg: nil, spo2Avg: avg)
                        }
                    }
                }
            }

        case StandardSigParsers.chrBatteryLevel:
            if let bat = StandardSigParsers.parseBatteryLevel(data) {
                batteryReading = bat
                store?.recordBatteryReading(percent: bat.percent, isCharging: bat.isCharging)
            }
        case StandardSigParsers.chrHeartRateMeas:
            if let hr = StandardSigParsers.parseHeartRateMeasurement(data) {
                rrWindow.append(contentsOf: hr.rrMs)
                if rrWindow.count > 32 { rrWindow.removeFirst(rrWindow.count - 32) }
                let rmssd = StandardSigParsers.computeRmssdMs(rrWindow)
                liveTelemetry.sourceProtocol = "Bluetooth HR"
                liveTelemetry.lastHrBpm = hr.bpm
                liveTelemetry.lastHrEpochMs = DateUtils.nowEpochMs()
                liveTelemetry.sensorContact = hr.contact
                if let rmssd { liveTelemetry.lastHrvRmssdMs = rmssd }
                store?.appendLiveHeartRateSample(bpm: hr.bpm, source: .deviceBLE)
            }
        case StandardSigParsers.chrPlxContinuous, StandardSigParsers.chrPlxSpotCheck:
            if let plx = StandardSigParsers.parsePlxMeasurement(data) {
                liveTelemetry.lastSpo2Percent = plx.spo2
                liveTelemetry.lastSpo2EpochMs = DateUtils.nowEpochMs()
                if let iso = store?.todayIso {
                    store?.upsertBleVitalsSeries(dateIso: iso, hrvAvg: nil, stressAvg: nil, spo2Avg: plx.spo2)
                }
            }
        case StandardSigParsers.chrRscMeas:
            if let rsc = StandardSigParsers.parseRscMeasurement(data) {
                liveTelemetry.runningSpeedMps = rsc.speedMps
                liveTelemetry.runningCadenceSpm = rsc.cadenceSpm
            }
        case StandardSigParsers.chrFirmwareRev:
            if let str = String(data: data, encoding: .utf8)?.trimmingCharacters(in: .controlCharacters.union(.whitespaces)) {
                store?.state.pairedDevice?.firmwareVersion = str
                store?.save()
            }
        case StandardSigParsers.chrHardwareRev:
            if let str = String(data: data, encoding: .utf8)?.trimmingCharacters(in: .controlCharacters.union(.whitespaces)) {
                store?.state.pairedDevice?.hardwareVersion = str
                store?.save()
            }
        case StandardSigParsers.chrModelNumber:
            if let str = String(data: data, encoding: .utf8)?.trimmingCharacters(in: .controlCharacters.union(.whitespaces)) {
                store?.state.pairedDevice?.model = str
                store?.save()
            }
        default:
            break
        }
    }
}
