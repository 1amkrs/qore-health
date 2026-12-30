import Foundation
#if canImport(WatchConnectivity)
import WatchConnectivity
#endif

/// Bridges real local health snapshots from iPhone to the Apple Watch companion app
/// and handles remote "sync now" requests from the wrist.
@MainActor
final class WatchConnectivityManager: NSObject {
    static let shared = WatchConnectivityManager()

    private weak var store: QoreStore?
    private weak var bleManager: BLEManager?
    private var pendingSnapshot: QoreSharedSnapshot?

    private override init() {
        super.init()
    }

    func configure(store: QoreStore, bleManager: BLEManager) {
        self.store = store
        self.bleManager = bleManager
        #if canImport(WatchConnectivity)
        if WCSession.isSupported() {
            let session = WCSession.default
            session.delegate = self
            session.activate()
        }
        #endif
        pushSnapshot(store.makeSharedSnapshot())
    }

    func pushSnapshot(_ snapshot: QoreSharedSnapshot) {
        pendingSnapshot = snapshot
        #if canImport(WatchConnectivity)
        guard WCSession.isSupported() else { return }
        let session = WCSession.default
        guard session.activationState == .activated,
              session.isPaired,
              session.isWatchAppInstalled,
              let data = try? JSONEncoder().encode(snapshot) else {
            return
        }
        try? session.updateApplicationContext(["snapshot": data])
        #endif
    }
}

#if canImport(WatchConnectivity)
extension WatchConnectivityManager: WCSessionDelegate {
    nonisolated func session(
        _ session: WCSession,
        activationDidCompleteWith activationState: WCSessionActivationState,
        error: Error?
    ) {
        guard activationState == .activated else { return }
        Task { @MainActor in
            if let snap = self.pendingSnapshot {
                self.pushSnapshot(snap)
            }
        }
    }

    nonisolated func sessionDidBecomeInactive(_ session: WCSession) {}

    nonisolated func sessionDidDeactivate(_ session: WCSession) {
        session.activate()
    }

    nonisolated func session(_ session: WCSession, didReceiveMessage message: [String: Any], replyHandler: @escaping ([String: Any]) -> Void) {
        let action = message["action"] as? String
        Task { @MainActor in
            switch action {
            case "syncNow":
                if self.bleManager?.connectionState == .connected {
                    self.bleManager?.syncNow()
                } else if self.store?.state.pairedDevice != nil {
                    self.bleManager?.reconnectSavedDevice()
                }
                var reply: [String: Any] = ["status": "ok"]
                if let snap = self.store?.makeSharedSnapshot(), let data = try? JSONEncoder().encode(snap) {
                    reply["snapshot"] = data
                }
                replyHandler(reply)
            case "requestSnapshot":
                if let snap = self.store?.makeSharedSnapshot(), let data = try? JSONEncoder().encode(snap) {
                    replyHandler(["snapshot": data])
                } else {
                    replyHandler([:])
                }
            default:
                replyHandler(["status": "ignored"])
            }
        }
    }
}
#endif
