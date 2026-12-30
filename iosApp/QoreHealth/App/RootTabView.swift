import SwiftUI

struct RootTabView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble
    @Environment(SmartScaleManager.self) private var scale
    @Environment(LiveGymController.self) private var gym
    @Environment(LiveWorkoutController.self) private var workout
    @Environment(\.scenePhase) private var scenePhase
    @State private var showDeviceSheet = false

    var body: some View {
        Group {
            if !store.state.hasCompletedOnboarding {
                OnboardingView()
            } else {
                mainTabs
            }
        }
        .onAppear {
            scale.configureAutoListen(enabled: store.state.hasCompletedOnboarding)
        }
        .onChange(of: store.state.hasCompletedOnboarding) { _, completed in
            scale.configureAutoListen(enabled: completed)
        }
        .onChange(of: scenePhase) { _, newPhase in
            if newPhase == .active {
                store.refreshTodayDate()
                scale.configureAutoListen(enabled: store.state.hasCompletedOnboarding)
                BackgroundSyncManager.shared.scheduleIfEnabled(store.state.backgroundSyncEnabled && store.state.pairedDevice != nil)
            } else if newPhase == .background {
                scale.configureAutoListen(enabled: false)
                store.publishSharedSnapshot()
                BackgroundSyncManager.shared.scheduleIfEnabled(store.state.backgroundSyncEnabled && store.state.pairedDevice != nil)
            }
        }
        .onOpenURL { url in
            guard url.scheme == QoreAppConstants.urlScheme else { return }
            switch url.host {
            case "summary": store.selectedTab = .summary
            case "activity": store.selectedTab = .activity
            case "workouts": store.selectedTab = .workouts
            case "tools": store.selectedTab = .tools
            case "settings": store.selectedTab = .settings
            case "device": showDeviceSheet = true
            default: store.selectedTab = .summary
            }
        }
        .sheet(isPresented: $showDeviceSheet) {
            NavigationStack {
                DeviceView()
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Done") { showDeviceSheet = false }
                        }
                    }
            }
        }
    }

    private var mainTabs: some View {
        @Bindable var bindableStore = store

        return ZStack(alignment: .bottom) {
                    TabView(selection: $bindableStore.selectedTab) {
                        SummaryView()
                            .tabItem {
                                Label("Summary", systemImage: "heart.text.square.fill")
                            }
                            .tag(QoreStore.AppTab.summary)

                        ActivityView()
                            .tabItem {
                                Label("Activity", systemImage: "figure.walk")
                            }
                            .tag(QoreStore.AppTab.activity)

                        WorkoutsView()
                            .tabItem {
                                Label("Workouts", systemImage: "dumbbell.fill")
                            }
                            .tag(QoreStore.AppTab.workouts)

                        ToolsView()
                            .tabItem {
                                Label("Tools", systemImage: "square.grid.2x2.fill")
                            }
                            .tag(QoreStore.AppTab.tools)

                        SettingsView()
                            .tabItem {
                                Label("Settings", systemImage: "gearshape.fill")
                            }
                            .tag(QoreStore.AppTab.settings)
                    }

                    // Active session mini-bar above the floating Liquid Glass tab bar
                    if gym.session.isActive && !store.showActiveGymSheet {
                        ActiveSessionBanner(
                            title: gym.session.title,
                            subtitle: gym.session.restRunning
                                ? "Rest \(HealthMath.formatTimer(Int64(gym.session.restRemainingSeconds * 1000)))"
                                : HealthMath.formatTimer(gym.session.elapsedMs),
                            systemImage: "dumbbell.fill",
                            tint: QoreColors.lime,
                            iconColor: QoreColors.onLime
                        ) {
                            store.showActiveGymSheet = true
                        }
                        .padding(.bottom, 76)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                    } else if workout.workout.isActive && !store.showActiveWorkoutSheet {
                        ActiveSessionBanner(
                            title: workout.workout.category.displayName,
                            subtitle: HealthMath.formatTimer(workout.workout.elapsedMs),
                            systemImage: workout.workout.category.sfSymbol,
                            tint: QoreColors.distance
                        ) {
                            store.showActiveWorkoutSheet = true
                        }
                        .padding(.bottom, 76)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                    }
                }
                .overlay(alignment: .top) {
                    if let toast = store.toastMessage {
                        ToastBannerView(message: toast)
                            .padding(.top, 8)
                            .transition(.move(edge: .top).combined(with: .opacity))
                            .allowsHitTesting(false)
                    }
                }
                .animation(.spring(response: 0.35, dampingFraction: 0.82), value: store.toastMessage)
                .animation(.spring(response: 0.35, dampingFraction: 0.82), value: gym.session.isActive)
                .animation(.spring(response: 0.35, dampingFraction: 0.82), value: workout.workout.isActive)
                .fullScreenCover(isPresented: $bindableStore.showActiveGymSheet) {
                    GymSessionView()
                }
                .fullScreenCover(isPresented: $bindableStore.showActiveWorkoutSheet) {
                    ActiveWorkoutView()
                }
                .sheet(isPresented: $bindableStore.showWorkoutSetupSheet) {
                    WorkoutSetupSheet()
                }
                .sheet(item: Binding(
                    get: { store.pendingWorkoutSummary.map { SummaryWrapper(id: $0.session.id, session: $0.session, detail: $0.detail) } },
                    set: { if $0 == nil { store.pendingWorkoutSummary = nil } }
                )) { w in
                    WorkoutSummarySheet(session: w.session, detail: w.detail)
                }
                .sheet(item: $bindableStore.newlyUnlockedMedal) { medal in
                    VStack(spacing: 22) {
                        Text("Medal Unlocked!")
                            .font(.title2.bold())
                        Medal3DView(badge: medal, size: 220, interactive: true)
                        VStack(spacing: 6) {
                            Text(medal.title).font(.title.bold())
                            Text(medal.description).font(.body).foregroundStyle(.secondary).multilineTextAlignment(.center)
                        }
                        Button {
                            store.newlyUnlockedMedal = nil
                        } label: {
                            Text("Awesome")
                                .font(.headline)
                                .foregroundStyle(QoreColors.onLime)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(QoreColors.lime)
                        .controlSize(.large)
                    }
                    .padding(24)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(QoreColors.groupedBackground)
                    .presentationDetents([.fraction(0.65), .large])
                }
    }
}

private struct SummaryWrapper: Identifiable {
    let id: String
    let session: WorkoutSession
    let detail: WorkoutDetail
}
