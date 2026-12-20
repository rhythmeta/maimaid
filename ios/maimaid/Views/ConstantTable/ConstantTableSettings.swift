import Foundation

struct ConstantTableSettings: Codable, Equatable, Sendable {
    var minLevel = 14.0
    var maxLevel = 15.0
    var includeScores = false
    var selectedCategories: Set<String> = []
    var selectedVersions: Set<String> = []
    var showFavoritesOnly = false
    var hideUnavailableSongs = false
    var showPlayableSongsOnly = false
    var utageOnly = false

    var range: ClosedRange<Double> {
        let normalized = normalized()
        return normalized.minLevel...normalized.maxLevel
    }

    /// Availability is inherent to the table's current-server chart policy.
    var hasFilters: Bool {
        showFavoritesOnly || !selectedCategories.isEmpty || !selectedVersions.isEmpty
            || showPlayableSongsOnly || hideUnavailableSongs
    }

    var filterSettings: FilterSettings {
        FilterSettings(
            selectedCategories: selectedCategories,
            selectedVersions: selectedVersions,
            showFavoritesOnly: showFavoritesOnly,
            hideDeletedSongs: hideUnavailableSongs,
            showOnlyPlayableSongs: showPlayableSongsOnly
        )
    }

    mutating func updateFilters(_ filters: FilterSettings) {
        selectedCategories = filters.selectedCategories
        selectedVersions = filters.selectedVersions
        showFavoritesOnly = filters.showFavoritesOnly
        hideUnavailableSongs = filters.hideDeletedSongs
        showPlayableSongsOnly = filters.showOnlyPlayableSongs
    }

    /// The chart budget is only known after the catalog loads.
    func normalized() -> Self {
        var result = self
        guard minLevel.isFinite, maxLevel.isFinite else {
            result.minLevel = 14
            result.maxLevel = 15
            return result
        }
        let first = Self.tenths(minLevel)
        let second = Self.tenths(maxLevel)
        let lower = min(first, second)
        let upper = max(first, second)
        result.minLevel = Double(lower) / 10
        result.maxLevel = Double(upper) / 10
        return result
    }

    /// Preserve the dragged endpoint and move the opposite thumb when the chart budget is exceeded.
    func adjustingRange(
        minLevel: Double, maxLevel: Double,
        limit: ConstantTableRangeLimit, previousRequestedRange: ClosedRange<Double>? = nil
    ) -> Self {
        guard minLevel.isFinite, maxLevel.isFinite else { return self }
        let first = Self.tenths(minLevel)
        let second = Self.tenths(maxLevel)
        var lower = min(first, second)
        var upper = max(first, second)
        if !utageOnly && limit.exceedsLimit(lower: lower, upper: upper) {
            let previous = previousRequestedRange ?? range
            let lowerChange = lower - Self.tenths(previous.lowerBound)
            let upperChange = upper - Self.tenths(previous.upperBound)
            if previousRequestedRange != nil && lowerChange == 0 && upperChange == 0 { return self }
            // Restores and filter changes keep the lower bound when neither thumb moved.
            let keepLower = abs(lowerChange) >= abs(upperChange)
            while lower < upper && limit.exceedsLimit(lower: lower, upper: upper) {
                if keepLower { upper -= 1 } else { lower += 1 }
            }
        }
        var result = self
        result.minLevel = Double(lower) / 10
        result.maxLevel = Double(upper) / 10
        return result
    }

    private static func tenths(_ value: Double) -> Int {
        Int((min(max(value, 1), 15) * 10).rounded())
    }
}

extension ConstantTableSettings {
    init(from decoder: any Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        minLevel = try container.decodeIfPresent(Double.self, forKey: .minLevel) ?? 14
        maxLevel = try container.decodeIfPresent(Double.self, forKey: .maxLevel) ?? 15
        includeScores = try container.decodeIfPresent(Bool.self, forKey: .includeScores) ?? false
        selectedCategories = try container.decodeIfPresent(Set<String>.self, forKey: .selectedCategories) ?? []
        selectedVersions = try container.decodeIfPresent(Set<String>.self, forKey: .selectedVersions) ?? []
        showFavoritesOnly = try container.decodeIfPresent(Bool.self, forKey: .showFavoritesOnly) ?? false
        hideUnavailableSongs = try container.decodeIfPresent(Bool.self, forKey: .hideUnavailableSongs) ?? false
        showPlayableSongsOnly = try container.decodeIfPresent(Bool.self, forKey: .showPlayableSongsOnly) ?? false
        utageOnly = try container.decodeIfPresent(Bool.self, forKey: .utageOnly) ?? false
    }
}
