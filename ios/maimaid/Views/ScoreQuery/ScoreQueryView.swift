import SwiftUI
import SwiftData

// Persisted filters, statistics, sorting, and result navigation share one query lifecycle.
// swiftlint:disable:next type_body_length
struct ScoreQueryView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.colorScheme) private var colorScheme
    @Query private var songs: [Song]
    @Query(filter: #Predicate<UserProfile> { $0.isActive == true }) private var activeProfiles: [UserProfile]

    // MARK: - State

    @State private var songMap: [String: Song] = [:]
    @State private var allEntries: [ScoreEntry] = []
    @State private var filteredEntries: [ScoreEntry] = []
    @State private var isLoading = true
    @State private var searchText = ""
    @State private var searchTask: Task<Void, Never>?
    @State private var preferences = ScoreQueryPreferences()
    @State private var isShowingFilters = false

    // Display settings (persisted)
    @AppStorage(AppStorageKeys.scoreQueryDisplayMode) private var displayMode: DisplayMode = .grid
    @AppStorage(AppStorageKeys.scoreQuerySortMode) private var sortMode: SortMode = .rating
    @AppStorage(AppStorageKeys.scoreQuerySortAscending) private var sortAscending: Bool = false

    // Stats

    private var filterBinding: Binding<ScoreQueryFilterSettings> {
        Binding(
            get: { preferences.filters },
            set: { preferences.filters = $0 }
        )
    }

    private var activeServer: GameServer {
        activeProfiles.first.flatMap { GameServer(rawValue: $0.server) } ?? .jp
    }

    /// 和曲库筛选同一套排序：分类按固定顺序，版本最新在前。
    private var filterCategories: [String] {
        Array(Set(songs.map(\.category).filter { !$0.isEmpty })).sorted {
            ThemeUtils.categorySortOrder($0) < ThemeUtils.categorySortOrder($1)
        }
    }

    private var filterVersions: [String] {
        Array(Set(songs.compactMap(\.version))).sorted {
            ThemeUtils.versionSortOrder($0) > ThemeUtils.versionSortOrder($1)
        }
    }

    // MARK: - Types

    enum DisplayMode: String, CaseIterable {
        case grid, list
    }

    enum SortMode: String, CaseIterable {
        case rating, achievement, level
    }

    struct ScoreEntry: Identifiable, Sendable {
        let id: String // sheetId
        let songId: Int
        let songIdentifier: String
        let songTitle: String
        let aliases: [String]
        let searchKeywords: String?
        let imageName: String
        let difficulty: String
        let type: String
        let category: String
        let version: String?
        let level: Double
        let achievement: Double
        let rank: String
        let rating: Int
        let fc: String?
        let fs: String?
        let dxScore: Int
        let maxDxScore: Int
        let playCount: Int?
    }

    // MARK: - Body

    var body: some View {
        Group {
            if isLoading {
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else if filteredEntries.isEmpty {
                ContentUnavailableView(
                    "scoreQuery.empty",
                    systemImage: "music.note.list",
                    description: Text("")
                )
            } else if displayMode == .grid {
                MaimaiCoverGrid(
                    items: filteredEntries,
                    itemID: \.id,
                    preferenceKey: AppStorageKeys.scoreQueryGridColumns,
                    contentTopPadding: 8,
                    contentBottomPadding: 28,
                    header: {
                        ScoreQuerySummaryCard(entries: filteredEntries)
                            .background(
                                Color(.secondarySystemGroupedBackground),
                                in: .rect(cornerRadius: ScoreQuerySummaryCard.cornerRadius)
                            )
                            .padding(.horizontal, 16)
                            .padding(.top, 8)
                    },
                    tile: { entry, columns, cellSize, transforming in
                        SongDetailLink(
                            song: songMap[entry.songIdentifier],
                            preferredType: entry.type,
                            isEnabled: !transforming
                        ) {
                            gridCell(
                                entry: entry,
                                cellSize: cellSize,
                                cornerRadius: columns == 3 ? 10 : 6,
                                intCols: columns
                            )
                        }
                    }
                )
            } else {
                List {
                    Section {
                        ScoreQuerySummaryCard(entries: filteredEntries)
                            .listRowInsets(EdgeInsets())
                            .listRowSeparator(.hidden)
                    }
                    .listSectionSpacing(8)

                    Section {
                        ForEach(filteredEntries) { entry in
                            SongDetailLink(song: songMap[entry.songIdentifier], preferredType: entry.type) {
                                ScoreEntryRow(entry: .init(
                                    songTitle: entry.songTitle,
                                    imageName: entry.imageName,
                                    achievement: entry.achievement,
                                    rating: entry.rating,
                                    level: entry.level,
                                    difficulty: entry.difficulty,
                                    type: entry.type,
                                    dxScore: entry.dxScore,
                                    maxDxScore: entry.maxDxScore,
                                    fc: entry.fc,
                                    fs: entry.fs,
                                    playCount: entry.playCount
                                ))
                            }
                        }
                    }
                }
            }
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle("scoreQuery.title")
        .navigationBarTitleDisplayMode(.large)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    withAnimation(.easeInOut(duration: 0.25)) {
                        displayMode = displayMode == .grid ? .list : .grid
                    }
                } label: {
                    Label(
                        displayMode == .grid ? "scoreQuery.display.list" : "scoreQuery.display.grid",
                        systemImage: displayMode == .grid ? "list.bullet" : "square.grid.2x2"
                    )
                    .contentTransition(.symbolEffect(.replace))
                }
            }

            ToolbarItem(placement: .topBarTrailing) {
                Menu("sort.title", systemImage: "arrow.up.arrow.down") {
                    Picker("sort.title", selection: $sortMode) {
                        Label("scoreQuery.sort.rating", systemImage: "star.fill").tag(SortMode.rating)
                        Label("scoreQuery.sort.achievement", systemImage: "percent").tag(SortMode.achievement)
                        Label("scoreQuery.sort.level", systemImage: "chart.bar.fill").tag(SortMode.level)
                    }

                    Divider()

                    Button {
                        sortAscending.toggle()
                    } label: {
                        Label(
                            sortAscending ? String(localized: "sort.ascending") : String(localized: "sort.descending"),
                            systemImage: sortAscending ? "arrow.up" : "arrow.down"
                        )
                    }
                }
            }

            ToolbarItem(placement: .topBarTrailing) {
                Button("filter.title", systemImage: "line.3.horizontal.decrease.circle") {
                    isShowingFilters = true
                }
                .tint(preferences.filters.isEmpty ? .primary : .blue)
            }
        }
        .searchable(text: $searchText, prompt: "search.placeholder")
        .sheet(isPresented: $isShowingFilters) {
            ScoreQueryFilterView(
                settings: filterBinding,
                categories: filterCategories,
                versions: filterVersions
            )
        }
        .onChange(of: searchText) { _, _ in
            debounceFilter()
        }
        .onChange(of: sortMode) { _, _ in applyFiltersAndSort() }
        .onChange(of: sortAscending) { _, _ in applyFiltersAndSort() }
        .onChange(of: preferences.filters) { _, _ in applyFiltersAndSort() }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiScoresDidChange)) { notification in
            if let changedProfileID = notification.object as? UUID,
               changedProfileID != activeProfiles.first?.id {
                return
            }
            Task { await loadData() }
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiSongAliasesDidChange)) { _ in
            applyFiltersAndSort()
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiPersonalSettingsDidRestore)) { _ in
            preferences.reload()
            applyFiltersAndSort()
        }
        .task(id: activeProfiles.first?.server) {
            await loadData()
        }
    }

    // MARK: - Content View

    private func gridCell(entry: ScoreEntry, cellSize: CGFloat, cornerRadius: CGFloat, intCols: Int) -> some View {
        ZStack(alignment: .bottomTrailing) {
            SongJacketView(
                imageName: entry.imageName,
                size: cellSize,
                cornerRadius: cornerRadius
            )
            .overlay {
                RoundedRectangle(cornerRadius: cornerRadius)
                    .stroke(
                        ThemeUtils.colorForDifficulty(entry.difficulty, entry.type, colorScheme),
                        lineWidth: intCols > 5 ? 1.5 : 2
                    )
            }

            scoreBadges(entry: entry, intCols: intCols)
                .padding(2)
        }
    }

    @ViewBuilder
    private func scoreBadges(entry: ScoreEntry, intCols: Int) -> some View {
        VStack(alignment: .trailing, spacing: 2) {
            gridBadge(
                text: entry.rank,
                color: RatingUtils.colorForRank(entry.rank),
                intCols: intCols
            )

            if let fc = entry.fc, !fc.isEmpty {
                gridBadge(
                    text: ThemeUtils.normalizeFC(fc),
                    color: ThemeUtils.fcColor(fc),
                    intCols: intCols
                )
            }

            if let fs = entry.fs, !fs.isEmpty {
                gridBadge(
                    text: ThemeUtils.normalizeFS(fs),
                    color: ThemeUtils.fsColor(fs),
                    intCols: intCols
                )
            }
        }
    }

    private func gridBadge(text: String, color: Color, intCols: Int) -> some View {
        Text(text)
            .font(.system(size: intCols > 5 ? 7 : 9, weight: .black, design: .rounded))
            .foregroundStyle(.white)
            .padding(.horizontal, 3)
            .padding(.vertical, 1)
            .background(color, in: RoundedRectangle(cornerRadius: 3))
            .lineLimit(1)
    }

    // MARK: - Data Loading

    private func loadData() async {
        let map = ScoreService.shared.scoreMap(context: modelContext)

        var sMap: [String: Song] = [:]
        var rootEntries: [ScoreEntry] = []

        for (index, song) in songs.enumerated() {
            if index.isMultiple(of: 32) {
                await Task.yield()
            }
            sMap[song.songIdentifier] = song

            if song.category.lowercased().contains("utage") || song.category.contains("宴") { continue }

            for sheet in song.sheets {
                if sheet.type.lowercased().contains("utage") { continue }

                guard ServerChartPolicy.isPlayable(sheet, on: activeServer) else { continue }
                let metadata = ServerChartPolicy.metadata(for: sheet, on: activeServer)
                guard let level = metadata.ratingLevel else { continue }

                let score = scoreForSheet(sheet, in: map)

                guard let score, score.rate > 0 else { continue }

                let rank = RatingUtils.calculateRank(achievement: score.rate)
                let rating = RatingUtils.calculateRating(internalLevel: level, achievement: score.rate)

                rootEntries.append(ScoreEntry(
                    id: "\(sheet.songIdentifier)_\(sheet.type)_\(sheet.difficulty)",
                    songId: song.songId,
                    songIdentifier: song.songIdentifier,
                    songTitle: song.title,
                    aliases: song.aliases,
                    searchKeywords: song.searchKeywords,
                    imageName: song.imageName,
                    difficulty: sheet.difficulty,
                    type: sheet.type,
                    category: song.category,
                    version: song.version,
                    level: level,
                    achievement: score.rate,
                    rank: rank,
                    rating: rating,
                    fc: score.fc,
                    fs: score.fs,
                    dxScore: score.dxScore,
                    maxDxScore: (sheet.total ?? 0) * 3,
                    playCount: score.playCount
                ))
            }
        }

        self.songMap = sMap
        self.allEntries = rootEntries
        applyFiltersAndSort()
        isLoading = false
    }

    // MARK: - Filtering & Sorting

    private func debounceFilter() {
        searchTask?.cancel()
        searchTask = Task {
            try? await Task.sleep(for: .milliseconds(300))
            if !Task.isCancelled {
                applyFiltersAndSort()
            }
        }
    }

    private func applyFiltersAndSort() {
//        let searchLower = searchText.lowercased()
        let hasSearch = !searchText.isEmpty
        let normalizedSearch = SearchTextNormalizer.normalized(searchText)
        let compactSearch = SearchTextNormalizer.compact(searchText)
        let diffFilter = preferences.filters.selectedDifficulties
        let versionFilter = preferences.filters.selectedVersions
        let categoryFilter = preferences.filters.selectedCategories
        let typeFilter = preferences.filters.selectedTypes
        let hasLevelRange = preferences.filters.hasLevelRange
        let minLevel = preferences.filters.minLevel
        let maxLevel = preferences.filters.maxLevel
        let rankFilter = preferences.filters.selectedRanks
        let fcFilter = preferences.filters.selectedFC
        let fsFilter = preferences.filters.selectedFS
        let currentSortMode = sortMode
        let ascending = sortAscending

        var entries: [ScoreEntry] = []

        for entry in allEntries {
            // Search filter
            if hasSearch {
                let searchableAliases = CommunityAliasService.shared.mergingSearchableAliases(
                    entry.aliases,
                    for: entry.songIdentifier
                )
                let matches = SearchTextNormalizer.matches(
                    entry.songTitle,
                    normalizedQuery: normalizedSearch,
                    compactQuery: compactSearch,
                ) || searchableAliases.contains(where: {
                    SearchTextNormalizer.matches(
                        $0,
                        normalizedQuery: normalizedSearch,
                        compactQuery: compactSearch,
                    )
                }) || (entry.searchKeywords.map {
                    SearchTextNormalizer.matches(
                        $0,
                        normalizedQuery: normalizedSearch,
                        compactQuery: compactSearch,
                    )
                } ?? false)
                if !matches { continue }
            }

            // Difficulty + constant range. The range hangs off the difficulty selection:
            // with no difficulty picked the range stays dormant, same as the catalog and Best table.
            if !diffFilter.isEmpty {
                if !diffFilter.contains(entry.difficulty.lowercased()) { continue }
                if hasLevelRange && (entry.level < minLevel || entry.level > maxLevel) { continue }
            }

            // Chart type filter (DX / STD)
            if !typeFilter.isEmpty {
                let normalizedType = entry.type.lowercased() == "standard" ? "std" : entry.type.lowercased()
                if !typeFilter.contains(normalizedType) { continue }
            }

            // Category filter
            if !categoryFilter.isEmpty && !categoryFilter.contains(entry.category) { continue }

            // Version filter; songs without a version never match an explicit selection.
            if !versionFilter.isEmpty {
                guard let version = entry.version, versionFilter.contains(version) else { continue }
            }

            // Rank filter
            if !rankFilter.isEmpty && !rankFilter.contains(entry.rank) { continue }

            // FC filter
            if !fcFilter.isEmpty {
                let normalizedFC = entry.fc.map { ThemeUtils.normalizeFC($0) } ?? ""
                if !fcFilter.contains(normalizedFC) { continue }
            }

            // FS filter
            if !fsFilter.isEmpty {
                let normalizedFS = entry.fs.map { ThemeUtils.normalizeFS($0) } ?? ""
                if !fsFilter.contains(normalizedFS) { continue }
            }

            entries.append(entry)
        }

        // Sort
        entries.sort { firstEntry, secondEntry in
            let result: Bool
            switch currentSortMode {
            case .rating:
                result = firstEntry.rating > secondEntry.rating
            case .achievement:
                result = firstEntry.achievement > secondEntry.achievement
            case .level:
                result = firstEntry.level > secondEntry.level
            }
            return ascending ? !result : result
        }

        filteredEntries = entries
    }

    private func scoreForSheet(_ sheet: Sheet, in map: [String: Score]) -> Score? {
        for candidate in candidateSheetIds(for: sheet) {
            if let score = map[candidate] {
                return score
            }
        }
        return nil
    }

    private func candidateSheetIds(for sheet: Sheet) -> [String] {
        let rawIdentifiers: [String?] = [
            sheet.songIdentifier,
            sheet.song.map { String($0.songId) },
            sheet.song?.songIdentifier,
            sheet.songId == 0 ? nil : String(sheet.songId)
        ]

        var candidates: [String] = []
        var seen = Set<String>()

        for raw in rawIdentifiers {
            guard let raw, !raw.isEmpty, raw != "0" else { continue }

            for separator in ["_", "-"] {
                let sheetId = "\(raw)\(separator)\(sheet.type)\(separator)\(sheet.difficulty)"
                if seen.insert(sheetId).inserted {
                    candidates.append(sheetId)
                }
            }
        }

        return candidates
    }
}
