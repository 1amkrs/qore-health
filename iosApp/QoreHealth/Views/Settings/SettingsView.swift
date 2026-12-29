import SwiftUI

struct SettingsView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble

    @State private var showGoalsSheet = false
    @State private var showDeleteConfirm = false
    @State private var showCreditsSheet = false

    var body: some View {
        @Bindable var bindableStore = store

        NavigationStack {
            Form {
                // Device & Health
                Section("Connections") {
                    NavigationLink {
                        DeviceView()
                    } label: {
                        HStack {
                            Label("Wearable Device", systemImage: "applewatch")
                            Spacer()
                            Text(ble.connectionState == .connected ? (ble.batteryReading.map { "\($0.percent)%" } ?? "Connected") : "Offline")
                                .foregroundStyle(.secondary)
                        }
                    }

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
                        Label("Sync Today from Apple Health", systemImage: "heart.fill")
                    }
                }

                // Quick Health Sections
                Section("Health") {
                    NavigationLink { HeartHealthView() } label: {
                        Label("Heart Health", systemImage: "waveform.path.ecg")
                    }
                    NavigationLink { SleepView() } label: {
                        Label("Sleep", systemImage: "moon.stars.fill")
                    }
                    Button {
                        showGoalsSheet = true
                    } label: {
                        HStack {
                            Label("Daily Goals", systemImage: "target")
                            Spacer()
                            Text("\(DateUtils.formatSteps(store.state.goals.dailySteps)) steps")
                                .foregroundStyle(.secondary)
                        }
                    }
                }

                // Training Preferences
                Section("Workout Preferences") {
                    Picker("Weight Unit", selection: $bindableStore.state.weightUnit) {
                        ForEach(WeightUnit.allCases) { u in Text(u.rawValue).tag(u) }
                    }
                    .onChange(of: store.state.weightUnit) { _, _ in store.save() }

                    Picker("Effort Tracking", selection: $bindableStore.state.effortScale) {
                        ForEach(EffortScale.allCases) { e in Text(e.label).tag(e) }
                    }
                    .onChange(of: store.state.effortScale) { _, _ in store.save() }

                    Stepper("Lighter Week: -\(store.state.deloadPercent)%", value: $bindableStore.state.deloadPercent, in: 5...50, step: 5)
                        .onChange(of: store.state.deloadPercent) { _, _ in store.save() }

                    Toggle("Voice Rest Coach", isOn: $bindableStore.state.voiceCoachEnabled)
                        .onChange(of: store.state.voiceCoachEnabled) { _, _ in store.save() }
                }

                // Reminders
                Section("Daily Reminders") {
                    Toggle("Morning Sleep Check-in", isOn: $bindableStore.state.reminders.morningSleepEnabled)
                        .onChange(of: store.state.reminders) { _, prefs in
                            Task {
                                if prefs.morningSleepEnabled || prefs.eveningStepsEnabled {
                                    _ = await NotificationManager.shared.requestPermissionIfNeeded()
                                }
                                NotificationManager.shared.syncReminders(prefs)
                            }
                            store.save()
                        }
                    Toggle("Evening Step Check-in", isOn: $bindableStore.state.reminders.eveningStepsEnabled)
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

                // Appearance
                Section("Appearance") {
                    Picker("Theme", selection: $bindableStore.state.themeMode) {
                        ForEach(ThemeMode.allCases) { m in Text(m.rawValue).tag(m) }
                    }
                    .onChange(of: store.state.themeMode) { _, _ in store.save() }
                }

                // Privacy & Data Ownership
                Section("Privacy & Data") {
                    ShareLink(item: store.exportJSONString(), subject: Text("Qore Health JSON Export")) {
                        Label("Export Data (JSON)", systemImage: "square.and.arrow.up")
                    }
                    ShareLink(item: store.exportCSVString(), subject: Text("Qore Health CSV Export")) {
                        Label("Export Data (CSV)", systemImage: "tablecells")
                    }
                    Button(role: .destructive) {
                        showDeleteConfirm = true
                    } label: {
                        Label("Delete All Local Data", systemImage: "trash")
                    }
                }

                Section {
                    Toggle("Demo Preview Mode", isOn: Binding(
                        get: { store.isDemoModeEnabled },
                        set: { enabled in
                            store.setDemoMode(enabled)
                            Haptics.selection()
                        }
                    ))
                } header: {
                    Text("Preview")
                } footer: {
                    Text("Populates sample activity, vitals, sleep, GPS route, strength PRs, body composition, and medals tagged as Demo. Turn off anytime to remove every demo entry cleanly.")
                }

                Section("About") {
                    Button("Replay Onboarding") {
                        store.state.hasCompletedOnboarding = false
                        store.save()
                    }
                    Button("Credits & Open Data") {
                        showCreditsSheet = true
                    }
                    HStack {
                        Text("Version")
                        Spacer()
                        Text("0.7.10 (iOS)").foregroundStyle(.secondary)
                    }
                }
            }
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
                    TextField("Name", text: $name)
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
                    Text("932 offline exercises normalized from yuhonas/free-exercise-db (Public Domain / Unlicense).")
                        .font(.footnote)
                }
                Section("Exercise Vector Art") {
                    Text("554 offline monochrome vector animations & illustrations (473 CC BY-SA 4.0 animations from Workout Guide / Everkinetic / Open Exercise Art + 81 custom Qore Health EvenOdd illustrations).")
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
