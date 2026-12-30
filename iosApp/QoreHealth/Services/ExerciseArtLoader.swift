import SwiftUI

struct LoadedExerciseArt: @unchecked Sendable {
    let frames: [Path]
    let bounds: CGRect
}

/// Loads and caches the 473 CC BY-SA 4.0 monochrome vector exercise animations
/// bundled offline inside Resources/exercise_art/, parsed directly to SwiftUI Path.
final class ExerciseArtLoader {
    static let shared = ExerciseArtLoader()

    private var nameToSlug: [String: String] = [:]
    private var cache: [String: LoadedExerciseArt] = [:]
    private let lock = NSLock()
    private var mapLoaded = false

    private init() {}

    private func ensureMapLoaded() {
        lock.lock()
        defer { lock.unlock() }
        guard !mapLoaded else { return }
        mapLoaded = true
        guard let url = Bundle.main.url(forResource: "exercise_art_map", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let dict = try? JSONDecoder().decode([String: String].self, from: data) else {
            return
        }
        nameToSlug = dict
    }

    private func normalizedKey(_ name: String) -> String {
        let lower = name.lowercased()
        let cleaned = lower.unicodeScalars.map { CharacterSet.alphanumerics.contains($0) ? Character($0) : " " }
        return String(cleaned).split(separator: " ").joined(separator: " ")
    }

    func slug(for exerciseName: String) -> String? {
        ensureMapLoaded()
        let key = normalizedKey(exerciseName)
        if let exact = nameToSlug[key] { return exact }
        // Safe numeric/prefix fallback (e.g. "3 4 sit up" -> "sit up")
        let tokens = key.split(separator: " ").map(String.init)
        if tokens.count >= 3, tokens[0].allSatisfy(\.isNumber), tokens[1].allSatisfy(\.isNumber) {
            let trimmed = tokens.dropFirst(2).joined(separator: " ")
            if let s = nameToSlug[trimmed] { return s }
        }
        return nil
    }

    func cachedArt(for exerciseName: String) -> LoadedExerciseArt? {
        guard let s = slug(for: exerciseName) else { return nil }
        lock.lock()
        defer { lock.unlock() }
        return cache[s]
    }

    func loadArt(for exerciseName: String) async -> LoadedExerciseArt? {
        guard let s = slug(for: exerciseName) else { return nil }
        if let existing = cachedArt(for: exerciseName) { return existing }

        return await Task.detached(priority: .userInitiated) {
            let url = Bundle.main.url(forResource: s, withExtension: "txt", subdirectory: "exercise_art")
                ?? Bundle.main.url(forResource: s, withExtension: "txt")
            guard let url, let content = try? String(contentsOf: url, encoding: .utf8) else { return nil }
            let lines = content.split(whereSeparator: \.isNewline)
                .map { $0.trimmingCharacters(in: .whitespaces) }
                .filter { !$0.isEmpty }
            let frames = lines.compactMap { SVGPathParser.parse($0) }.filter { !$0.isEmpty }
            guard !frames.isEmpty else { return nil }

            var union = frames[0].boundingRect
            for f in frames.dropFirst() {
                union = union.union(f.boundingRect)
            }
            guard union.width > 0, union.height > 0 else { return nil }
            let art = LoadedExerciseArt(frames: frames, bounds: union)
            self.lock.withLock {
                self.cache[s] = art
            }
            return art
        }.value
    }
}

/// Lightweight SVG path data parser covering M/m, L/l, H/h, V/v, C/c, S/s, Q/q, T/t, Z/z.
enum SVGPathParser {
    static func parse(_ d: String) -> Path? {
        var path = Path()
        let chars = Array(d.utf8)
        let n = chars.count
        var i = 0

        var cur = CGPoint.zero
        var start = CGPoint.zero
        var lastCtrl: CGPoint?
        var lastCmd: UInt8 = 0

        func skipSeparators() {
            while i < n {
                let c = chars[i]
                if c == 32 || c == 9 || c == 10 || c == 13 || c == 44 { i += 1 } else { break }
            }
        }

        func readNumber() -> CGFloat? {
            skipSeparators()
            guard i < n else { return nil }
            let begin = i
            if chars[i] == 45 || chars[i] == 43 { i += 1 }
            var sawDigit = false
            while i < n && chars[i] >= 48 && chars[i] <= 57 { sawDigit = true; i += 1 }
            if i < n && chars[i] == 46 {
                i += 1
                while i < n && chars[i] >= 48 && chars[i] <= 57 { sawDigit = true; i += 1 }
            }
            if !sawDigit { i = begin; return nil }
            if i < n && (chars[i] == 101 || chars[i] == 69) {
                i += 1
                if i < n && (chars[i] == 45 || chars[i] == 43) { i += 1 }
                while i < n && chars[i] >= 48 && chars[i] <= 57 { i += 1 }
            }
            guard let s = String(bytes: chars[begin..<i], encoding: .ascii), let v = Double(s) else { return nil }
            return CGFloat(v)
        }

        func isCommand(_ byte: UInt8) -> Bool {
            (byte >= 65 && byte <= 90) || (byte >= 97 && byte <= 122)
        }

        var cmd: UInt8 = 0
        while i < n {
            skipSeparators()
            guard i < n else { break }
            if isCommand(chars[i]) {
                cmd = chars[i]
                i += 1
            } else if cmd == 0 {
                return nil
            }

            switch cmd {
            case 77, 109: // M, m
                guard let x = readNumber(), let y = readNumber() else { return path }
                let pt = (cmd == 109) ? CGPoint(x: cur.x + x, y: cur.y + y) : CGPoint(x: x, y: y)
                path.move(to: pt)
                cur = pt; start = pt; lastCtrl = nil; lastCmd = cmd
                cmd = (cmd == 109) ? 108 : 76 // Subsequent pairs are lineto
            case 76, 108: // L, l
                guard let x = readNumber(), let y = readNumber() else { return path }
                let pt = (cmd == 108) ? CGPoint(x: cur.x + x, y: cur.y + y) : CGPoint(x: x, y: y)
                path.addLine(to: pt)
                cur = pt; lastCtrl = nil; lastCmd = cmd
            case 72, 104: // H, h
                guard let x = readNumber() else { return path }
                let pt = CGPoint(x: (cmd == 104) ? cur.x + x : x, y: cur.y)
                path.addLine(to: pt)
                cur = pt; lastCtrl = nil; lastCmd = cmd
            case 86, 118: // V, v
                guard let y = readNumber() else { return path }
                let pt = CGPoint(x: cur.x, y: (cmd == 118) ? cur.y + y : y)
                path.addLine(to: pt)
                cur = pt; lastCtrl = nil; lastCmd = cmd
            case 67, 99: // C, c
                guard let x1 = readNumber(), let y1 = readNumber(),
                      let x2 = readNumber(), let y2 = readNumber(),
                      let x = readNumber(), let y = readNumber() else { return path }
                let rel = (cmd == 99)
                let c1 = rel ? CGPoint(x: cur.x + x1, y: cur.y + y1) : CGPoint(x: x1, y: y1)
                let c2 = rel ? CGPoint(x: cur.x + x2, y: cur.y + y2) : CGPoint(x: x2, y: y2)
                let end = rel ? CGPoint(x: cur.x + x, y: cur.y + y) : CGPoint(x: x, y: y)
                path.addCurve(to: end, control1: c1, control2: c2)
                cur = end; lastCtrl = c2; lastCmd = cmd
            case 83, 115: // S, s
                guard let x2 = readNumber(), let y2 = readNumber(),
                      let x = readNumber(), let y = readNumber() else { return path }
                let rel = (cmd == 115)
                let c1: CGPoint = ([67, 99, 83, 115].contains(lastCmd) ? lastCtrl : nil).map {
                    CGPoint(x: 2 * cur.x - $0.x, y: 2 * cur.y - $0.y)
                } ?? cur
                let c2 = rel ? CGPoint(x: cur.x + x2, y: cur.y + y2) : CGPoint(x: x2, y: y2)
                let end = rel ? CGPoint(x: cur.x + x, y: cur.y + y) : CGPoint(x: x, y: y)
                path.addCurve(to: end, control1: c1, control2: c2)
                cur = end; lastCtrl = c2; lastCmd = cmd
            case 81, 113: // Q, q
                guard let x1 = readNumber(), let y1 = readNumber(),
                      let x = readNumber(), let y = readNumber() else { return path }
                let rel = (cmd == 113)
                let c1 = rel ? CGPoint(x: cur.x + x1, y: cur.y + y1) : CGPoint(x: x1, y: y1)
                let end = rel ? CGPoint(x: cur.x + x, y: cur.y + y) : CGPoint(x: x, y: y)
                path.addQuadCurve(to: end, control: c1)
                cur = end; lastCtrl = c1; lastCmd = cmd
            case 84, 116: // T, t
                guard let x = readNumber(), let y = readNumber() else { return path }
                let c1: CGPoint = ([81, 113, 84, 116].contains(lastCmd) ? lastCtrl : nil).map {
                    CGPoint(x: 2 * cur.x - $0.x, y: 2 * cur.y - $0.y)
                } ?? cur
                let end = (cmd == 116) ? CGPoint(x: cur.x + x, y: cur.y + y) : CGPoint(x: x, y: y)
                path.addQuadCurve(to: end, control: c1)
                cur = end; lastCtrl = c1; lastCmd = cmd
            case 65, 97: // A, a (SVG elliptical arc -> cubic bezier approximation)
                guard let rawRx = readNumber(), let rawRy = readNumber(),
                      let xRotDeg = readNumber(),
                      let largeArcFlag = readNumber(),
                      let sweepFlag = readNumber(),
                      let x = readNumber(), let y = readNumber() else { return path }
                let end = (cmd == 97) ? CGPoint(x: cur.x + x, y: cur.y + y) : CGPoint(x: x, y: y)
                addSvgArc(to: &path, from: cur, to: end, rx: rawRx, ry: rawRy, xAxisRotationDeg: xRotDeg, largeArc: largeArcFlag != 0, sweep: sweepFlag != 0)
                cur = end; lastCtrl = nil; lastCmd = cmd
            case 90, 122: // Z, z
                path.closeSubpath()
                cur = start; lastCtrl = nil; lastCmd = cmd
                cmd = 0
            default:
                i += 1
            }
        }
        return path
    }

    private static func addSvgArc(
        to path: inout Path,
        from p0: CGPoint,
        to p1: CGPoint,
        rx rawRx: CGFloat,
        ry rawRy: CGFloat,
        xAxisRotationDeg: CGFloat,
        largeArc: Bool,
        sweep: Bool
    ) {
        if p0 == p1 { return }
        var rx = abs(rawRx), ry = abs(rawRy)
        guard rx > 1e-6 && ry > 1e-6 else {
            path.addLine(to: p1)
            return
        }
        let phi = xAxisRotationDeg * .pi / 180.0
        let cosPhi = cos(phi), sinPhi = sin(phi)
        let dx2 = (p0.x - p1.x) / 2.0, dy2 = (p0.y - p1.y) / 2.0
        let x1p = cosPhi * dx2 + sinPhi * dy2
        let y1p = -sinPhi * dx2 + cosPhi * dy2
        let lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry)
        if lambda > 1.0 {
            let s = sqrt(lambda)
            rx *= s; ry *= s
        }
        let rx2 = rx * rx, ry2 = ry * ry
        let x1p2 = x1p * x1p, y1p2 = y1p * y1p
        let num = max(0, rx2 * ry2 - rx2 * y1p2 - ry2 * x1p2)
        let den = max(1e-9, rx2 * y1p2 + ry2 * x1p2)
        let coef = (largeArc == sweep ? -1.0 : 1.0) * sqrt(num / den)
        let cxp = coef * (rx * y1p / ry)
        let cyp = coef * (-ry * x1p / rx)
        let cx = cosPhi * cxp - sinPhi * cyp + (p0.x + p1.x) / 2.0
        let cy = sinPhi * cxp + cosPhi * cyp + (p0.y + p1.y) / 2.0

        func vecAngle(_ ux: CGFloat, _ uy: CGFloat, _ vx: CGFloat, _ vy: CGFloat) -> CGFloat {
            let dot = ux * vx + uy * vy
            let mag = max(1e-9, sqrt(ux * ux + uy * uy) * sqrt(vx * vx + vy * vy))
            let a = acos(max(-1.0, min(1.0, dot / mag)))
            return (ux * vy - uy * vx < 0) ? -a : a
        }

        let startAngle = vecAngle(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry)
        var deltaAngle = vecAngle((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry)
        if !sweep && deltaAngle > 0 { deltaAngle -= 2.0 * .pi }
        else if sweep && deltaAngle < 0 { deltaAngle += 2.0 * .pi }

        let segments = max(1, Int(ceil(abs(deltaAngle) / (.pi / 2.0))))
        let step = deltaAngle / CGFloat(segments)
        let alpha = (4.0 / 3.0) * tan(step / 4.0)

        for seg in 0..<segments {
            let t1 = startAngle + CGFloat(seg) * step
            let t2 = t1 + step
            let cos1 = cos(t1), sin1 = sin(t1)
            let cos2 = cos(t2), sin2 = sin(t2)
            let e1x = rx * cos1, e1y = ry * sin1
            let e2x = rx * cos2, e2y = ry * sin2
            let d1x = -rx * sin1, d1y = ry * cos1
            let d2x = -rx * sin2, d2y = ry * cos2
            func toWorld(_ lx: CGFloat, _ ly: CGFloat) -> CGPoint {
                CGPoint(x: cosPhi * lx - sinPhi * ly + cx, y: sinPhi * lx + cosPhi * ly + cy)
            }
            let c1 = toWorld(e1x + alpha * d1x, e1y + alpha * d1y)
            let c2 = toWorld(e2x - alpha * d2x, e2y - alpha * d2y)
            let end = toWorld(e2x, e2y)
            path.addCurve(to: end, control1: c1, control2: c2)
        }
    }
}
