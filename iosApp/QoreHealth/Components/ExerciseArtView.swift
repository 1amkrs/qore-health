import SwiftUI

struct ExerciseArtView: View {
    let exerciseName: String
    var equipment: EquipmentType = .dumbbell
    var tint: Color = QoreColors.strength
    var animate: Bool = true
    var cornerRadius: CGFloat = 14

    @State private var art: LoadedExerciseArt?
    @State private var frameIndex: Int = 0

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                .fill(Color(.tertiarySystemFill))

            if let art, !art.frames.isEmpty {
                Canvas { context, size in
                    let active = art.frames[animate ? frameIndex % art.frames.count : 0]
                    let b = art.bounds
                    let bw = max(1, b.width)
                    let bh = max(1, b.height)
                    let pad: CGFloat = 8
                    let s = min((size.width - pad * 2) / bw, (size.height - pad * 2) / bh)
                    let dx = (size.width - bw * s) / 2 - b.minX * s
                    let dy = (size.height - bh * s) / 2 - b.minY * s
                    context.translateBy(x: dx, y: dy)
                    context.scaleBy(x: s, y: s)
                    context.fill(active, with: .color(tint), style: FillStyle(eoFill: true))
                }
            } else {
                GeometryReader { geo in
                    let iconSize = max(18, min(geo.size.width, geo.size.height) * 0.34)
                    Image(systemName: equipment.sfSymbol)
                        .font(.system(size: iconSize, weight: .semibold))
                        .foregroundStyle(tint.opacity(0.75))
                        .frame(width: geo.size.width, height: geo.size.height)
                }
            }
        }
        .task(id: exerciseName) {
            if let cached = ExerciseArtLoader.shared.cachedArt(for: exerciseName) {
                art = cached
            } else {
                art = await ExerciseArtLoader.shared.loadArt(for: exerciseName)
            }
            guard animate, let count = art?.frames.count, count >= 2 else { return }
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 750_000_000)
                frameIndex = (frameIndex + 1) % count
            }
        }
    }
}
