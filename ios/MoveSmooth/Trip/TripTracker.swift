import Foundation
import MoveSmoothCore
import Observation

/// Holds the one active trip and feeds events into the shared TripEngine. The screens only read `session`.
@MainActor
@Observable
final class TripTracker {
    private(set) var session: TripSession?

    private let engine = TripEngine()
    private let location: LocationService
    private var clock: Task<Void, Never>?

    /// Tracking uses battery, so it waits until shortly before it is time to leave.
    private let trackBeforeMinutes: Int64 = 60

    init(location: LocationService) {
        self.location = location
        session = TripStore.load()
        TripAlerts.shared.setUp()
    }

    func start(_ plan: TripPlan) async {
        // Tracking works without either permission, just less well, so the trip starts whatever the answer.
        await TripAlerts.shared.askPermission()
        if !location.isAllowed { _ = await location.current() }
        location.stopTracking()
        change(to: engine.start(plan: plan, now: .now))
        resume()
    }

    func stop() {
        change(to: nil)
        clock?.cancel()
        clock = nil
    }

    func stepDone() { dispatch(TripEventStepDone(at: .now)) }

    /// Stands in for a live delay feed until one is connected.
    func simulate(_ update: LiveUpdate) { dispatch(TripEventLive(at: .now, update: update)) }

    /// Safe to call again and again. Call it while the app is on screen.
    func resume() {
        guard session != nil else { return }
        tick()
        guard clock == nil else { return }
        clock = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(15))
                self?.tick()
            }
        }
    }

    private func tick() {
        dispatch(TripEventTick(at: .now))
        guard let session, session.stage != .arrived else { return }
        let soon = session.plan.leaveAt - .now <= trackBeforeMinutes * 60_000
        if soon || session.stage != .beforeLeaving {
            location.track { [weak self] point in self?.dispatch(TripEventMoved(at: .now, point: point)) }
        }
    }

    private func dispatch(_ event: TripEvent) {
        guard let session else { return }
        change(to: engine.reduce(session: session, event: event))
    }

    private func change(to next: TripSession?) {
        let before = session
        session = next
        // Position and clock changes alone are not worth a write every few seconds.
        if next == nil || before == nil || !sameProgress(before!, next!) { TripStore.save(next) }
        if next == nil || next?.stage == .arrived { location.stopTracking() }
        TripAlerts.shared.update(from: before, to: next)
    }

    private func sameProgress(_ a: TripSession, _ b: TripSession) -> Bool {
        a.plan == b.plan && a.stage == b.stage && a.legIndex == b.legIndex && a.delays == b.delays
            && a.cancelledLegIds == b.cancelledLegIds && a.replanReason == b.replanReason
    }
}
