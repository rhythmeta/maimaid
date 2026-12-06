import SwiftUI

struct SongDetailRatingTableSection: View {
    let level: Double
    let currentAchievement: Double?
    /// Rating earned by the current best score, shown next to the section title.
    let currentRating: Int?
    let tint: Color
    @Binding var isExpanded: Bool
    @Binding var showAllRows: Bool

    private struct Row: Identifiable {
        let id: Int
        let rank: String
        let achievement: Double
        let rating: Int
        let delta: Int
    }

    private var rows: [Row] {
        let values = RatingUtils.rankThresholds
            .filter { $0.rank != "AP+" }
            .reversed()
            .map { item in
                (
                    rank: item.rank,
                    achievement: item.threshold,
                    rating: RatingUtils.calculateRating(internalLevel: level, achievements: item.threshold)
                )
            }

        return values.enumerated().map { index, item in
            let nextRating = index < values.count - 1 ? values[index + 1].rating : 0
            return Row(
                id: index,
                rank: item.rank,
                achievement: item.achievement,
                rating: item.rating,
                delta: max(0, item.rating - nextRating)
            )
        }
    }

    var body: some View {
        let allRows = rows
        let currentIndex = currentAchievement.flatMap { achievement -> Int? in
            guard achievement > 0, achievement.isFinite else { return nil }
            return allRows.firstIndex { achievement >= $0.achievement }
        }
        let visibleIndices = if let currentIndex, !showAllRows {
            max(0, currentIndex - 2)..<min(allRows.count, currentIndex + 3)
        } else {
            allRows.indices
        }

        VStack(spacing: 0) {
            HStack(spacing: 8) {
                Button(action: toggleExpanded) {
                    Text("song.detail.section.rating")
                        .font(.caption.bold())
                        .foregroundStyle(.primary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .contentShape(.rect)
                }

                if currentIndex != nil {
                    HStack(spacing: 0) {
                        SongDetailHistorySortOption(
                            title: "song.detail.rating.range.nearby", selected: !showAllRows, tint: tint
                        ) {
                            selectRange(showAllRows: false)
                        }
                        SongDetailHistorySortOption(
                            title: "song.detail.rating.range.all", selected: showAllRows, tint: tint
                        ) {
                            selectRange(showAllRows: true)
                        }
                    }
                }

                Button(action: toggleExpanded) {
                    HStack(spacing: 8) {
                        if let currentRating {
                            Text("\(currentRating)")
                                .font(.caption2.monospaced().weight(.semibold))
                                .foregroundStyle(.secondary)
                        }
                        Label("song.detail.section.rating", systemImage: "chevron.right")
                            .labelStyle(.iconOnly)
                            .font(.caption2.bold())
                            .foregroundStyle(.secondary.opacity(0.4))
                            .rotationEffect(.degrees(isExpanded ? 90 : 0))
                    }
                }
            }
            .buttonStyle(.plain)
            .padding(.horizontal, 20)
            .padding(.bottom, isExpanded ? 8 : 0)

            if isExpanded {
                VStack(spacing: 0) {
                    HStack {
                        Text("song.detail.table.achievement")
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text("song.detail.table.rating")
                            .frame(width: 50, alignment: .trailing)
                        Text("song.detail.table.delta")
                            .frame(width: 40, alignment: .trailing)
                    }
                    .font(.system(size: 9, weight: .bold))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 20)
                    .padding(.vertical, 4)

                    ForEach(allRows[visibleIndices]) { row in
                        let isCurrent = row.id == currentIndex
                        let background = if isCurrent {
                            tint.opacity(0.16)
                        } else if row.id.isMultiple(of: 2) {
                            Color.primary.opacity(0.02)
                        } else {
                            Color.clear
                        }
                        HStack {
                            HStack(spacing: 6) {
                                ScoreRankBadge(rank: row.rank)
                                    .frame(minWidth: 42, alignment: .leading)

                                Text("\(row.achievement, format: .number.precision(.fractionLength(4)))%")
                                    .font(.system(size: 11, design: .monospaced))
                                    .foregroundStyle(.primary)
                            }

                            Spacer()

                            Text("\(row.rating)")
                                .font(.system(size: 12, weight: .bold, design: .monospaced))
                                .foregroundStyle(.primary)
                                .frame(width: 50, alignment: .trailing)

                            if row.delta > 0 {
                                Text("↑\(row.delta)")
                                    .font(.system(size: 9, weight: .medium, design: .monospaced))
                                    .foregroundStyle(.secondary)
                                    .frame(width: 40, alignment: .trailing)
                            } else {
                                Text("")
                                    .frame(width: 40)
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.vertical, 5)
                        .background(background)
                        .accessibilityElement(children: .combine)
                        .accessibilityAddTraits(isCurrent ? .isSelected : [])
                    }
                }
                .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
    }

    private func toggleExpanded() {
        withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) {
            isExpanded.toggle()
        }
    }

    private func selectRange(showAllRows: Bool) {
        withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) {
            self.showAllRows = showAllRows
            isExpanded = true
        }
    }
}
