import CoreLocation
import MoveSmoothCore

@MainActor
final class LocationService: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var waiting: [CheckedContinuation<GeoPoint?, Never>] = []
    private var onMove: ((GeoPoint) -> Void)?

    /// Arrival is judged within about 60 m, so a vague fix would do more harm than good.
    private let maxErrorMeters = 150.0

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
    }

    var isAllowed: Bool {
        manager.authorizationStatus == .authorizedWhenInUse || manager.authorizationStatus == .authorizedAlways
    }

    var isTracking: Bool { onMove != nil }

    /// Asks for permission the first time. Nil if it is refused or no position can be found.
    func current() async -> GeoPoint? {
        await withCheckedContinuation { continuation in
            waiting.append(continuation)
            switch manager.authorizationStatus {
            case .notDetermined: manager.requestWhenInUseAuthorization()
            case .denied, .restricted: answer(nil)
            default: manager.requestLocation()
            }
        }
    }

    /// Keeps going with the screen locked. iOS shows its blue location sign the whole time.
    func track(_ handler: @escaping (GeoPoint) -> Void) {
        guard isAllowed, !isTracking else { return }
        onMove = handler
        manager.distanceFilter = 15
        manager.pausesLocationUpdatesAutomatically = false
        manager.allowsBackgroundLocationUpdates = true
        manager.showsBackgroundLocationIndicator = true
        manager.startUpdatingLocation()
    }

    func stopTracking() {
        guard isTracking else { return }
        onMove = nil
        manager.stopUpdatingLocation()
        manager.allowsBackgroundLocationUpdates = false
    }

    private func answer(_ point: GeoPoint?) {
        let asked = waiting
        waiting = []
        asked.forEach { $0.resume(returning: point) }
    }

    // iOS calls these on the main thread, because that is where the manager was created.

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        MainActor.assumeIsolated {
            guard !waiting.isEmpty, self.manager.authorizationStatus != .notDetermined else { return }
            if isAllowed { self.manager.requestLocation() } else { answer(nil) }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let latest = locations.last else { return }
        let point = GeoPoint(lat: latest.coordinate.latitude, lng: latest.coordinate.longitude)
        let error = latest.horizontalAccuracy
        MainActor.assumeIsolated {
            answer(point)
            if error >= 0, error <= maxErrorMeters { onMove?(point) }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        MainActor.assumeIsolated { answer(nil) }
    }
}
