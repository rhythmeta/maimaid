import SwiftData
import SwiftUI

struct SongGridCell: View {
    let song: Song
    var scoreCache: [String: Score]?
    var columnCount: Int = 4
    var cellSize: CGFloat = 60
    var cornerRadius: CGFloat = 6
    var showDots: Bool = true
    var actualSheet: Sheet?
    var showActualDifficultyBorder: Bool = false
    @Environment(\.modelContext) private var modelContext
    @Environment(\.colorScheme) private var colorScheme

    /// Height of the progress dots; the 宴 label is capped to it so utage badges match regular ones.
    private static let progressDotHeight: CGFloat = 8

    private static let utageLabelFontSize: CGFloat = 9

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            SongJacketView(
                imageName: song.imageName,
                size: cellSize,
                cornerRadius: cornerRadius,
                useThumbnail: true
            )
            .overlay {
                if showActualDifficultyBorder, let actualSheet {
                    RoundedRectangle(cornerRadius: cornerRadius)
                        .stroke(
                            ThemeUtils.colorForDifficulty(actualSheet.difficulty, actualSheet.type, colorScheme),
                            lineWidth: 2
                        )
                }
            }

            if showDots {
                let isUtage = song.songId > 100000
                let prioritizedSheets = song.progressDotSheets

                HStack(spacing: 2) {
                    if isUtage {
                        Text("宴")
                            .font(.system(size: Self.utageLabelFontSize, weight: .black))
                            .foregroundStyle(ThemeUtils.utageColor())
                            .frame(height: Self.progressDotHeight)
                            .padding(.horizontal, 2)
                    }

                    ForEach(prioritizedSheets) { sheet in
                        if let scoreCache {
                            ScoreProgressDotOptimized(sheet: sheet, scoreCache: scoreCache)
                        } else {
                            SongRowView.ScoreProgressDot(sheet: sheet, context: modelContext)
                        }
                    }
                }
                .padding(.horizontal, columnCount <= 3 ? 6 : 4)
                .padding(.vertical, columnCount <= 3 ? 3 : 2)
                .background(.ultraThickMaterial)
                .environment(\.colorScheme, .light)
                .clipShape(Capsule())
                .padding(columnCount <= 3 ? 6 : 4)
            }
        }
    }
}
