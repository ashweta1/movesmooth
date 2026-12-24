import CoreLocation
import MapKit
import MoveSmoothCore

/// Address and business search through Apple Maps, which needs no key.
enum PlaceSearch {
    static let suggestions = SampleNetwork.shared.places

    /// Results lean toward the Bay Area, because that is what the sample network covers.
    private static let bayArea = MKCoordinateRegion(
        center: CLLocationCoordinate2D(latitude: 37.6, longitude: -122.2),
        span: MKCoordinateSpan(latitudeDelta: 1.5, longitudeDelta: 1.6)
    )

    static func search(_ text: String) async -> [Place] {
        let query = text.trimmingCharacters(in: .whitespaces)
        guard query.count >= 2 else { return suggestions }
        let known = suggestions.filter {
            $0.name.localizedCaseInsensitiveContains(query) || $0.address.localizedCaseInsensitiveContains(query)
        }
        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = query
        request.region = bayArea
        let found = (try? await MKLocalSearch(request: request).start())?.mapItems ?? []
        let places = found.map { item in
            Place(
                name: item.name ?? query,
                address: item.placemark.title ?? "",
                point: GeoPoint(lat: item.placemark.coordinate.latitude, lng: item.placemark.coordinate.longitude)
            )
        }
        return Array((known + places).prefix(6))
    }

    static func describe(_ point: GeoPoint) async -> Place {
        let mark = try? await CLGeocoder().reverseGeocodeLocation(CLLocation(latitude: point.lat, longitude: point.lng)).first
        return Place(name: "Current location", address: mark?.name ?? "", point: point)
    }
}
