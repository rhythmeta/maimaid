import SwiftUI
import SwiftData

struct SongRowView: View {
    let song: Song
    var chartType: String?
    var actualSheet: Sheet?
    var scoreCache: [String: Score]?
    var showsCardBackground = true
    @Environment(\.modelContext) private var modelContext
    @Environment(\.colorScheme) private var colorScheme

    private var versionBadgeChartTypes: [String] {
        ThemeUtils.versionBadgeChartTypes(
            sheetTypes: song.sheets.map(\.type),
            explicitType: chartType
        )
    }

    var body: some View {
        let prioritizedSheets = song.progressDotSheets
        let highest = prioritizedSheets.first.flatMap { $0.type.lowercased().contains("utage") ? nil : $0 }
        let accentColor = (actualSheet ?? highest).map {
            ThemeUtils.colorForDifficulty($0.difficulty, $0.type, colorScheme)
        } ?? ThemeUtils.utageColor(colorScheme)
        HStack(spacing: 0) {
            // Difficulty accent bar
            RoundedRectangle(cornerRadius: 2)
                .fill(accentColor)
                .frame(width: 4)
                .padding(.vertical, 8)

            HStack(spacing: 14) {
                // Jacket
                SongJacketView(
                    imageName: song.imageName,
                    size: showsCardBackground ? 52 : 56,
                    cornerRadius: showsCardBackground ? 12 : 10
                )

                // Info
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 4) {
                        MarqueeText(
                            text: song.title, font: .system(size: 15, weight: .semibold), fontWeight: .semibold,
                            color: .primary
                        )
                            .frame(height: 20)
                    }

                    MarqueeText(text: song.artist, font: .system(size: 12), color: .secondary, speed: 30)
                        .frame(height: 16)
                }

                Spacer()

                // Version + Type badge
                VStack(alignment: .trailing, spacing: 4) {
                    if let version = song.version {
                        ChartTypeVersionBadge(
                            text: ThemeUtils.versionAbbreviation(version),
                            chartTypes: versionBadgeChartTypes
                        )
                    }

                    // Difficulty dots - use cached scores for better performance
                    HStack(spacing: 3) {
                        ForEach(prioritizedSheets) { sheet in
                            if let scoreCache {
                                ScoreProgressDotOptimized(sheet: sheet, scoreCache: scoreCache)
                            } else {
                                ScoreProgressDot(sheet: sheet, context: modelContext)
                            }
                        }
                    }
                }
            }
            .padding(.leading, 10)
            .padding(.trailing, showsCardBackground ? 14 : 0)
        }
        .padding(.vertical, showsCardBackground ? 12 : 2)
        .background {
            if showsCardBackground {
                RoundedRectangle(cornerRadius: 14)
                    .fill(.ultraThinMaterial)
            }
        }
        .overlay {
            if showsCardBackground {
                RoundedRectangle(cornerRadius: 14)
                    .strokeBorder(accentColor.opacity(0.12), lineWidth: 1)
            }
        }
        .padding(.horizontal, showsCardBackground ? 16 : 0)
    }

    // MARK: - Progress Dot (original - with context)

    struct ScoreProgressDot: View {
        let sheet: Sheet
        let context: ModelContext
        @Environment(\.colorScheme) private var colorScheme

        var body: some View {
            ScoreProgressDotRing(
                rate: ScoreService.shared.score(for: sheet, context: context)?.rate ?? 0,
                color: ThemeUtils.colorForDifficulty(sheet.difficulty, sheet.type, colorScheme),
                ringLineWidth: 1
            )
        }
    }
}

// MARK: - Optimized Progress Dot (with cache)

struct ScoreProgressDotOptimized: View {
    let sheet: Sheet
    let scoreCache: [String: Score]
    @Environment(\.colorScheme) private var colorScheme

    private var color: Color {
        ThemeUtils.colorForDifficulty(sheet.difficulty, sheet.type, colorScheme)
    }

    private var sheetId: String {
        "\(sheet.songIdentifier)_\(sheet.type)_\(sheet.difficulty)"
    }

    var body: some View {
        ScoreProgressDotRing(
            rate: scoreCache[sheetId]?.rate ?? 0,
            color: ThemeUtils.colorForDifficulty(sheet.difficulty, sheet.type, colorScheme)
        )
    }
}
