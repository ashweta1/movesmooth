import MoveSmoothCore
import SwiftUI

struct Panel<Content: View>: View {
    var color = Palette.panel
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 4) { content }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(color, in: .rect(cornerRadius: 16))
    }
}

struct SectionTitle: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(Palette.quiet)
            .padding(.top, 12)
            .accessibilityAddTraits(.isHeader)
    }
}

struct Chip: View {
    let title: String
    var symbol: String?
    let isOn: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if let symbol { Image(systemName: symbol) }
                Text(title)
            }
            .font(.subheadline.weight(.medium))
            .padding(.horizontal, 14)
            .frame(minHeight: 44)
            .foregroundStyle(isOn ? Palette.onPrimary : Palette.ink)
            .background(isOn ? Palette.primary : Palette.panel, in: .capsule)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

struct BigButtonStyle: ButtonStyle {
    var isPrimary = true
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .frame(maxWidth: .infinity, minHeight: 52)
            .foregroundStyle(isPrimary ? Palette.onPrimary : Palette.primary)
            .background(isPrimary ? Palette.primary : Palette.panel, in: .rect(cornerRadius: 14))
            .opacity(!isEnabled ? 0.4 : configuration.isPressed ? 0.8 : 1)
    }
}

/// The whole trip as one line, each part coloured by mode and sized by how long it takes.
struct TripStrip: View {
    let plan: TripPlan

    var body: some View {
        // A floor keeps short walks wide enough to show their icon.
        let weights = plan.legs.map { CGFloat(max($0.durationMinutes, plan.durationMinutes / 7 + 1)) }
        ProportionalRow(weights: weights, spacing: 4) {
            ForEach(plan.legs, id: \.id) { leg in
                VStack(spacing: 4) {
                    Image(systemName: leg.mode.symbol).font(.footnote).foregroundStyle(leg.mode.color).frame(height: 18)
                    Capsule().fill(leg.mode.color).frame(height: 6)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Route: " + plan.legs.map { "\($0.mode.label) \($0.durationMinutes) minutes" }.joined(separator: ", then "))
    }
}

struct LegRow: View {
    let leg: Leg
    let rideApp: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: leg.mode.symbol)
                .font(.footnote)
                .foregroundStyle(leg.mode.color)
                .frame(width: 36, height: 36)
                .background(Palette.muted, in: .circle)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(leg.title(rideApp: rideApp)).font(.body.weight(.medium)).foregroundStyle(Palette.ink)
                Text(facts).font(.subheadline).foregroundStyle(Palette.quiet)
                if let hint = leg.paymentHint() { Text(hint).font(.footnote).foregroundStyle(Palette.quiet) }
            }
            Spacer(minLength: 0)
            Text(leg.departAt.asTime).font(.subheadline).foregroundStyle(Palette.ink)
        }
        .padding(.vertical, 8)
        .accessibilityElement(children: .combine)
    }

    private var facts: String {
        [leg.durationMinutes.asDuration, leg.price.isFree ? nil : leg.price.asText(), leg.headsign]
            .compactMap { $0 }.joined(separator: " · ")
    }
}

/// Every leg in a panel, with a line between them.
struct LegList: View {
    let legs: [Leg]
    let rideApp: String

    var body: some View {
        Panel {
            ForEach(Array(legs.enumerated()), id: \.element.id) { index, leg in
                if index > 0 { Divider() }
                LegRow(leg: leg, rideApp: rideApp)
            }
        }
    }
}

/// Says where the times come from, so nobody mistakes sample times for real ones.
struct DataNote: View {
    let isSample: Bool

    var body: some View {
        Text(isSample
            ? "Sample times and estimated prices. To see real ones, add a Google Maps key in Settings."
            : "Routes and times from Google Maps. Ride prices and some fares are estimates. Live delays aren't connected yet.")
            .font(.footnote)
            .foregroundStyle(Palette.quiet)
    }
}
