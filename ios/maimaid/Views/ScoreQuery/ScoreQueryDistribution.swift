import Foundation

/// 成绩查询顶部汇总卡的分布维度，分档数与游戏内档位一致（评级 5 档、星数 7 档、连击 5 档、同步 6 档）。
enum ScoreQueryDistributionDimension: Int, CaseIterable, Sendable {
    case rank
    case dxStar
    case combo
    case sync

    var bucketCount: Int {
        switch self {
        case .rank, .combo: return 5
        case .dxStar: return DXScoreStars.levels.count
        case .sync: return 6
        }
    }

    /// 分档顺序：评级 SSS+/SSS/SS+/SS/S+以下；星数 6★→0★；连击 AP+/AP/FC+/FC/无；
    /// 同步 FDX+/FDX/FS+/FS/SYNC/无。
    func bucketIndex(entry: ScoreQueryView.ScoreEntry) -> Int {
        switch self {
        case .rank:
            switch entry.rank.trimmingCharacters(in: .whitespaces).uppercased() {
            case "SSS+": return 0
            case "SSS": return 1
            case "SS+": return 2
            case "SS": return 3
            default: return 4
            }
        case .dxStar:
            let stars = RatingUtils.dxStars(dxScore: entry.dxScore, maxDxScore: entry.maxDxScore)
            return bucketCount - 1 - stars
        case .combo:
            guard let fc = entry.fc, !fc.isEmpty else { return 4 }
            switch ThemeUtils.normalizeFC(fc) {
            case "AP+": return 0
            case "AP": return 1
            case "FC+": return 2
            case "FC": return 3
            default: return 4
            }
        case .sync:
            guard let fs = entry.fs, !fs.isEmpty else { return 5 }
            switch ThemeUtils.normalizeFS(fs) {
            case "FDX+": return 0
            case "FDX": return 1
            case "FS+": return 2
            case "FS": return 3
            case "SYNC": return 4
            default: return 5
            }
        }
    }
}

struct ScoreQueryDistribution: Equatable, Sendable {
    let total: Int
    private let buckets: [ScoreQueryDistributionDimension: [Int]]

    init(total: Int = 0, buckets: [ScoreQueryDistributionDimension: [Int]] = [:]) {
        self.total = total
        self.buckets = buckets
    }

    func counts(_ dimension: ScoreQueryDistributionDimension) -> [Int] {
        buckets[dimension] ?? Array(repeating: 0, count: dimension.bucketCount)
    }

    static func make(entries: [ScoreQueryView.ScoreEntry]) -> ScoreQueryDistribution {
        guard !entries.isEmpty else { return ScoreQueryDistribution() }
        var buckets = Dictionary(
            uniqueKeysWithValues: ScoreQueryDistributionDimension.allCases.map {
                ($0, Array(repeating: 0, count: $0.bucketCount))
            }
        )
        for entry in entries {
            for dimension in ScoreQueryDistributionDimension.allCases {
                buckets[dimension]?[dimension.bucketIndex(entry: entry)] += 1
            }
        }
        return ScoreQueryDistribution(total: entries.count, buckets: buckets)
    }
}
