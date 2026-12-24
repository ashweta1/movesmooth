import MoveSmoothCore
import SwiftUI

struct OptionsView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        let options = model.planner.options
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(options, id: \.plan.id) { option in
                    Button {
                        model.planner.selected = option.plan
                        model.path.append(.detail)
                    } label: { OptionCard(option: option) }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("option")
                }
                DataNote(isSample: options.contains { $0.plan.hasSampleData })
            }
            .padding(16)
        }
        .background(Palette.background)
        .navigationTitle(model.planner.toText)
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct OptionCard: View {
    let option: RankedPlan

    var body: some View {
        let plan = option.plan
        Panel {
            if !tags.isEmpty { Text(tags).font(.subheadline.weight(.semibold)).foregroundStyle(Palette.primary) }
            HStack {
                Text(plan.durationMinutes.asDuration).font(.title2.bold())
                Spacer()
                Text(plan.price.asText()).font(.title2)
            }
            TripStrip(plan: plan).padding(.vertical, 6)
            Text("Leave \(plan.leaveAt.asDayAndTime(now: .now)), arrive \(plan.arriveAt.asTime)").font(.subheadline)
            Text(FormatKt.changesText(changes: plan.changes) + (plan.walkMinutes > 0 ? " · \(plan.walkMinutes) min walking" : ""))
                .font(.subheadline)
                .foregroundStyle(Palette.quiet)
        }
        .foregroundStyle(Palette.ink)
    }

    private var tags: String {
        PlanTag.entries.filter { option.tags.contains($0) }.map(\.label).joined(separator: " · ")
    }
}
