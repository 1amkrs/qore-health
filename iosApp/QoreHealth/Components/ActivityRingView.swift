import SwiftUI

struct ProgressRingView: View {
    let progress: Double
    var lineWidth: CGFloat = 12
    var color: Color = QoreColors.steps
    var trackOpacity: Double = 0.16

    var body: some View {
        let clamped = min(1.0, max(0.0, progress))
        ZStack {
            Circle()
                .stroke(color.opacity(trackOpacity), style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
            Circle()
                .trim(from: 0, to: clamped)
                .stroke(
                    AngularGradient(
                        gradient: Gradient(colors: [color.opacity(0.75), color, color]),
                        center: .center,
                        startAngle: .degrees(0),
                        endAngle: .degrees(360 * max(0.05, clamped))
                    ),
                    style: StrokeStyle(lineWidth: lineWidth, lineCap: .round)
                )
                .rotationEffect(.degrees(-90))
                .animation(.spring(response: 0.7, dampingFraction: 0.78), value: clamped)

            // Crisp specular leading dot cap once meaningful progress exists
            if clamped > 0.04 {
                GeometryReader { geo in
                    let r = (min(geo.size.width, geo.size.height)) / 2
                    let angle = (clamped * 2 * .pi) - (.pi / 2)
                    let cx = geo.size.width / 2 + CGFloat(cos(angle)) * r
                    let cy = geo.size.height / 2 + CGFloat(sin(angle)) * r
                    Circle()
                        .fill(Color.white.opacity(0.85))
                        .frame(width: lineWidth * 0.36, height: lineWidth * 0.36)
                        .position(x: cx, y: cy)
                }
            }
        }
    }
}

/// Flagship concentric rings for daily Steps, Active Energy, and Sleep.
struct TripleActivityRingsView: View {
    let stepsProgress: Double
    let energyProgress: Double
    let sleepProgress: Double
    var lineWidth: CGFloat = 11.5
    var gap: CGFloat = 14.5

    var body: some View {
        ZStack {
            ProgressRingView(progress: stepsProgress, lineWidth: lineWidth, color: QoreColors.steps, trackOpacity: 0.19)
            ProgressRingView(progress: energyProgress, lineWidth: lineWidth, color: QoreColors.energy, trackOpacity: 0.19)
                .padding(gap)
            ProgressRingView(progress: sleepProgress, lineWidth: lineWidth, color: QoreColors.sleep, trackOpacity: 0.19)
                .padding(gap * 2)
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
                    .font(.caption2.weight(.bold))
            }
            Text(text)
                .font(.caption.weight(.semibold))
                .monospacedDigit()
        }
        .foregroundStyle(color)
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(Capsule().fill(color.opacity(0.15)))
        .overlay(Capsule().strokeBorder(color.opacity(0.22), lineWidth: 0.5))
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
                .font(.system(size: 30, weight: .semibold))
                .foregroundStyle(QoreColors.strength)
                .frame(width: 62, height: 62)
                .background(Circle().fill(QoreColors.strength.opacity(0.12)))
            Text(title)
                .font(.headline)
            Text(message)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            if let actionTitle, let action {
                Button(action: action) {
                    Text(actionTitle)
                        .font(.subheadline.weight(.bold))
                        .foregroundStyle(QoreColors.onLime)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 9)
                        .background(Capsule().fill(QoreColors.lime))
                }
                .buttonStyle(QorePressButtonStyle())
                .padding(.top, 4)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 26)
        .padding(.horizontal, 18)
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
            .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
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
        .overlay(Capsule().stroke(.separator.opacity(0.35), lineWidth: 0.5))
        .shadow(color: .black.opacity(0.12), radius: 8, y: 3)
    }
}
