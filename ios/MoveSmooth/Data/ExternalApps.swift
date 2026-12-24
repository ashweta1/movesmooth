import MoveSmoothCore
import UIKit

/// Opens other apps for the step the traveller is on.
@MainActor
enum ExternalApps {
    static func openRide(_ handoff: Handoff) {
        switch handoff {
        case let link as HandoffLink: open(link.url)
        // Waymo publishes no link that opens its app, so its website offers the way in.
        case let app as HandoffOpenApp: open(app.fallbackUrl)
        default: break
        }
    }

    static func openDirections(_ leg: Leg) {
        let mode = switch leg.mode {
        case .walk: "w"
        case .rideHail, .drive: "d"
        default: "r"
        }
        open("https://maps.apple.com/?daddr=\(leg.to.point.lat),\(leg.to.point.lng)&dirflg=\(mode)")
    }

    private static func open(_ text: String) {
        // Uber's link has square brackets, which iOS wants escaped.
        let safe = text.replacingOccurrences(of: "[", with: "%5B").replacingOccurrences(of: "]", with: "%5D")
        if let url = URL(string: safe) { UIApplication.shared.open(url) }
    }
}
