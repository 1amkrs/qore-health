import SwiftUI

struct DeviceView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble
    @Environment(SmartScaleManager.self) private var scale

    @State private var showScannerSheet = false
    @State private var showForgetAlert = false

    var body: some View {
        let isConnected = ble.connectionState == .connected
        let saved = store.state.pairedDevice

        List {
            // Hero section with concentric signal radar
            Section {
                VStack(spacing: 16) {
                    ZStack {
                        Circle()
                            .stroke((isConnected ? QoreColors.steps : QoreColors.distance).opacity(0.14), lineWidth: 1)
                            .frame(width: 128, height: 128)
                        Circle()
                            .stroke((isConnected ? QoreColors.steps : QoreColors.distance).opacity(0.24), lineWidth: 1)
                            .frame(width: 100, height: 100)
                        Circle()
                            .fill((isConnected ? QoreColors.steps : QoreColors.distance).opacity(0.16))
                            .frame(width: 76, height: 76)
                        Image(systemName: isConnected ? "applewatch.radiowaves.left.and.right" : "applewatch")
                            .font(.system(size: 34, weight: .semibold))
                            .foregroundStyle(isConnected ? QoreColors.steps : QoreColors.distance)
                    }
                    VStack(spacing: 4) {
                        Text(saved?.name ?? "No Device Paired")
                            .font(.title3.bold())
                        MetricPillBadge(
                            text: ble.connectionState.label,
                            systemImage: isConnected ? "checkmark.circle.fill" : "dot.radiowaves.left.and.right",
                            color: isConnected ? QoreColors.steps : .secondary
                        )
                    }

                    if let msg = ble.lastSyncMessage {
                        Text(msg)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    if let err = ble.lastError {
                        Text(err)
                            .font(.caption)
                            .foregroundStyle(.red)
                            .multilineTextAlignment(.center)
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
            }

            // Battery & Sync Actions
            if saved != nil {
                Section("Battery") {
                    HStack {
                        Image(systemName: batterySymbol)
                            .foregroundStyle(batteryTint)
                            .font(.title3)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(saved?.batteryPercent.map { "\($0)%" } ?? "Reading unavailable")
                                .font(.headline.monospacedDigit())
                            Text(batteryEstimateText)
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        if let pct = saved?.batteryPercent {
                            ProgressView(value: Double(min(100, max(0, pct))), total: 100)
                                .tint(batteryTint)
                                .frame(width: 80)
                        }
                    }
                }

                if !ble.activeCapabilities.isEmpty {
                    Section {
                        DetectedCapabilitiesCard(
                            capabilities: ble.activeCapabilities,
                            sourceSubtitle: saved?.protocolVerified == true ? "Pebble Qore GATT" : "Bluetooth SIG"
                        )
                        .listRowInsets(EdgeInsets(top: 14, leading: 14, bottom: 14, trailing: 14))
                        .listRowBackground(QoreColors.cardBackground)
                    }
                }

                Section("Device Actions") {
                    if isConnected {
                        Button {
                            ble.syncNow()
                            Haptics.light()
                        } label: {
                            HStack {
                                Label("Sync Now", systemImage: "arrow.triangle.2.circlepath")
                                Spacer()
                                if ble.isSyncing { ProgressView() }
                            }
                        }
                        Button(role: .destructive) {
                            ble.disconnect()
                        } label: {
                            Label("Disconnect", systemImage: "link.badge.minus")
                        }
                    } else {
                        Button {
                            ble.reconnectSavedDevice()
                        } label: {
                            Label("Reconnect", systemImage: "arrow.clockwise")
                        }
                    }

                    Button("Forget Device", role: .destructive) {
                        showForgetAlert = true
                    }
                }

                Section("Details") {
                    if let model = saved?.model { infoRow("Model", model) }
                    if let fw = saved?.firmwareVersion { infoRow("Software", fw) }
                    infoRow("Type", saved?.protocolVerified == true ? "Pebble Qore" : "Bluetooth Sensor")
                    infoRow("Last Sync", DateUtils.relativeTime(epochMs: saved?.lastSyncEpochMs))
                }
            }

            Section("Smart Scale") {
                HStack {
                    Image(systemName: "scalemass.fill")
                        .foregroundStyle(scale.status == .connected ? .green : QoreColors.strength)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(store.state.pairedScaleName ?? "Smart Scale")
                            .font(.subheadline.weight(.semibold))
                        Text(!scale.isBluetoothPoweredOn ? "Bluetooth off" : (scale.statusMessage ?? scale.status.label))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    if let r = scale.latestReading {
                        Text(String(format: "%.2f %@", GymMath.kgToDisplay(r.weightKg, unit: store.state.weightUnit), store.state.weightUnit.label))
                            .font(.subheadline.weight(.bold).monospacedDigit())
                    }
                }
                Button {
                    if scale.status == .scanning || scale.status == .connecting {
                        scale.stopWeighIn()
                    } else {
                        scale.startScanAndWeighIn()
                    }
                } label: {
                    HStack {
                        Label(scale.status == .scanning || scale.status == .connecting ? "Stop Scale Scan" : "Auto Weigh-In (Step On)", systemImage: "dot.radiowaves.left.and.right")
                        Spacer()
                        if scale.status == .scanning || scale.status == .connecting {
                            ProgressView()
                        }
                    }
                }
                if !scale.discoveredScales.isEmpty && scale.status != .connected {
                    ForEach(scale.discoveredScales) { item in
                        Button {
                            scale.connect(to: item)
                        } label: {
                            HStack {
                                Text(item.name ?? "Smart Scale")
                                Spacer()
                                Text(signalLabel(item.rssi))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                }
                if store.state.pairedScaleAddress != nil {
                    Button("Forget Scale", role: .destructive) { scale.forgetScale() }
                }
            }

            Section {
                Button {
                    showScannerSheet = true
                } label: {
                    Label(saved == nil ? "Find & Pair Device" : "Scan for Another Device", systemImage: "dot.radiowaves.left.and.right")
                }
            } footer: {
                Text("Supports Pebble Qore, Dr Trust scales, and Bluetooth heart rate straps.")
            }
        }
        .scrollContentBackground(.hidden)
        .background(QoreCanvasBackground(tint: isConnected ? QoreColors.steps : QoreColors.distance))
        .navigationTitle("Device")
        .sheet(isPresented: $showScannerSheet) {
            DeviceScannerSheet()
        }
        .alert("Forget Paired Device?", isPresented: $showForgetAlert) {
            Button("Forget", role: .destructive) { ble.forgetPairedDevice() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Your previously synced health history will stay safely on this iPhone.")
        }
    }

    private var batterySymbol: String {
        if store.state.pairedDevice?.isCharging == true { return "battery.100percent.bolt" }
        guard let pct = store.state.pairedDevice?.batteryPercent else { return "battery.0percent" }
        if pct >= 75 { return "battery.100percent" }
        if pct >= 50 { return "battery.75percent" }
        if pct >= 25 { return "battery.50percent" }
        return "battery.25percent"
    }

    private var batteryTint: Color {
        guard let pct = store.state.pairedDevice?.batteryPercent else { return .secondary }
        return pct <= 20 ? .red : (pct <= 40 ? .orange : .green)
    }

    private var batteryEstimateText: String {
        switch store.batteryEstimate {
        case .unknown: return "No battery reading yet"
        case .charging: return "Charging"
        case .estimating: return "Estimating drain from real readings…"
        case .remaining(_, _, let label, _, _, _): return label
        }
    }

    private func infoRow(_ label: String, _ value: String) -> some View {
        HStack {
            Text(label).foregroundStyle(.secondary)
            Spacer()
            Text(value).font(.subheadline).multilineTextAlignment(.trailing)
        }
    }
}

private func signalLabel(_ rssi: Int) -> String {
    if rssi >= -62 { return "Strong" }
    if rssi >= -78 { return "Good" }
    return "Weak"
}

private struct DetectedCapabilitiesCard: View {
    let capabilities: Set<WearableCapability>
    let sourceSubtitle: String

    private var ordered: [WearableCapability] {
        capabilities.sorted { lhs, rhs in
            if lhs.displayOrder != rhs.displayOrder {
                return lhs.displayOrder < rhs.displayOrder
            }
            return lhs.label < rhs.label
        }
    }

    var body: some View {
        let items = ordered
        let featured: WearableCapability? = items.count.isMultiple(of: 2) ? nil : items.first
        let gridItems: [WearableCapability] = featured == nil ? items : Array(items.dropFirst())

        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .center, spacing: 10) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Detected Capabilities")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.primary)
                    Text(sourceSubtitle)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                HStack(spacing: 5) {
                    Circle()
                        .fill(QoreColors.strength)
                        .frame(width: 6, height: 6)
                    Text("\(items.count) active")
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(QoreColors.strength)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 5)
                .background(QoreColors.strength.opacity(0.14), in: Capsule())
            }

            if let featured {
                capabilityBanner(featured)
            }

            if !gridItems.isEmpty {
                LazyVGrid(
                    columns: [
                        GridItem(.flexible(), spacing: 10),
                        GridItem(.flexible(), spacing: 10)
                    ],
                    spacing: 10
                ) {
                    ForEach(gridItems) { cap in
                        capabilityTile(cap)
                    }
                }
            }
        }
    }

    private func capabilityBanner(_ cap: WearableCapability) -> some View {
        let tint = cap.accentColor
        let shape = RoundedRectangle(cornerRadius: 14, style: .continuous)
        return HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 11, style: .continuous)
                    .fill(tint.opacity(0.16))
                    .frame(width: 38, height: 38)
                Image(systemName: cap.sfSymbol)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(tint)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(cap.label)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Text(cap.shortDetail)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(tint)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(shape.fill(QoreColors.elevatedBackground))
        .overlay(shape.strokeBorder(tint.opacity(0.24), lineWidth: 0.75))
    }

    private func capabilityTile(_ cap: WearableCapability) -> some View {
        let tint = cap.accentColor
        let shape = RoundedRectangle(cornerRadius: 14, style: .continuous)
        return HStack(spacing: 10) {
            ZStack {
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(tint.opacity(0.16))
                    .frame(width: 32, height: 32)
                Image(systemName: cap.sfSymbol)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(tint)
            }
            VStack(alignment: .leading, spacing: 1) {
                Text(cap.label)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
                Text(cap.shortDetail)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(shape.fill(QoreColors.elevatedBackground))
        .overlay(shape.strokeBorder(QoreColors.cardStroke, lineWidth: 0.5))
    }
}

private extension WearableCapability {
    var displayOrder: Int {
        switch self {
        case .fullSync: return 0
        case .heartRate: return 1
        case .hrv: return 2
        case .spo2: return 3
        case .battery: return 4
        case .running: return 5
        case .cycling: return 6
        }
    }

    var accentColor: Color {
        switch self {
        case .fullSync: return QoreColors.strength
        case .heartRate: return QoreColors.heart
        case .hrv: return QoreColors.hrv
        case .spo2: return QoreColors.spo2
        case .battery: return QoreColors.steps
        case .running: return QoreColors.energy
        case .cycling: return QoreColors.distance
        }
    }

    var shortDetail: String {
        switch self {
        case .fullSync: return "History & sleep sync"
        case .heartRate: return "Live & log"
        case .hrv: return "Recovery"
        case .spo2: return "SpO₂ levels"
        case .battery: return "Charge level"
        case .running: return "Pace & cadence"
        case .cycling: return "Wheel & cadence"
        }
    }
}

private struct DeviceScannerSheet: View {
    @Environment(BLEManager.self) private var ble
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                if !ble.isBluetoothPoweredOn {
                    Label("Turn on Bluetooth in iOS Settings to scan.", systemImage: "exclamationmark.triangle.fill")
                        .foregroundStyle(.orange)
                }

                Section {
                    if !ble.isBluetoothPoweredOn {
                        Label("Bluetooth is off", systemImage: "bolt.horizontal.circle")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    } else {
                        HStack(spacing: 12) {
                            ProgressView()
                            Text(ble.connectionState == .scanning ? "Scanning nearby Bluetooth devices…" : "Ready to scan")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                    }
                }

                Section("Nearby Devices (\(ble.scanResults.count))") {
                    if ble.scanResults.isEmpty {
                        Text("Make sure your Pebble Qore band or sensor is awake and nearby.")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    ForEach(ble.scanResults) { item in
                        Button {
                            ble.connect(to: item)
                            dismiss()
                        } label: {
                            HStack {
                                Image(systemName: "applewatch")
                                    .foregroundStyle(QoreColors.distance)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(item.name ?? "Unnamed Device")
                                        .foregroundStyle(.primary)
                                        .font(.headline)
                                    Text(signalLabel(item.rssi))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption)
                                    .foregroundStyle(.tertiary)
                            }
                        }
                    }
                }
            }
            .navigationTitle("Find Devices")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { ble.stopScan(); dismiss() }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Rescan") { ble.startScan() }
                        .disabled(!ble.isBluetoothPoweredOn)
                }
            }
            .onAppear { ble.startScan() }
            .onDisappear { ble.stopScan() }
        }
    }
}
