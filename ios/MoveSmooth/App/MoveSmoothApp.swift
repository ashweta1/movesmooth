import SwiftUI

@main
struct MoveSmoothApp: App {
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .tint(Palette.primary)
        }
        .onChange(of: scenePhase) { _, phase in
            // iOS only lets location tracking begin while the app is on screen, so this is
            // where a trip planned earlier picks up its tracking.
            if phase == .active { model.tracker.resume() }
        }
    }
}
