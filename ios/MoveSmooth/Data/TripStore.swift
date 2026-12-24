import Foundation
import MoveSmoothCore

/// Keeps the active trip if the app closes or the phone restarts.
enum TripStore {
    private static let key = "activeTrip"

    static func load() -> TripSession? {
        UserDefaults.standard.string(forKey: key).flatMap { Saved.shared.decodeSession(text: $0) }
    }

    static func save(_ session: TripSession?) {
        UserDefaults.standard.set(session.map { Saved.shared.encodeSession(session: $0) }, forKey: key)
    }
}
