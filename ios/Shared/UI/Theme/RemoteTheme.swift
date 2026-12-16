import SwiftUI
import UIKit

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

enum RemoteTheme {
    static var primary: Color { Color(hex: BrandConfig.primaryAccentHex) }
    static var onPrimary: Color { BrandConfig.isBrandedOem ? Color.white : Color(hex: 0x06202E) }
    static var primaryContainer: Color { BrandConfig.isBrandedOem ? Color(hex: 0x4C0519) : Color(hex: 0x0C4A6E) }
    static var onPrimaryContainer: Color { BrandConfig.isBrandedOem ? Color(hex: 0xFFE4E6) : Color(hex: 0xE0F2FE) }

    static var secondary: Color { Color(hex: BrandConfig.secondaryAccentHex) }
    static var onSecondary: Color { BrandConfig.isBrandedOem ? Color(hex: 0x06202E) : Color(hex: 0x1E1B4B) }
    static var secondaryContainer: Color { Color(hex: 0x4A4458) }
    static var onSecondaryContainer: Color { Color(hex: 0xE8DEF8) }

    static let background = Color(hex: 0x0B1120)
    static let onBackground = Color(hex: 0xF1F5F9)
    static let surface = Color(hex: 0x111827)
    static let onSurface = Color(hex: 0xF1F5F9)
    static let surfaceVariant = Color(hex: 0x1E293B)
    static let onSurfaceVariant = Color(hex: 0x94A3B8)
    static let outline = Color(hex: 0x334155)
    static let error = Color(hex: 0xF87171)

    static let success = Color(hex: 0x22C55E)
    static let successText = Color(hex: 0x15803D)
    static let warning = Color(hex: 0xF59E0B)
    static let splashTop = Color(hex: 0x070B16)
    static let splashMid = Color(hex: 0x0F172A)
    static let splashBottom = Color(hex: 0x1A0B1E)
}

enum Haptics {
    static func tap() {
        let gen = UIImpactFeedbackGenerator(style: .light)
        gen.impactOccurred()
    }

    static func longPress() {
        let gen = UIImpactFeedbackGenerator(style: .medium)
        gen.impactOccurred()
    }
}
