import Foundation
import MoveSmoothCore
import Observation

/// The one place where the app's parts are created and joined together.
@MainActor
@Observable
final class AppModel {
    let settings: SettingsStore
    let planner: PlannerModel
    let tracker: TripTracker
    var path: [Route] = []

    init() {
        // The automated run-through starts from a clean app every time.
        if ProcessInfo.processInfo.arguments.contains("-reset") { SettingsStore.reset(); TripStore.save(nil) }

        let location = LocationService()
        settings = SettingsStore()
        tracker = TripTracker(location: location)
        planner = PlannerModel(settings: settings, location: location)
        // Opening the app during a trip should land on the trip.
        if tracker.session != nil { path = [.trip] }
    }

    /// Only the provider chosen in Settings is ever used or shown on a trip. Uber's API terms
    /// bar showing it next to competitors, so don't turn this into a side-by-side comparison.
    var rideProvider: RideProvider {
        settings.rideApp == .waymo ? WaymoHandoffProvider() : UberHandoffProvider(clientId: "")
    }

    func findOptions() async {
        if await planner.findOptions() { path.append(.options) }
    }

    /// Fresh options from where the traveller is now, for when a trip goes wrong.
    func replan() async {
        guard let session = tracker.session else { return }
        if await planner.replan(session) { path.append(.options) }
    }

    func startTrip(_ plan: TripPlan) async {
        await tracker.start(plan)
        path = [.trip]
    }

    func endTrip() {
        tracker.stop()
        path = []
    }
}

enum Route: Hashable {
    case options, detail, trip, settings
}
