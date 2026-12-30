import SwiftUI

/// Clean-room parametric front & back anatomical muscle map (200 x 440 space)
/// supporting interactive muscle selection and 7-day working-set heat visualization.
struct MuscleMapView: View {
    var selectedMuscles: Set<MuscleGroup>
    var onToggleMuscle: (MuscleGroup) -> Void
    var heatLoad: [MuscleGroup: Int]?
    var height: CGFloat = 260

    private let figW: CGFloat = 200
    private let figH: CGFloat = 440
    private let midX: CGFloat = 100

    private var frontParts: [MusclePart] { buildFrontAnatomy() }
    private var backParts: [MusclePart] { buildBackAnatomy() }
    private var isHeatMode: Bool { heatLoad != nil }

    var body: some View {
        VStack(spacing: 10) {
            HStack {
                Text("FRONT")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity)
                Text("BACK")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity)
            }

            GeometryReader { geo in
                let halfW = geo.size.width / 2
                let h = geo.size.height
                Canvas { context, size in
                    let hw = size.width / 2
                    drawPanel(context: &context, originX: 0, panelW: hw, panelH: size.height, parts: frontParts)
                    drawPanel(context: &context, originX: hw, panelW: hw, panelH: size.height, parts: backParts)
                }
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onEnded { value in
                            guard !isHeatMode else { return }
                            let pt = value.location
                            let isFront = pt.x < halfW
                            let originX = isFront ? 0 : halfW
                            let tf = transform(originX: originX, panelW: halfW, panelH: h)
                            let vx = (pt.x - tf.tx) / tf.s
                            let vy = (pt.y - tf.ty) / tf.s
                            if let muscle = hitTest(vx: vx, vy: vy, isFront: isFront) {
                                Haptics.selection()
                                onToggleMuscle(muscle)
                            }
                        }
                )
            }
            .frame(height: height)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(isHeatMode ? "7-day muscle training heat map" : "Interactive muscle selector")
            .accessibilityHint(isHeatMode ? "Shows completed working sets per muscle group" : "Tap muscles to focus your workout")

            if isHeatMode {
                HStack(spacing: 6) {
                    Text("Low").font(.caption2).foregroundStyle(.secondary)
                    ForEach([0.0, 0.36, 0.68, 1.0], id: \.self) { level in
                        Capsule()
                            .fill(level == 0 ? Color(.tertiarySystemFill) : QoreColors.strength.opacity(level))
                            .frame(width: 20, height: 6)
                    }
                    Text("High").font(.caption2).foregroundStyle(.secondary)
                }
            } else {
                Text("Tap any muscle group to build a balanced session")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .qoreCard(padding: 16, cornerRadius: 22, tint: QoreColors.strength)
    }

    private struct FigTransform {
        let s: CGFloat
        let tx: CGFloat
        let ty: CGFloat
    }

    private struct MusclePart {
        let muscle: MuscleGroup?
        let path: Path
    }

    private func transform(originX: CGFloat, panelW: CGFloat, panelH: CGFloat) -> FigTransform {
        let s = min((panelW * 0.92) / figW, panelH / figH)
        let tx = originX + (panelW - figW * s) / 2
        let ty = (panelH - figH * s) / 2
        return FigTransform(s: s, tx: tx, ty: ty)
    }

    private func colorFor(_ muscle: MuscleGroup?) -> Color {
        guard let muscle else { return Color.secondary.opacity(0.28) }
        if let heat = heatLoad {
            let sets = heat[muscle] ?? 0
            if sets >= 10 { return QoreColors.strength }
            if sets >= 5 { return QoreColors.strength.opacity(0.75) }
            if sets >= 1 { return QoreColors.strength.opacity(0.42) }
            return Color.secondary.opacity(0.22)
        }
        return selectedMuscles.contains(muscle) ? QoreColors.lime : Color.secondary.opacity(0.22)
    }

    private func drawPanel(context: inout GraphicsContext, originX: CGFloat, panelW: CGFloat, panelH: CGFloat, parts: [MusclePart]) {
        let tf = transform(originX: originX, panelW: panelW, panelH: panelH)
        var ctx = context
        ctx.translateBy(x: tf.tx, y: tf.ty)
        ctx.scaleBy(x: tf.s, y: tf.s)
        let seam = GraphicsContext.Shading.color(QoreColors.cardBackground.opacity(0.92))
        let style = StrokeStyle(lineWidth: 2.2, lineCap: .round, lineJoin: .round)

        for part in parts {
            let fill = colorFor(part.muscle)
            ctx.fill(part.path, with: .color(fill))
            ctx.stroke(part.path, with: seam, style: style)
        }
    }

    private func mx(_ side: CGFloat, _ offset: CGFloat) -> CGFloat { midX + side * offset }

    private func leftRight(_ muscle: MuscleGroup?, build: (CGFloat) -> Path) -> [MusclePart] {
        [MusclePart(muscle: muscle, path: build(-1)), MusclePart(muscle: muscle, path: build(1))]
    }

    private func symmetricHead() -> MusclePart {
        var p = Path()
        p.move(to: CGPoint(x: midX, y: 14))
        p.addCurve(to: CGPoint(x: 118, y: 48), control1: CGPoint(x: 118, y: 14), control2: CGPoint(x: 121, y: 34))
        p.addCurve(to: CGPoint(x: midX, y: 69), control1: CGPoint(x: 115, y: 60), control2: CGPoint(x: 108, y: 68))
        p.addCurve(to: CGPoint(x: 82, y: 48), control1: CGPoint(x: 92, y: 68), control2: CGPoint(x: 85, y: 60))
        p.addCurve(to: CGPoint(x: midX, y: 14), control1: CGPoint(x: 79, y: 34), control2: CGPoint(x: 82, y: 14))
        p.closeSubpath()
        return MusclePart(muscle: nil, path: p)
    }

    private func symmetricNeck() -> MusclePart {
        var p = Path()
        p.move(to: CGPoint(x: 88, y: 63))
        p.addCurve(to: CGPoint(x: 112, y: 63), control1: CGPoint(x: 94, y: 67), control2: CGPoint(x: 106, y: 67))
        p.addLine(to: CGPoint(x: 115, y: 82))
        p.addCurve(to: CGPoint(x: 85, y: 82), control1: CGPoint(x: 106, y: 89), control2: CGPoint(x: 94, y: 89))
        p.closeSubpath()
        return MusclePart(muscle: nil, path: p)
    }

    private func handsAndFeet() -> [MusclePart] {
        var out: [MusclePart] = []
        out += leftRight(nil) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 72), y: 240))
            p.addLine(to: CGPoint(x: mx(s, 81), y: 242))
            p.addCurve(to: CGPoint(x: mx(s, 85), y: 273), control1: CGPoint(x: mx(s, 88), y: 250), control2: CGPoint(x: mx(s, 91), y: 261))
            p.addCurve(to: CGPoint(x: mx(s, 75), y: 268), control1: CGPoint(x: mx(s, 82), y: 277), control2: CGPoint(x: mx(s, 77), y: 275))
            p.addCurve(to: CGPoint(x: mx(s, 68), y: 259), control1: CGPoint(x: mx(s, 73), y: 261), control2: CGPoint(x: mx(s, 70), y: 255))
            p.addCurve(to: CGPoint(x: mx(s, 66), y: 249), control1: CGPoint(x: mx(s, 65), y: 261), control2: CGPoint(x: mx(s, 63), y: 257))
            p.closeSubpath()
            return p
        }
        out += leftRight(nil) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 22), y: 408))
            p.addLine(to: CGPoint(x: mx(s, 36), y: 408))
            p.addCurve(to: CGPoint(x: mx(s, 41), y: 432), control1: CGPoint(x: mx(s, 40), y: 418), control2: CGPoint(x: mx(s, 44), y: 426))
            p.addCurve(to: CGPoint(x: mx(s, 18), y: 429), control1: CGPoint(x: mx(s, 33), y: 434), control2: CGPoint(x: mx(s, 22), y: 433))
            p.addCurve(to: CGPoint(x: mx(s, 22), y: 408), control1: CGPoint(x: mx(s, 16), y: 423), control2: CGPoint(x: mx(s, 19), y: 416))
            p.closeSubpath()
            return p
        }
        return out
    }

    private func buildFrontAnatomy() -> [MusclePart] {
        var list: [MusclePart] = [symmetricHead(), symmetricNeck()]

        list += leftRight(.shoulders) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 13), y: 78))
            p.addCurve(to: CGPoint(x: mx(s, 43), y: 93), control1: CGPoint(x: mx(s, 24), y: 83), control2: CGPoint(x: mx(s, 35), y: 88))
            p.addLine(to: CGPoint(x: mx(s, 32), y: 96))
            p.addCurve(to: CGPoint(x: mx(s, 10), y: 86), control1: CGPoint(x: mx(s, 22), y: 95), control2: CGPoint(x: mx(s, 14), y: 92))
            p.closeSubpath()
            return p
        }
        list += leftRight(.shoulders) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 34), y: 94))
            p.addCurve(to: CGPoint(x: mx(s, 60), y: 116), control1: CGPoint(x: mx(s, 47), y: 88), control2: CGPoint(x: mx(s, 58), y: 98))
            p.addCurve(to: CGPoint(x: mx(s, 42), y: 133), control1: CGPoint(x: mx(s, 59), y: 129), control2: CGPoint(x: mx(s, 51), y: 137))
            p.addCurve(to: CGPoint(x: mx(s, 34), y: 94), control1: CGPoint(x: mx(s, 36), y: 123), control2: CGPoint(x: mx(s, 33), y: 110))
            p.closeSubpath()
            return p
        }
        list += leftRight(.chest) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 2.5), y: 96))
            p.addCurve(to: CGPoint(x: mx(s, 36), y: 101), control1: CGPoint(x: mx(s, 16), y: 95), control2: CGPoint(x: mx(s, 29), y: 95))
            p.addCurve(to: CGPoint(x: mx(s, 32), y: 138), control1: CGPoint(x: mx(s, 40), y: 112), control2: CGPoint(x: mx(s, 38), y: 128))
            p.addCurve(to: CGPoint(x: mx(s, 2.5), y: 138), control1: CGPoint(x: mx(s, 21), y: 144), control2: CGPoint(x: mx(s, 9), y: 143))
            p.closeSubpath()
            return p
        }
        list += leftRight(.biceps) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 42), y: 133))
            p.addCurve(to: CGPoint(x: mx(s, 61), y: 140), control1: CGPoint(x: mx(s, 51), y: 135), control2: CGPoint(x: mx(s, 59), y: 131))
            p.addCurve(to: CGPoint(x: mx(s, 60), y: 189), control1: CGPoint(x: mx(s, 64), y: 158), control2: CGPoint(x: mx(s, 66), y: 175))
            p.addCurve(to: CGPoint(x: mx(s, 46), y: 174), control1: CGPoint(x: mx(s, 54), y: 192), control2: CGPoint(x: mx(s, 48), y: 186))
            p.addCurve(to: CGPoint(x: mx(s, 42), y: 133), control1: CGPoint(x: mx(s, 44), y: 160), control2: CGPoint(x: mx(s, 42), y: 146))
            p.closeSubpath()
            return p
        }
        list += leftRight(.forearms) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 51), y: 186))
            p.addCurve(to: CGPoint(x: mx(s, 72), y: 201), control1: CGPoint(x: mx(s, 58), y: 184), control2: CGPoint(x: mx(s, 67), y: 188))
            p.addCurve(to: CGPoint(x: mx(s, 81), y: 242), control1: CGPoint(x: mx(s, 77), y: 216), control2: CGPoint(x: mx(s, 80), y: 230))
            p.addLine(to: CGPoint(x: mx(s, 72), y: 241))
            p.addCurve(to: CGPoint(x: mx(s, 51), y: 186), control1: CGPoint(x: mx(s, 65), y: 227), control2: CGPoint(x: mx(s, 57), y: 212))
            p.closeSubpath()
            return p
        }
        for (idx, span) in [(142.0, 164.0), (165.0, 187.0), (188.0, 217.0)].enumerated() {
            let y0 = CGFloat(span.0), y1 = CGFloat(span.1)
            let wTop: CGFloat = idx == 0 ? 14.5 : (idx == 1 ? 13.5 : 12)
            let wBot: CGFloat = idx == 0 ? 13.5 : (idx == 1 ? 12.5 : 7)
            list += leftRight(.core) { s in
                var p = Path()
                p.move(to: CGPoint(x: mx(s, 2.2), y: y0))
                p.addLine(to: CGPoint(x: mx(s, wTop), y: y0 + 2))
                p.addCurve(to: CGPoint(x: mx(s, wBot), y: y1), control1: CGPoint(x: mx(s, wTop + 1), y: (y0 + y1) / 2), control2: CGPoint(x: mx(s, wBot + 1), y: y1 - 3))
                p.addLine(to: CGPoint(x: mx(s, 2.2), y: y1 + (idx == 2 ? 4 : 0)))
                p.closeSubpath()
                return p
            }
        }
        list += leftRight(.core) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 17), y: 144))
            p.addCurve(to: CGPoint(x: mx(s, 35), y: 146), control1: CGPoint(x: mx(s, 26), y: 143), control2: CGPoint(x: mx(s, 33), y: 139))
            p.addCurve(to: CGPoint(x: mx(s, 35), y: 203), control1: CGPoint(x: mx(s, 32), y: 165), control2: CGPoint(x: mx(s, 31), y: 183))
            p.addCurve(to: CGPoint(x: mx(s, 14), y: 220), control1: CGPoint(x: mx(s, 29), y: 213), control2: CGPoint(x: mx(s, 21), y: 219))
            p.addCurve(to: CGPoint(x: mx(s, 17), y: 144), control1: CGPoint(x: mx(s, 15), y: 196), control2: CGPoint(x: mx(s, 16), y: 170))
            p.closeSubpath()
            return p
        }
        list += leftRight(.quads) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 34), y: 210))
            p.addCurve(to: CGPoint(x: mx(s, 39), y: 300), control1: CGPoint(x: mx(s, 44), y: 232), control2: CGPoint(x: mx(s, 46), y: 266))
            p.addCurve(to: CGPoint(x: mx(s, 29), y: 325), control1: CGPoint(x: mx(s, 36), y: 313), control2: CGPoint(x: mx(s, 33), y: 322))
            p.addCurve(to: CGPoint(x: mx(s, 24), y: 232), control1: CGPoint(x: mx(s, 29), y: 296), control2: CGPoint(x: mx(s, 28), y: 262))
            p.closeSubpath()
            return p
        }
        list += leftRight(.quads) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 16), y: 224))
            p.addLine(to: CGPoint(x: mx(s, 25), y: 226))
            p.addCurve(to: CGPoint(x: mx(s, 25), y: 323), control1: CGPoint(x: mx(s, 29), y: 258), control2: CGPoint(x: mx(s, 29), y: 292))
            p.addCurve(to: CGPoint(x: mx(s, 15), y: 318), control1: CGPoint(x: mx(s, 21), y: 326), control2: CGPoint(x: mx(s, 17), y: 325))
            p.addCurve(to: CGPoint(x: mx(s, 16), y: 224), control1: CGPoint(x: mx(s, 12), y: 288), control2: CGPoint(x: mx(s, 12), y: 252))
            p.closeSubpath()
            return p
        }
        list += leftRight(.quads) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 4), y: 236))
            p.addLine(to: CGPoint(x: mx(s, 13), y: 227))
            p.addCurve(to: CGPoint(x: mx(s, 16), y: 321), control1: CGPoint(x: mx(s, 14), y: 260), control2: CGPoint(x: mx(s, 15), y: 294))
            p.addCurve(to: CGPoint(x: mx(s, 6), y: 288), control1: CGPoint(x: mx(s, 11), y: 320), control2: CGPoint(x: mx(s, 8), y: 306))
            p.addCurve(to: CGPoint(x: mx(s, 4), y: 236), control1: CGPoint(x: mx(s, 4), y: 268), control2: CGPoint(x: mx(s, 3), y: 250))
            p.closeSubpath()
            return p
        }
        list += leftRight(nil) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 17), y: 343))
            p.addCurve(to: CGPoint(x: mx(s, 37), y: 353), control1: CGPoint(x: mx(s, 25), y: 345), control2: CGPoint(x: mx(s, 33), y: 343))
            p.addCurve(to: CGPoint(x: mx(s, 34), y: 408), control1: CGPoint(x: mx(s, 42), y: 368), control2: CGPoint(x: mx(s, 39), y: 390))
            p.addLine(to: CGPoint(x: mx(s, 21), y: 408))
            p.addCurve(to: CGPoint(x: mx(s, 17), y: 343), control1: CGPoint(x: mx(s, 15), y: 388), control2: CGPoint(x: mx(s, 13), y: 366))
            p.closeSubpath()
            return p
        }
        list += handsAndFeet()
        return list
    }

    private func buildBackAnatomy() -> [MusclePart] {
        var list: [MusclePart] = [symmetricHead(), symmetricNeck()]

        var traps = Path()
        traps.move(to: CGPoint(x: 86, y: 78))
        traps.addCurve(to: CGPoint(x: 114, y: 78), control1: CGPoint(x: 94, y: 82), control2: CGPoint(x: 106, y: 82))
        traps.addLine(to: CGPoint(x: 139, y: 94))
        traps.addCurve(to: CGPoint(x: midX, y: 148), control1: CGPoint(x: 133, y: 115), control2: CGPoint(x: 121, y: 134))
        traps.addCurve(to: CGPoint(x: 61, y: 94), control1: CGPoint(x: 79, y: 134), control2: CGPoint(x: 67, y: 115))
        traps.closeSubpath()
        list.append(MusclePart(muscle: .back, path: traps))

        list += leftRight(.shoulders) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 37), y: 94))
            p.addCurve(to: CGPoint(x: mx(s, 61), y: 117), control1: CGPoint(x: mx(s, 49), y: 89), control2: CGPoint(x: mx(s, 59), y: 99))
            p.addCurve(to: CGPoint(x: mx(s, 41), y: 133), control1: CGPoint(x: mx(s, 60), y: 130), control2: CGPoint(x: mx(s, 51), y: 136))
            p.addCurve(to: CGPoint(x: mx(s, 37), y: 94), control1: CGPoint(x: mx(s, 35), y: 122), control2: CGPoint(x: mx(s, 34), y: 108))
            p.closeSubpath()
            return p
        }
        list += leftRight(.back) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 14), y: 122))
            p.addLine(to: CGPoint(x: mx(s, 36), y: 96))
            p.addCurve(to: CGPoint(x: mx(s, 39), y: 135), control1: CGPoint(x: mx(s, 42), y: 109), control2: CGPoint(x: mx(s, 43), y: 124))
            p.addCurve(to: CGPoint(x: mx(s, 2.5), y: 150), control1: CGPoint(x: mx(s, 27), y: 140), control2: CGPoint(x: mx(s, 13), y: 146))
            p.addCurve(to: CGPoint(x: mx(s, 14), y: 122), control1: CGPoint(x: mx(s, 5), y: 139), control2: CGPoint(x: mx(s, 9), y: 130))
            p.closeSubpath()
            return p
        }
        list += leftRight(.back) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 39), y: 134))
            p.addCurve(to: CGPoint(x: mx(s, 35), y: 184), control1: CGPoint(x: mx(s, 44), y: 147), control2: CGPoint(x: mx(s, 41), y: 167))
            p.addCurve(to: CGPoint(x: mx(s, 19), y: 206), control1: CGPoint(x: mx(s, 31), y: 196), control2: CGPoint(x: mx(s, 26), y: 205))
            p.addCurve(to: CGPoint(x: mx(s, 4), y: 152), control1: CGPoint(x: mx(s, 15), y: 192), control2: CGPoint(x: mx(s, 11), y: 174))
            p.addCurve(to: CGPoint(x: mx(s, 39), y: 134), control1: CGPoint(x: mx(s, 15), y: 146), control2: CGPoint(x: mx(s, 28), y: 140))
            p.closeSubpath()
            return p
        }
        list += leftRight(.back) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 2), y: 151))
            p.addCurve(to: CGPoint(x: mx(s, 19), y: 206), control1: CGPoint(x: mx(s, 9), y: 168), control2: CGPoint(x: mx(s, 15), y: 188))
            p.addCurve(to: CGPoint(x: mx(s, 2), y: 210), control1: CGPoint(x: mx(s, 13), y: 209), control2: CGPoint(x: mx(s, 7), y: 210))
            p.closeSubpath()
            return p
        }
        list += leftRight(.triceps) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 42), y: 134))
            p.addCurve(to: CGPoint(x: mx(s, 61), y: 142), control1: CGPoint(x: mx(s, 52), y: 134), control2: CGPoint(x: mx(s, 59), y: 133))
            p.addCurve(to: CGPoint(x: mx(s, 61), y: 190), control1: CGPoint(x: mx(s, 64), y: 159), control2: CGPoint(x: mx(s, 66), y: 176))
            p.addCurve(to: CGPoint(x: mx(s, 45), y: 174), control1: CGPoint(x: mx(s, 55), y: 193), control2: CGPoint(x: mx(s, 48), y: 186))
            p.addCurve(to: CGPoint(x: mx(s, 42), y: 134), control1: CGPoint(x: mx(s, 42), y: 160), control2: CGPoint(x: mx(s, 40), y: 147))
            p.closeSubpath()
            return p
        }
        list += leftRight(.forearms) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 51), y: 186))
            p.addCurve(to: CGPoint(x: mx(s, 72), y: 201), control1: CGPoint(x: mx(s, 58), y: 184), control2: CGPoint(x: mx(s, 67), y: 189))
            p.addCurve(to: CGPoint(x: mx(s, 81), y: 242), control1: CGPoint(x: mx(s, 77), y: 216), control2: CGPoint(x: mx(s, 80), y: 230))
            p.addLine(to: CGPoint(x: mx(s, 72), y: 241))
            p.addCurve(to: CGPoint(x: mx(s, 51), y: 186), control1: CGPoint(x: mx(s, 65), y: 227), control2: CGPoint(x: mx(s, 57), y: 212))
            p.closeSubpath()
            return p
        }
        list += leftRight(.glutes) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 2.2), y: 210))
            p.addCurve(to: CGPoint(x: mx(s, 33), y: 210), control1: CGPoint(x: mx(s, 13), y: 205), control2: CGPoint(x: mx(s, 26), y: 202))
            p.addCurve(to: CGPoint(x: mx(s, 33), y: 255), control1: CGPoint(x: mx(s, 41), y: 224), control2: CGPoint(x: mx(s, 41), y: 244))
            p.addCurve(to: CGPoint(x: mx(s, 2.2), y: 248), control1: CGPoint(x: mx(s, 22), y: 261), control2: CGPoint(x: mx(s, 10), y: 259))
            p.closeSubpath()
            return p
        }
        list += leftRight(.hamstrings) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 21), y: 258))
            p.addCurve(to: CGPoint(x: mx(s, 41), y: 259), control1: CGPoint(x: mx(s, 29), y: 255), control2: CGPoint(x: mx(s, 37), y: 252))
            p.addCurve(to: CGPoint(x: mx(s, 33), y: 328), control1: CGPoint(x: mx(s, 43), y: 282), control2: CGPoint(x: mx(s, 40), y: 308))
            p.addCurve(to: CGPoint(x: mx(s, 21), y: 321), control1: CGPoint(x: mx(s, 27), y: 329), control2: CGPoint(x: mx(s, 23), y: 327))
            p.addCurve(to: CGPoint(x: mx(s, 21), y: 258), control1: CGPoint(x: mx(s, 20), y: 298), control2: CGPoint(x: mx(s, 20), y: 278))
            p.closeSubpath()
            return p
        }
        list += leftRight(.hamstrings) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 4), y: 252))
            p.addCurve(to: CGPoint(x: mx(s, 20), y: 259), control1: CGPoint(x: mx(s, 11), y: 257), control2: CGPoint(x: mx(s, 17), y: 259))
            p.addCurve(to: CGPoint(x: mx(s, 18), y: 324), control1: CGPoint(x: mx(s, 20), y: 280), control2: CGPoint(x: mx(s, 20), y: 302))
            p.addCurve(to: CGPoint(x: mx(s, 6), y: 292), control1: CGPoint(x: mx(s, 12), y: 324), control2: CGPoint(x: mx(s, 8), y: 312))
            p.addCurve(to: CGPoint(x: mx(s, 4), y: 252), control1: CGPoint(x: mx(s, 4), y: 276), control2: CGPoint(x: mx(s, 3), y: 262))
            p.closeSubpath()
            return p
        }
        list += leftRight(.calves) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 25), y: 342))
            p.addCurve(to: CGPoint(x: mx(s, 41), y: 362), control1: CGPoint(x: mx(s, 32), y: 343), control2: CGPoint(x: mx(s, 39), y: 348))
            p.addCurve(to: CGPoint(x: mx(s, 34), y: 408), control1: CGPoint(x: mx(s, 42), y: 379), control2: CGPoint(x: mx(s, 37), y: 395))
            p.addLine(to: CGPoint(x: mx(s, 26), y: 408))
            p.addLine(to: CGPoint(x: mx(s, 25), y: 342))
            p.closeSubpath()
            return p
        }
        list += leftRight(.calves) { s in
            var p = Path()
            p.move(to: CGPoint(x: mx(s, 15), y: 344))
            p.addLine(to: CGPoint(x: mx(s, 24), y: 342))
            p.addLine(to: CGPoint(x: mx(s, 25), y: 408))
            p.addLine(to: CGPoint(x: mx(s, 20), y: 408))
            p.addCurve(to: CGPoint(x: mx(s, 15), y: 344), control1: CGPoint(x: mx(s, 15), y: 392), control2: CGPoint(x: mx(s, 12), y: 373))
            p.closeSubpath()
            return p
        }
        list += handsAndFeet()
        return list
    }

    private func hitTest(vx: CGFloat, vy: CGFloat, isFront: Bool) -> MuscleGroup? {
        let dx = abs(vx - midX)
        if (76...136).contains(vy) && (33...64).contains(dx) { return .shoulders }
        if !isFront && (76...120).contains(vy) && dx <= 36 { return .back }
        if (132...192).contains(vy) && (40...68).contains(dx) { return isFront ? .biceps : .triceps }
        if (186...246).contains(vy) && (50...85).contains(dx) { return .forearms }
        if (92...145).contains(vy) && dx <= 36 { return isFront ? .chest : .back }
        if (143...208).contains(vy) && dx <= 36 { return isFront ? .core : .back }
        if (204...258).contains(vy) && dx <= 42 { return isFront ? .core : .glutes }
        if (226...332).contains(vy) && (2...48).contains(dx) { return isFront ? .quads : .hamstrings }
        if !isFront && (340...412).contains(vy) && (10...45).contains(dx) { return .calves }
        return nil
    }
}
