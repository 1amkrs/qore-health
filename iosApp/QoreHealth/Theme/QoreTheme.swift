import SwiftUI
import UIKit

/// Flagship athletic palette inspired by Apple Fitness+, Oura, and Bevel.
/// Deep layered surfaces in Dark Mode, crisp pearlescent elevation in Light Mode,
/// centered on brand lime rgb(223, 252, 161) / #DFFCA1.
enum QoreColors {
    static let groupedBackground = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.024, green: 0.028, blue: 0.038, alpha: 1.0) // #06070A
            : UIColor(red: 0.945, green: 0.953, blue: 0.968, alpha: 1.0) // #F1F3F7
    })
    static let cardBackground = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.098, green: 0.106, blue: 0.125, alpha: 1.0) // #191B20
            : UIColor.white
    })
    static let cardTopSurface = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.122, green: 0.133, blue: 0.157, alpha: 1.0) // #1F2228
            : UIColor.white
    })
    static let elevatedBackground = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.155, green: 0.168, blue: 0.198, alpha: 1.0)
            : UIColor(red: 0.94, green: 0.95, blue: 0.97, alpha: 1.0)
    })

    // Primary brand lime: rgb(223, 252, 161) / #DFFCA1
    static let lime = Color(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0)
    /// High-contrast ink for text & icons placed directly on `lime` fills.
    static let onLime = Color(red: 20.0 / 255.0, green: 28.0 / 255.0, blue: 6.0 / 255.0)

    // Semantic domain accents
    static let steps = Color(red: 0.22, green: 0.85, blue: 0.44)
    static let heart = Color(red: 1.00, green: 0.24, blue: 0.44)
    static let energy = Color(red: 1.00, green: 0.56, blue: 0.18)
    static let distance = Color(red: 0.22, green: 0.62, blue: 1.00)
    static let sleep = Color(red: 0.46, green: 0.48, blue: 1.00)
    /// Adaptive lime accent: exact #DFFCA1 in Dark Mode, legible olive-lime in Light Mode.
    static let strength = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0, alpha: 1.0)
            : UIColor(red: 74.0 / 255.0, green: 110.0 / 255.0, blue: 8.0 / 255.0, alpha: 1.0)
    })
    static let spo2 = Color(red: 0.14, green: 0.80, blue: 0.86)
    static let hrv = Color(red: 0.26, green: 0.78, blue: 0.98)
    static let stress = Color(red: 0.98, green: 0.68, blue: 0.16)
    static let success = Color(red: 0.22, green: 0.85, blue: 0.44)
    static let caution = Color(red: 1.00, green: 0.60, blue: 0.16)
    /// Adaptive medal gold: radiant gold in Dark Mode, rich antique amber in Light Mode.
    static let gold = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 1.00, green: 0.84, blue: 0.16, alpha: 1.0)
            : UIColor(red: 0.66, green: 0.45, blue: 0.02, alpha: 1.0)
    })

    /// Crisp inner glass edge highlight (top brighter, bottom subtle).
    static let cardStroke = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor.white.withAlphaComponent(0.085)
            : UIColor.black.withAlphaComponent(0.045)
    })
    static let cardTopBevel = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor.white.withAlphaComponent(0.13)
            : UIColor.white.withAlphaComponent(0.95)
    })
    static let cardBottomBevel = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor.white.withAlphaComponent(0.025)
            : UIColor.black.withAlphaComponent(0.05)
    })
}

/// Native iOS haptic feedback helper.
enum Haptics {
    static func light() { UIImpactFeedbackGenerator(style: .light).impactOccurred() }
    static func medium() { UIImpactFeedbackGenerator(style: .medium).impactOccurred() }
    static func selection() { UISelectionFeedbackGenerator().selectionChanged() }
    static func success() { UINotificationFeedbackGenerator().notificationOccurred(.success) }
    static func warning() { UINotificationFeedbackGenerator().notificationOccurred(.warning) }
}

/// Tactile spring press style for interactive cards and tiles.
struct QorePressButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.975 : 1.0)
            .opacity(configuration.isPressed ? 0.90 : 1.0)
            .animation(.spring(response: 0.22, dampingFraction: 0.72), value: configuration.isPressed)
    }
}

/// Layered physical card surface with directional specular hairline rim & light-mode lift.
struct QoreCardModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
    var padding: CGFloat = 16
    var cornerRadius: CGFloat = 20
    var tint: Color? = nil

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content
            .padding(padding)
            .background {
                ZStack {
                    shape.fill(
                        LinearGradient(
                            colors: [QoreColors.cardTopSurface, QoreColors.cardBackground],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                    )
                    if let tint {
                        shape.fill(
                            LinearGradient(
                                colors: [tint.opacity(colorScheme == .dark ? 0.16 : 0.08), .clear],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                    }
                }
            }
            .overlay(
                shape.strokeBorder(
                    LinearGradient(
                        colors: [
                            tint.map { $0.opacity(colorScheme == .dark ? 0.30 : 0.20) } ?? QoreColors.cardTopBevel,
                            QoreColors.cardBottomBevel
                        ],
                        startPoint: .top,
                        endPoint: .bottom
                    ),
                    lineWidth: 0.75
                )
            )
            .shadow(
                color: colorScheme == .dark ? .clear : Color.black.opacity(0.05),
                radius: 12,
                x: 0,
                y: 5
            )
    }
}

/// Elevated hero card with directional atmospheric satin wash.
struct QoreHeroCardModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
    var tint: Color
    var padding: CGFloat = 20
    var cornerRadius: CGFloat = 24

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content
            .padding(padding)
            .background {
                ZStack {
                    shape.fill(
                        LinearGradient(
                            colors: [QoreColors.cardTopSurface, QoreColors.cardBackground],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    shape.fill(
                        RadialGradient(
                            colors: [
                                tint.opacity(colorScheme == .dark ? 0.22 : 0.13),
                                tint.opacity(colorScheme == .dark ? 0.05 : 0.02),
                                .clear
                            ],
                            center: .topTrailing,
                            startRadius: 8,
                            endRadius: 240
                        )
                    )
                }
            }
            .overlay(
                shape.strokeBorder(
                    LinearGradient(
                        colors: [
                            tint.opacity(colorScheme == .dark ? 0.34 : 0.24),
                            QoreColors.cardBottomBevel
                        ],
                        startPoint: .topTrailing,
                        endPoint: .bottomLeading
                    ),
                    lineWidth: 0.85
                )
            )
            .shadow(
                color: colorScheme == .dark ? .clear : Color.black.opacity(0.065),
                radius: 16,
                x: 0,
                y: 7
            )
    }
}

extension View {
    func qoreCard(padding: CGFloat = 16, cornerRadius: CGFloat = 20, tint: Color? = nil) -> some View {
        modifier(QoreCardModifier(padding: padding, cornerRadius: cornerRadius, tint: tint))
    }

    func qoreHeroCard(tint: Color, padding: CGFloat = 20, cornerRadius: CGFloat = 24) -> some View {
        modifier(QoreHeroCardModifier(tint: tint, padding: padding, cornerRadius: cornerRadius))
    }

    func sectionHeaderStyle() -> some View {
        self
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(.secondary)
            .textCase(nil)
    }
}
