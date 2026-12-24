import MoveSmoothCore
import SwiftUI

struct SettingsView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        @Bindable var settings = model.settings
        Form {
            Section {
                SecureField("Key", text: $settings.googleKey)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
            } header: {
                Text("Google Maps key")
            } footer: {
                Text(settings.googleKey.isEmpty
                    ? "Without a key, the app shows sample times."
                    : "Using real routes and timetables. The key stays on this iPhone.")
            }
            Section {
                Picker("Ride app", selection: $settings.rideApp) {
                    ForEach(RideProviderId.entries, id: \.name) { Text($0.displayName).tag($0) }
                }
            } footer: {
                Text("You confirm and pay in the ride app. Move Smooth never sees your payment details.")
            }
            Section {
                Picker("Longest walk", selection: Binding(
                    get: { settings.preferences.maxWalkMinutes },
                    set: { settings.setLongestWalk($0) }
                )) {
                    ForEach([Int32(5), 10, 20, 30], id: \.self) { Text("\($0) min").tag($0) }
                }
            }
        }
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
    }
}
