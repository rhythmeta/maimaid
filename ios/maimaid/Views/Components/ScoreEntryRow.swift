import SwiftUI

struct ScoreEntryRow: View {
    let entry: ScoreEntryRowData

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

                Text("\(entry.achievement, format: .number.precision(.fractionLength(4)))%")
                    .font(.subheadline.bold())
                    .foregroundStyle(colorScheme == .light ? Color(hex: "#3C3C43").opacity(0.76) : Color.secondary)
                    .padding(.top, 2)

                FlowLayout(spacing: 4) {
                    ScoreTintBadge(
                        text: entry.type.uppercased(),
                        tint: entry.type.uppercased() == "DX" ? .orange : .blue
                    )

                    ScoreRankBadge(rank: RatingUtils.calculateRank(achievement: entry.achievement))

                    if dxStars > 0 {
                        ScoreTintBadge(text: "\(dxStars) ★", tint: .yellow)
                    }

                    if let fc = entry.fc, !fc.isEmpty {
                        ScoreTintBadge(text: ThemeUtils.normalizeFC(fc), tint: ThemeUtils.fcColor(fc))
                    }

                    if let fs = entry.fs, !fs.isEmpty {
                        ScoreTintBadge(text: ThemeUtils.normalizeFS(fs), tint: ThemeUtils.fsColor(fs))
                    }
                }
                .padding(.top, 6)
            }

            Spacer()

            VStack(alignment: .trailing, spacing: 2) {
                Text("\(entry.rating)")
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
