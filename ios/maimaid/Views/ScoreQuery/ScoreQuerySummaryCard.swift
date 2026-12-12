import SwiftUI

/// 成绩查询顶部的汇总卡：分段标签切换「评级 / 星数 / 连击 / 同步」，
/// 下方是该维度的色块分布条和分档计数。仅展示，不参与筛选。
struct ScoreQuerySummaryCard: View {
    private let distribution: ScoreQueryDistribution
    @AppStorage(AppStorageKeys.scoreQuerySummaryTab) private var selectedTab = 0

    init(entries: [ScoreQueryView.ScoreEntry]) {
        distribution = .make(entries: entries)
    }

    private var dimension: ScoreQueryDistributionDimension {
        ScoreQueryDistributionDimension(rawValue: selectedTab) ?? .rank
    }

    private var counts: [Int] { distribution.counts(dimension) }

    private var colors: [Color] { ScoreQuerySummaryPalette.colors(for: dimension) }

    private var labels: [String] { ScoreQuerySummaryPalette.labels(for: dimension) }

    var body: some View {
        VStack(spacing: 14) {
            Picker("scoreQuery.summary.title", selection: $selectedTab) {
                ForEach(ScoreQueryDistributionDimension.allCases, id: \.rawValue) { dimension in
                    Text(ScoreQuerySummaryPalette.tabTitle(for: dimension)).tag(dimension.rawValue)
                }
            }
            .pickerStyle(.segmented)
            .labelsHidden()

            Text("scoreQuery.summary.total \(distribution.total)")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)

            ScoreQueryDistributionBar(counts: counts, colors: colors)

            HStack(spacing: 4) {
                ForEach(counts.indices, id: \.self) { index in
                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 4) {
                            Circle()
                                .fill(colors[index])
                                .frame(width: 7, height: 7)
                            Text(labels[index])
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                        Text("\(counts[index])")
                            .font(.system(size: 18, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .lineLimit(1)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
        }
        .padding(16)
    }

    /// 和列表分组单元格一致的圆角（iOS 26 的 insetGrouped section 形状）。
    static let cornerRadius: CGFloat = 26
}

/// 色块条：按数量分配宽度，但每档至少 [ScoreQueryDistributionBar.minimumWidth]。
/// 色块条的尺寸常量：放在非 MainActor 的类型里，供 `Layout` 的 nonisolated 方法读取。
private enum ScoreQueryBarMetrics {
    nonisolated static let height: CGFloat = 14
    nonisolated static let spacing: CGFloat = 3
    nonisolated static let minimumWidth: CGFloat = 8
}

private struct ScoreQueryDistributionBar: View {
    let counts: [Int]
    let colors: [Color]

    var body: some View {
        if counts.allSatisfy({ $0 == 0 }) {
            RoundedRectangle(cornerRadius: 4)
                .fill(Color.primary.opacity(0.08))
                .frame(height: ScoreQueryBarMetrics.height)
        } else {
            ScoreQueryDistributionBarLayout(
                counts: counts,
                spacing: ScoreQueryBarMetrics.spacing,
                minimumWidth: ScoreQueryBarMetrics.minimumWidth
            ) {
                ForEach(counts.indices, id: \.self) { index in
                    RoundedRectangle(cornerRadius: 4)
                        .fill(colors[index])
                }
            }
            .frame(height: ScoreQueryBarMetrics.height)
        }
    }
}

private struct ScoreQueryDistributionBarLayout: Layout {
    let counts: [Int]
    let spacing: CGFloat
    let minimumWidth: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        CGSize(width: proposal.width ?? 0, height: proposal.height ?? ScoreQueryBarMetrics.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let visible = counts.indices.filter { counts[$0] > 0 }
        guard !visible.isEmpty else { return }
        let gaps = spacing * CGFloat(max(visible.count - 1, 0))
        let available = max(bounds.width - gaps, 0)
        let widths = Self.segmentWidths(counts: counts, available: available, minimumWidth: minimumWidth)
        var x = bounds.minX
        for index in visible {
            subviews[index].place(
                at: CGPoint(x: x, y: bounds.minY),
                proposal: ProposedViewSize(width: widths[index], height: bounds.height)
            )
            x += widths[index] + spacing
        }
    }

    /// 先给不足最小宽度的档固定宽度，再把剩余空间按比例分给其余档；空间太窄时等比让位。
    nonisolated static func segmentWidths(counts: [Int], available: CGFloat, minimumWidth: CGFloat) -> [CGFloat] {
        let total = counts.reduce(0, +)
        let visible = counts.indices.filter { counts[$0] > 0 }
        guard total > 0, !visible.isEmpty else { return counts.map { _ in 0 } }

        let minimum = min(minimumWidth, available / CGFloat(visible.count))
        var widths = [CGFloat](repeating: 0, count: counts.count)
        var remaining = available
        var pool = visible
        while !pool.isEmpty {
            let poolTotal = CGFloat(pool.reduce(0) { $0 + counts[$1] })
            let tooNarrow = pool.filter { remaining * CGFloat(counts[$0]) / poolTotal < minimum }
            if tooNarrow.isEmpty {
                for index in pool {
                    widths[index] = remaining * CGFloat(counts[index]) / poolTotal
                }
                break
            }
            for index in tooNarrow {
                widths[index] = minimum
                remaining -= minimum
            }
            let narrow = Set(tooNarrow)
            pool = pool.filter { !narrow.contains($0) }
        }
        return widths
    }
}

private enum ScoreQuerySummaryPalette {
    static func tabTitle(for dimension: ScoreQueryDistributionDimension) -> LocalizedStringKey {
        switch dimension {
        case .rank: return "scoreQuery.summary.tab.rank"
        case .dxStar: return "scoreQuery.summary.tab.star"
        case .combo: return "scoreQuery.summary.tab.combo"
        case .sync: return "scoreQuery.summary.tab.sync"
        }
    }

    static func labels(for dimension: ScoreQueryDistributionDimension) -> [String] {
        switch dimension {
        case .rank:
            return ["SSS+", "SSS", "SS+", "SS", String(localized: "scoreQuery.summary.rankBelow")]
        case .dxStar:
            return DXScoreStars.levels.reversed().map { "\($0)★" }
        case .combo:
            return ["AP+", "AP", "FC+", "FC", String(localized: "scoreQuery.summary.none")]
        case .sync:
            return ["FDX+", "FDX", "FS+", "FS", "SYNC", String(localized: "scoreQuery.summary.none")]
        }
    }

    /// 沿用 App 内的档位色：同色的相邻档给低的一档减淡；「无」统一用中性灰。
    static func colors(for dimension: ScoreQueryDistributionDimension) -> [Color] {
        switch dimension {
        case .rank:
            return [
                Color(hex: "#FFD900"),
                Color(hex: "#FFE766"),
                Color(hex: "#FFBF00"),
                Color(hex: "#FFD966"),
                Color(hex: "#FF9900")
            ]
        case .dxStar:
            return [
                Color(hex: "#FFD700"),
                Color(hex: "#FFD700"),
                Color(hex: "#FF9900"),
                Color(hex: "#FFB340"),
                Color(hex: "#33BF33"),
                Color(hex: "#66D966"),
                gray
            ]
        case .combo:
            return [
                Color(hex: "#FFC400"),
                Color(hex: "#FFDD77"),
                Color(hex: "#33BF33"),
                Color(hex: "#7FD97F"),
                gray
            ]
        case .sync:
            return [
                Color(hex: "#FFD700"),
                Color(hex: "#FFE766"),
                Color(hex: "#4D80FF"),
                Color(hex: "#7FA3FF"),
                Color(hex: "#B3C7FF"),
                gray
            ]
        }
    }

    private static let gray = Color(hex: "#C7C7CC")
}
