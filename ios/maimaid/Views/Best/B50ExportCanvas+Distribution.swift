import CoreGraphics

extension B50ExportCanvas {
    mutating func drawDistribution(
        _ distribution: Best50ExportDistribution, title: String, x positionX: CGFloat, stars: Bool,
        centerY: CGFloat? = nil
    ) {
        let width: CGFloat = 415
        var size: CGFloat = 9
        var items = legendItems(distribution, stars: stars, size: size, width: width)
        if (items.last?.row ?? 0) > 1 {
            size = 8
            items = legendItems(distribution, stars: stars, size: size, width: width)
        }
        let emptyLabel = stars ? document.labels.noData : document.labels.noScores
        context.saveGState()
        defer { context.restoreGState() }
        if let centerY {
            context.translateBy(x: 0, y: distributionOffset(
                title: title, items: items, size: size, emptyLabel: emptyLabel, centerY: centerY
            ))
        }
        text(title, x: positionX, baseline: 180, size: 9, color: palette.secondary, weight: 600)
        let track = CGRect(x: positionX, y: 187, width: width, height: 8)
        roundedRect(track, color: palette.line, radius: 4)
        context.saveGState()
        context.addPath(CGPath(roundedRect: track, cornerWidth: 4, cornerHeight: 4, transform: nil))
        context.clip()
        var offset: CGFloat = 0
        for (index, bucket) in distribution.buckets.enumerated() {
            let segmentWidth = index == distribution.buckets.count - 1
                ? width - offset : width * bucket.proportion
            roundedRect(CGRect(x: positionX + offset, y: 187, width: segmentWidth, height: 8),
                        color: bucketColor(bucket.key, stars: stars))
            if index > 0 {
                line(from: CGPoint(x: positionX + offset, y: 187), to: CGPoint(x: positionX + offset, y: 195),
                     color: palette.header)
            }
            offset += segmentWidth
        }
        context.restoreGState()
        guard distribution.total > 0 else {
            text(emptyLabel, x: positionX, baseline: 210, size: 9, color: palette.subtle)
            return
        }
        for item in items {
            let baseline: CGFloat = items.last?.row == 0 ? 210 : 204 + CGFloat(item.row) * 12
            circle(x: positionX + item.offset + 2.5, y: baseline - 3, radius: 2.5, color: item.color)
            text(item.text, x: positionX + item.offset + 10, baseline: baseline,
                 size: size, color: palette.secondary, weight: 500)
        }
    }

    private mutating func distributionOffset(
        title: String, items: [B50ExportLegendItem], size: CGFloat, emptyLabel: String, centerY: CGFloat
    ) -> CGFloat {
        var top = min(187, 180 - inkBounds(title, size: 9, weight: 600).maxY)
        var bottom: CGFloat = 195
        if items.isEmpty {
            let bounds = inkBounds(emptyLabel, size: 9, weight: 400)
            top = min(top, 210 - bounds.maxY)
            bottom = max(bottom, 210 - bounds.minY)
        }
        for item in items {
            let baseline: CGFloat = items.last?.row == 0 ? 210 : 204 + CGFloat(item.row) * 12
            let bounds = inkBounds(item.text, size: size, weight: 500)
            top = min(top, baseline - bounds.maxY, baseline - 5.5)
            bottom = max(bottom, baseline - bounds.minY, baseline - 0.5)
        }
        return centerY - (top + bottom) / 2
    }

    mutating func legendItems(
        _ distribution: Best50ExportDistribution, stars: Bool, size: CGFloat, width: CGFloat
    ) -> [B50ExportLegendItem] {
        var row = 0
        var cursor: CGFloat = 0
        return distribution.buckets.map { bucket in
            let label = stars ? "\(bucket.key) ★" : bucket.key
            let value = "\(label) · \(bucket.count)"
            let itemWidth = 10 + measure(value, size: size, weight: 500)
            if cursor > 0, cursor + itemWidth > width {
                row += 1
                cursor = 0
            }
            let item = B50ExportLegendItem(text: value, color: bucketColor(bucket.key, stars: stars),
                                          offset: cursor, row: row)
            cursor += itemWidth + 13
            return item
        }
    }

    func bucketColor(_ key: String, stars: Bool) -> CGColor {
        if stars, let index = Int(key), B50ExportPalette.starColors.indices.contains(index) {
            return B50ExportPalette.starColors[index]
        }
        if let index = Best50ExportDistributionCalculator.rankOrder.firstIndex(of: key) {
            return B50ExportPalette.rankColors[index]
        }
        return palette.subtle
    }
}
