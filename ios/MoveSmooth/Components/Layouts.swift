import SwiftUI

/// Places items left to right and wraps to a new row when one is full.
struct FlowLayout: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? .infinity
        let spots = positions(width, subviews)
        let height = zip(spots, subviews).map { $0.y + $1.sizeThatFits(.unspecified).height }.max() ?? 0
        let used = zip(spots, subviews).map { $0.x + $1.sizeThatFits(.unspecified).width }.max() ?? 0
        return CGSize(width: proposal.width ?? used, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (spot, view) in zip(positions(bounds.width, subviews), subviews) {
            view.place(at: CGPoint(x: bounds.minX + spot.x, y: bounds.minY + spot.y), proposal: .unspecified)
        }
    }

    private func positions(_ width: CGFloat, _ subviews: Subviews) -> [CGPoint] {
        var x: CGFloat = 0, y: CGFloat = 0, rowHeight: CGFloat = 0
        return subviews.map { view in
            let size = view.sizeThatFits(.unspecified)
            if x > 0, x + size.width > width { x = 0; y += rowHeight + spacing; rowHeight = 0 }
            defer { x += size.width + spacing; rowHeight = max(rowHeight, size.height) }
            return CGPoint(x: x, y: y)
        }
    }
}

/// One row whose items share the width in proportion to their weights.
struct ProportionalRow: Layout {
    let weights: [CGFloat]
    var spacing: CGFloat = 4

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let height = subviews.map { $0.sizeThatFits(.unspecified).height }.max() ?? 0
        return CGSize(width: proposal.width ?? 200, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let free = bounds.width - spacing * CGFloat(max(subviews.count - 1, 0))
        let total = max(weights.reduce(0, +), 1)
        var x = bounds.minX
        for (weight, view) in zip(weights, subviews) {
            let width = max(free * weight / total, 0)
            view.place(at: CGPoint(x: x, y: bounds.minY), proposal: ProposedViewSize(width: width, height: bounds.height))
            x += width + spacing
        }
    }
}
