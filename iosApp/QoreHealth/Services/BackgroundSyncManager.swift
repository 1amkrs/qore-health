import BackgroundTasks
import Foundation

/// Periodic background refresh scheduler mirroring Android's `BackgroundSyncWorker`.
/// Reconnects or refreshes a paired wearable via `BGAppRefreshTask`, updates the shared
/// App Group snapshot for WidgetKit, and reschedules the next 30-minute window.
@MainActor
final class BackgroundSyncManager {
    static let shared = BackgroundSyncManager()

    private weak var store: QoreStore?
    private weak var bleManager: BLEManager?
    private var hasRegistered = false

    private init() {}

    func configure(store: QoreStore, bleManager: BLEManager) {
        self.store = store
        self.bleManager = bleManager
    }

    func register() {
        guard !hasRegistered else { return }
        hasRegistered = true
        BGTaskScheduler.shared.register(
            forTaskWithIdentifier: QoreAppConstants.bgSyncTaskId,
            using: nil
        ) { task in
            guard let refreshTask = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            Task { @MainActor in
                BackgroundSyncManager.shared.handleAppRefresh(refreshTask)
            }
        }
    }

    func scheduleIfEnabled(_ enabled: Bool) {
        BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: QoreAppConstants.bgSyncTaskId)
        guard enabled else { return }
        let request = BGAppRefreshTaskRequest(identifier: QoreAppConstants.bgSyncTaskId)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 30 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    private func handleAppRefresh(_ task: BGAppRefreshTask) {
        guard let store, let bleManager else {
            task.setTaskCompleted(success: false)
            return
        }

        let shouldRun = store.state.backgroundSyncEnabled && store.state.pairedDevice != nil
        scheduleIfEnabled(shouldRun)

        guard shouldRun else {
            store.publishSharedSnapshot()
            task.setTaskCompleted(success: true)
            return
        }

        let syncWork = Task { @MainActor in
            if bleManager.isBluetoothPoweredOn {
                switch bleManager.connectionState {
                case .connected:
                    bleManager.syncNow()
                case .disconnected:
                    bleManager.reconnectSavedDevice()
                default:
                    break
                }
            }
            try? await Task.sleep(nanoseconds: 6_000_000_000)
            guard !Task.isCancelled else { return }
            store.publishSharedSnapshot()
            task.setTaskCompleted(success: true)
        }

        task.expirationHandler = {
            syncWork.cancel()
            Task { @MainActor in
                store.publishSharedSnapshot()
            }
            task.setTaskCompleted(success: false)
        }
    }
}
