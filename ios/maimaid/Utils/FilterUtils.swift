import Foundation

struct FilterSettings: Equatable, Sendable {
    var selectedCategories: Set<String> = []
    var selectedVersions: Set<String> = []
    var selectedDifficulties: Set<String> = []
    var selectedTypes: Set<String> = []

    var minLevel: Double = 1.0
    var maxLevel: Double = 15.0
    var showFavoritesOnly: Bool = false

    // Initialized from UserDefaults, persisted in FilterView
    var hideDeletedSongs: Bool = UserDefaults.app.hideDeletedSongs
    var showOnlyPlayableSongs: Bool = UserDefaults.app.showOnlyPlayableSongs
}

@MainActor
class FilterUtils {
    static func filterSongs(
        _ songs: [Song],
        settings: FilterSettings,
        searchText: String = "",
        server: GameServer = .jp
    ) -> [Song] {
        songs.filter { song in
            // 1. Search Text
            if !searchText.isEmpty {
                let normalizedSearch = SearchTextNormalizer.normalized(searchText)
                let compactSearch = SearchTextNormalizer.compact(searchText)
                let matchesSearch = SearchTextNormalizer.matches(
                    song.title,
                    normalizedQuery: normalizedSearch,
                    compactQuery: compactSearch,
                ) || SearchTextNormalizer.matches(
                    song.artist,
                    normalizedQuery: normalizedSearch,
                    compactQuery: compactSearch,
                ) || song.sheets.contains(where: { sheet in
                    guard let noteDesigner = sheet.noteDesigner else { return false }
                    return SearchTextNormalizer.matches(
                        noteDesigner,
                        normalizedQuery: normalizedSearch,
                        compactQuery: compactSearch,
                    )
                }) || (song.searchKeywords.map {
                    SearchTextNormalizer.matches(
                        $0,
                        normalizedQuery: normalizedSearch,
                        compactQuery: compactSearch,
                    )
                } ?? false) || song.aliases.contains(where: {
                    SearchTextNormalizer.matches(
                        $0,
                        normalizedQuery: normalizedSearch,
                        compactQuery: compactSearch,
                    )
                }) || String(song.songId) == searchText
                if !matchesSearch { return false }
            }

            // 2. Favorites
            if settings.showFavoritesOnly && !song.isFavorite {
                return false
            }

            // 3. Multi-Categories
            if !settings.selectedCategories.isEmpty && !settings.selectedCategories.contains(song.category) {
                return false
            }

            // 4. Versions
            if !settings.selectedVersions.isEmpty {
                guard let version = song.version, settings.selectedVersions.contains(version) else {
                    return false
                }
            }

            // 5. Types
            if !settings.selectedTypes.isEmpty {
                let hasMatchingType = song.sheets.contains { sheet in
                    settings.selectedTypes.contains(sheet.type.lowercased())
                }
                if !hasMatchingType { return false }
            }

            // 6. Difficulty Range + Reference Levels
            if !settings.selectedDifficulties.isEmpty {
                let hasMatchingDifficultyInRange = song.sheets.contains { sheet in
                    let difficultyMatches = settings.selectedDifficulties.contains(sheet.difficulty.lowercased())
                    if !difficultyMatches { return false }

                    let level = ServerChartPolicy.metadata(for: sheet, on: server).ratingLevel ?? 0.0
                    return level >= settings.minLevel && level <= settings.maxLevel
                }
                if !hasMatchingDifficultyInRange { return false }
            }

            // 7. Hide Deleted Songs
            if settings.hideDeletedSongs {
                let isPlayable = song.sheets.contains { sheet in
                    sheet.regionJp || sheet.regionIntl || sheet.regionCn
                }

                if !isPlayable {
                    return false
                }
            }

            if settings.showOnlyPlayableSongs,
               !song.sheets.contains(where: { ServerChartPolicy.isPlayable($0, on: server) }) {
                return false
            }

            return true
        }
    }
}
