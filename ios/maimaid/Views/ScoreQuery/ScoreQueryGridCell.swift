import SwiftUI

struct ScoreQueryGridCell: View {
    let entry: ScoreQueryView.ScoreEntry
    let columns: Int
    let cellSize: CGFloat

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let compact = columns == 5
        let cornerRadius: CGFloat = compact ? 6 : 10
        let outline = RoundedRectangle(cornerRadius: cornerRadius)

        SongJacketView(imageName: entry.imageName, size: cellSize, cornerRadius: cornerRadius)
            .overlay(alignment: .bottomTrailing) {
                GridScoreBadge(
                    labels: badgeLabels,
                    compact: compact,
                    cornerRadius: cornerRadius,
                    cellSize: cellSize
                )
            }
            .clipShape(outline)
            .overlay {
                outline.stroke(
                    ThemeUtils.colorForDifficulty(entry.difficulty, entry.type, colorScheme),
                    lineWidth: 2
                )
            }
    }

    private var badgeLabels: [GridScoreBadge.Label] {
        var labels = [
            GridScoreBadge.Label(
                id: 0,
                text: entry.rank,
                tint: RatingUtils.colorForRank(entry.rank, highContrastOnLight: colorScheme == .light)
            )
        ]
        if let fc = ThemeUtils.canonicalFC(entry.fc) {
            labels.append(GridScoreBadge.Label(id: 1, text: ThemeUtils.normalizeFC(fc), tint: ThemeUtils.fcColor(fc)))
        }
        if let fs = entry.fs, !fs.isEmpty {
            labels.append(GridScoreBadge.Label(id: 2, text: ThemeUtils.normalizeFS(fs), tint: ThemeUtils.fsColor(fs)))
        }
        if let playCount = entry.playCount {
            labels.append(GridScoreBadge.Label(id: 3, text: "PC: \(playCount)", tint: .teal))
        }
        return labels
    }
}
