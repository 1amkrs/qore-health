import Foundation
import Observation
import SwiftUI
#if canImport(WatchConnectivity)
import WatchConnectivity
#endif

@MainActor
@Observable
final class WatchReceiver: NSObject {
    var snapshot: QoreSharedSnapshot?
    var isSyncing = false
    var statusMessage: String?

    private let cacheKey = "qore_watch_last_snapshot_v1"

    override init() {
        super.init()
        if let data = UserDefaults.standard.data(forKey: cacheKey),
           let decoded = try? JSONDecoder().decode(QoreSharedSnapshot.self, from: data) {
            self.snapshot = decoded
        }
        #if canImport(WatchConnectivity)
        if WCSession.isSupported() {
            let session = WCSession.default
            session.delegate = self
            session.activate()
        }
        #endif
    }

    func applySnapshotData(_ data: Data) {
        guard let decoded = try? JSONDecoder().decode(QoreSharedSnapshot.self, from: data) else { return }
        UserDefaults.standard.set(data, forKey: cacheKey)
        snapshot = decoded
        statusMessage = "Updated"
    }

    func requestSyncNow() {
        #if canImport(WatchConnectivity)
        guard WCSession.isSupported(), WCSession.default.isReachable else {
            statusMessage = "Open iPhone app"
            return
        }
        isSyncing = true
        statusMessage = "Syncing…"
        WCSession.default.sendMessage(["action": "syncNow"]) { [weak self] reply in
            Task { @MainActor in
                self?.isSyncing = false
                if let data = reply["snapshot"] as? Data {
                    self?.applySnapshotData(data)
                } else {
                    self?.statusMessage = "Sync requested"
                }
            }
        } errorHandler: { [weak self] _ in
            Task { @MainActor in
                self?.isSyncing = false
                self?.statusMessage = "iPhone unreachable"
            }
        }
        #else
        statusMessage = "WatchConnectivity unavailable"
        #endif
    }

    func requestLatestSnapshot() {
        #if canImport(WatchConnectivity)
        guard WCSession.isSupported(), WCSession.default.isReachable else { return }
        WCSession.default.sendMessage(["action": "requestSnapshot"]) { [weak self] reply in
            guard let data = reply["snapshot"] as? Data else { return }
            Task { @MainActor in
                self?.applySnapshotData(data)
            }
        } errorHandler: { _ in }
        #endif
    }
}

#if canImport(WatchConnectivity)
extension WatchReceiver: WCSessionDelegate {
    nonisolated func session(
        _ session: WCSession,
        activationDidCompleteWith activationState: WCSessionActivationState,
        error: Error?
    ) {
        guard activationState == .activated else { return }
        let contextData = session.receivedApplicationContext["snapshot"] as? Data
        Task { @MainActor in
            if let contextData {
                self.applySnapshotData(contextData)
            } else {
                self.requestLatestSnapshot()
            }
        }
    }

    nonisolated func session(_ session: WCSession, didReceiveApplicationContext applicationContext: [String: Any]) {
        guard let data = applicationContext["snapshot"] as? Data else { return }
        Task { @MainActor in
            self.applySnapshotData(data)
        }
    }
}
#endif

@main
struct QoreHealthWatchApp: App {
    @State private var receiver = WatchReceiver()

    var body: some Scene {
        WindowGroup {
            WatchContentView()
                .environment(receiver)
        }
    }
}
