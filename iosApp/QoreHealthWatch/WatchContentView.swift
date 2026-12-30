import SwiftUI

struct WatchContentView: View {
    @Environment(WatchReceiver.self) private var receiver

    private let lime = Color(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0)
    private let moveGreen = Color(red: 0.19, green: 0.87, blue: 0.35)
    private let heartRed = Color(red: 0.99, green: 0.20, blue: 0.38)
    private let sleepIndigo = Color(red: 0.38, green: 0.44, blue: 1.00)

    var body: some View {
        TabView {
            activityPage
            vitalsPage
            actionsPage
        }
        .tabViewStyle(.verticalPage)
        .onAppear {
            receiver.requestLatestSnapshot()
        }
    }

    private var activityPage: some View {
        let snap = receiver.snapshot
        let steps = snap?.steps ?? 0
        let goal = max(1, snap?.stepGoal ?? 10_000)
        let progress = min(1.0, max(0.0, Double(steps) / Double(goal)))

        return VStack(spacing: 8) {
            ZStack {
                Circle()
                    .stroke(moveGreen.opacity(0.24), lineWidth: 10)
                Circle()
                    .trim(from: 0, to: progress)
                    .stroke(moveGreen, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                VStack(spacing: 1) {
                    Text(snap == nil ? "—" : steps.formatted())
                        .font(.system(size: 22, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .minimumScaleFactor(0.65)
                        .lineLimit(1)
                    Text("STEPS")
                        .font(.system(size: 9, weight: .bold))
                        .foregroundStyle(.secondary)
                }
                .padding(.horizontal, 10)
            }
            .frame(width: 102, height: 102)

            if let snap {
                HStack(spacing: 10) {
                    Label("\(snap.caloriesKcal)", systemImage: "flame.fill")
                        .font(.caption2.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.orange)
                    if snap.streakDays > 0 {
                        Label("\(snap.streakDays)d", systemImage: "bolt.fill")
                            .font(.caption2.weight(.semibold).monospacedDigit())
                            .foregroundStyle(lime)
                    }
                }
            } else {
                Text("Open iPhone app")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.horizontal, 6)
    }

    private var vitalsPage: some View {
        let snap = receiver.snapshot
        let sleepText: String = {
            guard let mins = snap?.sleepMinutes, mins > 0 else { return "—" }
            let h = mins / 60
            let m = mins % 60
            return h > 0 ? "\(h)h \(m)m" : "\(m)m"
        }()

        return ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                Text("Vitals")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(.secondary)

                watchRow(icon: "heart.fill", label: "Heart", value: snap?.avgHeartRateBpm.map { "\($0) bpm" } ?? "—", tint: heartRed)
                watchRow(icon: "waveform.path.ecg", label: "Resting", value: snap?.restingHeartRateBpm.map { "\($0) bpm" } ?? "—", tint: heartRed)
                watchRow(icon: "moon.stars.fill", label: "Sleep", value: sleepText, tint: sleepIndigo)
                watchRow(icon: "lungs.fill", label: "SpO₂", value: snap?.spo2Percent.map { "\($0)%" } ?? "—", tint: .cyan)
                watchRow(icon: "waveform", label: "HRV", value: snap?.hrvMs.map { "\($0) ms" } ?? "—", tint: .mint)
                if let pct = snap?.batteryPercent {
                    watchRow(
                        icon: snap?.isCharging == true ? "battery.100percent.bolt" : "battery.75percent",
                        label: "Band",
                        value: "\(pct)%",
                        tint: pct <= 20 && snap?.isCharging != true ? heartRed : lime
                    )
                }
            }
            .padding(.horizontal, 4)
        }
    }

    private var actionsPage: some View {
        VStack(spacing: 10) {
            Text("Qore Health")
                .font(.headline)

            Button {
                receiver.requestSyncNow()
            } label: {
                HStack(spacing: 6) {
                    if receiver.isSyncing {
                        ProgressView()
                    } else {
                        Image(systemName: "arrow.triangle.2.circlepath")
                    }
                    Text("Sync Band")
                }
                .font(.footnote.weight(.bold))
                .foregroundStyle(.black)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
                .background(Capsule().fill(lime))
            }
            .buttonStyle(.plain)
            .disabled(receiver.isSyncing)

            if let msg = receiver.statusMessage {
                Text(msg)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }

            if let ts = receiver.snapshot?.updatedAtEpochMs {
                Text(Date(timeIntervalSince1970: Double(ts) / 1000.0), style: .relative)
                    .font(.caption2)
                    .foregroundStyle(.tertiary)
            }
        }
        .padding(.horizontal, 8)
    }

    private func watchRow(icon: String, label: String, value: String, tint: Color) -> some View {
        HStack {
            Image(systemName: icon)
                .font(.caption2.weight(.bold))
                .foregroundStyle(tint)
                .frame(width: 14)
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
            Spacer()
            Text(value)
                .font(.caption2.weight(.bold).monospacedDigit())
        }
    }
}
