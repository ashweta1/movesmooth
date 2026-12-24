import MoveSmoothCore
import SwiftUI

struct HomeView: View {
    @Environment(AppModel.self) private var model
    @FocusState private var focus: PlannerModel.Field?
    @State private var isPickingTime = false

    private var planner: PlannerModel { model.planner }
    private var settings: SettingsStore { model.settings }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                if let trip = model.tracker.session { activeTrip(trip) }
                places
                if let message = planner.message {
                    Text(message).font(.subheadline).foregroundStyle(Palette.quiet).padding(.top, 4)
                }
                // Suggestions stay out of the way once both ends are chosen.
                if focus != nil || planner.to == nil { suggestions }
                choices
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 16)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Palette.background)
        .safeAreaInset(edge: .bottom) {
            Button(planner.isPlanning ? "Finding options…" : "Show options") {
                focus = nil
                Task { await model.findOptions() }
            }
            .buttonStyle(BigButtonStyle())
            .disabled(!planner.canPlan)
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .background(Palette.background)
        }
        .navigationTitle("Where to?")
        .toolbar {
            Button("Settings", systemImage: "gearshape") { model.path.append(.settings) }
        }
        .sheet(isPresented: $isPickingTime) { ArriveBySheet(arriveBy: Bindable(planner).arriveBy) }
    }

    private var places: some View {
        Panel {
            HStack {
                placeField("From", .from, planner.fromText)
                Button("Use my current location", systemImage: "location.fill") {
                    focus = nil
                    Task { await planner.useCurrentLocation() }
                }
                .labelStyle(.iconOnly)
                .frame(width: 44, height: 44)
                .disabled(planner.isLocating)
            }
            Divider()
            placeField("To", .to, planner.toText)
        }
    }

    private func placeField(_ label: String, _ field: PlannerModel.Field, _ text: String) -> some View {
        HStack(spacing: 12) {
            Text(label).font(.subheadline).foregroundStyle(Palette.quiet).frame(width: 44, alignment: .leading)
            TextField(field == .from ? "Starting address" : "Destination", text: Binding(get: { text }, set: { planner.edit(field, $0) }))
                .focused($focus, equals: field)
                .autocorrectionDisabled()
                .submitLabel(.done)
                .frame(minHeight: 44)
                .accessibilityLabel(label)
                .accessibilityIdentifier("field-\(label)")
        }
    }

    private var suggestions: some View {
        // With no field selected, a tap on a suggestion means "take me there".
        let field = focus ?? .to
        return VStack(alignment: .leading, spacing: 8) {
            SectionTitle(text: field == .from ? "Start from" : "Go to")
            Panel {
                if planner.suggestions.isEmpty { Text("No matches. Try a street address.").foregroundStyle(Palette.quiet) }
                ForEach(Array(planner.suggestions.enumerated()), id: \.offset) { _, place in
                    Button {
                        planner.choose(place, for: field)
                        focus = nil
                    } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(place.name).foregroundStyle(Palette.ink)
                            Text(place.address).font(.footnote).foregroundStyle(Palette.quiet)
                        }
                        .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
                        .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    @ViewBuilder
    private var choices: some View {
        SectionTitle(text: "When")
        FlowLayout {
            Chip(title: "Leave now", isOn: planner.arriveBy == nil) { planner.arriveBy = nil }
            Chip(title: arriveByTitle, isOn: planner.arriveBy != nil) { isPickingTime = true }
        }
        SectionTitle(text: "What matters most")
        FlowLayout {
            ForEach(Priority.entries, id: \.name) { priority in
                Chip(title: priority.label, isOn: settings.preferences.priority == priority) { settings.setPriority(priority) }
            }
        }
        SectionTitle(text: "Ways to travel")
        FlowLayout {
            ForEach(TravelMode.entries, id: \.name) { mode in
                Chip(title: mode.label, symbol: mode.symbol, isOn: settings.preferences.allowedModes.contains(mode)) { settings.toggle(mode) }
            }
        }
    }

    private var arriveByTitle: String {
        guard let time = planner.arriveBy else { return "Arrive by…" }
        return "Arrive by \(Int64(time.timeIntervalSince1970 * 1000).asTime)"
    }

    private func activeTrip(_ trip: TripSession) -> some View {
        Button { model.path.append(.trip) } label: {
            Panel(color: Palette.highlight) {
                Text("On your way to \(trip.plan.destination.name)").font(.headline)
                Text("Tap to go back to your trip").font(.subheadline)
            }
            .foregroundStyle(Palette.ink)
        }
        .buttonStyle(.plain)
    }
}

private struct ArriveBySheet: View {
    @Binding var arriveBy: Date?
    @State private var time = Date().addingTimeInterval(2 * 60 * 60)
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 16) {
            DatePicker("Arrive by", selection: $time, displayedComponents: .hourAndMinute)
                .datePickerStyle(.wheel)
                .labelsHidden()
            Button("Set arrival time") {
                arriveBy = next(time)
                dismiss()
            }
            .buttonStyle(BigButtonStyle())
        }
        .padding(16)
        .presentationDetents([.height(340)])
    }

    /// A time that has already gone today means tomorrow.
    private func next(_ picked: Date) -> Date {
        let parts = Calendar.current.dateComponents([.hour, .minute], from: picked)
        return Calendar.current.nextDate(after: Date(), matching: parts, matchingPolicy: .nextTime) ?? picked
    }
}
