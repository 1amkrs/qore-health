import SceneKit
import SwiftUI
import UIKit

/// Real 3D PBR metallic achievement medal powered by SceneKit.
/// - `interactive: true` renders a live 60fps extruded coin with procedural studio
///   environment reflections, tangent-space embossed front & engraved back faces,
///   360° inertial spin, vertical tilt, double-tap flip, and gentle idle rotation.
/// - `interactive: false` renders a lightweight hyper-metallic multi-layered thumbnail
///   tuned for smooth 120fps scrolling inside grids.
struct Medal3DView: View {
    @Environment(\.colorScheme) private var colorScheme
    let badge: AwardBadge
    var size: CGFloat = 132
    var interactive: Bool = false

    var body: some View {
        if interactive {
            let bg: UIColor = colorScheme == .dark ? .black : .systemGroupedBackground
            MedalSceneKitView(badge: badge, backgroundColor: bg)
                .frame(width: size, height: size)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("\(badge.title) 3D medal, \(badge.unlocked ? "unlocked" : "locked")")
                .accessibilityHint("Drag to spin 360 degrees, double-tap to flip between front and back")
        } else {
            MedalMetallicThumbnail(badge: badge, size: size)
        }
    }
}

// MARK: - Shared Metallic Palette & Artwork Helpers

private struct MetalFinish {
    let rimLight: UIColor
    let rimBase: UIColor
    let rimDeep: UIColor
    let faceLight: UIColor
    let faceDark: UIColor
    let accent: UIColor
    let metalness: CGFloat
    let rimRoughness: CGFloat
    let symbolName: String
    let categoryLabel: String

    static func forBadge(_ badge: AwardBadge) -> MetalFinish {
        guard badge.unlocked else {
            return MetalFinish(
                rimLight: UIColor(red: 0.66, green: 0.68, blue: 0.72, alpha: 1),
                rimBase: UIColor(red: 0.36, green: 0.38, blue: 0.42, alpha: 1),
                rimDeep: UIColor(red: 0.16, green: 0.17, blue: 0.20, alpha: 1),
                faceLight: UIColor(red: 0.40, green: 0.42, blue: 0.46, alpha: 1),
                faceDark: UIColor(red: 0.19, green: 0.20, blue: 0.23, alpha: 1),
                accent: UIColor(red: 0.72, green: 0.74, blue: 0.78, alpha: 1),
                metalness: 0.80,
                rimRoughness: 0.34,
                symbolName: "lock.fill",
                categoryLabel: badge.category.rawValue.uppercased()
            )
        }
        switch badge.category {
        case .sessions: // 24K Polished Gold
            return MetalFinish(
                rimLight: UIColor(red: 1.00, green: 0.92, blue: 0.60, alpha: 1),
                rimBase: UIColor(red: 0.88, green: 0.67, blue: 0.20, alpha: 1),
                rimDeep: UIColor(red: 0.48, green: 0.30, blue: 0.05, alpha: 1),
                faceLight: UIColor(red: 0.98, green: 0.84, blue: 0.38, alpha: 1),
                faceDark: UIColor(red: 0.62, green: 0.41, blue: 0.08, alpha: 1),
                accent: UIColor(red: 1.00, green: 0.95, blue: 0.72, alpha: 1),
                metalness: 0.96,
                rimRoughness: 0.14,
                symbolName: "figure.strengthtraining.traditional",
                categoryLabel: "SESSIONS"
            )
        case .volume: // Cobalt Anodized Titanium
            return MetalFinish(
                rimLight: UIColor(red: 0.78, green: 0.88, blue: 1.00, alpha: 1),
                rimBase: UIColor(red: 0.34, green: 0.56, blue: 0.96, alpha: 1),
                rimDeep: UIColor(red: 0.12, green: 0.22, blue: 0.58, alpha: 1),
                faceLight: UIColor(red: 0.50, green: 0.70, blue: 1.00, alpha: 1),
                faceDark: UIColor(red: 0.16, green: 0.30, blue: 0.68, alpha: 1),
                accent: UIColor(red: 0.88, green: 0.94, blue: 1.00, alpha: 1),
                metalness: 0.94,
                rimRoughness: 0.15,
                symbolName: "dumbbell.fill",
                categoryLabel: "VOLUME"
            )
        case .consistency: // Brushed Lime-Emerald Titanium
            return MetalFinish(
                rimLight: UIColor(red: 0.87, green: 0.99, blue: 0.63, alpha: 1), // #DFFCA1
                rimBase: UIColor(red: 0.28, green: 0.82, blue: 0.50, alpha: 1),
                rimDeep: UIColor(red: 0.06, green: 0.36, blue: 0.22, alpha: 1),
                faceLight: UIColor(red: 0.58, green: 0.94, blue: 0.62, alpha: 1),
                faceDark: UIColor(red: 0.10, green: 0.48, blue: 0.30, alpha: 1),
                accent: UIColor(red: 0.92, green: 1.00, blue: 0.76, alpha: 1),
                metalness: 0.93,
                rimRoughness: 0.16,
                symbolName: "flame.fill",
                categoryLabel: "STREAK"
            )
        case .records: // Rose Gold / Ruby Chrome
            return MetalFinish(
                rimLight: UIColor(red: 1.00, green: 0.80, blue: 0.74, alpha: 1),
                rimBase: UIColor(red: 0.92, green: 0.36, blue: 0.44, alpha: 1),
                rimDeep: UIColor(red: 0.48, green: 0.08, blue: 0.18, alpha: 1),
                faceLight: UIColor(red: 1.00, green: 0.54, blue: 0.58, alpha: 1),
                faceDark: UIColor(red: 0.58, green: 0.12, blue: 0.22, alpha: 1),
                accent: UIColor(red: 1.00, green: 0.88, blue: 0.84, alpha: 1),
                metalness: 0.95,
                rimRoughness: 0.14,
                symbolName: "trophy.fill",
                categoryLabel: "RECORD"
            )
        case .explore: // Amethyst Platinum Chrome
            return MetalFinish(
                rimLight: UIColor(red: 0.90, green: 0.84, blue: 1.00, alpha: 1),
                rimBase: UIColor(red: 0.62, green: 0.44, blue: 0.96, alpha: 1),
                rimDeep: UIColor(red: 0.26, green: 0.12, blue: 0.56, alpha: 1),
                faceLight: UIColor(red: 0.76, green: 0.60, blue: 1.00, alpha: 1),
                faceDark: UIColor(red: 0.34, green: 0.18, blue: 0.64, alpha: 1),
                accent: UIColor(red: 0.95, green: 0.91, blue: 1.00, alpha: 1),
                metalness: 0.94,
                rimRoughness: 0.15,
                symbolName: "sparkles",
                categoryLabel: "EXPLORE"
            )
        }
    }
}

// MARK: - Hyper-Metallic Fast Thumbnail (Grid)

private struct MedalMetallicThumbnail: View {
    let badge: AwardBadge
    let size: CGFloat

    var body: some View {
        let f = MetalFinish.forBadge(badge)
        let light = Color(f.rimLight)
        let base = Color(f.rimBase)
        let deep = Color(f.rimDeep)
        let faceL = Color(f.faceLight)
        let faceD = Color(f.faceDark)

        ZStack {
            // Extruded beveled rim depth
            ScallopShape(lobes: 16, depth: 0.036)
                .fill(
                    LinearGradient(colors: [base, deep], startPoint: .top, endPoint: .bottom)
                )
                .frame(width: size, height: size)
                .offset(y: size * 0.045)

            // Outer milled scalloped rim with metallic conic sheen
            ScallopShape(lobes: 16, depth: 0.036)
                .fill(
                    AngularGradient(
                        colors: [light, base, deep, light, base, deep, light],
                        center: .center,
                        startAngle: .degrees(-40),
                        endAngle: .degrees(320)
                    )
                )
                .frame(width: size, height: size)
                .overlay(
                    ScallopShape(lobes: 16, depth: 0.036)
                        .stroke(
                            LinearGradient(colors: [.white.opacity(0.75), .clear, .black.opacity(0.35)], startPoint: .topLeading, endPoint: .bottomTrailing),
                            lineWidth: max(1, size * 0.018)
                        )
                )

            // Recessed satin-brushed inner face
            Circle()
                .fill(
                    RadialGradient(
                        colors: [faceL, faceD],
                        center: UnitPoint(x: 0.34, y: 0.28),
                        startRadius: size * 0.04,
                        endRadius: size * 0.44
                    )
                )
                .frame(width: size * 0.78, height: size * 0.78)
                .overlay(
                    Circle()
                        .stroke(
                            AngularGradient(
                                colors: [.white.opacity(0.65), deep.opacity(0.6), .white.opacity(0.45), deep.opacity(0.55), .white.opacity(0.65)],
                                center: .center
                            ),
                            lineWidth: max(1, size * 0.025)
                        )
                )

            // Embossed metallic center icon
            Image(systemName: f.symbolName)
                .font(.system(size: size * 0.31, weight: .bold))
                .foregroundStyle(
                    LinearGradient(
                        colors: [Color.white, Color(f.accent), base],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
                .shadow(color: .black.opacity(0.42), radius: 2, y: 1.5)

            // Diagonal specular reflection glint
            Circle()
                .fill(
                    LinearGradient(
                        colors: [.white.opacity(0.38), .white.opacity(0.06), .clear, .clear],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
                .frame(width: size * 0.80, height: size * 0.80)
                .mask(
                    Capsule()
                        .frame(width: size * 0.32, height: size * 1.15)
                        .rotationEffect(.degrees(28))
                        .offset(x: -size * 0.14)
                )
        }
        .shadow(color: deep.opacity(badge.unlocked ? 0.50 : 0.22), radius: 8, y: 5)
    }
}

// MARK: - Live 60fps SceneKit 3D PBR Metallic Medal

private struct MedalSceneKitView: UIViewRepresentable {
    let badge: AwardBadge
    let backgroundColor: UIColor

    func makeCoordinator() -> Coordinator {
        Coordinator(badge: badge, backgroundColor: backgroundColor)
    }

    func makeUIView(context: Context) -> SCNView {
        #if targetEnvironment(simulator)
        let scnView = SCNView(frame: CGRect(x: 0, y: 0, width: 240, height: 240), options: [
            SCNView.Option.preferredRenderingAPI.rawValue: SCNRenderingAPI.metal.rawValue
        ])
        scnView.antialiasingMode = .none
        #else
        let scnView = SCNView(frame: .zero)
        scnView.antialiasingMode = .multisampling4X
        #endif
        scnView.backgroundColor = backgroundColor
        scnView.isOpaque = true
        scnView.preferredFramesPerSecond = 60
        scnView.rendersContinuously = true
        scnView.autoenablesDefaultLighting = false
        scnView.scene = context.coordinator.scene
        scnView.pointOfView = context.coordinator.cameraNode
        scnView.delegate = context.coordinator
        scnView.play(nil)

        let pan = UIPanGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.handlePan(_:)))
        scnView.addGestureRecognizer(pan)

        let doubleTap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.handleDoubleTap))
        doubleTap.numberOfTapsRequired = 2
        scnView.addGestureRecognizer(doubleTap)

        return scnView
    }

    func updateUIView(_ uiView: SCNView, context: Context) {
        uiView.backgroundColor = backgroundColor
        context.coordinator.scene.background.contents = backgroundColor
        if context.coordinator.badge.id != badge.id ||
            context.coordinator.badge.unlocked != badge.unlocked ||
            context.coordinator.badge.current != badge.current {
            context.coordinator.rebuild(badge: badge)
        }
    }

    static func dismantleUIView(_ uiView: SCNView, coordinator: Coordinator) {
        uiView.delegate = nil
    }

    final class Coordinator: NSObject, SCNSceneRendererDelegate {
        var badge: AwardBadge
        let scene = SCNScene()
        let cameraNode = SCNNode()
        private let medalPivot = SCNNode()

        private var yaw: Float = -0.28
        private var pitch: Float = 0.08
        private var velocityY: Float = 0
        private var isDragging = false
        private var lastInteractionTime: TimeInterval = 0
        private var lastFrameTime: TimeInterval = 0
        private var flipTargetYaw: Float?

        // Shared procedural studio softbox lighting environment for liquid-metal PBR reflections.
        private static let sharedEnvImage: UIImage = MedalProceduralTextures.makeStudioEnvironment()

        init(badge: AwardBadge, backgroundColor: UIColor) {
            self.badge = badge
            super.init()
            setupScene(backgroundColor: backgroundColor)
            buildMedalGeometry(for: badge)
            medalPivot.eulerAngles = SCNVector3(pitch, yaw, 0)
        }

        func rebuild(badge: AwardBadge) {
            self.badge = badge
            medalPivot.childNodes.forEach { $0.removeFromParentNode() }
            buildMedalGeometry(for: badge)
        }

        private func setupScene(backgroundColor: UIColor) {
            scene.background.contents = backgroundColor
            scene.lightingEnvironment.contents = Self.sharedEnvImage
            scene.lightingEnvironment.intensity = 1.65

            // Camera
            cameraNode.camera = SCNCamera()
            cameraNode.camera?.fieldOfView = 34
            cameraNode.camera?.zNear = 0.1
            cameraNode.camera?.zFar = 20
            cameraNode.position = SCNVector3(0, 0, 4.35)
            scene.rootNode.addChildNode(cameraNode)

            // Key studio directional light (upper-left warm specular)
            let keyLight = SCNNode()
            keyLight.light = SCNLight()
            keyLight.light?.type = .directional
            keyLight.light?.intensity = 900
            keyLight.light?.color = UIColor(red: 1.0, green: 0.98, blue: 0.93, alpha: 1)
            keyLight.eulerAngles = SCNVector3(-0.55, 0.50, 0)
            scene.rootNode.addChildNode(keyLight)

            // Cool edge rim light (makes coin edges gleam while rotating)
            let rimLight = SCNNode()
            rimLight.light = SCNLight()
            rimLight.light?.type = .directional
            rimLight.light?.intensity = 700
            rimLight.light?.color = UIColor(red: 0.80, green: 0.90, blue: 1.0, alpha: 1)
            rimLight.eulerAngles = SCNVector3(0.4, -2.5, 0)
            scene.rootNode.addChildNode(rimLight)

            // Subtle lower fill light
            let fillLight = SCNNode()
            fillLight.light = SCNLight()
            fillLight.light?.type = .ambient
            fillLight.light?.intensity = 220
            fillLight.light?.color = UIColor.white
            scene.rootNode.addChildNode(fillLight)

            scene.rootNode.addChildNode(medalPivot)
        }

        private func buildMedalGeometry(for badge: AwardBadge) {
            let finish = MetalFinish.forBadge(badge)
            let depth: CGFloat = 0.22
            let chamfer: CGFloat = 0.048

            // 1. Extruded scalloped metallic coin body with beveled edges
            let coinPath = MedalProceduralTextures.makeScallopBezierPath(radius: 1.02, lobes: 24, depth: 0.022)
            let bodyShape = SCNShape(path: coinPath, extrusionDepth: depth)
            bodyShape.chamferRadius = chamfer
            bodyShape.chamferMode = .both
            bodyShape.chamferProfile = MedalProceduralTextures.makeBevelProfile()

            let rimMat = SCNMaterial()
            rimMat.lightingModel = .physicallyBased
            rimMat.diffuse.contents = finish.rimBase
            rimMat.metalness.contents = finish.metalness
            rimMat.roughness.contents = finish.rimRoughness
            rimMat.specular.contents = finish.rimLight
            rimMat.normal.contents = MedalProceduralTextures.makeBrushedRimNormalMap()
            rimMat.normal.intensity = 0.35

            // Subtle darker milled side band so edge depth pops
            let sideMat = SCNMaterial()
            sideMat.lightingModel = .physicallyBased
            sideMat.diffuse.contents = finish.rimBase
            sideMat.metalness.contents = finish.metalness
            sideMat.roughness.contents = max(0.18, finish.rimRoughness + 0.06)
            sideMat.normal.contents = MedalProceduralTextures.makeCoinReedNormalMap()
            sideMat.normal.intensity = 0.9

            bodyShape.materials = [rimMat, rimMat, sideMat, rimMat, rimMat]
            let bodyNode = SCNNode(geometry: bodyShape)
            medalPivot.addChildNode(bodyNode)

            // 2. Raised polished metallic bezel collar (front & back, flush on coin body)
            let bezelGeo = SCNTorus(ringRadius: 0.87, pipeRadius: 0.046)
            bezelGeo.ringSegmentCount = 96
            bezelGeo.pipeSegmentCount = 24
            let bezelMat = SCNMaterial()
            bezelMat.lightingModel = .physicallyBased
            bezelMat.diffuse.contents = finish.rimLight
            bezelMat.metalness.contents = 0.98
            bezelMat.roughness.contents = max(0.08, finish.rimRoughness - 0.05)
            bezelGeo.materials = [bezelMat]

            let faceZ = Float(depth / 2) + 0.004
            for sign: Float in [1, -1] {
                let collar = SCNNode(geometry: bezelGeo)
                collar.eulerAngles.x = .pi / 2
                collar.position = SCNVector3(0, 0, sign * Float(depth / 2))
                medalPivot.addChildNode(collar)
            }

            // 3. Front embossed PBR face (SCNPlane guarantees upright, un-rotated UVs!)
            let frontMaps = MedalProceduralTextures.makeFaceMaps(badge: badge, finish: finish, isBack: false)
            let frontPlane = SCNPlane(width: 1.72, height: 1.72)
            let frontMat = SCNMaterial()
            frontMat.lightingModel = .physicallyBased
            frontMat.diffuse.contents = frontMaps.diffuse
            frontMat.normal.contents = frontMaps.normal
            frontMat.normal.intensity = 1.15
            frontMat.roughness.contents = frontMaps.roughness
            frontMat.metalness.contents = finish.metalness
            frontMat.transparencyMode = .aOne
            frontMat.isDoubleSided = false
            frontPlane.materials = [frontMat]

            let frontNode = SCNNode(geometry: frontPlane)
            frontNode.position = SCNVector3(0, 0, faceZ)
            medalPivot.addChildNode(frontNode)

            // 4. Back engraved PBR face (rotated 180° around Y so text is upright & legible from behind!)
            let backMaps = MedalProceduralTextures.makeFaceMaps(badge: badge, finish: finish, isBack: true)
            let backPlane = SCNPlane(width: 1.72, height: 1.72)
            let backMat = SCNMaterial()
            backMat.lightingModel = .physicallyBased
            backMat.diffuse.contents = backMaps.diffuse
            backMat.normal.contents = backMaps.normal
            backMat.normal.intensity = 1.05
            backMat.roughness.contents = backMaps.roughness
            backMat.metalness.contents = finish.metalness
            backMat.transparencyMode = .aOne
            backMat.isDoubleSided = false
            backPlane.materials = [backMat]

            let backNode = SCNNode(geometry: backPlane)
            backNode.eulerAngles = SCNVector3(0, Float.pi, 0)
            backNode.position = SCNVector3(0, 0, -faceZ)
            medalPivot.addChildNode(backNode)
        }

        // MARK: - Touch Spin & Inertia Physics

        @objc func handlePan(_ gesture: UIPanGestureRecognizer) {
            guard let view = gesture.view else { return }
            let now = CACurrentMediaTime()
            switch gesture.state {
            case .began:
                isDragging = true
                flipTargetYaw = nil
                velocityY = 0
                lastInteractionTime = now
            case .changed:
                let delta = gesture.translation(in: view)
                gesture.setTranslation(.zero, in: view)
                yaw += Float(delta.x) * 0.014
                pitch = max(-0.68, min(0.68, pitch + Float(delta.y) * 0.011))
                lastInteractionTime = now
            case .ended, .cancelled:
                isDragging = false
                let v = gesture.velocity(in: view)
                velocityY = max(-18, min(18, Float(v.x) * 0.0085))
                lastInteractionTime = now
                if abs(velocityY) > 6.5 {
                    UIImpactFeedbackGenerator(style: .light).impactOccurred()
                }
            default:
                break
            }
        }

        @objc func handleDoubleTap() {
            let now = CACurrentMediaTime()
            lastInteractionTime = now
            velocityY = 0
            // Snap to nearest opposite face (front 0 or back π)
            let normalized = yaw.truncatingRemainder(dividingBy: 2 * .pi)
            let facingFront = cos(normalized) >= 0
            let currentTurns = (yaw / (2 * .pi)).rounded() * (2 * .pi)
            flipTargetYaw = currentTurns + (facingFront ? Float.pi : 0)
            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        }

        func renderer(_ renderer: SCNSceneRenderer, updateAtTime time: TimeInterval) {
            let dt: Float
            if lastFrameTime == 0 {
                dt = 1.0 / 60.0
            } else {
                dt = Float(min(0.05, max(0.001, time - lastFrameTime)))
            }
            lastFrameTime = time
            let now = CACurrentMediaTime()

            if !isDragging {
                if let target = flipTargetYaw {
                    let diff = target - yaw
                    if abs(diff) < 0.01 {
                        yaw = target
                        flipTargetYaw = nil
                    } else {
                        yaw += diff * min(1.0, dt * 8.5)
                    }
                    pitch += (0.06 - pitch) * min(1.0, dt * 5.0)
                } else if abs(velocityY) > 0.08 {
                    yaw += velocityY * dt
                    velocityY *= pow(0.955, dt * 60.0)
                    pitch += (0.06 - pitch) * min(1.0, dt * 2.5)
                } else {
                    velocityY = 0
                    // Smooth idle turntable rotation after user pauses for 2.2s
                    if now - lastInteractionTime > 2.2 || lastInteractionTime == 0 {
                        yaw += dt * 0.65
                        let targetPitch = Float(sin(time * 0.85)) * 0.14
                        pitch += (targetPitch - pitch) * min(1.0, dt * 2.2)
                    }
                }
            }

            medalPivot.eulerAngles = SCNVector3(pitch, yaw, 0)
        }
    }
}

// MARK: - Procedural Studio Environment & Tangent-Space PBR Texture Generator

private enum MedalProceduralTextures {
    struct FaceMaps {
        let diffuse: UIImage
        let normal: UIImage
        let roughness: UIImage
    }

    static func makeScallopBezierPath(radius: CGFloat, lobes: Int, depth: CGFloat) -> UIBezierPath {
        let path = UIBezierPath()
        let steps = lobes * 10
        for i in 0...steps {
            let angle = (Double(i) / Double(steps)) * 2 * .pi
            let r = radius * (1.0 - depth + depth * CGFloat(cos(Double(lobes) * angle)))
            let pt = CGPoint(x: r * CGFloat(cos(angle)), y: r * CGFloat(sin(angle)))
            if i == 0 { path.move(to: pt) } else { path.addLine(to: pt) }
        }
        path.close()
        return path
    }

    static func makeBevelProfile() -> UIBezierPath {
        let path = UIBezierPath()
        path.move(to: CGPoint(x: 0, y: 1))
        path.addCurve(to: CGPoint(x: 1, y: 0), controlPoint1: CGPoint(x: 0.45, y: 0.98), controlPoint2: CGPoint(x: 0.98, y: 0.45))
        return path
    }

    /// Generates an equirectangular studio softbox map so PBR metals catch bright crisp gleams.
    static func makeStudioEnvironment() -> UIImage {
        let w = 512, h = 256
        let renderer = UIGraphicsImageRenderer(size: CGSize(width: w, height: h))
        return renderer.image { ctx in
            let cg = ctx.cgContext
            // Rich dark studio gradient base
            let bgColors = [
                UIColor(white: 0.28, alpha: 1).cgColor,
                UIColor(white: 0.08, alpha: 1).cgColor,
                UIColor(white: 0.22, alpha: 1).cgColor,
                UIColor(white: 0.04, alpha: 1).cgColor
            ]
            if let grad = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: bgColors as CFArray, locations: [0, 0.35, 0.65, 1]) {
                cg.drawLinearGradient(grad, start: .zero, end: CGPoint(x: 0, y: h), options: [])
            }

            // Overhead warm softbox strip
            cg.setFillColor(UIColor(red: 1.0, green: 0.97, blue: 0.90, alpha: 1).cgColor)
            cg.fill(CGRect(x: 40, y: 18, width: 220, height: 42))

            // Side vertical rim light bars (dramatic gleaming reflection sweeps as coin spins!)
            cg.setFillColor(UIColor(red: 0.88, green: 0.94, blue: 1.0, alpha: 1).cgColor)
            cg.fill(CGRect(x: 310, y: 24, width: 46, height: 180))

            cg.setFillColor(UIColor(white: 0.96, alpha: 0.95).cgColor)
            cg.fill(CGRect(x: 110, y: 76, width: 28, height: 130))

            cg.setFillColor(UIColor(red: 1.0, green: 0.95, blue: 0.85, alpha: 0.85).cgColor)
            cg.fill(CGRect(x: 420, y: 60, width: 58, height: 96))

            // Subtle lower bounce strip
            cg.setFillColor(UIColor(white: 0.55, alpha: 0.65).cgColor)
            cg.fill(CGRect(x: 0, y: 214, width: w, height: 22))
        }
    }

    static func makeBrushedRimNormalMap() -> UIImage {
        let size = 128
        var height = [Float](repeating: 0.5, count: size * size)
        let center = Float(size) / 2
        for y in 0..<size {
            for x in 0..<size {
                let dx = Float(x) - center
                let dy = Float(y) - center
                let r = sqrt(dx * dx + dy * dy)
                height[y * size + x] = 0.5 + 0.08 * sin(r * 2.4)
            }
        }
        return heightToNormalImage(height, width: size, height: size, strength: 1.4)
    }

    static func makeCoinReedNormalMap() -> UIImage {
        let w = 256, h = 64
        var height = [Float](repeating: 0.5, count: w * h)
        for y in 0..<h {
            for x in 0..<w {
                height[y * w + x] = 0.5 + 0.45 * sin(Float(x) / Float(w) * 2.0 * .pi * 48.0)
            }
        }
        return heightToNormalImage(height, width: w, height: h, strength: 2.2)
    }

    static func makeFaceMaps(badge: AwardBadge, finish: MetalFinish, isBack: Bool) -> FaceMaps {
        let px = 384
        let size = CGSize(width: px, height: px)
        let center = CGPoint(x: px / 2, y: px / 2)

        // 1. Grayscale heightmap (brighter = raised embossed relief)
        let heightImg = UIGraphicsImageRenderer(size: size).image { ctx in
            let cg = ctx.cgContext
            cg.setFillColor(UIColor(white: 0.25, alpha: 1).cgColor)
            cg.fill(CGRect(origin: .zero, size: size))

            // Fine brushed concentric rings
            for r in stride(from: 24, to: 186, by: 4) {
                let lum: CGFloat = (r % 8 == 0) ? 0.30 : 0.23
                cg.setStrokeColor(UIColor(white: lum, alpha: 1).cgColor)
                cg.setLineWidth(1.5)
                cg.strokeEllipse(in: CGRect(x: center.x - CGFloat(r), y: center.y - CGFloat(r), width: CGFloat(r * 2), height: CGFloat(r * 2)))
            }

            // Outer raised decorative ring
            cg.setStrokeColor(UIColor(white: 0.92, alpha: 1).cgColor)
            cg.setLineWidth(10)
            cg.strokeEllipse(in: CGRect(x: 20, y: 20, width: px - 40, height: px - 40))

            // Subtle inner groove ring
            cg.setStrokeColor(UIColor(white: 0.78, alpha: 1).cgColor)
            cg.setLineWidth(3)
            cg.strokeEllipse(in: CGRect(x: 42, y: 42, width: px - 84, height: px - 84))

            if !isBack {
                // Radial tick marks around medal face
                cg.saveGState()
                cg.translateBy(x: center.x, y: center.y)
                cg.setStrokeColor(UIColor(white: 0.85, alpha: 1).cgColor)
                cg.setLineWidth(3)
                for i in 0..<24 {
                    cg.saveGState()
                    cg.rotate(by: CGFloat(i) * (.pi / 12))
                    let y0: CGFloat = (i % 6 == 0) ? -148 : -144
                    cg.move(to: CGPoint(x: 0, y: y0))
                    cg.addLine(to: CGPoint(x: 0, y: -158))
                    cg.strokePath()
                    cg.restoreGState()
                }
                cg.restoreGState()

                drawCenteredSymbol(finish.symbolName, color: UIColor(white: 0.98, alpha: 1), size: 146, in: CGRect(origin: .zero, size: size))
            } else {
                drawBackTypography(badge: badge, finish: finish, textColor: UIColor(white: 0.08, alpha: 1), in: size)
            }
        }

        // 2. Diffuse albedo map (circular alpha mask so corners outside bezel are transparent)
        let alphaFormat = UIGraphicsImageRendererFormat()
        alphaFormat.opaque = false
        let diffuse = UIGraphicsImageRenderer(size: size, format: alphaFormat).image { ctx in
            let cg = ctx.cgContext
            cg.addEllipse(in: CGRect(x: 2, y: 2, width: px - 4, height: px - 4))
            cg.clip()
            let colors = [finish.faceLight.cgColor, finish.faceDark.cgColor]
            if let grad = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors as CFArray, locations: [0, 1]) {
                cg.drawRadialGradient(
                    grad,
                    startCenter: CGPoint(x: CGFloat(px) * 0.36, y: CGFloat(px) * 0.30),
                    startRadius: 8,
                    endCenter: center,
                    endRadius: CGFloat(px) * 0.56,
                    options: [.drawsAfterEndLocation]
                )
            }

            // Concentric brushed sheen rings
            for r in stride(from: 20, to: 188, by: 3) {
                cg.setStrokeColor(UIColor.white.withAlphaComponent(r % 6 == 0 ? 0.05 : 0.02).cgColor)
                cg.setLineWidth(1)
                cg.strokeEllipse(in: CGRect(x: center.x - CGFloat(r), y: center.y - CGFloat(r), width: CGFloat(r * 2), height: CGFloat(r * 2)))
            }

            // Outer polished ring & inner engraving ring
            cg.setStrokeColor(finish.rimLight.cgColor)
            cg.setLineWidth(10)
            cg.strokeEllipse(in: CGRect(x: 20, y: 20, width: px - 40, height: px - 40))

            cg.setStrokeColor(finish.accent.withAlphaComponent(0.75).cgColor)
            cg.setLineWidth(3)
            cg.strokeEllipse(in: CGRect(x: 42, y: 42, width: px - 84, height: px - 84))

            if !isBack {
                cg.saveGState()
                cg.translateBy(x: center.x, y: center.y)
                cg.setStrokeColor(finish.accent.withAlphaComponent(0.85).cgColor)
                cg.setLineWidth(3)
                for i in 0..<24 {
                    cg.saveGState()
                    cg.rotate(by: CGFloat(i) * (.pi / 12))
                    let y0: CGFloat = (i % 6 == 0) ? -148 : -144
                    cg.move(to: CGPoint(x: 0, y: y0))
                    cg.addLine(to: CGPoint(x: 0, y: -158))
                    cg.strokePath()
                    cg.restoreGState()
                }
                cg.restoreGState()

                drawCenteredSymbol(finish.symbolName, color: finish.accent, size: 146, in: CGRect(origin: .zero, size: size))
            } else {
                drawBackTypography(badge: badge, finish: finish, textColor: finish.rimDeep, in: size)
            }
        }

        // 3. Roughness map (dark = mirror polished raised icon/ring, mid-gray = satin face)
        let roughness = UIGraphicsImageRenderer(size: size).image { ctx in
            let cg = ctx.cgContext
            let fieldGray: CGFloat = badge.unlocked ? 0.34 : 0.48
            cg.setFillColor(UIColor(white: fieldGray, alpha: 1).cgColor)
            cg.fill(CGRect(origin: .zero, size: size))

            cg.setStrokeColor(UIColor(white: badge.unlocked ? 0.08 : 0.28, alpha: 1).cgColor)
            cg.setLineWidth(12)
            cg.strokeEllipse(in: CGRect(x: 20, y: 20, width: px - 40, height: px - 40))

            if !isBack {
                drawCenteredSymbol(finish.symbolName, color: UIColor(white: badge.unlocked ? 0.08 : 0.28, alpha: 1), size: 146, in: CGRect(origin: .zero, size: size))
            } else {
                drawBackTypography(badge: badge, finish: finish, textColor: UIColor(white: badge.unlocked ? 0.52 : 0.60, alpha: 1), in: size)
            }
        }

        let normal = imageToNormalMap(heightImg, strength: 3.2)
        return FaceMaps(diffuse: diffuse, normal: normal, roughness: roughness)
    }

    private static func drawCenteredSymbol(_ name: String, color: UIColor, size pointSize: CGFloat, in rect: CGSize) {
        let cfg = UIImage.SymbolConfiguration(pointSize: pointSize, weight: .bold)
        guard let sym = UIImage(systemName: name, withConfiguration: cfg)?.withTintColor(color, renderingMode: .alwaysOriginal) else { return }
        let drawSize = sym.size
        let origin = CGPoint(x: (rect.width - drawSize.width) / 2, y: (rect.height - drawSize.height) / 2)
        sym.draw(in: CGRect(origin: origin, size: drawSize))
    }

    private static func drawCenteredSymbol(_ name: String, color: UIColor, size pointSize: CGFloat, in rect: CGRect) {
        drawCenteredSymbol(name, color: color, size: pointSize, in: rect.size)
    }

    private static func drawBackTypography(badge: AwardBadge, finish: MetalFinish, textColor: UIColor, in size: CGSize) {
        let paragraph = NSMutableParagraphStyle()
        paragraph.alignment = .center

        let catAttrs: [NSAttributedString.Key: Any] = [
            .font: UIFont.systemFont(ofSize: 18, weight: .bold),
            .foregroundColor: textColor.withAlphaComponent(0.75),
            .kern: 2.0,
            .paragraphStyle: paragraph
        ]
        (finish.categoryLabel as NSString).draw(in: CGRect(x: 56, y: 108, width: size.width - 112, height: 28), withAttributes: catAttrs)

        let titleAttrs: [NSAttributedString.Key: Any] = [
            .font: UIFont.systemFont(ofSize: 32, weight: .heavy),
            .foregroundColor: textColor,
            .paragraphStyle: paragraph
        ]
        (badge.title.uppercased() as NSString).draw(in: CGRect(x: 52, y: 150, width: size.width - 104, height: 82), withAttributes: titleAttrs)

        let progressText = badge.unlocked ? "★ UNLOCKED ★" : "\(badge.current) / \(badge.target)"
        let progAttrs: [NSAttributedString.Key: Any] = [
            .font: UIFont.monospacedDigitSystemFont(ofSize: 22, weight: .bold),
            .foregroundColor: textColor.withAlphaComponent(0.9),
            .kern: 1.2,
            .paragraphStyle: paragraph
        ]
        (progressText as NSString).draw(in: CGRect(x: 56, y: 248, width: size.width - 112, height: 34), withAttributes: progAttrs)
    }

    /// Converts a grayscale UIImage heightmap to a tangent-space RGB normal map.
    private static func imageToNormalMap(_ image: UIImage, strength: Float) -> UIImage {
        guard let cgImage = image.cgImage else { return image }
        let w = cgImage.width
        let h = cgImage.height
        var gray = [UInt8](repeating: 0, count: w * h)
        let colorSpace = CGColorSpaceCreateDeviceGray()
        guard let ctx = CGContext(
            data: &gray,
            width: w,
            height: h,
            bitsPerComponent: 8,
            bytesPerRow: w,
            space: colorSpace,
            bitmapInfo: CGImageAlphaInfo.none.rawValue
        ) else { return image }
        ctx.draw(cgImage, in: CGRect(x: 0, y: 0, width: w, height: h))
        let floats = gray.map { Float($0) / 255.0 }
        return heightToNormalImage(floats, width: w, height: h, strength: strength)
    }

    private static func heightToNormalImage(_ height: [Float], width w: Int, height h: Int, strength: Float) -> UIImage {
        var rgba = [UInt8](repeating: 255, count: w * h * 4)
        func sample(_ x: Int, _ y: Int) -> Float {
            let cx = max(0, min(w - 1, x))
            let cy = max(0, min(h - 1, y))
            return height[cy * w + cx]
        }
        for y in 0..<h {
            for x in 0..<w {
                let dx = (sample(x + 1, y) - sample(x - 1, y)) * strength
                let dy = (sample(x, y + 1) - sample(x, y - 1)) * strength
                var nx = -dx
                var ny = dy
                var nz: Float = 1.0
                let len = max(0.0001, sqrt(nx * nx + ny * ny + nz * nz))
                nx /= len; ny /= len; nz /= len
                let idx = (y * w + x) * 4
                rgba[idx] = UInt8(max(0, min(255, (nx * 0.5 + 0.5) * 255.0)))
                rgba[idx + 1] = UInt8(max(0, min(255, (ny * 0.5 + 0.5) * 255.0)))
                rgba[idx + 2] = UInt8(max(0, min(255, (nz * 0.5 + 0.5) * 255.0)))
                rgba[idx + 3] = 255
            }
        }
        let colorSpace = CGColorSpaceCreateDeviceRGB()
        guard let provider = CGDataProvider(data: Data(rgba) as CFData),
              let cg = CGImage(
                  width: w,
                  height: h,
                  bitsPerComponent: 8,
                  bitsPerPixel: 32,
                  bytesPerRow: w * 4,
                  space: colorSpace,
                  bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue),
                  provider: provider,
                  decode: nil,
                  shouldInterpolate: true,
                  intent: .defaultIntent
              ) else {
            return UIImage()
        }
        return UIImage(cgImage: cg)
    }
}

struct ScallopShape: Shape {
    var lobes: Int = 12
    var depth: CGFloat = 0.05

    func path(in rect: CGRect) -> Path {
        let center = CGPoint(x: rect.midX, y: rect.midY)
        let baseR = min(rect.width, rect.height) / 2
        let steps = max(120, lobes * 10)
        var path = Path()
        for i in 0...steps {
            let angle = (Double(i) / Double(steps)) * 2 * .pi
            let r = baseR * (1.0 - depth + depth * CGFloat(cos(Double(lobes) * angle)))
            let pt = CGPoint(x: center.x + r * CGFloat(cos(angle)), y: center.y + r * CGFloat(sin(angle)))
            if i == 0 { path.move(to: pt) } else { path.addLine(to: pt) }
        }
        path.closeSubpath()
        return path
    }
}
