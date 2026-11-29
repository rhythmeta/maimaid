import SwiftUI

struct ConstantTablePreviewChart: View {
    let entry: ConstantTableEntry
    let includesScores: Bool

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ConstantTablePreviewJacket(imageName: entry.imageName)
            .overlay(alignment: .topTrailing) {
                if entry.isUtage {
                    ConstantTablePreviewBadge(text: entry.utageKind, color: ThemeUtils.utageColor(colorScheme))
                        .padding(6)
                }
            }
            .overlay(alignment: .bottomTrailing) {
                if includesScores {
                    VStack(alignment: .trailing, spacing: 1) {
                        ConstantTablePreviewBadge(text: entry.rank, color: entry.rank.map(RatingUtils.colorForRank))
                        ConstantTablePreviewBadge(
                            text: entry.fc.map(ThemeUtils.normalizeFC), color: entry.fc.map(ThemeUtils.fcColor)
                        )
                        ConstantTablePreviewBadge(text: syncStatus, color: entry.fs.map(ThemeUtils.fsColor))
                    }
                    .padding(2)
                }
            }
            .clipShape(.rect(cornerRadius: 9))
            .overlay {
                RoundedRectangle(cornerRadius: 9)
                    .stroke(entry.isUtage ? ThemeUtils.utageColor(colorScheme)
                            : ThemeUtils.colorForDifficulty(entry.difficulty, entry.type, colorScheme), lineWidth: 1.5)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(entry.songTitle)
            .accessibilityValue(accessibilityValue)
    }

    private var syncStatus: String? {
        guard let status = entry.fs else { return nil }
        return ["s", "sync"].contains(status.lowercased()) ? "SYNC" : ThemeUtils.normalizeFS(status)
    }

    private var accessibilityValue: String {
        var values = [
            entry.difficulty, entry.type.uppercased(), entry.level.formatted(.number.precision(.fractionLength(1)))
        ]
        if includesScores {
            if let achievement = entry.achievement {
                values.append(achievement.formatted(.number.precision(.fractionLength(4))) + "%")
                let statuses = [entry.rank, entry.fc.map(ThemeUtils.normalizeFC), syncStatus].compactMap { $0 }
                values.append(contentsOf: statuses)
            } else {
                values.append(String(localized: .ConstantTableExport.constantTableExportUnplayed))
            }
        }
        return values.joined(separator: ", ")
    }
}
