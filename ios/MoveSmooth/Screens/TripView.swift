import MoveSmoothCore
import SwiftUI

struct TripView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        if let session = model.tracker.session { content(session) }
    }

    private func content(_ session: TripSession) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if session.stage != .arrived {
                    Text("Arriving around \(session.plan.arriveAt.asTime)").font(.subheadline).foregroundStyle(Palette.quiet)
                }
                TripAlertPanel(session: session)
                NextStep(session: session)
                if !session.remainingLegs.isEmpty {
                    SectionTitle(text: "Then")
                    LegList(legs: session.remainingLegs, rideApp: model.settings.rideApp.displayName)
                }
                DataNote(isSample: session.plan.hasSampleData)
                #if DEBUG
                TryDisruptions(session: session)
                #endif
            }
            .padding(16)
        }
        .background(Palette.background)
        .navigationTitle(session.plan.destination.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if session.stage != .arrived { Button("End trip") { model.endTrip() } }
        }
    }
}

/// The heart of the app: one thing to do, one button to help, one button to say it's done.
private struct NextStep: View {
    @Environment(AppModel.self) private var model
    let session: TripSession

    var body: some View {
        // The session's clock moves with every tick, which is what keeps the countdown fresh.
        let guidance = Guide.shared.guidanceFor(session: session, now: session.updatedAt)
        let isUrgent = guidance.urgency == .now

        Panel(color: isUrgent ? Palette.primary : Palette.panel) {
            Image(systemName: session.currentLeg.mode.symbol).font(.largeTitle).accessibilityHidden(true)
            Text(guidance.headline(session: session)).font(.title.bold()).padding(.top, 8).accessibilityIdentifier("headline")
            Text(guidance.detail(session: session))
        }
        .foregroundStyle(isUrgent ? Palette.onPrimary : Palette.ink)

        if guidance.action == .orderRide {
            Button("Open \(model.settings.rideApp.displayName)") {
                ExternalApps.openRide(model.rideProvider.handoff(leg: session.currentLeg))
            }
            .buttonStyle(BigButtonStyle())
        } else if guidance.action == .openDirections {
            Button("Directions") { ExternalApps.openDirections(session.currentLeg) }.buttonStyle(BigButtonStyle())
        }
        // No wallet button here: an iPhone pays at the reader without opening an app first.

        Button(session.confirmLabel()) {
            if session.stage == .arrived { model.endTrip() } else { model.tracker.stepDone() }
        }
        .buttonStyle(BigButtonStyle(isPrimary: false))
        .accessibilityIdentifier("confirm")
    }
}

private struct TripAlertPanel: View {
    @Environment(AppModel.self) private var model
    let session: TripSession

    var body: some View {
        let late = session.plan.legs.dropFirst(Int(session.legIndex)).first { delay($0) > 0 }
        if session.replanReason != nil || late != nil {
            Panel(color: Palette.alert) {
                if let late {
                    Text("\(late.line ?? late.mode.label) is \(delay(late)) min late").font(.headline)
                    if session.replanReason == nil { Text("Your times are updated.") }
                }
                if let reason = session.replanReason {
                    Text(reason.message()).font(.headline)
                    Button(model.planner.isPlanning ? "Finding options…" : "See new options") {
                        Task { await model.replan() }
                    }
                    .buttonStyle(BigButtonStyle())
                    .disabled(model.planner.isPlanning)
                    .padding(.top, 8)
                    if let message = model.planner.message { Text(message) }
                }
            }
            .foregroundStyle(Palette.onAlert)
        }
    }

    private func delay(_ leg: Leg) -> Int32 { session.delays[leg.id]?.int32Value ?? 0 }
}

#if DEBUG
/// Lets you see how the app reacts to trouble before a live feed is connected.
private struct TryDisruptions: View {
    @Environment(AppModel.self) private var model
    let session: TripSession

    var body: some View {
        let open = session.plan.legs.dropFirst(Int(session.legIndex) + (session.stage == .moving ? 1 : 0))
        if let target = open.first(where: { $0.hasTimetable }) {
            SectionTitle(text: "Try it (test builds only)")
            FlowLayout {
                Chip(title: "12 min late", isOn: false) { model.tracker.simulate(LiveUpdateDelay(legId: target.id, minutes: 12)) }
                Chip(title: "Cancelled", isOn: false) { model.tracker.simulate(LiveUpdateCancelled(legId: target.id)) }
            }
        }
    }
}
#endif
