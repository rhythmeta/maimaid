//
//  ContentView.swift
//  maimaid
//
//  Created by 西 宫缄 on 2/23/26.
//

import SwiftUI
import SwiftData

enum SortOption: String, CaseIterable, Identifiable, Sendable {
    case defaultOrder = "sort.default"
    case versionAndDate = "sort.versionDate"
    case difficulty = "sort.difficulty"

    var id: String { self.rawValue }
}

// Catalog filtering, navigation, and scroll restoration share one screen lifecycle.
// swiftlint:disable:next type_body_length
struct SongsView: View {
    private static var prefetchedSongsDescriptor: FetchDescriptor<Song> {
        var descriptor = FetchDescriptor<Song>(sortBy: [SortDescriptor(\Song.sortOrder, order: .forward)])
        descriptor.relationshipKeyPathsForPrefetching = [\Song.sheets]
        return descriptor
    }

    private static let providerSongIdsByName: [String: Set<Int>] = {
        guard let resourceURL = Bundle.main.url(forResource: "songid", withExtension: "json"),
              let resourceData = try? Data(contentsOf: resourceURL),
              let providerSongs = try? JSONDecoder().decode([SongIdItem].self, from: resourceData) else {
            return [:]
        }
        return Dictionary(grouping: providerSongs, by: \.name).mapValues { songs in
            Set(songs.map(\.id))
        }
    }()

    @Environment(\.modelContext) private var modelContext
    @Query(Self.prefetchedSongsDescriptor) private var songs: [Song]
    @Query(filter: #Predicate<UserProfile> { $0.isActive == true }) private var activeProfiles: [UserProfile]

    var searchText: String = ""

    @State private var filterSettings = FilterSettings()
    @State private var showFilterSheet = false
    @State private var isFetching = false
    @AppStorage(AppStorageKeys.songsSortOption) private var sortOption: SortOption = .defaultOrder
    @AppStorage(AppStorageKeys.songsSortAscending) private var sortAscending: Bool = true
    @State private var isGridView: Bool = false
    @State private var displayedSongs: [Song] = []
    @State private var isSorting: Bool = false
    @State private var searchTask: Task<Void, Never>?
    @State private var searchCache = CatalogSearchCache()
    @State private var songsByIdentifier: [String: Song] = [:]
    @State private var snapshotCache: [SongFilterSnapshot] = []

    // Performance: Cache score map to avoid repeated lookups
    @State private var scoreCache: [String: Score] = [:]

    /// Task for background score cache refresh
    @State private var scoreCacheTask: Task<Void, Never>?

    private var activeServer: GameServer {
        activeProfiles.first.flatMap { GameServer(rawValue: $0.server) } ?? .jp
    }

    private func refreshScoreCache() {
        scoreCacheTask?.cancel()
        scoreCacheTask = Task { @MainActor in
            // Small delay to debounce rapid calls
            try? await Task.sleep(for: .milliseconds(50))
            guard !Task.isCancelled else { return }
            scoreCache = ScoreService.shared.scoreMap(context: modelContext)
        }
    }

    var allCategories: [String] {
        Array(Set(songs.map { $0.category })).sorted {
            ThemeUtils.categorySortOrder($0) < ThemeUtils.categorySortOrder($1)
        }
    }

    var allVersions: [String] {
        Array(Set(songs.compactMap { $0.version })).sorted {
            ThemeUtils.versionSortOrder($0) < ThemeUtils.versionSortOrder($1)
        }
    }

    private func extractSongSnapshot(_ song: Song) -> SongSnapshotExtraction {
        var sheets: [SongSnapshotExtraction.SheetExtraction] = []
        sheets.reserveCapacity(song.sheets.count)

        for sheet in song.sheets {
            let metadata = ServerChartPolicy.metadata(for: sheet, on: activeServer)
            sheets.append(
                SongSnapshotExtraction.SheetExtraction(
                    type: sheet.type,
                    difficulty: sheet.difficulty,
                    noteDesigner: sheet.noteDesigner,
                    ratingLevel: metadata.ratingLevel,
                    isPlayable: sheet.regionJp || sheet.regionIntl || sheet.regionCn,
                    isPlayableOnActiveServer: ServerChartPolicy.isPlayable(sheet, on: activeServer)
                )
            )
        }

        let providerSongIds = Self.providerSongIdsByName[song.songIdentifier, default: []]
            .union(Self.providerSongIdsByName[song.title, default: []])

        return SongSnapshotExtraction(
            songIdentifier: song.songIdentifier,
            songId: song.songId,
            category: song.category,
            title: song.title,
            artist: song.artist,
            version: song.version,
            releaseDate: song.releaseDate,
            sortOrder: song.sortOrder,
            isFavorite: song.isFavorite,
            searchKeywords: song.searchKeywords,
            // Pending submissions by the signed-in account stay searchable before approval.
            aliases: CommunityAliasService.shared.mergingSearchableAliases(
                song.aliases,
                for: song.songIdentifier
            ),
            providerSongIds: providerSongIds,
            sheets: sheets
        )
    }

    private func updateDisplayedSongs(debounce: Duration? = nil, refreshSnapshots: Bool = false) {
        searchTask?.cancel()
        if refreshSnapshots {
            snapshotCache = []
            searchCache = CatalogSearchCache()
            songsByIdentifier = [:]
        }
        isSorting = true

        searchTask = Task { @MainActor in
            defer { if !Task.isCancelled { isSorting = false } }
            if let debounce {
                try? await Task.sleep(for: debounce)
            }
            guard !Task.isCancelled else { return }

            let snapshots: [SongFilterSnapshot]
            if snapshotCache.isEmpty {
                let currentSongs = songs
                let extractions = currentSongs.map(extractSongSnapshot)
                snapshots = await Task.detached(priority: .userInitiated) {
                    extractions.map(Self.makeSongSnapshot(from:))
                }.value
                guard !Task.isCancelled else { return }
                songsByIdentifier = Dictionary(uniqueKeysWithValues: currentSongs.map { ($0.songIdentifier, $0) })
                snapshotCache = snapshots
            } else {
                snapshots = snapshotCache
            }

            let currentFilter = filterSettings
            let currentSearch = searchText
            let currentSort = sortOption
            let currentAscending = sortAscending

            let previousCache = searchCache
            let (identifiers, updatedCache) = await Task.detached(priority: .userInitiated) {
                var cache = previousCache
                let results = Self.filterAndSortSongIdentifiers(
                    from: snapshots,
                    cache: &cache,
                    settings: currentFilter,
                    searchText: currentSearch,
                    sort: (currentSort, currentAscending)
                )
                return (results, cache)
            }.value

            guard !Task.isCancelled else { return }
            searchCache = updatedCache
            displayedSongs = identifiers.compactMap { songsByIdentifier[$0] }
        }
    }

    var body: some View {
        NavigationStack {
            ZStack {
                if songs.isEmpty && !isFetching {
                    ContentUnavailableView {
                        Label("songs.unavailable.title", systemImage: "music.note.list")
                    } description: {
                        Text("songs.unavailable.description")
                    }
                } else {
                    Group {
                        if isGridView {
                            gridBody()
                        } else {
                            ScrollView { listContent }
                        }
                    }
                    .overlay {
                        if isSorting {
                            ProgressView()
                                .padding()
                                .background(.ultraThinMaterial)
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                    }

                    if !searchText.isEmpty && displayedSongs.isEmpty && !isSorting {
                        ContentUnavailableView.search(text: searchText)
                            .padding(.top, 40)
                    }
                }
            }
            .navigationTitle("songs.title")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        withAnimation(.easeInOut(duration: 0.25)) {
                            isGridView.toggle()
                        }
                    } label: {
                        Image(systemName: isGridView ? "list.bullet" : "square.grid.2x2")
                            .contentTransition(.symbolEffect(.replace))
                    }
                }

                ToolbarItem(placement: .topBarTrailing) {
                    Menu {
                        Picker("sort.title", selection: $sortOption.animation(.easeInOut)) {
                            ForEach(SortOption.allCases) { option in
                                Text(LocalizedStringKey(option.rawValue)).tag(option)
                            }
                        }

                        Divider()

                        Button {
                            withAnimation(.easeInOut) {
                                sortAscending.toggle()
                            }
                        } label: {
                            Label(
                                sortAscending ? "sort.ascending" : "sort.descending",
                                systemImage: sortAscending ? "arrow.up" : "arrow.down"
                            )
                        }
                    } label: {
                        Image(systemName: "arrow.up.arrow.down")
                    }
                }

                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        showFilterSheet = true
                    } label: {
                        Image(systemName: "line.3.horizontal.decrease.circle")
                            .foregroundStyle(filterSettings == FilterSettings() ? Color.primary : Color.blue)
                    }
                }
            }
        }
        .sheet(isPresented: $showFilterSheet) {
            FilterView(settings: $filterSettings, allCategories: allCategories, allVersions: allVersions)
        }
        .onAppear {
            refreshScoreCache()
            if displayedSongs.isEmpty && !songs.isEmpty {
                updateDisplayedSongs(refreshSnapshots: true)
            }
        }
        // Use single onChange for profile changes
        .onChange(of: activeProfiles.first?.id) { _, _ in
            scoreCache = [:]
            refreshScoreCache()
        }
        .onChange(of: activeProfiles.first?.server) { _, _ in
            updateDisplayedSongs(refreshSnapshots: true)
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiScoresDidChange)) { notification in
            if let changedProfileID = notification.object as? UUID,
               changedProfileID != activeProfiles.first?.id {
                return
            }
            refreshScoreCache()
        }
        .onChange(of: songs) { _, _ in updateDisplayedSongs(refreshSnapshots: true) }
        // Catalog and alias updates can change fields without changing song identities.
        .onReceive(NotificationCenter.default.publisher(for: .maimaiCatalogDidChange)) { _ in
            updateDisplayedSongs(refreshSnapshots: true)
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiSongAliasesDidChange)) { _ in
            updateDisplayedSongs(refreshSnapshots: true)
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiPersonalSettingsDidRestore)) { _ in
            filterSettings.hideDeletedSongs = UserDefaults.app.hideDeletedSongs
            filterSettings.showOnlyPlayableSongs = UserDefaults.app.showOnlyPlayableSongs
        }
        .onChange(of: searchText) { _, _ in updateDisplayedSongs(debounce: .milliseconds(200)) }
        .onChange(of: filterSettings) { _, _ in updateDisplayedSongs() }
        .onChange(of: sortOption) { _, _ in updateDisplayedSongs() }
        .onChange(of: sortAscending) { _, _ in updateDisplayedSongs() }
        .onDisappear {
            searchTask?.cancel()
            scoreCacheTask?.cancel()
            isSorting = false
            songsByIdentifier = [:]
            searchCache = CatalogSearchCache()
            snapshotCache = []
        }
    }

    // MARK: - List Layout

    private var listContent: some View {
        LazyVStack(spacing: 8) {
            ForEach(displayedSongs) { song in
                SongDetailLink(song: song) {
                    SongRowView(song: song, scoreCache: scoreCache)
                }
            }
        }
        .padding(.vertical, 12)
    }

    // MARK: - Grid Layout

    private func gridBody() -> some View {
        MaimaiCoverGrid(
            items: displayedSongs,
            itemID: \.songIdentifier,
            preferenceKey: AppStorageKeys.songsGridColumns,
            contentTopPadding: 12,
            contentBottomPadding: 96,
            header: { EmptyView() },
            tile: { song, columns, cellSize, transforming in
                gridCellView(
                    song: song,
                    intCols: columns,
                    cellSize: cellSize,
                    transforming: transforming
                )
            }
        )
    }

    @ViewBuilder
    private func gridCellView(
        song: Song,
        intCols: Int,
        cellSize: CGFloat,
        transforming: Bool
    ) -> some View {
        SongDetailLink(song: song, isEnabled: !transforming) {
            SongGridCell(
                song: song,
                scoreCache: scoreCache,
                columnCount: intCols,
                cellSize: cellSize,
                cornerRadius: 0,
                showDots: true
            )
        }
    }
}

// MARK: - Conditional modifier helper

extension View {
    @ViewBuilder
    func `if`<Content: View>(_ condition: Bool, transform: (Self) -> Content) -> some View {
        if condition {
            transform(self)
        } else {
            self
        }
    }
}
