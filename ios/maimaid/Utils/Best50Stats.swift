import Foundation

/// Aggregate chart-constant, achievement and DX-score metrics for a Best 50 bucket.
struct Best50SummaryStats: Equatable, Sendable {
    let averageAchievement: Double
    /// Average DX-score rate in percent (0...100).
    let dxAchievement: Double
    let dxStars: Int
    let hasDxData: Bool
    let averageConstant: Double
}

enum Best50StatsCalculator {
    /// Entries without a recorded DX score are excluded from the DX average entirely
    /// instead of counting as zero.
    static func calculate(_ entries: [RatingUtils.RatingEntry]) -> Best50SummaryStats? {
        guard !entries.isEmpty else { return nil }

        let dxEntries = entries.filter { $0.dxScore > 0 && $0.maxDxScore > 0 }
        let averageDx = dxEntries.isEmpty
            ? 0
            : dxEntries.reduce(0.0) { partial, entry in
                partial + Double(entry.dxScore) / Double(entry.maxDxScore)
            } / Double(dxEntries.count)

        return Best50SummaryStats(
            averageAchievement: entries.reduce(0.0) { $0 + $1.achievement } / Double(entries.count),
            dxAchievement: averageDx * 100,
            dxStars: dxEntries.isEmpty ? 0 : RatingUtils.dxStars(rate: averageDx),
            hasDxData: !dxEntries.isEmpty,
            averageConstant: entries.reduce(0.0) { $0 + $1.level } / Double(entries.count)
        )
    }
}

extension RatingUtils {
    /// In-game DX star count for a chart's DX score.
    static func dxStars(dxScore: Int, maxDxScore: Int) -> Int {
        DXScoreStars.count(score: dxScore, maximum: maxDxScore)
    }

    /// The same DX star thresholds for an already averaged achievement rate (0...1).
    static func dxStars(rate: Double) -> Int {
        DXScoreStars.count(rate: rate)
    }
}
