import CoreGraphics
import Foundation

/// Immutable poster snapshot, including wrapped filters and stable achievement ordering.
struct ConstantTableExportDocument {
    let sections: [ConstantTableSection]
    let sectionFrames: [CGRect]
    let settings: ConstantTableSettings
    let labels: ConstantTableExportLabels
    let date: String
    let filterLines: [String]

    var entries: [ConstantTableEntry] { sections.flatMap(\.entries) }
    var headerHeight: CGFloat { filterLines.isEmpty ? 248 : 304 + CGFloat(filterLines.count - 1) * 19 }
    var sectionTop: CGFloat { headerHeight + 26 }
    var height: CGFloat {
        sectionTop + (sectionFrames.last?.maxY ?? 195) + 88
    }
    var rangeLabel: String {
        let levels = settings.utageOnly ? entries.map(\.level).filter(\.isFinite) : []
        let minimum = Self.number(levels.min() ?? settings.minLevel, decimals: 1)
        let maximum = Self.number(levels.max() ?? settings.maxLevel, decimals: 1)
        return minimum == maximum ? minimum : "\(minimum)–\(maximum)"
    }

    init(
        sections: [ConstantTableSection], settings: ConstantTableSettings,
        server: String, currentVersion: String?, locale: Locale = .current, date: Date = .now
    ) {
        self.settings = settings
        sectionFrames = ConstantTableExportLayout.sectionFrames(
            counts: sections.map { $0.entries.count }, includesScores: settings.includeScores
        )
        self.sections = sections.map { section in
            guard settings.includeScores else { return section }
            return ConstantTableSection(
                levelLabel: section.levelLabel,
                entries: section.entries.enumerated().sorted { lhs, rhs in
                    let left = lhs.element.achievement ?? -1
                    let right = rhs.element.achievement ?? -1
                    return left == right ? lhs.offset < rhs.offset : left > right
                }.map(\.element)
            )
        }
        let entries = sections.flatMap(\.entries)
        labels = ConstantTableExportLabels(
            server: server, version: currentVersion,
            played: entries.filter { $0.achievement != nil }.count, total: entries.count, locale: locale,
            utageOnly: settings.utageOnly
        )
        let components = Calendar(identifier: .gregorian).dateComponents([.year, .month, .day], from: date)
        self.date = [components.year ?? 0, components.month ?? 0, components.day ?? 0]
            .map { $0.formatted(.number.grouping(.never).precision(.integerLength(2...))) }
            .joined(separator: ".")
        var parts: [String] = []
        if settings.showFavoritesOnly { parts.append(labels.favorite) }
        parts += settings.selectedCategories.sorted()
        parts += settings.selectedVersions.sorted()
        var typography = B50ExportTypography()
        let left = max(127, 44 + typography.measure(labels.filters, size: 11, weight: 650) + 24)
        var lines: [String] = []
        var current = ""
        for part in parts {
            let candidate = current.isEmpty ? part : "\(current)  /  \(part)"
            if !current.isEmpty, typography.measure(candidate, size: 10, weight: 500) > 1416 - left {
                lines.append(current)
                current = part
            } else {
                current = candidate
            }
        }
        if !current.isEmpty { lines.append(current) }
        filterLines = lines
    }

    static func number(_ value: Double, decimals: Int) -> String {
        value.formatted(
            .number.precision(.fractionLength(decimals)).grouping(.never).locale(Locale(identifier: "en_US_POSIX"))
        )
    }
}
