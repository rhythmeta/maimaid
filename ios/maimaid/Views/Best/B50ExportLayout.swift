import CoreGraphics

/// Shared logical coordinates for both platforms' 4K export template.
enum B50ExportLayout {
    static let width: CGFloat = 1460
    static let outputWidth: CGFloat = 3840
    static let columns = 5
    static let sectionPadding: CGFloat = 44
    static let cardSpacing: CGFloat = 12
    static let cardWidth = (width - sectionPadding * 2 - cardSpacing * CGFloat(columns - 1)) / CGFloat(columns)
    static let cardHeight: CGFloat = 108
    static let jacketSize: CGFloat = 80
    static let headerHeight: CGFloat = 220
    static let sectionHeaderHeight: CGFloat = 76
    static let footerHeight: CGFloat = 100

    static func sectionHeight(_ count: Int) -> CGFloat {
        guard count > 0 else { return 0 }
        let rows = (count + columns - 1) / columns
        return sectionHeaderHeight + CGFloat(rows) * (cardHeight + cardSpacing) + 12
    }

    static func height(newCount: Int, oldCount: Int) -> CGFloat {
        let empty = newCount + oldCount == 0
        return headerHeight + (empty ? 240 : 24)
            + sectionHeight(newCount) + sectionHeight(oldCount) + footerHeight
    }
}
