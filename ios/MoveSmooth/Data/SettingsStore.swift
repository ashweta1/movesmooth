import Foundation
import MoveSmoothCore
import Observation

@MainActor
@Observable
final class SettingsStore {
    private static let preferencesKey = "preferences"
    private static let rideAppKey = "rideApp"

    private(set) var preferences: TravelPreferences
    var rideApp: RideProviderId {
        didSet { UserDefaults.standard.set(rideApp.name, forKey: Self.rideAppKey) }
    }
    var googleKey: String {
        didSet { Keychain.save(googleKey) }
    }

    init() {
        let saved = UserDefaults.standard.string(forKey: Self.preferencesKey)
        preferences = saved.flatMap { Saved.shared.decodePreferences(text: $0) } ?? Saved.shared.defaultPreferences()
        rideApp = UserDefaults.standard.string(forKey: Self.rideAppKey) == RideProviderId.waymo.name ? .waymo : .uber
        googleKey = Keychain.load()
    }

    func setPriority(_ priority: Priority) {
        update(modes: preferences.allowedModes, priority: priority, walk: preferences.maxWalkMinutes)
    }

    func toggle(_ mode: TravelMode) {
        update(modes: preferences.allowedModes.symmetricDifference([mode]), priority: preferences.priority, walk: preferences.maxWalkMinutes)
    }

    func setLongestWalk(_ minutes: Int32) {
        update(modes: preferences.allowedModes, priority: preferences.priority, walk: minutes)
    }

    private func update(modes: Set<TravelMode>, priority: Priority, walk: Int32) {
        preferences = TravelPreferences(allowedModes: modes, priority: priority, maxWalkMinutes: walk)
        UserDefaults.standard.set(Saved.shared.encodePreferences(preferences: preferences), forKey: Self.preferencesKey)
    }

    static func reset() {
        UserDefaults.standard.removeObject(forKey: preferencesKey)
        UserDefaults.standard.removeObject(forKey: rideAppKey)
        Keychain.save("")
    }
}
