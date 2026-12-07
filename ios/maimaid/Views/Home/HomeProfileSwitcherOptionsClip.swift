import SwiftUI

@Animatable
nonisolated struct HomeProfileSwitcherOptionsClip: Shape {
    var reveal: CGFloat
    @AnimatableIgnored var expandedBounds: CGRect

    func path(in rect: CGRect) -> Path {
        let progress = min(1, max(0, reveal))
        let top = rect.minY + (expandedBounds.minY - rect.minY) * progress
        let bottom = rect.maxY + (expandedBounds.maxY - rect.maxY) * progress
        return Path(CGRect(x: rect.minX, y: top, width: rect.width, height: max(0, bottom - top)))
    }
}
