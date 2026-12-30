import SwiftUI
import UIKit

/// Apple HIG semantic palette inspired by Apple Health & Fitness.
/// Adapts automatically to Light, Dark, and High Contrast modes.
enum QoreColors {
    static let groupedBackground = Color(.systemGroupedBackground)
    static let cardBackground = Color(.secondarySystemGroupedBackground)
    static let elevatedBackground = Color(.tertiarySystemGroupedBackground)

    // Primary brand lime: rgb(223, 252, 161) / #DFFCA1
    static let lime = Color(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0)
    /// High-contrast ink for text & icons placed directly on `lime` fills.
    static let onLime = Color(red: 20.0 / 255.0, green: 28.0 / 255.0, blue: 6.0 / 255.0)

    // Semantic domain accents
    static let steps = Color.green
    static let heart = Color.pink
    static let energy = Color.orange
    static let distance = Color.blue
    static let sleep = Color.indigo
    /// Adaptive lime accent: exact #DFFCA1 in Dark Mode, legible olive-lime in Light Mode.
    static let strength = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0, alpha: 1.0)
            : UIColor(red: 78.0 / 255.0, green: 114.0 / 255.0, blue: 10.0 / 255.0, alpha: 1.0)
    })
    static let spo2 = Color.teal
    static let hrv = Color.cyan
    static let stress = Color.amber
    static let success = Color.green
    static let caution = Color.orange

    /// Native subtle hairline separator for Dark Mode card separation (clear in Light Mode).
    static let cardStroke = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor.white.withAlphaComponent(0.07)
            : UIColor.clear
    })
}

private extension Color {
    static let amber = Color(red: 0.96, green: 0.65, blue: 0.14)
}

/// Native iOS haptic feedback helper.
enum Haptics {
    static func light() {
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
    }

    static func medium() {
        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
    }

    static func selection() {
        UISelectionFeedbackGenerator().selectionChanged()
    }

    static func success() {
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }

    static func warning() {
        UINotificationFeedbackGenerator().notificationOccurred(.warning)
    }
}

/// Subtle tactile spring press style for interactive cards.
struct QorePressButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.98 : 1.0)
            .opacity(configuration.isPressed ? 0.88 : 1.0)
            .animation(.easeOut(duration: 0.16), value: configuration.isPressed)
    }
}

/// Clean Apple HIG grouped card surface without decorative glows or shadows.
struct QoreCardModifier: ViewModifier {
    var padding: CGFloat = 16
    var cornerRadius: CGFloat = 18

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content
            .padding(padding)
            .background(shape.fill(QoreColors.cardBackground))
            .overlay(shape.strokeBorder(QoreColors.cardStroke, lineWidth: 0.5))
    }
}

extension View {
    func qoreCard(padding: CGFloat = 16, cornerRadius: CGFloat = 18) -> some View {
        modifier(QoreCardModifier(padding: padding, cornerRadius: cornerRadius))
    }

    func sectionHeaderStyle() -> some View {
        self
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(.secondary)
            .textCase(nil)
    }
}
