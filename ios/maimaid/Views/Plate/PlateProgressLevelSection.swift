import SwiftUI

struct PlateProgressLevelSection: View {
    @Environment(\.accessibilityDifferentiateWithoutColor) private var differentiateWithoutColor
    let section: (level: String, sheets: [Sheet])
    let plate: PlateType
    let remainingOnly: Bool
    let achievements: [String: Bool]
    let scores: [String: Score]

    var body: some View {
        let completedCount = section.sheets.count(where: isAchieved)
        let visibleSheets = remainingOnly
            ? section.sheets.filter { !isAchieved($0) }
            : section.sheets

        let columns = Array(repeating: GridItem(.flexible(), spacing: 12), count: 5)

        return VStack(alignment: .leading, spacing: 10) {
            Text("Lv. \(section.level)")
                .font(.headline.bold())

            HStack(spacing: 10) {
                Text("plate.section.progress \(completedCount) \(section.sheets.count)")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)

                ProgressView(value: Double(completedCount), total: Double(section.sheets.count))
                    .tint(Color(hex: plate.color))
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            LazyVGrid(columns: columns, alignment: .leading, spacing: 12) {
                ForEach(visibleSheets) { sheet in
                    if let song = sheet.song {
                        SongDetailLink(song: song, preferredType: sheet.type) {
                            jacketItem(sheet)
                        }
                    } else {
                        jacketItem(sheet)
                    }
                }
            }
        }
    }

    private func jacketItem(_ sheet: Sheet) -> some View {
        let isAchieved = isAchieved(sheet)
        let color = Color(hex: plate.color)

        return GeometryReader { geometry in
            SongJacketView(
                imageName: sheet.song?.imageName ?? "",
                size: geometry.size.width,
                cornerRadius: 12
            )
            .saturation(isAchieved ? 1 : 0.08)
            .brightness(isAchieved ? -0.08 : 0)
            .overlay(alignment: .bottom) {
                if isAchieved {
                    LinearGradient(
                        colors: [Color.clear, color.opacity(0.75)],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                    .frame(height: 22)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }
            }
            .overlay(alignment: .center) {
                if !isAchieved && differentiateWithoutColor {
                    Image(systemName: "circle.dashed")
                        .font(.title3)
                        .foregroundStyle(.white.opacity(0.85))
                        .shadow(radius: 4)
                }
            }
            .overlay(alignment: .bottomTrailing) {
                achievementBadge(sheet: sheet, cellSize: geometry.size.width)
            }
            // The badge sits in the corner, so the cover clips it to the same rounded outline.
            .clipShape(.rect(cornerRadius: 12))
            .overlay {
                RoundedRectangle(cornerRadius: 12)
                    .strokeBorder(
                        isAchieved ? color.opacity(0.7) : Color.primary.opacity(0.08), lineWidth: isAchieved ? 2 : 1)
            }
        }
        .aspectRatio(1, contentMode: .fit)
        .contentShape(RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(jacketAccessibilityLabel(for: sheet, achieved: isAchieved))
    }

    @ViewBuilder
    private func achievementBadge(sheet: Sheet, cellSize: CGFloat) -> some View {
        if let marker = achievementMarker(sheet: sheet) {
            GridScoreBadge(
                labels: [GridScoreBadge.Label(id: 0, text: marker.text, tint: marker.color)],
                compact: true,
                cornerRadius: 12,
                cellSize: cellSize
            )
        }
    }

    private func achievementMarker(sheet: Sheet) -> (text: String, color: Color)? {
        let key = BackendSyncShared.canonicalScoreSheetId(for: sheet)
        let score = scores[key]

        switch plate {
        case .kiwami:
            if let fc = score?.fc, !fc.isEmpty {
                return (ThemeUtils.normalizeFC(fc), ThemeUtils.fcColor(fc))
            }
        case .sho:
            if let score {
                let rank = RatingUtils.calculateRank(achievement: score.rate)
                if rank.contains("SSS") {
                    return (rank, RatingUtils.colorForRank(rank))
                }
            }
        case .shin:
            if let fc = score?.fc, fc.lowercased().contains("ap") {
                return (ThemeUtils.normalizeFC(fc), ThemeUtils.fcColor(fc))
            }
        case .maimai:
            if let fs = score?.fs, fs.lowercased().contains("fsd") {
                return (ThemeUtils.normalizeFS(fs), ThemeUtils.fsColor(fs))
            }
        }
        return nil
    }

    private func isAchieved(_ sheet: Sheet) -> Bool {
        achievements[BackendSyncShared.canonicalScoreSheetId(for: sheet)] == true
    }

    private func jacketAccessibilityLabel(for sheet: Sheet, achieved: Bool) -> String {
        let title = sheet.song?.title ?? String(localized: "common.unknown")
        let state = achieved
            ? String(localized: "plate.status.completed")
            : String(localized: "plate.status.incomplete")
        return String(localized: "plate.chart.accessibility \(title) \(sheet.difficulty.uppercased()) \(state)")
    }
}
