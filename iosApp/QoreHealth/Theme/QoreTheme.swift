import SwiftUI
import UIKit

/// Apple Fitness-inspired OLED flat palette:
/// Pure true black canvas & neutral #1C1C1E cards in Dark Mode;
/// #F2F2F7 canvas & crisp #FFFFFF cards in Light Mode.
/// Zero gradients — color lives strictly in data, rings, charts, icons, and CTAs.
enum QoreColors {
    static let groupedBackground = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark ? UIColor.black : UIColor.systemGroupedBackground
    })
    static let cardBackground = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.110, green: 0.110, blue: 0.118, alpha: 1.0) // #1C1C1E
            : UIColor.white
    })
    static let cardTopSurface = cardBackground
    static let elevatedBackground = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.173, green: 0.173, blue: 0.180, alpha: 1.0) // #2C2C2E
            : UIColor(red: 0.945, green: 0.945, blue: 0.960, alpha: 1.0)
    })

    // Primary brand lime: rgb(223, 252, 161) / #DFFCA1
    static let lime = Color(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0)
    /// High-contrast ink for text & icons placed directly on `lime` fills.
    static let onLime = Color(red: 20.0 / 255.0, green: 28.0 / 255.0, blue: 6.0 / 255.0)

    // Vibrant flat Apple Fitness data accents
    static let steps = Color(red: 0.19, green: 0.87, blue: 0.35)      // crisp Move green
    static let heart = Color(red: 0.99, green: 0.20, blue: 0.38)      // Apple Fitness rose-pink
    static let energy = Color(red: 1.00, green: 0.56, blue: 0.10)     // crisp orange
    static let distance = Color(red: 0.16, green: 0.64, blue: 1.00)   // bright sky blue
    static let sleep = Color(red: 0.38, green: 0.44, blue: 1.00)      // crisp indigo
    /// Adaptive lime accent: exact #DFFCA1 in Dark Mode, legible olive-lime in Light Mode.
    static let strength = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0, alpha: 1.0)
            : UIColor(red: 72.0 / 255.0, green: 108.0 / 255.0, blue: 8.0 / 255.0, alpha: 1.0)
    })
    static let spo2 = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.14, green: 0.82, blue: 0.86, alpha: 1.0)
            : UIColor(red: 0.00, green: 0.48, blue: 0.56, alpha: 1.0)
    })
    static let hrv = Color(red: 0.22, green: 0.78, blue: 0.98)
    static let stress = Color(red: 0.98, green: 0.68, blue: 0.14)
    static let success = steps
    static let caution = energy
    /// Adaptive medal gold: radiant gold in Dark Mode, rich antique amber in Light Mode.
    static let gold = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 1.00, green: 0.84, blue: 0.14, alpha: 1.0)
            : UIColor(red: 0.66, green: 0.45, blue: 0.02, alpha: 1.0)
    })

    static let cardStroke = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor.white.withAlphaComponent(0.06)
            : UIColor.black.withAlphaComponent(0.04)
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

/// Tactile spring press style for interactive cards.
struct QorePressButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.975 : 1.0)
            .opacity(configuration.isPressed ? 0.88 : 1.0)
            .animation(.spring(response: 0.22, dampingFraction: 0.76), value: configuration.isPressed)
    }
}

/// Neutral Apple Fitness card surface (pure #1C1C1E Dark / #FFFFFF Light, zero gradients or tinted washes).
struct QoreCardModifier: ViewModifier {
    var padding: CGFloat = 16
    var cornerRadius: CGFloat = 18
    var tint: Color? = nil

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content
            .padding(padding)
            .background(shape.fill(QoreColors.cardBackground))
            .overlay(shape.strokeBorder(QoreColors.cardStroke, lineWidth: 0.5))
    }
}

/// Primary Fitness card surface — same crisp neutral charcoal, slight extra radius & clean hairline.
struct QoreHeroCardModifier: ViewModifier {
    var tint: Color
    var padding: CGFloat = 18
    var cornerRadius: CGFloat = 20

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content
            .padding(padding)
            .background(shape.fill(QoreColors.cardBackground))
            .overlay(shape.strokeBorder(QoreColors.cardStroke, lineWidth: 0.5))
    }
}

extension View {
    func qoreCard(padding: CGFloat = 16, cornerRadius: CGFloat = 18, tint: Color? = nil) -> some View {
        modifier(QoreCardModifier(padding: padding, cornerRadius: cornerRadius, tint: tint))
    }

    func qoreHeroCard(tint: Color, padding: CGFloat = 18, cornerRadius: CGFloat = 20) -> some View {
        modifier(QoreHeroCardModifier(tint: tint, padding: padding, cornerRadius: cornerRadius))
    }

    func sectionHeaderStyle() -> some View {
        self
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(.secondary)
            .textCase(nil)
    }

    func qoreNumericDoneToolbar() -> some View {
        self
            .scrollDismissesKeyboard(.interactively)
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button("Done") {
                        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
                    }
                    .fontWeight(.semibold)
                }
            }
    }
}

enum QoreLayout {
    static let tabBottomPadding: CGFloat = 112
    static let activeBannerBottomPadding: CGFloat = 180
}
