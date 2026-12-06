import SwiftUI

struct ConstantTablePreviewChart: View {
    let entry: ConstantTableEntry
    let includesScores: Bool

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ConstantTablePreviewJacket(imageName: entry.imageName)
            .overlay(alignment: .topLeading) {
                if entry.isUtage {
                    ConstantTablePreviewBadge(text: entry.utageKind, color: ThemeUtils.utageColor(colorScheme))
                        .padding(6)
                }
            }
            .overlay(alignment: .bottomTrailing) {
                if includesScores, let rank = entry.rank {
                    GridScoreBadge(
                        labels: [GridScoreBadge.Label(id: 0, text: rank, tint: RatingUtils.colorForRank(rank))],
                        compact: true,
                        cornerRadius: 9
                    )
                }
            }
            .overlay(alignment: .bottomLeading) {
                if includesScores, let fc = entry.fc {
                    let combo = ThemeUtils.normalizeFC(fc)
                    let label = GridScoreBadge.Label(id: 1, text: combo, tint: ThemeUtils.fcColor(fc))
                    GridScoreBadge(labels: [label], compact: true, cornerRadius: 9, corner: .bottomLeading)
                }
            }
            .overlay(alignment: .topTrailing) {
                if includesScores, let fs = entry.fs, let syncStatus {
                    GridScoreBadge(
                        labels: [GridScoreBadge.Label(id: 2, text: syncStatus, tint: ThemeUtils.fsColor(fs))],
                        compact: true,
                        cornerRadius: 9,
                        corner: .topTrailing
                    )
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
