import SwiftUI

@main
struct QoreHealthApp: App {
    @State private var store: QoreStore
    @State private var bleManager: BLEManager
    @State private var scaleManager: SmartScaleManager
    @State private var gymController: LiveGymController
    @State private var workoutController: LiveWorkoutController

    init() {
        let s = QoreStore()
        let ble = BLEManager()
        let scale = SmartScaleManager()
        let gym = LiveGymController()
        let workout = LiveWorkoutController()

        ble.store = s
        scale.store = s
        gym.store = s
        workout.store = s
        workout.bleManager = ble

        gym.restoreDraftIfPresent()
        workout.restoreDraftIfPresent()

        BackgroundSyncManager.shared.configure(store: s, bleManager: ble)
        BackgroundSyncManager.shared.register()
        WatchConnectivityManager.shared.configure(store: s, bleManager: ble)

        _store = State(initialValue: s)
        _bleManager = State(initialValue: ble)
        _scaleManager = State(initialValue: scale)
        _gymController = State(initialValue: gym)
        _workoutController = State(initialValue: workout)
    }

    var body: some Scene {
        WindowGroup {
            RootTabView()
                .environment(store)
                .environment(bleManager)
                .environment(scaleManager)
                .environment(gymController)
                .environment(workoutController)
                .preferredColorScheme(preferredScheme)
        }
    }

    private var preferredScheme: ColorScheme? {
        switch store.state.themeMode {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}
