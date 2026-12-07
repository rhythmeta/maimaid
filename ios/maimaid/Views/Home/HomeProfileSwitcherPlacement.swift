import CoreGraphics

struct HomeProfileSwitcherPlacement {
    private static let shadowGutter: CGFloat = 16
    let options: CGRect
    let opensAbove: Bool

    init(anchor: CGRect, viewport: CGSize) {
        let gap: CGFloat = 8
        let bottom = max(0, viewport.height - gap)
        let optionsBelow = max(0, anchor.maxY + gap)
        let optionsAbove = min(bottom, anchor.minY - gap)
        let spaceBelow = max(0, bottom - optionsBelow)
        let spaceAbove = max(0, optionsAbove)
        opensAbove = spaceBelow < 72 && spaceAbove > spaceBelow
        let height = min(384, opensAbove ? spaceAbove : spaceBelow)
        options = CGRect(
            x: anchor.minX,
            y: opensAbove ? optionsAbove - height : optionsBelow,
            width: anchor.width,
            height: height
        )
    }

    func optionsFrame(contentHeight: CGFloat?) -> CGRect {
        let height = min(options.height, max(0, contentHeight ?? options.height))
        return CGRect(
            x: options.minX,
            y: opensAbove ? options.maxY - height : options.minY,
            width: options.width,
            height: height
        )
    }

    func shadowFrame(for list: CGRect) -> CGRect {
        list.insetBy(dx: -Self.shadowGutter, dy: -Self.shadowGutter)
    }
}
