import SwiftUI

struct SettingsView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble
    @Environment(SmartScaleManager.self) private var scale

    @State private var showGoalsSheet = false
    @State private var showDeleteConfirm = false
    @State private var showCreditsSheet = false

    var body: some View {
        @Bindable var bindableStore = store
        let name = store.state.goals.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        let displayName = name.isEmpty ? "Friend" : name
        let initial = String(displayName.prefix(1)).uppercased()
        let bandConnected = ble.connectionState == .connected
        let scaleConnected = scale.status == .connected

        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 16) {
                    // 1. Athlete Profile Hero Card
                    VStack(spacing: 14) {
                        HStack(spacing: 14) {
                            ZStack {
                                Circle()
                                    .strokeBorder(QoreColors.strength, lineWidth: 2.5)
                                    .frame(width: 58, height: 58)
                                Circle()
                                    .fill(QoreColors.elevatedBackground)
                                    .frame(width: 50, height: 50)
                                Text(initial)
                                    .font(.title2.bold())
                                    .foregroundStyle(QoreColors.strength)
                            }
                            VStack(alignment: .leading, spacing: 3) {
                                Text(displayName)
                                    .font(.title3.bold())
                                Text(store.state.weightUnit.rawValue)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button("Edit") {
                                showGoalsSheet = true
                            }
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(QoreColors.onLime)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 7)
                            .background(Capsule().fill(QoreColors.lime))
                            .buttonStyle(QorePressButtonStyle())
                        }

                        // Compact Target Pills
                        HStack(spacing: 8) {
                            goalPill("\(DateUtils.formatSteps(store.state.goals.dailySteps))", label: "Steps", tint: QoreColors.steps)
                            goalPill("\(store.state.goals.dailyCaloriesKcal)", label: "kcal", tint: QoreColors.energy)
                            goalPill(DateUtils.formatDurationMinutes(store.state.goals.dailySleepMinutes), label: "Sleep", tint: QoreColors.sleep)
                        }
                    }
                    .qoreHeroCard(tint: QoreColors.lime, padding: 18, cornerRadius: 24)

                    // 2. Dual Gear Status Cards (Wearable & Smart Scale)
                    HStack(spacing: 12) {
                        NavigationLink {
                            DeviceView()
                        } label: {
                            gearTile(
                                title: store.state.pairedDevice?.name ?? "Wearable",
                                status: bandConnected ? (ble.batteryReading.map { "\($0.percent)% battery" } ?? "Connected") : "Not connected",
                                icon: bandConnected ? "applewatch.radiowaves.left.and.right" : "applewatch",
                                tint: bandConnected ? QoreColors.steps : .secondary
                            )
                        }
                        .buttonStyle(QorePressButtonStyle())

                        NavigationLink {
                            BodyCompositionView()
                        } label: {
                            gearTile(
                                title: store.state.pairedScaleName ?? "Smart Scale",
                                status: !scale.isBluetoothPoweredOn ? "Bluetooth off" : (scaleConnected ? "Connected" : "Ready"),
                                icon: "scalemass.fill",
                                tint: scaleConnected ? QoreColors.steps : (scale.isBluetoothPoweredOn ? QoreColors.strength : .secondary)
                            )
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }

                    // 3. Health & Sync Group
                    settingsCard(title: "Health & Sync") {
                        Button {
                            Task {
                                let ok = await HealthKitManager.shared.requestReadAuthorization()
                                if ok {
                                    await HealthKitManager.shared.syncTodaySteps(into: store)
                                } else {
                                    store.showToast("Apple Health unavailable")
                                }
                            }
                        } label: {
                            settingsRow("Apple Health", icon: "heart.fill", tint: QoreColors.heart, trailing: "Sync")
                        }
                        .buttonStyle(.plain)
                        rowDivider
                        NavigationLink { HeartHealthView() } label: {
                            settingsRow("Heart Health", icon: "waveform.path.ecg", tint: QoreColors.heart, showChevron: true)
                        }
                        .buttonStyle(.plain)
                        rowDivider
                        NavigationLink { SleepView() } label: {
                            settingsRow("Sleep", icon: "moon.stars.fill", tint: QoreColors.sleep, showChevron: true)
                        }
                        .buttonStyle(.plain)
                        rowDivider
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "arrow.triangle.2.circlepath.circle.fill", tint: QoreColors.distance, size: 30, iconSize: 13, cornerRadius: 8)
                            Toggle("Auto Background Sync", isOn: $bindableStore.state.backgroundSyncEnabled)
                                .onChange(of: store.state.backgroundSyncEnabled) { _, enabled in
                                    BackgroundSyncManager.shared.scheduleIfEnabled(enabled && store.state.pairedDevice != nil)
                                    store.save()
                                }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                    }

                    // 4. Training Preferences
                    settingsCard(title: "Workout Preferences") {
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "scalemass.fill", tint: QoreColors.strength, size: 30, iconSize: 13, cornerRadius: 8)
                            Text("Weight Unit")
                            Spacer()
                            Picker("Weight Unit", selection: $bindableStore.state.weightUnit) {
                                ForEach(WeightUnit.allCases) { u in Text(u.rawValue).tag(u) }
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 112)
                            .onChange(of: store.state.weightUnit) { _, _ in store.save() }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        rowDivider
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "gauge.medium", tint: QoreColors.energy, size: 30, iconSize: 13, cornerRadius: 8)
                            Text("Effort Scale")
                            Spacer()
                            Picker("Effort Tracking", selection: $bindableStore.state.effortScale) {
                                ForEach(EffortScale.allCases) { e in Text(e.label).tag(e) }
                            }
                            .labelsHidden()
                            .onChange(of: store.state.effortScale) { _, _ in store.save() }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        rowDivider
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "arrow.down.right.circle.fill", tint: .teal, size: 30, iconSize: 13, cornerRadius: 8)
                            Stepper("Recovery Week: -\(store.state.deloadPercent)%", value: $bindableStore.state.deloadPercent, in: 5...50, step: 5)
                                .onChange(of: store.state.deloadPercent) { _, _ in store.save() }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        rowDivider
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "speaker.wave.2.fill", tint: QoreColors.distance, size: 30, iconSize: 13, cornerRadius: 8)
                            Toggle("Voice Rest Coach", isOn: $bindableStore.state.voiceCoachEnabled)
                                .onChange(of: store.state.voiceCoachEnabled) { _, _ in store.save() }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                    }

                    // 5. Reminders & Appearance
                    settingsCard(title: "Reminders & Theme") {
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "sunrise.fill", tint: QoreColors.sleep, size: 30, iconSize: 13, cornerRadius: 8)
                            Toggle("Sleep Reminder", isOn: $bindableStore.state.reminders.morningSleepEnabled)
                                .onChange(of: store.state.reminders) { _, prefs in
                                    Task {
                                        if prefs.morningSleepEnabled || prefs.eveningStepsEnabled {
                                            _ = await NotificationManager.shared.requestPermissionIfNeeded()
                                        }
                                        NotificationManager.shared.syncReminders(prefs)
                                    }
                                    store.save()
                                }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        rowDivider
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "sunset.fill", tint: QoreColors.energy, size: 30, iconSize: 13, cornerRadius: 8)
                            Toggle("Step Reminder", isOn: $bindableStore.state.reminders.eveningStepsEnabled)
                                .onChange(of: store.state.reminders) { _, prefs in
                                    Task {
                                        if prefs.morningSleepEnabled || prefs.eveningStepsEnabled {
                                            _ = await NotificationManager.shared.requestPermissionIfNeeded()
                                        }
                                        NotificationManager.shared.syncReminders(prefs)
                                    }
                                    store.save()
                                }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        rowDivider
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "circle.lefthalf.filled", tint: .purple, size: 30, iconSize: 13, cornerRadius: 8)
                            Text("Appearance")
                            Spacer()
                            Picker("Theme", selection: $bindableStore.state.themeMode) {
                                ForEach(ThemeMode.allCases) { m in Text(m.rawValue).tag(m) }
                            }
                            .labelsHidden()
                            .onChange(of: store.state.themeMode) { _, _ in store.save() }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                    }

                    // 6. Privacy & Data Ownership
                    settingsCard(title: "Privacy & Data") {
                        ShareLink(item: store.exportJSONString(), subject: Text("Qore Health Backup")) {
                            settingsRow("Export Backup", icon: "square.and.arrow.up", tint: QoreColors.distance, showChevron: true)
                        }
                        .buttonStyle(.plain)
                        rowDivider
                        ShareLink(item: store.exportCSVString(), subject: Text("Qore Health Spreadsheet")) {
                            settingsRow("Export Spreadsheet", icon: "tablecells", tint: QoreColors.steps, showChevron: true)
                        }
                        .buttonStyle(.plain)
                        rowDivider
                        Button {
                            showDeleteConfirm = true
                        } label: {
                            settingsRow("Delete All Data", icon: "trash.fill", tint: .red, titleColor: .red)
                        }
                        .buttonStyle(.plain)
                    }

                    #if DEBUG
                    settingsCard(title: "Developer Preview") {
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "flask.fill", tint: QoreColors.strength, size: 30, iconSize: 13, cornerRadius: 8)
                            Toggle("Demo Preview Mode", isOn: Binding(
                                get: { store.isDemoModeEnabled },
                                set: { enabled in
                                    store.setDemoMode(enabled)
                                    Haptics.selection()
                                }
                            ))
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                    }
                    #endif

                    settingsCard(title: "About") {
                        Button {
                            store.state.hasCompletedOnboarding = false
                            store.save()
                        } label: {
                            settingsRow("Replay Onboarding", icon: "hand.wave.fill", tint: QoreColors.strength, showChevron: true)
                        }
                        .buttonStyle(.plain)
                        rowDivider
                        Button {
                            showCreditsSheet = true
                        } label: {
                            settingsRow("Credits & Open Data", icon: "doc.text.fill", tint: .secondary, showChevron: true)
                        }
                        .buttonStyle(.plain)
                        rowDivider
                        settingsRow(
                            "Version",
                            icon: "info.circle.fill",
                            tint: .secondary,
                            trailing: (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "0.7.10"
                        )
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 108)
            }
            .background(QoreCanvasBackground(tint: QoreColors.distance))
            .navigationTitle("Settings")
            .sheet(isPresented: $showGoalsSheet) {
                GoalsEditorSheet()
                    .presentationDetents([.medium])
            }
            .sheet(isPresented: $showCreditsSheet) {
                CreditsSheet()
                    .presentationDetents([.medium])
            }
            .alert("Delete All Data?", isPresented: $showDeleteConfirm) {
                Button("Delete Everything", role: .destructive) {
                    store.deleteAllData()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This permanently removes all activity, sleep, vitals, workouts, routines, measurements, photos, and journal notes from this device.")
            }
        }
    }

    private func goalPill(_ value: String, label: String, tint: Color) -> some View {
        VStack(spacing: 1) {
            Text(value)
                .font(.subheadline.weight(.bold).monospacedDigit())
                .foregroundStyle(.primary)
            Text(label)
                .font(.caption2)
                .foregroundStyle(tint)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
        .background(tint.opacity(0.11), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func gearTile(title: String, status: String, icon: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                QoreIconBadge(systemImage: icon, tint: tint, size: 34, iconSize: 15, cornerRadius: 10)
                Spacer()
                Circle()
                    .fill(tint == .secondary ? Color.secondary.opacity(0.45) : tint)
                    .frame(width: 8, height: 8)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                Text(status)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 20)
    }

    private func settingsCard<Content: View>(title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .sectionHeaderStyle()
                .padding(.horizontal, 6)
            VStack(spacing: 0) {
                content()
            }
            .qoreCard(padding: 0, cornerRadius: 20)
        }
    }

    private var rowDivider: some View {
        Divider().padding(.leading, 56)
    }

    private func settingsRow(
        _ title: String,
        icon: String,
        tint: Color,
        trailing: String? = nil,
        showChevron: Bool = false,
        titleColor: Color = .primary
    ) -> some View {
        HStack(spacing: 12) {
            QoreIconBadge(systemImage: icon, tint: tint, size: 30, iconSize: 13, cornerRadius: 8)
            Text(title)
                .font(.body)
                .foregroundStyle(titleColor)
            Spacer()
            if let trailing {
                Text(trailing)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            if showChevron {
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .contentShape(Rectangle())
    }
}

private struct GoalsEditorSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var steps = 10_000.0
    @State private var kcal = 450.0
    @State private var sleepHours = 8.0

    var body: some View {
        NavigationStack {
            Form {
                Section("Profile") {
                    LabeledContent("Display Name") {
                        TextField("Friend", text: $name)
                            .multilineTextAlignment(.trailing)
                    }
                }
                Section("Targets") {
                    VStack(alignment: .leading) {
                        Text("Steps: \(DateUtils.formatSteps(Int(steps)))").monospacedDigit()
                        Slider(value: $steps, in: 2_000...25_000, step: 500)
                    }
                    VStack(alignment: .leading) {
                        Text("Active Energy: \(Int(kcal)) kcal").monospacedDigit()
                        Slider(value: $kcal, in: 150...2_000, step: 50)
                    }
                    VStack(alignment: .leading) {
                        Text(String(format: "Sleep: %.1f hours", sleepHours)).monospacedDigit()
                        Slider(value: $sleepHours, in: 5...11, step: 0.5)
                    }
                }
            }
            .navigationTitle("Daily Goals")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        store.state.goals = UserGoals(
                            dailySteps: Int(steps),
                            dailyCaloriesKcal: Int(kcal),
                            dailyActiveMinutes: store.state.goals.dailyActiveMinutes,
                            dailySleepMinutes: Int((sleepHours * 60).rounded()),
                            userName: name.trimmingCharacters(in: .whitespaces).isEmpty ? "Friend" : name
                        )
                        store.save()
                        Haptics.success()
                        dismiss()
                    }
                }
            }
            .onAppear {
                name = store.state.goals.userName
                steps = Double(store.state.goals.dailySteps)
                kcal = Double(store.state.goals.dailyCaloriesKcal)
                sleepHours = Double(store.state.goals.dailySleepMinutes) / 60.0
            }
        }
    }
}

private struct CreditsSheet: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section("Exercise Library") {
                    Text("Exercise names and instructions from open public-domain fitness datasets.")
                        .font(.footnote)
                }
                Section("Artwork") {
                    Text("Vector exercise illustrations from open fitness artwork libraries and custom Qore Health graphics.")
                        .font(.footnote)
                }
                Section("Original Project") {
                    Text("Native iOS SwiftUI port of Qore Health (1amkrs/qore-health), redesigned following Apple Human Interface Guidelines.")
                        .font(.footnote)
                }
            }
            .navigationTitle("Credits")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } }
            }
        }
    }
}
