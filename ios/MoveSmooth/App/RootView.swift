import SwiftUI

struct RootView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        @Bindable var model = model
        NavigationStack(path: $model.path) {
            HomeView()
                .navigationDestination(for: Route.self) { route in
                    switch route {
                    case .options: OptionsView()
                    case .detail: DetailView()
                    case .trip: TripView()
                    case .settings: SettingsView()
                    }
                }
        }
    }
}
