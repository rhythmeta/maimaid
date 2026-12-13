import Foundation

extension SongsView {
    nonisolated static func makeSongSnapshot(from extraction: SongSnapshotExtraction) -> SongFilterSnapshot {
        let sheetSnapshots = extraction.sheets.map { sheet in
            SongFilterSnapshot.SheetSnapshot(
                type: sheet.type.lowercased(),
                difficulty: sheet.difficulty.lowercased(),
                noteDesigner: sheet.noteDesigner,
                ratingLevel: sheet.ratingLevel,
                isPlayable: sheet.isPlayable,
                isPlayableOnActiveServer: sheet.isPlayableOnActiveServer
            )
        }

        let maxDifficulty = sheetSnapshots.filter(\.isPlayable).compactMap(\.ratingLevel).max() ?? 0.0

        return SongFilterSnapshot(
            songIdentifier: extraction.songIdentifier,
            songId: extraction.songId,
            category: extraction.category,
            title: extraction.title,
            artist: extraction.artist,
            version: extraction.version,
            releaseDate: extraction.releaseDate,
            sortOrder: extraction.sortOrder,
            isFavorite: extraction.isFavorite,
            searchKeywords: extraction.searchKeywords,
            aliases: extraction.aliases,
            providerSongIds: extraction.providerSongIds,
            sheets: sheetSnapshots,
            maxDifficulty: maxDifficulty
        )
    }

    // Combined filters intentionally remain in one pure function so background sorting is deterministic.
    // swiftlint:disable:next cyclomatic_complexity function_body_length
    nonisolated static func filterAndSortSongIdentifiers(
        from snapshots: [SongFilterSnapshot],
        cache: inout CatalogSearchCache,
        settings: FilterSettings,
        searchText: String,
        sort: (option: SortOption, ascending: Bool)
    ) -> [String] {
        let normalizedSearch = SearchTextNormalizer.normalized(searchText)
        let compactSearch = normalizedSearch.filter { !$0.isWhitespace }
        let searchedSongId = Int(searchText.trimmingCharacters(in: .whitespacesAndNewlines))
        let hasSearch = !searchText.isEmpty
        let hasCategories = !settings.selectedCategories.isEmpty
        let hasVersions = !settings.selectedVersions.isEmpty
        let hasTypes = !settings.selectedTypes.isEmpty
        let hasDifficulties = !settings.selectedDifficulties.isEmpty

        let filtered = snapshots.filter { song in
            if hasSearch {
                func matches(_ value: String) -> Bool {
                    cache.matches(value, query: normalizedSearch, compactQuery: compactSearch)
                }
                let idMatch = searchedSongId.map { songId in
                    songId > 0 && (song.songId == songId || song.providerSongIds.contains(songId))
                } ?? false
                guard idMatch || matches(song.title) || matches(song.artist)
                    || song.searchKeywords.map(matches) == true || song.aliases.contains(where: matches)
                    || song.sheets.contains(where: { $0.noteDesigner.map(matches) == true }) else {
                    return false
                }
            }

            if settings.showFavoritesOnly && !song.isFavorite {
                return false
            }

            if hasCategories && !settings.selectedCategories.contains(song.category) {
                return false
            }

            if hasVersions {
                guard let version = song.version, settings.selectedVersions.contains(version) else {
                    return false
                }
            }

            if hasTypes || hasDifficulties || settings.hideDeletedSongs || settings.showOnlyPlayableSongs {
                var hasMatchingType = !hasTypes
                var hasMatchingDifficulty = !hasDifficulties
                var isPlayable = !settings.hideDeletedSongs
                var hasPlayableOnActiveServer = !settings.showOnlyPlayableSongs

                for sheet in song.sheets {
                    if hasTypes && settings.selectedTypes.contains(sheet.type) {
                        hasMatchingType = true
                    }

                    if hasDifficulties && settings.selectedDifficulties.contains(sheet.difficulty) {
                        let level = sheet.ratingLevel ?? 0.0
                        if level >= settings.minLevel && level <= settings.maxLevel {
                            hasMatchingDifficulty = true
                        }
                    }

                    if settings.hideDeletedSongs && sheet.isPlayable {
                        isPlayable = true
                    }

                    if settings.showOnlyPlayableSongs && sheet.isPlayableOnActiveServer {
                        hasPlayableOnActiveServer = true
                    }
                }

                if !hasMatchingType || !hasMatchingDifficulty || !isPlayable || !hasPlayableOnActiveServer {
                    return false
                }
            }

            return true
        }

        let (sortOption, sortAscending) = sort
        return filtered.sorted { firstSong, secondSong in
            switch sortOption {
            case .defaultOrder:
                return sortAscending
                    ? (firstSong.sortOrder < secondSong.sortOrder)
                    : (firstSong.sortOrder > secondSong.sortOrder)
            case .versionAndDate:
                let orderA = ThemeUtils.versionSortOrder(firstSong.version ?? "")
                let orderB = ThemeUtils.versionSortOrder(secondSong.version ?? "")

                if orderA != orderB {
                    return sortAscending ? (orderA < orderB) : (orderA > orderB)
                }

                let releaseA = firstSong.releaseDate ?? "0000-00-00"
                let releaseB = secondSong.releaseDate ?? "0000-00-00"
                if releaseA != releaseB {
                    return sortAscending ? (releaseA < releaseB) : (releaseA > releaseB)
                }
                return firstSong.sortOrder < secondSong.sortOrder
            case .difficulty:
                if firstSong.maxDifficulty == secondSong.maxDifficulty {
                    return firstSong.sortOrder < secondSong.sortOrder
                }
                return sortAscending
                    ? (firstSong.maxDifficulty < secondSong.maxDifficulty)
                    : (firstSong.maxDifficulty > secondSong.maxDifficulty)
            }
        }
        .map(\.songIdentifier)
    }
}
