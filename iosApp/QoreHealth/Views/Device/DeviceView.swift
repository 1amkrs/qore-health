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
            // Hero section
            Section {
                VStack(spacing: 14) {
                    ZStack {
                        Circle()
                            .fill((isConnected ? Color.green : Color.secondary).opacity(0.14))
                            .frame(width: 84, height: 84)
                        Image(systemName: isConnected ? "applewatch.radiowaves.left.and.right" : "applewatch")
                            .font(.system(size: 38))
                            .foregroundStyle(isConnected ? .green : .secondary)
                    }
                    VStack(spacing: 4) {
                        Text(saved?.name ?? "No Device Paired")
                            .font(.title3.bold())
                        Text(ble.connectionState.label)
                            .font(.subheadline)
                            .foregroundStyle(isConnected ? .green : .secondary)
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
                            ProgressView(value: Double(pct), total: 100)
                                .tint(batteryTint)
                                .frame(width: 80)
                        }
                    }
                }

                if !ble.activeCapabilities.isEmpty {
                    Section("Detected Capabilities") {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 110), spacing: 8)], alignment: .leading, spacing: 8) {
                            ForEach(Array(ble.activeCapabilities).sorted(by: { $0.label < $1.label })) { cap in
                                MetricPillBadge(text: cap.label, systemImage: cap.sfSymbol, color: QoreColors.distance)
                            }
                        }
                        .padding(.vertical, 4)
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

                Section("Hardware Info") {
                    if let model = saved?.model { infoRow("Model", model) }
                    if let hw = saved?.hardwareVersion { infoRow("Hardware", hw) }
                    if let fw = saved?.firmwareVersion { infoRow("Firmware", fw) }
                    infoRow("Protocol", saved?.protocolVerified == true ? "Pebble Qore (Verified Read-Only)" : "Standard Bluetooth")
                    infoRow("Last Sync", DateUtils.relativeTime(epochMs: saved?.lastSyncEpochMs))
                }
            }

            Section("Smart Scale") {
                HStack {
                    Image(systemName: "scalemass.fill")
                        .foregroundStyle(scale.status == .connected ? .green : QoreColors.strength)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(store.state.pairedScaleName ?? "Dr Trust SSW526 / SIG Scale")
                            .font(.subheadline.weight(.semibold))
                        Text(scale.statusMessage ?? scale.status.label)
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
                                Text("\(item.rssi) dBm")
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
                Text("Supports Pebble Qore (PFB94), Dr Trust SSW526 smart scales, and standard Bluetooth Heart Rate, SpO₂, Weight, Running, and Cycling sensors. Strictly read-only — firmware updates and resets are never sent.")
            }
        }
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
                    HStack(spacing: 12) {
                        ProgressView()
                        Text(ble.connectionState == .scanning ? "Scanning nearby Bluetooth devices…" : "Ready to scan")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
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
                                    Text("Signal \(item.rssi) dBm")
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
                }
            }
            .onAppear { ble.startScan() }
            .onDisappear { ble.stopScan() }
        }
    }
}
