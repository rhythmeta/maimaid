import Foundation

struct ConstantTableSettings: Codable, Equatable, Sendable {
    static let maximumGroupCount = 11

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

    /// Restored ranges use the lower bound as their anchor, without slider drag history.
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
        let upper = min(max(first, second), lower + Self.maximumGroupCount - 1)
        result.minLevel = Double(lower) / 10
        result.maxLevel = Double(upper) / 10
        return result
    }

    /// Preserve the dragged endpoint and move the opposite thumb when the span exceeds 1.0.
    func adjustingRange(
        minLevel: Double, maxLevel: Double,
        previousRequestedRange: ClosedRange<Double>? = nil
    ) -> Self {
        guard minLevel.isFinite, maxLevel.isFinite else { return self }
        let first = Self.tenths(minLevel)
        let second = Self.tenths(maxLevel)
        var lower = min(first, second)
        var upper = max(first, second)
        let maximumSpan = Self.maximumGroupCount - 1
        if upper - lower > maximumSpan {
            let previous = previousRequestedRange ?? normalized().range
            let lowerChange = lower - Self.tenths(previous.lowerBound)
            let upperChange = upper - Self.tenths(previous.upperBound)
            guard lowerChange != 0 || upperChange != 0 else { return self }
            if abs(lowerChange) >= abs(upperChange) {
                upper = lower + maximumSpan
            } else {
                lower = upper - maximumSpan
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
