import SwiftUI
import SwiftData

struct PlateProgressView: View {
    @Environment(\.modelContext) private var modelContext
    @Query private var songs: [Song]
    @Query(filter: #Predicate<UserProfile> { $0.isActive }) private var activeProfiles: [UserProfile]

    @AppStorage(AppStorageKeys.plateProgressGroup) private var selectedGroupID = ""
    @AppStorage(AppStorageKeys.plateProgressDifficulty) private var storedDifficulty = "master"
    @AppStorage(AppStorageKeys.plateProgressType) private var selectedPlate: PlateType = .sho
    @AppStorage(AppStorageKeys.plateProgressRemainingOnly) private var remainingOnly = false
    @AppStorage(AppStorageKeys.plateProgressSortByProgress) private var sortByProgress = true
    @State private var showingFilters = false
    @State private var toast = DetailToast()

    @State private var groups: [VersionPlateGroup] = []
    @State private var rankedGroups: [VersionPlateGroup] = []
    @State private var cachedSections: [(level: String, sheets: [Sheet])] = []
    @State private var achievedCache: [String: Bool] = [:]
    @State private var scoreCache: [String: Score] = [:]
    @State private var isComputing = true
    @State private var recomputeTask: Task<Void, Never>?

    private var selection: PlateProgressSnapshot.Selection? {
        guard let group = groups.first(where: { $0.preferenceID == selectedGroupID }) ?? groups.first else {
            return nil
        }
        return .init(group: group, difficulty: storedDifficulty, plate: selectedPlate)
    }

    private var hasFilters: Bool {
        guard let first = groups.first else { return false }
        return !sortByProgress || remainingOnly || selection != PlateProgressSnapshot.Selection(group: first)
    }

    private var activeServer: GameServer {
        activeProfiles.first.flatMap { GameServer(rawValue: $0.server) } ?? .jp
    }

    private var totalSheetCount: Int {
        cachedSections.reduce(0) { $0 + $1.sheets.count }
    }

    private var achievedSheetCount: Int {
        cachedSections.reduce(0) { partialResult, section in
            partialResult + section.sheets.count(where: isAchieved)
        }
    }

    private var visibleSections: [(level: String, sheets: [Sheet])] {
        guard remainingOnly else { return cachedSections }
        return cachedSections.filter { section in
            section.sheets.contains { !isAchieved($0) }
        }
    }

    var body: some View {
        let sections = visibleSections
        ScrollView {
            VStack(spacing: 20) {
                if let selection {
                    PlateProgressSummary(selection: selection, completed: achievedSheetCount, total: totalSheetCount)
                }

                if isComputing {
                    ProgressView("plate.loading")
                        .controlSize(.large)
                        .frame(maxWidth: .infinity, minHeight: 240)
                } else if cachedSections.isEmpty {
                    ContentUnavailableView(
                        "plate.unavailable.title", systemImage: "music.note.list",
                        description: Text("plate.unavailable.description")
                    )
                    .frame(maxWidth: .infinity, minHeight: 280)
                } else if sections.isEmpty {
                    ContentUnavailableView("plate.remaining.empty", systemImage: "checkmark.circle")
                        .frame(maxWidth: .infinity, minHeight: 280)
                } else if let selection {
                    LazyVStack(spacing: 24) {
                        ForEach(sections, id: \.level) { section in
                            PlateProgressLevelSection(
                                section: section,
                                plate: selection.plate,
                                remainingOnly: remainingOnly,
                                achievements: achievedCache,
                                scores: scoreCache
                            )
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 40)
        }
        .background(Color(.systemGroupedBackground))
        .modifier(DetailToastModifier(toast: toast))
        .navigationTitle("plate.title")
        .navigationBarTitleDisplayMode(.large)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button(
                    "filter.title",
                    systemImage: hasFilters
                        ? "line.3.horizontal.decrease.circle.fill" : "line.3.horizontal.decrease.circle"
                ) {
                    showingFilters = true
                }
                .disabled(selection == nil)
            }
        }
        .sheet(isPresented: $showingFilters) {
            if let selection {
                PlateProgressFilterSheet(
                    groups: sortByProgress ? rankedGroups : PlateService.shared.newestFirst(groups),
                    selection: selection,
                    remainingOnly: $remainingOnly, sortByProgress: $sortByProgress,
                    canReset: hasFilters, select: select, reset: resetFilters
                )
            }
        }
        .task {
            // Keep the chart list and scroll position when returning from collectible details.
            if isComputing { reloadGroups() }
        }
        .onChange(of: selection) { scheduleRecompute() }
        .onChange(of: activeProfiles.first?.id) { scheduleRecompute() }
        .onChange(of: activeServer) { scheduleRecompute() }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiScoresDidChange)) { _ in
            recomputeProgress()
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiCatalogDidChange)) { _ in
            reloadGroups()
        }
        .onDisappear {
            recomputeTask?.cancel()
        }
    }

    private func select(_ newSelection: PlateProgressSnapshot.Selection) {
        selectedGroupID = newSelection.group.preferenceID
        storedDifficulty = newSelection.difficulty
        selectedPlate = newSelection.plate
    }

    private func resetFilters() {
        selectedGroupID = ""
        storedDifficulty = "master"
        selectedPlate = .sho
        remainingOnly = false
        sortByProgress = true
    }

    private func reloadGroups() {
        let previous = selection
        groups = PlateService.shared.getVersionGroups()
        if let selection {
            storedDifficulty = selection.difficulty
            selectedPlate = selection.plate
        } else {
            showingFilters = false
        }
        // A changed selection already schedules its update through onChange.
        if selection == previous { scheduleRecompute() }
    }

    private func scheduleRecompute() {
        isComputing = true
        cachedSections = []
        recomputeTask?.cancel()
        recomputeTask = Task { @MainActor in
            // Coalesce a group change and its difficulty/plate fallbacks before reading SwiftData.
            await Task.yield()
            guard !Task.isCancelled else { return }
            recomputeProgress()
        }
    }

    private func recomputeProgress() {
        defer { isComputing = false }
        guard let selection else {
            rankedGroups = []
            cachedSections = []
            achievedCache = [:]
            scoreCache = [:]
            return
        }
        scoreCache = ScoreService.shared.scoreMap(context: modelContext)
        let progress = PlateService.shared.calculateProgress(
            songs: songs,
            groups: groups,
            selection: selection,
            server: activeServer,
            scores: scoreCache
        )
        rankedGroups = progress.groups
        cachedSections = progress.sections.map { (level: $0.key, sheets: $0.value) }
            .sorted { parseLevel($0.level) > parseLevel($1.level) }
        achievedCache = progress.achieved
    }

    private func isAchieved(_ sheet: Sheet) -> Bool {
        achievedCache[BackendSyncShared.canonicalScoreSheetId(for: sheet)] == true
    }

    private func parseLevel(_ level: String) -> Double {
        Double(level.replacing("+", with: ".7")) ?? 0
    }
}
