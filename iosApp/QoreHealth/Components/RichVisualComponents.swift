import SwiftUI

// MARK: - Flat Canvas Background

struct QoreCanvasBackground: View {
    var tint: Color = QoreColors.lime

    var body: some View {
        QoreColors.groupedBackground
            .ignoresSafeArea()
    }
}

// MARK: - Icon Badge

struct QoreIconBadge: View {
    let systemImage: String
    let tint: Color
    var size: CGFloat = 34
    var iconSize: CGFloat = 15
    var cornerRadius: CGFloat = 10

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        ZStack {
            shape.fill(tint.opacity(0.16))
            Image(systemName: systemImage)
                .font(.system(size: iconSize, weight: .semibold))
                .foregroundStyle(tint)
        }
        .frame(width: size, height: size)
    }
}

// MARK: - Signature Apple Fitness Weekly Mini Rings Row

struct MiniDayRingsRow: View {
    struct DayRing: Identifiable {
        let id: String
        let label: String
        let stepsProgress: Double
        let energyProgress: Double
        let sleepProgress: Double
        let isToday: Bool
    }

    let days: [DayRing]

    var body: some View {
        HStack(spacing: 4) {
            ForEach(days) { day in
                VStack(spacing: 6) {
                    Text(day.label)
                        .font(.caption2.weight(day.isToday ? .bold : .medium))
                        .foregroundStyle(day.isToday ? .primary : .secondary)
                    TripleActivityRingsView(
                        stepsProgress: day.stepsProgress,
                        energyProgress: day.energyProgress,
                        sleepProgress: day.sleepProgress,
                        lineWidth: 3.4,
                        gap: 4.5
                    )
                    .frame(width: 34, height: 34)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }
}

// MARK: - Apple Fitness Trend Arrow Badge

struct TrendArrowTile: View {
    let title: String
    let value: String
    let isUp: Bool?
    let tint: Color

    var body: some View {
        HStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(tint.opacity(0.16))
                    .frame(width: 38, height: 38)
                Image(systemName: isUp == nil ? "arrow.right" : (isUp == true ? "arrow.up" : "arrow.down"))
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(tint)
            }
            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                Text(value)
                    .font(.subheadline.weight(.bold).monospacedDigit())
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            Spacer(minLength: 0)
        }
        .qoreCard(padding: 12, cornerRadius: 16)
    }
}

// MARK: - Radial Segmented Score Arc Gauge

struct ScoreArcGauge: View {
    let score: Int
    var maxScore: Int = 100
    var subtitle: String = ""
    var tint: Color = QoreColors.strength
    var size: CGFloat = 96
    var lineWidth: CGFloat = 8
    var displayText: String? = nil

    private var progress: Double {
        guard maxScore > 0 else { return 0 }
        return min(1.0, max(0.0, Double(score) / Double(maxScore)))
    }

    var body: some View {
        ZStack {
            Canvas { context, canvasSize in
                let center = CGPoint(x: canvasSize.width / 2, y: canvasSize.height / 2)
                let outerR = min(canvasSize.width, canvasSize.height) / 2 - 1
                let innerR = outerR - max(3.5, lineWidth * 0.55)
                let totalTicks = 32
                let startDeg = 135.0
                let sweepDeg = 270.0
                for i in 0..<totalTicks {
                    let frac = Double(i) / Double(totalTicks - 1)
                    let deg = startDeg + frac * sweepDeg
                    let rad = deg * .pi / 180.0
                    var p = Path()
                    p.move(to: CGPoint(x: center.x + CGFloat(cos(rad)) * innerR, y: center.y + CGFloat(sin(rad)) * innerR))
                    p.addLine(to: CGPoint(x: center.x + CGFloat(cos(rad)) * outerR, y: center.y + CGFloat(sin(rad)) * outerR))
                    let active = frac <= progress
                    context.stroke(
                        p,
                        with: .color(active ? tint : Color.secondary.opacity(0.22)),
                        style: StrokeStyle(lineWidth: active ? 2.4 : 1.5, lineCap: .round)
                    )
                }
            }
            .frame(width: size, height: size)

            Circle()
                .trim(from: 0, to: 0.75 * progress)
                .stroke(tint, style: StrokeStyle(lineWidth: max(3.2, lineWidth * 0.50), lineCap: .round))
                .rotationEffect(.degrees(135))
                .padding(max(9, lineWidth + 4.5))
                .animation(.spring(response: 0.75, dampingFraction: 0.8), value: progress)

            VStack(spacing: 0) {
                Text(displayText ?? "\(score)")
                    .font(.system(size: size * 0.28, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                    .minimumScaleFactor(0.75)
                    .lineLimit(1)
                if !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.system(size: max(8, size * 0.095), weight: .semibold))
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                        .frame(maxWidth: size * 0.56)
                }
            }
            .offset(y: size * 0.02)
        }
        .frame(width: size, height: size)
    }
}

// MARK: - Fast Canvas Sparkline

struct MiniSparkline: View {
    let values: [Double]
    var tint: Color = QoreColors.heart
    var lineWidth: CGFloat = 2.2
    var showEndDot: Bool = true

    var body: some View {
        Canvas { context, size in
            guard values.count >= 2,
                  let lo = values.min(),
                  let hi = values.max() else { return }
            let span = max(0.001, hi - lo)
            let padTop: CGFloat = 4
            let padBottom: CGFloat = 4
            let drawH = max(1, size.height - padTop - padBottom)
            let stepX = size.width / CGFloat(values.count - 1)

            func pt(_ i: Int) -> CGPoint {
                let x = CGFloat(i) * stepX
                let norm = (values[i] - lo) / span
                let y = padTop + (1.0 - norm) * drawH
                return CGPoint(x: x, y: y)
            }

            var line = Path()
            line.move(to: pt(0))
            for i in 1..<values.count {
                let prev = pt(i - 1)
                let curr = pt(i)
                let midX = (prev.x + curr.x) / 2
                line.addCurve(to: curr, control1: CGPoint(x: midX, y: prev.y), control2: CGPoint(x: midX, y: curr.y))
            }

            var fill = line
            fill.addLine(to: CGPoint(x: size.width, y: size.height))
            fill.addLine(to: CGPoint(x: 0, y: size.height))
            fill.closeSubpath()

            context.fill(fill, with: .color(tint.opacity(0.12)))
            context.stroke(line, with: .color(tint), style: StrokeStyle(lineWidth: lineWidth, lineCap: .round, lineJoin: .round))

            if showEndDot {
                let end = pt(values.count - 1)
                context.fill(Path(ellipseIn: CGRect(x: end.x - 3, y: end.y - 3, width: 6, height: 6)), with: .color(tint))
            }
        }
    }
}

// MARK: - Compact Mini Bar Histogram (Apple Fitness Step/Distance Tile Chart)

struct MiniBarHistogram: View {
    let values: [Double]
    var tint: Color = QoreColors.steps

    var body: some View {
        let hi = max(1.0, values.max() ?? 1.0)
        HStack(alignment: .bottom, spacing: 3) {
            ForEach(Array(values.enumerated()), id: \.offset) { _, v in
                let frac = min(1.0, max(0.08, v / hi))
                RoundedRectangle(cornerRadius: 2, style: .continuous)
                    .fill(v <= 0 ? Color.secondary.opacity(0.18) : tint)
                    .frame(maxWidth: .infinity)
                    .frame(height: max(3, 30 * frac))
            }
        }
        .frame(height: 30, alignment: .bottom)
    }
}

// MARK: - Sleep Stage Ribbon

struct SleepStageStrip: View {
    let session: SleepSession
    var height: CGFloat = 10

    var body: some View {
        let d = Double(max(0, session.deepMinutes ?? 0))
        let l = Double(max(0, session.lightMinutes ?? 0))
        let r = Double(max(0, session.remMinutes ?? 0))
        let a = Double(max(0, session.awakeMinutes ?? 0))
        let total = max(1, d + l + r + a)

        let segments: [(Double, Color)] = [
            (l * 0.35, .blue),
            (d * 0.60, .indigo),
            (l * 0.30, .blue),
            (r * 0.45, .cyan),
            (a * 0.55, .orange),
            (d * 0.40, .indigo),
            (l * 0.35, .blue),
            (r * 0.55, .cyan),
            (a * 0.45, .orange)
        ].filter { $0.0 > 0.5 }

        GeometryReader { geo in
            let gaps = CGFloat(max(0, segments.count - 1)) * 2.0
            let availW = max(1, geo.size.width - gaps)
            HStack(spacing: 2) {
                ForEach(Array(segments.enumerated()), id: \.offset) { _, seg in
                    RoundedRectangle(cornerRadius: height / 3, style: .continuous)
                        .fill(seg.1)
                        .frame(width: max(3, availW * (seg.0 / total)), height: height)
                }
            }
        }
        .frame(height: height)
    }
}

// MARK: - Sleek 3-Column Horizontal Vitals Strip

struct VitalsTripleStrip: View {
    let spo2Text: String
    let hrvText: String
    let stressText: String
    let onTapSpo2: () -> Void
    let onTapHrv: () -> Void
    let onTapStress: () -> Void

    var body: some View {
        HStack(spacing: 0) {
            vitalCell(icon: "drop.fill", tint: QoreColors.spo2, label: "SpO₂", value: spo2Text, action: onTapSpo2)
            stripDivider
            vitalCell(icon: "waveform.path.ecg", tint: QoreColors.hrv, label: "HRV", value: hrvText, action: onTapHrv)
            stripDivider
            vitalCell(icon: "brain.head.profile", tint: QoreColors.stress, label: "Stress", value: stressText, action: onTapStress)
        }
        .qoreCard(padding: 12, cornerRadius: 18)
    }

    private var stripDivider: some View {
        Rectangle()
            .fill(Color.secondary.opacity(0.22))
            .frame(width: 0.75, height: 34)
    }

    private func vitalCell(icon: String, tint: Color, label: String, value: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 5) {
                HStack(spacing: 4) {
                    Image(systemName: icon)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(tint)
                    Text(label)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(.secondary)
                }
                Text(value)
                    .font(.headline.weight(.bold).monospacedDigit())
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(QorePressButtonStyle())
    }
}

// MARK: - Weekly Activity Streak Strip

struct WeeklyStreakStrip: View {
    let days: [(label: String, isActive: Bool, isToday: Bool)]
    var activeTint: Color = QoreColors.lime
    var activeInk: Color = QoreColors.onLime

    var body: some View {
        HStack(spacing: 6) {
            ForEach(Array(days.enumerated()), id: \.offset) { _, day in
                VStack(spacing: 5) {
                    ZStack {
                        Circle()
                            .fill(day.isActive ? activeTint : Color(.tertiarySystemFill))
                            .frame(width: 28, height: 28)
                        if day.isActive {
                            Image(systemName: "checkmark")
                                .font(.system(size: 11, weight: .black))
                                .foregroundStyle(activeInk)
                        } else if day.isToday {
                            Circle()
                                .strokeBorder(QoreColors.strength, lineWidth: 1.8)
                                .frame(width: 28, height: 28)
                        }
                    }
                    Text(day.label)
                        .font(.caption2.weight(day.isToday ? .bold : .medium))
                        .foregroundStyle(day.isToday ? .primary : .secondary)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }
}

// MARK: - Compact Route Map Thumbnail

struct RouteThumbnailView: View {
    let points: [RoutePoint]
    var strokeColor: Color = QoreColors.distance

    var body: some View {
        Canvas { context, size in
            guard points.count >= 2 else { return }
            let lats = points.map(\.latitude)
            let lons = points.map(\.longitude)
            guard let minLat = lats.min(), let maxLat = lats.max(),
                  let minLon = lons.min(), let maxLon = lons.max() else { return }
            let pad: CGFloat = 7
            let spanLat = max(0.0001, maxLat - minLat)
            let spanLon = max(0.0001, maxLon - minLon)
            let scale = min((size.width - pad * 2) / spanLon, (size.height - pad * 2) / spanLat)
            let ox = (size.width - spanLon * scale) / 2
            let oy = (size.height - spanLat * scale) / 2
            var path = Path()
            for (i, p) in points.enumerated() {
                let pt = CGPoint(x: ox + (p.longitude - minLon) * scale, y: oy + (maxLat - p.latitude) * scale)
                if i == 0 { path.move(to: pt) } else { path.addLine(to: pt) }
            }
            context.stroke(path, with: .color(strokeColor), style: StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round))
        }
        .background(strokeColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

// MARK: - Ring Legend Item

struct RingLegendItem: View {
    let color: Color
    let label: String
    let value: String

    var body: some View {
        HStack(spacing: 6) {
            Circle()
                .fill(color)
                .frame(width: 8, height: 8)
            if !label.isEmpty {
                Text(label)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Text(value)
                .font(.caption.weight(.bold).monospacedDigit())
                .foregroundStyle(.primary)
        }
    }
}
