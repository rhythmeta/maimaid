import CoreGraphics

enum ConstantTableExportLayout {
    static let width: CGFloat = 1460
    static let outputWidth: CGFloat = 3840
    static let columns = 12
    static let jacketSize: CGFloat = 94
    static let maximumEdge: CGFloat = 16383
    static let maximumPixels: CGFloat = 56_000_000

    static func rowHeight(includesScores: Bool) -> CGFloat { includesScores ? 165 : 129 }

    static func sectionHeight(count: Int, includesScores: Bool) -> CGFloat {
        CGFloat((count + columns - 1) / columns) * rowHeight(includesScores: includesScores) + 28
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
