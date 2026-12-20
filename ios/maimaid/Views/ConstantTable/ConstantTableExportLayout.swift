import CoreGraphics

enum ConstantTableExportLayout {
    static let width: CGFloat = 1460
    static let outputWidth: CGFloat = 3840
    static let columns = 12
    static let jacketSize: CGFloat = 94
    static let columnStride: CGFloat = 104.5
    static let maximumEdge: CGFloat = 16383
    static let maximumPixels: CGFloat = 56_000_000

    static func rowHeight(includesScores: Bool) -> CGFloat { includesScores ? 165 : 129 }

    static func sectionHeight(count: Int, includesScores: Bool) -> CGFloat {
        CGFloat((count + columns - 1) / columns) * rowHeight(includesScores: includesScores) + 28
    }

    /// Pack whole groups in reading order. Multi-row groups always fill the available width.
    static func sectionFrames(counts: [Int], includesScores: Bool) -> [CGRect] {
        let availableWidth = width - 2 * 44
        var left: CGFloat = 0
        var top: CGFloat = 0
        var bottom: CGFloat = 0
        return counts.map { count in
            let columnsUsed = min(columns, max(1, count))
            let groupWidth = 128 + jacketSize + CGFloat(columnsUsed - 1) * columnStride
            if left + groupWidth > availableWidth {
                left = 0
                top = bottom
            }
            let frame = CGRect(x: left, y: top, width: groupWidth,
                               height: sectionHeight(count: max(1, count), includesScores: includesScores))
            left = frame.maxX + 32
            bottom = frame.maxY
            return frame
        }
    }

    /// Keep normal tables at 4K while respecting WebP's edge limit and bounded bitmap memory.
    static func outputScale(height: CGFloat) -> CGFloat {
        min(outputWidth / width, maximumEdge / height, (maximumPixels / (width * height)).squareRoot())
    }

    static func outputSize(height: CGFloat) -> CGSize {
        let scale = outputScale(height: height)
        return CGSize(width: (width * scale).rounded(), height: (height * scale).rounded())
    }
}
