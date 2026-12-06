import SwiftUI

struct ScoreEntryRow: View {
    let entry: ScoreEntryRowData
    var recommendation: (targetRank: String, gain: Int)?

    @Environment(\.colorScheme) private var colorScheme

    private var dxStars: Int {
        RatingUtils.dxStars(dxScore: entry.dxScore, maxDxScore: entry.maxDxScore)
    }

    var body: some View {
        HStack(alignment: .center, spacing: 14) {
            HStack(spacing: 10) {
                RoundedRectangle(cornerRadius: 2)
                    .fill(ThemeUtils.colorForDifficulty(entry.difficulty, entry.type, colorScheme))
                    .frame(width: 4, height: 40)

                SongJacketView(
                    imageName: entry.imageName,
                    size: 56,
                    cornerRadius: 10,
                    useThumbnail: true
                )
            }

            VStack(alignment: .leading, spacing: 0) {
                MarqueeText(
                    text: entry.songTitle,
                    font: .system(size: 15, weight: .bold),
                    fontWeight: .bold,
                    color: .primary
                )
                .frame(height: 20)

                HStack(alignment: .center, spacing: 6) {
                    Group {
                        if let achievement = entry.achievement {
                            Text("\(achievement, format: .number.precision(.fractionLength(4)))%")
                        } else {
                            Text("rec.status.notPlayed")
                        }
                    }
                    .font(.subheadline)
                    .foregroundStyle(colorScheme == .light ? Color(hex: "#3C3C43").opacity(0.76) : Color.secondary)

                    if let achievement = entry.achievement {
                        ScoreRankBadge(rank: RatingUtils.calculateRank(achievement: achievement))
                    }
                }
                .padding(.top, 2)

                FlowLayout(spacing: 4) {
                    ScoreTintBadge(
                        text: entry.type.uppercased(),
                        tint: entry.type.uppercased() == "DX" ? .orange : .blue
                    )

                    if dxStars > 0 {
                        ScoreTintBadge(text: "\(dxStars) ★", tint: .yellow)
                    }

                    if let fc = entry.fc, !fc.isEmpty {
                        ScoreTintBadge(text: ThemeUtils.normalizeFC(fc), tint: ThemeUtils.fcColor(fc))
                    }

                    if let fs = entry.fs, !fs.isEmpty {
                        ScoreTintBadge(text: ThemeUtils.normalizeFS(fs), tint: ThemeUtils.fsColor(fs))
                    }

                    if let playCount = entry.playCount {
                        ScoreTintBadge(text: "PC: \(playCount)", tint: .teal)
                    }

                    if let recommendation {
                        ScoreRankBadge(
                            rank: recommendation.targetRank,
                            label: String(localized: "rec.afterRank \(recommendation.targetRank)")
                        )
                    }
                }
                .padding(.top, 6)
            }

            Spacer()

            VStack(alignment: .trailing, spacing: 2) {
                Text(recommendation.map { "+\($0.gain)" } ?? entry.rating.formatted(.number.grouping(.never)))
                    .font(.system(size: 18, weight: .black, design: .rounded))
                    .foregroundStyle(ThemeUtils.ratingGradient(entry.rating * 50))
                    .brightness(colorScheme == .light ? -0.28 : 0)
                Text("bestTable.base \(entry.level, specifier: "%.1f")")
                    .font(.system(size: 11))
                    .foregroundStyle(.secondary)
            }
            .fixedSize()
        }
        .padding(.vertical, 6)
    }
}
