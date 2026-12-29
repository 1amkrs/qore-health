import SwiftUI

struct ProgressRingView: View {
    let progress: Double
    var lineWidth: CGFloat = 12
    var color: Color = QoreColors.steps
    var trackOpacity: Double = 0.16

    var body: some View {
        ZStack {
            Circle()
                .stroke(color.opacity(trackOpacity), style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
            Circle()
                .trim(from: 0, to: min(1.0, max(0.0, progress)))
                .stroke(
                    AngularGradient(
                        colors: [color.opacity(0.85), color],
                        center: .center,
                        startAngle: .degrees(0),
                        endAngle: .degrees(360)
                    ),
                    style: StrokeStyle(lineWidth: lineWidth, lineCap: .round)
                )
                .rotationEffect(.degrees(-90))
                .animation(.spring(response: 0.65, dampingFraction: 0.8), value: progress)
        }
    }
}

/// Apple Fitness-inspired concentric rings for daily Steps, Active Energy, and Sleep.
struct TripleActivityRingsView: View {
    let stepsProgress: Double
    let energyProgress: Double
    let sleepProgress: Double

    var body: some View {
        ZStack {
            ProgressRingView(progress: stepsProgress, lineWidth: 11, color: QoreColors.steps, trackOpacity: 0.2)
            ProgressRingView(progress: energyProgress, lineWidth: 11, color: QoreColors.energy, trackOpacity: 0.2)
                .padding(14)
            ProgressRingView(progress: sleepProgress, lineWidth: 11, color: QoreColors.sleep, trackOpacity: 0.2)
                .padding(28)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            "Activity rings: steps \(Int((min(1, max(0, stepsProgress)) * 100).rounded())) percent, energy \(Int((min(1, max(0, energyProgress)) * 100).rounded())) percent, sleep \(Int((min(1, max(0, sleepProgress)) * 100).rounded())) percent"
        )
    }
}

struct MetricPillBadge: View {
    let text: String
    var systemImage: String?
    var color: Color = .accentColor

    var body: some View {
        HStack(spacing: 4) {
            if let systemImage {
                Image(systemName: systemImage)
                    .font(.caption2.weight(.semibold))
            }
            Text(text)
                .font(.caption.weight(.semibold))
                .monospacedDigit()
        }
        .foregroundStyle(color)
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(Capsule().fill(color.opacity(0.14)))
    }
}

struct EmptyStateCard: View {
    let systemImage: String
    let title: String
    let message: String
    var actionTitle: String?
    var action: (() -> Void)?

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: systemImage)
                .font(.system(size: 36))
                .foregroundStyle(.secondary)
            Text(title)
                .font(.headline)
            Text(message)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            if let actionTitle, let action {
                Button(action: action) {
                    Text(actionTitle)
                        .foregroundStyle(QoreColors.onLime)
                }
                .buttonStyle(.borderedProminent)
                .tint(QoreColors.lime)
                .controlSize(.small)
                .padding(.top, 4)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 24)
        .padding(.horizontal, 16)
        .qoreCard()
    }
}

struct ActiveSessionBanner: View {
    let title: String
    let subtitle: String
    let systemImage: String
    let tint: Color
    var iconColor: Color = .white
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 12) {
                Image(systemName: systemImage)
                    .font(.headline)
                    .foregroundStyle(iconColor)
                    .frame(width: 34, height: 34)
                    .background(Circle().fill(tint))
                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.primary)
                    Text(subtitle)
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "chevron.up")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(.secondary)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .background(.regularMaterial, in: Capsule())
            .overlay(Capsule().stroke(.separator.opacity(0.35), lineWidth: 0.5))
            .shadow(color: .black.opacity(0.12), radius: 10, y: 4)
        }
        .buttonStyle(.plain)
        .padding(.horizontal, 16)
    }
}

struct ToastBannerView: View {
    let message: String

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "checkmark.circle.fill")
                .foregroundStyle(QoreColors.success)
            Text(message)
                .font(.subheadline.weight(.medium))
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(.ultraThinMaterial, in: Capsule())
        .overlay(Capsule().stroke(.separator.opacity(0.4), lineWidth: 0.5))
        .shadow(color: .black.opacity(0.12), radius: 8, y: 3)
    }
}
