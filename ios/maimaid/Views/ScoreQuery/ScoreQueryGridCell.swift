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
                ScoreQueryGridBadge(
                    entry: entry,
                    compact: compact,
                    cellSize: cellSize,
                    cornerRadius: cornerRadius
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
}
