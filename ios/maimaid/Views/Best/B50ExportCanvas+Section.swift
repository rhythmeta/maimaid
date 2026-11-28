import CoreGraphics

extension B50ExportCanvas {
    mutating func drawSection(_ entries: [RatingUtils.RatingEntry], title: String, isNew: Bool, top: CGFloat) {
        let accent = isNew ? B50ExportPalette.newAccent : B50ExportPalette.oldAccent
        let right = B50ExportLayout.width - 44
        let baseline = top + 35
        let captionBaseline = top + 48
        let ratingBounds = inkBounds("0123456789", size: 27, weight: 700)
        let captionBounds = inkBounds("NEW RATING OLD RATING", size: 8, weight: 500)
        let groupTop = baseline - ratingBounds.maxY
        let groupBottom = captionBaseline - captionBounds.minY
        let groupHeight = groupBottom - groupTop
        let center = (groupTop + groupBottom) / 2
        roundedRect(CGRect(x: 44, y: groupTop, width: 4, height: groupHeight), color: accent, radius: 2)
        let titleWidth = measure(title, size: 30, weight: 700)
        let titleBounds = inkBounds(title, size: 30, weight: 700)
        text(title, x: 60, baseline: center + titleBounds.midY, size: 30, color: palette.primary, weight: 700)
        let count = "B\(entries.count)"
        let countWidth = max(54, measure(count, size: 16, weight: 700) + 20)
        let countLeft = 60 + titleWidth + 15
        roundedRect(CGRect(x: countLeft, y: groupTop, width: countWidth, height: groupHeight),
                    color: alpha(accent, 0.086), radius: 7)
        let countBounds = inkBounds(count, size: 16, weight: 700)
        text(count, x: countLeft + countWidth / 2, baseline: center + countBounds.midY,
             size: 16, color: accent, weight: 700, alignment: .center)
        let rating = entries.reduce(0) { $0 + $1.rating }
        text(String(rating), x: right, baseline: baseline, size: 27, color: palette.primary,
             weight: 700, alignment: .right, tracking: -0.5)
        text(isNew ? "NEW RATING" : "OLD RATING", x: right - 1, baseline: captionBaseline,
             size: 8, color: palette.secondary, weight: 500, alignment: .right, tracking: 1.4)
        drawSectionMetrics(entries, rating: rating, baseline: baseline, captionBaseline: captionBaseline)
        for (index, entry) in entries.enumerated() {
            let left = B50ExportLayout.sectionPadding + CGFloat(index % B50ExportLayout.columns)
                * (B50ExportLayout.cardWidth + B50ExportLayout.cardSpacing)
            let cardTop = top + B50ExportLayout.sectionHeaderHeight + CGFloat(index / B50ExportLayout.columns)
                * (B50ExportLayout.cardHeight + B50ExportLayout.cardSpacing)
            drawSongCard(entry, left: left, top: cardTop)
        }
    }

    private mutating func drawSectionMetrics(
        _ entries: [RatingUtils.RatingEntry], rating: Int, baseline: CGFloat, captionBaseline: CGFloat
    ) {
        guard let stats = Best50StatsCalculator.calculate(entries) else { return }
        let metrics = [
            B50ExportSectionMetric(positionX: 684, value: number(stats.averageConstant, decimals: 2),
                                   label: "AVG. CONSTANT"),
            B50ExportSectionMetric(positionX: 832, value: number(stats.averageAchievement, decimals: 4) + "%",
                                   label: "AVG. ACHIEVEMENT"),
            B50ExportSectionMetric(positionX: 980,
                                   value: stats.hasDxData ? number(stats.dxAchievement, decimals: 2) + "%" : "—",
                                   label: "AVG. DX SCORE"),
            B50ExportSectionMetric(positionX: 1120, value: stats.hasDxData ? "\(stats.dxStars) ★" : "—",
                                   label: "AVG. DX STARS"),
            B50ExportSectionMetric(positionX: 1272,
                                   value: number(Double(rating) / Double(entries.count), decimals: 1),
                                   label: "AVG. RATING")
        ]
        for metric in metrics {
            text(metric.value, x: metric.positionX, baseline: baseline, size: 15, color: palette.secondary,
                 weight: 600, alignment: .right)
            text(metric.label, x: metric.positionX, baseline: captionBaseline, size: 7.5, color: palette.secondary,
                 alignment: .right, tracking: 0.8)
        }
    }
}
