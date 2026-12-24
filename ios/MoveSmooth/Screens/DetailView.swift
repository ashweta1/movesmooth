import MoveSmoothCore
import SwiftUI

struct DetailView: View {
    @Environment(AppModel.self) private var model
    @State private var isStarting = false

    var body: some View {
        if let plan = model.planner.selected { content(plan) }
    }

    private func content(_ plan: TripPlan) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Panel {
                    Text("Leave \(plan.leaveAt.asDayAndTime(now: .now))").font(.title2.bold())
                    Text("Arrive \(plan.arriveAt.asTime) · \(plan.durationMinutes.asDuration) · \(plan.price.asText())")
                    TripStrip(plan: plan).padding(.top, 8)
                }
                LegList(legs: plan.legs, rideApp: model.settings.rideApp.displayName)
                DataNote(isSample: plan.hasSampleData)
            }
            .foregroundStyle(Palette.ink)
            .padding(16)
        }
        .background(Palette.background)
        .safeAreaInset(edge: .bottom) {
            Button(model.tracker.session == nil ? "Track this trip" : "Switch to this plan") {
                isStarting = true
                Task {
                    await model.startTrip(plan)
                    isStarting = false
                }
            }
            .buttonStyle(BigButtonStyle())
            .disabled(isStarting)
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .background(Palette.background)
        }
        .navigationTitle("Your plan")
        .navigationBarTitleDisplayMode(.inline)
    }
}
