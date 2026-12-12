/// Presentation aggregates for the exported selection, independent of B15/B35 calculation.
enum Best50ExportDistributionCalculator {
    static let rankOrder = RatingUtils.rankThresholds.reversed().map(\.rank)
    private static let starOrder = DXScoreStars.levels.map(String.init)

    static func calculate(_ entries: [RatingUtils.RatingEntry]) -> Best50ExportDistributions {
        let rankCounts = entries.reduce(into: [String: Int]()) { counts, entry in
            counts[RatingUtils.calculateRank(achievement: entry.achievement), default: 0] += 1
        }
        // Zero represents missing DX data; a recorded score below 85% is still zero stars.
        let validDxEntries = entries.filter { entry in
            entry.dxScore > 0 && entry.maxDxScore > 0 && entry.dxScore <= entry.maxDxScore
        }
        let starCounts = validDxEntries.reduce(into: [String: Int]()) { counts, entry in
            let stars = DXScoreStars.count(score: entry.dxScore, maximum: entry.maxDxScore)
            counts[String(stars), default: 0] += 1
        }

        return Best50ExportDistributions(
            ranks: distribution(total: entries.count, order: rankOrder, counts: rankCounts),
            dxStars: distribution(total: validDxEntries.count, order: starOrder, counts: starCounts)
        )
    }

    private static func distribution(
        total: Int,
        order: [String],
        counts: [String: Int]
    ) -> Best50ExportDistribution {
        Best50ExportDistribution(
            total: total,
            buckets: order.compactMap { key in
                guard let count = counts[key] else { return nil }
                return Best50ExportBucket(
                    key: key,
                    count: count,
                    proportion: Double(count) / Double(total)
                )
            }
        )
    }
}
