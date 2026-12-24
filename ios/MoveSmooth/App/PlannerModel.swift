import Foundation
import MoveSmoothCore
import Observation

/// State for choosing where to go and picking an option.
@MainActor
@Observable
final class PlannerModel {
    enum Field { case from, to }

    private(set) var from: Place?
    private(set) var to: Place?
    private(set) var fromText = ""
    private(set) var toText = ""
    private(set) var suggestions = PlaceSearch.suggestions
    /// Nil means leave now.
    var arriveBy: Date?
    private(set) var isLocating = false
    private(set) var isPlanning = false
    private(set) var options: [RankedPlan] = []
    private(set) var message: String?
    var selected: TripPlan?

    private let settings: SettingsStore
    private let location: LocationService
    private let search = TripSearch(http: NsUrlHttp())
    private var lookup: Task<Void, Never>?

    init(settings: SettingsStore, location: LocationService) {
        self.settings = settings
        self.location = location
    }

    var canPlan: Bool { from != nil && to != nil && !isPlanning }

    func edit(_ field: Field, _ text: String) {
        // The text field reports its value again after a place is chosen. That isn't an edit.
        guard text != (field == .from ? fromText : toText) else { return }
        message = nil
        if field == .from { fromText = text; from = nil } else { toText = text; to = nil }
        lookup?.cancel()
        lookup = Task {
            try? await Task.sleep(for: .milliseconds(300)) // Wait for a pause in typing.
            guard !Task.isCancelled else { return }
            let found = await PlaceSearch.search(text)
            if !Task.isCancelled { suggestions = found }
        }
    }

    func choose(_ place: Place, for field: Field) {
        lookup?.cancel()
        suggestions = PlaceSearch.suggestions
        if field == .from { from = place; fromText = place.name } else { to = place; toText = place.name }
    }

    func useCurrentLocation() async {
        guard !isLocating else { return }
        isLocating = true
        defer { isLocating = false }
        message = nil
        if let point = await location.current() {
            choose(await PlaceSearch.describe(point), for: .from)
        } else {
            message = "Couldn't find your location. Type a starting address instead."
        }
    }

    /// True when there is something to show.
    func findOptions() async -> Bool {
        guard let from, let to else { return false }
        return await plan(from: from, to: to, arriveBy: arriveBy)
    }

    func replan(_ session: TripSession) async -> Bool {
        var start = session.currentLeg.from
        if let here = session.lastLocation { start = await PlaceSearch.describe(here) }
        else if let here = await location.current() { start = await PlaceSearch.describe(here) }
        return await plan(from: start, to: session.plan.destination, arriveBy: nil)
    }

    private func plan(from start: Place, to end: Place, arriveBy: Date?) async -> Bool {
        isPlanning = true
        defer { isPlanning = false }
        message = nil
        let now = Int64.now
        let time: TripTime = arriveBy.map { TripTimeArriveBy(at: Int64($0.timeIntervalSince1970 * 1000)) } ?? TripTimeLeaveAt(at: now)
        let request = TripRequest(origin: start, destination: end, time: time, now: now, preferences: settings.preferences)
        guard let result = try? await search.find(request: request, googleKey: settings.googleKey) else { return false }
        choose(start, for: .from)
        choose(end, for: .to)
        options = result.options
        message = result.message
        return !options.isEmpty
    }
}
