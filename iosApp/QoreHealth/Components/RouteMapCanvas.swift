import SwiftUI

/// Pure SwiftUI privacy-first GPS route polyline preview (zero map SDKs or external tile requests).
struct RouteMapCanvas: View {
    let points: [RoutePoint]
    var strokeColor: Color = QoreColors.distance

    var body: some View {
        Canvas { context, size in
            guard points.count >= 2 else { return }
            let lats = points.map(\.latitude)
            let lons = points.map(\.longitude)
            guard let minLat = lats.min(), let maxLat = lats.max(),
                  let minLon = lons.min(), let maxLon = lons.max() else { return }

            let pad: CGFloat = 18
            let spanLat = max(0.0001, maxLat - minLat)
            let spanLon = max(0.0001, maxLon - minLon)
            let drawW = size.width - pad * 2
            let drawH = size.height - pad * 2
            let scale = min(drawW / spanLon, drawH / spanLat)
            let offsetX = (size.width - spanLon * scale) / 2
            let offsetY = (size.height - spanLat * scale) / 2

            func map(_ pt: RoutePoint) -> CGPoint {
                let x = offsetX + (pt.longitude - minLon) * scale
                let y = offsetY + (maxLat - pt.latitude) * scale
                return CGPoint(x: x, y: y)
            }

            var path = Path()
            path.move(to: map(points[0]))
            for p in points.dropFirst() {
                path.addLine(to: map(p))
            }
            context.stroke(path, with: .color(strokeColor), style: StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))

            // Start (green) & End (red) pins
            let start = map(points.first!)
            let end = map(points.last!)
            context.fill(Path(ellipseIn: CGRect(x: start.x - 5, y: start.y - 5, width: 10, height: 10)), with: .color(.green))
            context.fill(Path(ellipseIn: CGRect(x: end.x - 5, y: end.y - 5, width: 10, height: 10)), with: .color(.red))
        }
        .background(Color(.tertiarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}
