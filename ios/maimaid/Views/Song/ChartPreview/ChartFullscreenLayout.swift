import Foundation

nonisolated struct ChartFullscreenLayout {
    static let margin: CGFloat = 12
    let width: CGFloat
    let height: CGFloat
    let leading: CGFloat
    let trailing: CGFloat
    let rotation: Double

    init(size: CGSize, top: CGFloat, bottom: CGFloat, left: CGFloat, right: CGFloat, reversed: Bool) {
        let portrait = size.height > size.width
        width = max(size.width, size.height)
        height = min(size.width, size.height)
        rotation = portrait ? (reversed ? -90 : 90) : 0
        leading = Self.margin + (portrait ? (reversed ? bottom : top) : left)
        trailing = Self.margin + (portrait ? (reversed ? top : bottom) : right)
    }

    var side: CGFloat { min(height, width * 0.6) }

    /// Fit the lower-left corner of the lane just outside the disc.
    func laneWidth(bottom: CGFloat) -> CGFloat {
        let radius = side / 2 + 4
        let distance = min(radius, max(0, height / 2 - bottom))
        return max(0, width / 2 - trailing - sqrt(radius * radius - distance * distance))
    }
}
