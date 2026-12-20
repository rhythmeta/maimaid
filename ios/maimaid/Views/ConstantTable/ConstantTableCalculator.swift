import Foundation

enum ConstantTableCalculator {
    static let precisionTolerance = 0.0000001

    static func sections(entries: [ConstantTableEntry], settings: ConstantTableSettings) -> [ConstantTableSection] {
        let settings = settings.normalized()
        let filtered = entries.filter { entry in
            guard entry.isUtage == settings.utageOnly else { return false }
            guard entry.level.isFinite else { return false }
            if !settings.utageOnly {
                guard entry.level >= settings.minLevel - precisionTolerance,
                      entry.level <= settings.maxLevel + precisionTolerance else { return false }
            }
            return matchesFilters(entry, settings: settings)
        }
        return Dictionary(grouping: filtered, by: { constantKey(for: $0.level) })
            .map { level, entries in
                ConstantTableSection(
                    levelLabel: level,
                    entries: entries.sorted(by: settings.includeScores ? scoreComparator : entryComparator)
                )
            }
            .sorted { (Double($0.levelLabel) ?? 0) > (Double($1.levelLabel) ?? 0) }
    }

    static func matchesFilters(_ entry: ConstantTableEntry, settings: ConstantTableSettings) -> Bool {
        if settings.showFavoritesOnly && !entry.isFavorite { return false }
        if !settings.selectedCategories.isEmpty,
           !settings.selectedCategories.contains(entry.category) { return false }
        if !settings.selectedVersions.isEmpty {
            guard let version = entry.version, settings.selectedVersions.contains(version) else { return false }
        }
        if settings.showPlayableSongsOnly && !entry.isPlayableOnActiveServer { return false }
        if settings.hideUnavailableSongs && !entry.isAvailableAnywhere { return false }
        return true
    }

    private static func constantKey(for level: Double) -> String {
        let normalized = floor(level * 10 + precisionTolerance) / 10
        return normalized.formatted(.number.locale(Locale(identifier: "en_US_POSIX")).precision(.fractionLength(1)))
    }

    private static func scoreComparator(_ lhs: ConstantTableEntry, _ rhs: ConstantTableEntry) -> Bool {
        switch (lhs.achievement, rhs.achievement) {
        case let (left?, right?) where left != right:
            return left > right
        case (_?, nil):
            return true
        case (nil, _?):
            return false
        default:
            return entryComparator(lhs, rhs)
        }
    }

    private static func entryComparator(_ lhs: ConstantTableEntry, _ rhs: ConstantTableEntry) -> Bool {
        if lhs.songTitle != rhs.songTitle {
            return lhs.songTitle.localizedStandardCompare(rhs.songTitle) == .orderedAscending
        }
        let leftDifficulty = ThemeUtils.difficultyOrder(lhs.difficulty)
        let rightDifficulty = ThemeUtils.difficultyOrder(rhs.difficulty)
        if leftDifficulty != rightDifficulty {
            return leftDifficulty > rightDifficulty
        }
        if lhs.type != rhs.type {
            return lhs.type.localizedStandardCompare(rhs.type) == .orderedAscending
        }
        return lhs.id < rhs.id
    }
}
