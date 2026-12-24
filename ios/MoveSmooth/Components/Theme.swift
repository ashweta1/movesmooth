import MoveSmoothCore
import SwiftUI

enum Palette {
    static let primary = Color(light: 0x1C3FD1, dark: 0xAFBEFF)
    static let onPrimary = Color(light: 0xFFFFFF, dark: 0x0A1C66)
    static let highlight = Color(light: 0xE3E8FF, dark: 0x24368A)
    static let background = Color(light: 0xF5F7FA, dark: 0x0E131C)
    static let panel = Color(light: 0xFFFFFF, dark: 0x171E2A)
    static let muted = Color(light: 0xE9EDF3, dark: 0x242D3C)
    static let ink = Color(light: 0x111827, dark: 0xE8ECF3)
    static let quiet = Color(light: 0x4A5567, dark: 0xAEB9CB)
    static let alert = Color(light: 0xFFE4DE, dark: 0x6B2413)
    static let onAlert = Color(light: 0x7A1E0A, dark: 0xFFE4DE)
}

/// Line colours, used like a transit map. An icon or name always sits beside them.
extension TravelMode {
    var color: Color {
        switch self {
        case .walk: Color(light: 0x7A869A, dark: 0x8D99AE)
        case .rideHail: Color(light: 0x111827, dark: 0xE8ECF3)
        case .train: Color(light: 0xC62839, dark: 0xFF8A80)
        case .metro: Color(light: 0x0070B8, dark: 0x7CC4FF)
        case .bus: Color(light: 0xB45F00, dark: 0xFFC247)
        default: Color(light: 0x1B7A4B, dark: 0x7ED6A5)
        }
    }

    var symbol: String {
        switch self {
        case .walk: "figure.walk"
        case .rideHail: "car.fill"
        case .train: "train.side.front.car"
        case .metro: "tram.fill"
        case .bus: "bus.fill"
        default: "steeringwheel"
        }
    }
}

extension Color {
    init(light: UInt32, dark: UInt32) {
        self.init(uiColor: UIColor { $0.userInterfaceStyle == .dark ? UIColor(hex: dark) : UIColor(hex: light) })
    }
}

private extension UIColor {
    convenience init(hex: UInt32) {
        self.init(
            red: CGFloat(hex >> 16 & 0xFF) / 255, green: CGFloat(hex >> 8 & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255, alpha: 1
        )
    }
}
