import SwiftUI
import SwiftData

// Plate filters and progress presentation operate over the same cached song snapshot.
// swiftlint:disable:next type_body_length
struct PlateProgressView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Query private var songs: [Song]
    @Query(filter: #Predicate<UserProfile> { $0.isActive }) private var activeProfiles: [UserProfile]

    // Filters
    @AppStorage(AppStorageKeys.plateProgressGroup) private var selectedGroupID = ""
    @AppStorage(AppStorageKeys.plateProgressDifficulty) private var storedDifficulty = "master"
    @AppStorage(AppStorageKeys.plateProgressType) private var selectedPlate: PlateType = .sho
    @AppStorage(AppStorageKeys.plateProgressRemainingOnly) private var remainingOnly = false

    // Data
    @State private var groups: [VersionPlateGroup] = []

    // Cached computation results
    @State private var rankedGroups: [VersionPlateGroup] = []
    @State private var cachedSections: [(level: String, sheets: [Sheet])] = []
    @State private var achievedCache: [String: Bool] = [:]
    @State private var scoreCache: [String: Score] = [:]
    @State private var isComputing = false
    @State private var hasAppeared = false
    @State private var recomputeTask: Task<Void, Never>?

    private let difficulties = ["basic", "advanced", "expert", "master", "remaster"]

    private var selectedGroup: VersionPlateGroup? {
        groups.first(where: { $0.preferenceID == selectedGroupID }) ?? groups.first
    }

    private var selectedDifficulty: String {
        guard difficulties.contains(storedDifficulty) else { return "master" }
        return selectedGroup?.supportedDifficulty(storedDifficulty) ?? "master"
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

    private var progressValue: Double {
        guard totalSheetCount > 0 else { return 0 }
        return Double(achievedSheetCount) / Double(totalSheetCount)
    }

    private var remainingSheetCount: Int {
        max(totalSheetCount - achievedSheetCount, 0)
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
                headerView

                if selectedGroup == nil {
                    ProgressView()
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
                } else {
                    LazyVStack(spacing: 24) {
                        ForEach(sections, id: \.level) { section in
                            PlateProgressLevelSection(
                                section: section,
                                plate: selectedPlate,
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
        .navigationTitle("plate.title")
        .navigationBarTitleDisplayMode(.large)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Menu {
                    Toggle("plate.filter.remainingOnly", isOn: $remainingOnly)
                } label: {
                    Label("filter.title", systemImage: remainingOnly
                          ? "line.3.horizontal.decrease.circle.fill" : "line.3.horizontal.decrease.circle")
                        .labelStyle(.iconOnly)
                }
                .tint(.primary)
            }
        }
        .overlay {
            if isComputing, hasAppeared, !cachedSections.isEmpty {
                loadingOverlay
                    .transition(.opacity)
            }
        }
        .animation(reduceMotion ? .easeOut(duration: 0.15) : .snappy(duration: 0.22), value: isComputing)
        .task {
            guard !hasAppeared else { return }
            hasAppeared = true
            setupData()
        }
        .onChange(of: selectedGroup) { _, newValue in
            applyFallbacks(newGroup: newValue)
            scheduleRecompute()
        }
        .onChange(of: selectedDifficulty) { _, _ in
            scheduleRecompute()
        }
        .onChange(of: selectedPlate) { _, newValue in
            if newValue == .sho && selectedGroup?.hasSho == false {
                selectedPlate = .kiwami
            } else {
                recomputeProgress()
            }
        }
        .onChange(of: activeProfiles.first?.id) { _, _ in
            scheduleRecompute()
        }
        .onChange(of: activeServer) { _, _ in
            scheduleRecompute()
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiScoresDidChange)) { _ in
            recomputeProgress()
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiCatalogDidChange)) { _ in
            setupData()
            scheduleRecompute()
        }
        .onDisappear {
            recomputeTask?.cancel()
        }
    }

    // MARK: - Setup

    private func setupData() {
        groups = PlateService.shared.getVersionGroups()
    }

    // MARK: - Recomputation

    /// Debounced recompute: yield to let UI settle before heavy work
    private func scheduleRecompute() {
        isComputing = true
        // Clear sections immediately so we show the spinner
        cachedSections = []

        // Cancel previous task and create new one with debounce
        recomputeTask?.cancel()
        recomputeTask = Task { @MainActor in
            // Yield one frame to allow SwiftUI to render the spinner
            await Task.yield()
            guard !Task.isCancelled else { return }
            recomputeProgress()
        }
    }

    private func recomputeProgress() {
        defer { isComputing = false }
        guard let group = selectedGroup else {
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
            selection: .init(group: group, difficulty: selectedDifficulty, plate: group.supportedPlate(selectedPlate)),
            server: activeServer,
            scores: scoreCache
        )
        rankedGroups = progress.groups
        cachedSections = progress.sections.map { (level: $0.key, sheets: $0.value) }
            .sorted { parseLevel($0.level) > parseLevel($1.level) }
        achievedCache = progress.achieved
    }

    // MARK: - Helpers

    private func isAchieved(_ sheet: Sheet) -> Bool {
        achievedCache[BackendSyncShared.canonicalScoreSheetId(for: sheet)] == true
    }

    private func parseLevel(_ level: String) -> Double {
        Double(level.replacingOccurrences(of: "+", with: ".7")) ?? 0
    }

    private func applyFallbacks(newGroup: VersionPlateGroup?) {
        guard let group = newGroup else { return }

        // 只有舞代支持 REMASTER，其他版本自动退到 MASTER
        let difficulty = group.supportedDifficulty(storedDifficulty)
        if storedDifficulty != difficulty {
            storedDifficulty = difficulty
        }

        // 如果选择的版本组不支持将牌，自动切换到极牌
        let plate = group.supportedPlate(selectedPlate)
        if selectedPlate != plate {
            selectedPlate = plate
        }
    }

    // MARK: - Header

    private var headerView: some View {
        VStack(alignment: .leading, spacing: 16) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .top, spacing: 12) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(progressTitle)
                            .font(.title3.bold())
                        Text(summarySubtitle)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }

                    Spacer(minLength: 12)

                    Text(progressText)
                        .font(.headline.monospacedDigit().bold())
                        .foregroundStyle(Color(hex: selectedPlate.color))
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(Color(hex: selectedPlate.color).opacity(0.12), in: Capsule())
                }

                ProgressView(value: progressValue)
                    .tint(Color(hex: selectedPlate.color))

                HStack(spacing: 12) {
                    summaryMetric(
                        title: "plate.summary.completed", value: achievedSheetCount,
                        tint: Color(hex: selectedPlate.color))
                    summaryMetric(title: "plate.summary.remaining", value: remainingSheetCount, tint: .secondary)
                    summaryMetric(title: "plate.summary.total", value: totalSheetCount, tint: .secondary)
                }
            }
            .padding(16)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 20))

            HStack(spacing: 10) {
                PlateFilterMenu(
                    title: "plate.menu.version",
                    selection: Binding(
                        get: { selectedGroup?.preferenceID ?? "" },
                        set: { selectedGroupID = $0 }
                    ),
                    selectionLabel: displayName(for: selectedGroup),
                    systemImage: "square.stack.3d.up.fill"
                ) {
                    ForEach(rankedGroups) { group in
                        Text(displayName(for: group)).tag(group.preferenceID)
                    }
                }
                .menuOrder(.fixed)

                PlateFilterMenu(
                    title: "plate.menu.difficulty",
                    selection: Binding(get: { selectedDifficulty }, set: { storedDifficulty = $0 }),
                    selectionLabel: selectedDifficulty.uppercased(),
                    systemImage: "dial.medium.fill"
                ) {
                    ForEach(difficulties, id: \.self) { difficulty in
                        Text(difficulty.uppercased()).tag(difficulty)
                            .disabled(difficulty == "remaster" && selectedGroup?.includeReMasterByDefault != true)
                    }
                }

                PlateFilterMenu(
                    title: "plate.menu.plate",
                    selection: $selectedPlate,
                    selectionLabel: localizedPlateName(selectedPlate),
                    systemImage: "sparkles.rectangle.stack.fill"
                ) {
                    ForEach(PlateType.allCases) { plate in
                        Text(localizedPlateName(plate)).tag(plate)
                            .disabled(plate == .sho && selectedGroup?.hasSho != true)
                    }
                }
            }
            .buttonStyle(.plain)
            .tint(.primary)
        }
    }

    private func displayName(for group: VersionPlateGroup?) -> String {
        guard let group = group else { return "..." }
        return (group.name == group.platePrefix || group.name == "舞代") ? group.name : group.platePrefix
    }

    private func localizedPlateName(_ plate: PlateType) -> String {
        String(localized: LocalizedStringResource(stringLiteral: plate.rawValue))
    }

    private var loadingOverlay: some View {
        ZStack {
            Color.black.opacity(0.04)
                .ignoresSafeArea()

            ProgressView("plate.loading")
                .padding(.horizontal, 18)
                .padding(.vertical, 14)
                .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 16))
        }
        .allowsHitTesting(false)
    }

    private var progressText: String {
        guard totalSheetCount > 0 else { return "0%" }
        return "\(Int(progressValue * 100))%"
    }

    private var progressTitle: String {
        guard let group = selectedGroup else { return String(localized: "plate.title") }

        let groupName = plateTitlePrefix(for: group)
        return String(localized: "plate.progress.title \(groupName) \(selectedPlate.shortName)")
    }

    private func plateTitlePrefix(for group: VersionPlateGroup) -> String {
        let prefix = group.platePrefix
        guard let opening = prefix.lastIndex(of: "("),
              let closing = prefix[opening...].firstIndex(of: ")"),
              opening < closing else {
            return prefix
        }
        let value = prefix[prefix.index(after: opening)..<closing]
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return value.isEmpty ? prefix : value
    }

    private var summarySubtitle: String {
        let groupName = displayName(for: selectedGroup)
        let difficultyName = selectedDifficulty.uppercased()
        return "\(groupName) · \(difficultyName) · \(localizedPlateName(selectedPlate))"
    }

    private func summaryMetric(title: LocalizedStringKey, value: Int, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.secondary)
            Text(value.formatted())
                .font(.headline.monospacedDigit().bold())
                .foregroundStyle(tint)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
