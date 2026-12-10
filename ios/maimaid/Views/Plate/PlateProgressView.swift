import SwiftUI
import SwiftData

// Plate filters and progress presentation operate over the same cached song snapshot.
// swiftlint:disable:next type_body_length
struct PlateProgressView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.accessibilityDifferentiateWithoutColor) private var differentiateWithoutColor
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
        guard difficulties.contains(storedDifficulty),
              storedDifficulty != "remaster" || selectedGroup?.includeReMasterByDefault == true else { return "master" }
        return storedDifficulty
    }

    private var activeServer: GameServer {
        activeProfiles.first.flatMap { GameServer(rawValue: $0.server) } ?? .jp
    }

    private var totalSheetCount: Int {
        cachedSections.reduce(0) { $0 + $1.sheets.count }
    }

    private var achievedSheetCount: Int {
        cachedSections.reduce(0) { partialResult, section in
            partialResult + section.sheets.filter { achievedCache[Self.sheetKey($0)] == true }.count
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
            section.sheets.contains { achievedCache[Self.sheetKey($0)] != true }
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
                            levelSection(section)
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
                recomputeAchievements()
            }
        }
        .onChange(of: activeServer) { _, _ in
            scheduleRecompute()
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiScoresDidChange)) { _ in
            recomputeAchievements()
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

    private static func sheetKey(_ sheet: Sheet) -> String {
        "\(sheet.songIdentifier)_\(sheet.type)_\(sheet.difficulty)"
    }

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
            recomputeSections()
        }
    }

    private func recomputeSections() {
        guard let group = selectedGroup else {
            cachedSections = []
            isComputing = false
            return
        }
        let targetDifficulty = selectedDifficulty.lowercased()

        var sheets: [Sheet] = []
        for song in songs {
            if isUtageCategory(song.category) { continue }
            for sheet in song.sheets {
                if isUtageType(sheet.type) { continue }
                if !ServerChartPolicy.isPlayable(sheet, on: activeServer) { continue }
                if !PlateService.shared.isSheetIncluded(
                    sheet,
                    song: song,
                    in: group,
                    server: activeServer
                ) { continue }
                if sheet.difficulty.lowercased() == targetDifficulty {
                    sheets.append(sheet)
                }
            }
        }

        let grouped = Dictionary(grouping: sheets) { sheet in
            ServerChartPolicy.metadata(for: sheet, on: activeServer).displayLevel
        }

        cachedSections = grouped.map { (level: $0.key, sheets: $0.value) }
            .sorted { parseLevel($0.level) > parseLevel($1.level) }

        recomputeAchievements()
        isComputing = false
    }

    private func recomputeAchievements() {
        let allSheets = cachedSections.flatMap { $0.sheets }

        // Use scoreMap() for better performance
        scoreCache = ScoreService.shared.scoreMap(context: modelContext)

        var newAchievedCache: [String: Bool] = [:]
        newAchievedCache.reserveCapacity(allSheets.count)

        for sheet in allSheets {
            let key = Self.sheetKey(sheet)
            newAchievedCache[key] = selectedPlate.isAchieved(score: scoreCache[key])
        }
        achievedCache = newAchievedCache
    }

    // MARK: - Helpers

    private func isUtageCategory(_ category: String) -> Bool {
        category.lowercased().contains("utage") || category.contains("宴")
    }

    private func isUtageType(_ type: String) -> Bool {
        type.lowercased().contains("utage")
    }

    private func parseLevel(_ level: String) -> Double {
        Double(level.replacingOccurrences(of: "+", with: ".7")) ?? 0
    }

    private func applyFallbacks(newGroup: VersionPlateGroup?) {
        guard let group = newGroup else { return }

        // 只有舞代支持 REMASTER，其他版本自动退到 MASTER
        if !group.includeReMasterByDefault && storedDifficulty == "remaster" {
            storedDifficulty = "master"
        }

        // 如果选择的版本组不支持将牌，自动切换到极牌
        if !group.hasSho && selectedPlate == .sho {
            selectedPlate = .kiwami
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
                menuButton(
                    title: "plate.menu.version",
                    selection: Binding(
                        get: { selectedGroup?.preferenceID ?? "" },
                        set: { selectedGroupID = $0 }
                    ),
                    selectionLabel: displayName(for: selectedGroup),
                    systemImage: "square.stack.3d.up.fill"
                ) {
                    ForEach(groups) { group in
                        Text(displayName(for: group)).tag(group.preferenceID)
                    }
                }

                menuButton(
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

                menuButton(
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

    private func menuButton<Value: Hashable, Options: View>(
        title: LocalizedStringKey,
        selection: Binding<Value>,
        selectionLabel: String,
        systemImage: String,
        @ViewBuilder options: () -> Options
    ) -> some View {
        Menu {
            Picker(title, selection: selection) {
                options()
            }
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                Label(title, systemImage: systemImage)
                    .font(.caption.bold())
                    .foregroundStyle(.secondary)
                    .labelStyle(.titleAndIcon)

                HStack(spacing: 6) {
                    Text(selectionLabel)
                        .font(.subheadline.bold())
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.down")
                        .font(.caption.bold())
                        .foregroundStyle(.tertiary)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 54, alignment: .leading)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16))
        }
        .accessibilityLabel(Text(title))
        .accessibilityValue(Text(selectionLabel))
    }

    private func localizedPlateName(_ plate: PlateType) -> String {
        String(localized: LocalizedStringResource(stringLiteral: plate.rawValue))
    }

    // MARK: - Level Section

    private func levelSection(_ section: (level: String, sheets: [Sheet])) -> some View {
        let completedCount = section.sheets.filter { achievedCache[Self.sheetKey($0)] == true }.count
        let visibleSheets = remainingOnly
            ? section.sheets.filter { achievedCache[Self.sheetKey($0)] != true }
            : section.sheets

        let columns = Array(repeating: GridItem(.flexible(), spacing: 12), count: 5)

        return VStack(alignment: .leading, spacing: 10) {
            Text("Lv. \(section.level)")
                .font(.headline.bold())

            HStack(spacing: 10) {
                Text("plate.section.progress \(completedCount) \(section.sheets.count)")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)

                ProgressView(value: Double(completedCount), total: Double(section.sheets.count))
                    .tint(Color(hex: selectedPlate.color))
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            LazyVGrid(columns: columns, alignment: .leading, spacing: 12) {
                ForEach(visibleSheets) { sheet in
                    if let song = sheet.song {
                        SongDetailLink(song: song, preferredType: sheet.type) {
                            jacketItem(sheet)
                        }
                    } else {
                        jacketItem(sheet)
                    }
                }
            }
        }
    }

    private func jacketItem(_ sheet: Sheet) -> some View {
        let key = Self.sheetKey(sheet)
        let isAchieved = achievedCache[key] ?? false
        let color = Color(hex: selectedPlate.color)

        return GeometryReader { geometry in
            SongJacketView(
                imageName: sheet.song?.imageName ?? "",
                size: geometry.size.width,
                cornerRadius: 12
            )
            .saturation(isAchieved ? 1 : 0.08)
            .brightness(isAchieved ? -0.08 : 0)
            .overlay(alignment: .bottom) {
                if isAchieved {
                    LinearGradient(
                        colors: [Color.clear, color.opacity(0.75)],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                    .frame(height: 22)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }
            }
            .overlay(alignment: .center) {
                if !isAchieved && differentiateWithoutColor {
                    Image(systemName: "circle.dashed")
                        .font(.title3)
                        .foregroundStyle(.white.opacity(0.85))
                        .shadow(radius: 4)
                }
            }
            .overlay(alignment: .bottomTrailing) {
                achievementBadge(sheet: sheet, cellSize: geometry.size.width)
            }
            // The badge sits in the corner, so the cover clips it to the same rounded outline.
            .clipShape(.rect(cornerRadius: 12))
            .overlay {
                RoundedRectangle(cornerRadius: 12)
                    .strokeBorder(
                        isAchieved ? color.opacity(0.7) : Color.primary.opacity(0.08), lineWidth: isAchieved ? 2 : 1)
            }
        }
        .aspectRatio(1, contentMode: .fit)
        .contentShape(RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(jacketAccessibilityLabel(for: sheet, achieved: isAchieved))
    }

    @ViewBuilder
    private func achievementBadge(sheet: Sheet, cellSize: CGFloat) -> some View {
        if let marker = achievementMarker(sheet: sheet) {
            GridScoreBadge(
                labels: [GridScoreBadge.Label(id: 0, text: marker.text, tint: marker.color)],
                compact: true,
                cornerRadius: 12,
                cellSize: cellSize
            )
        }
    }

    private func achievementMarker(sheet: Sheet) -> (text: String, color: Color)? {
        let key = Self.sheetKey(sheet)
        let score = scoreCache[key]

        switch selectedPlate {
        case .kiwami:
            if let fc = score?.fc, !fc.isEmpty {
                return (ThemeUtils.normalizeFC(fc), ThemeUtils.fcColor(fc))
            }
        case .sho:
            if let score {
                let rank = RatingUtils.calculateRank(achievement: score.rate)
                if rank.contains("SSS") {
                    return (rank, RatingUtils.colorForRank(rank))
                }
            }
        case .shin:
            if let fc = score?.fc, fc.lowercased().contains("ap") {
                return (ThemeUtils.normalizeFC(fc), ThemeUtils.fcColor(fc))
            }
        case .maimai:
            if let fs = score?.fs, fs.lowercased().contains("fsd") {
                return (ThemeUtils.normalizeFS(fs), ThemeUtils.fsColor(fs))
            }
        }
        return nil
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

    private func jacketAccessibilityLabel(for sheet: Sheet, achieved: Bool) -> String {
        let title = sheet.song?.title ?? String(localized: "common.unknown")
        let state = achieved
            ? String(localized: "plate.status.completed")
            : String(localized: "plate.status.incomplete")
        return String(localized: "plate.chart.accessibility \(title) \(sheet.difficulty.uppercased()) \(state)")
    }
}
