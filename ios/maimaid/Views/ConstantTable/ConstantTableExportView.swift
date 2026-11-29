import SwiftData
import SwiftUI

struct ConstantTableExportView: View {
    private static var songsDescriptor: FetchDescriptor<Song> {
        var descriptor = FetchDescriptor<Song>()
        descriptor.relationshipKeyPathsForPrefetching = [\Song.sheets]
        return descriptor
    }

    @Environment(\.modelContext) private var modelContext
    @Environment(\.colorScheme) private var colorScheme
    @Query(Self.songsDescriptor) private var songs: [Song]
    @Query(filter: #Predicate<UserProfile> { $0.isActive == true }) private var activeProfiles: [UserProfile]
    @State private var model = ConstantTableViewModel()
    @State private var showsFilters = false
    @State private var reloadID = 0
    @State private var isExporting = false
    @State private var shareURL: URL?
    @State private var showsShareSheet = false
    @State private var showsMessage = false
    @State private var message = ""

    private var activeProfile: UserProfile? { activeProfiles.first }
    private var server: GameServer { activeProfile.flatMap { GameServer(rawValue: $0.server) } ?? .jp }
    private var sourceID: String {
        "\(activeProfile?.id.uuidString ?? "")/\(server.rawValue)/\(songs.count)/\(reloadID)"
    }
    private var categories: [String] {
        Set(songs.map(\.category)).sorted { ThemeUtils.categorySortOrder($0) < ThemeUtils.categorySortOrder($1) }
    }
    private var versions: [String] {
        Set(songs.compactMap(\.version)).sorted { ThemeUtils.versionSortOrder($0) < ThemeUtils.versionSortOrder($1) }
    }

    var body: some View {
        List {
            ConstantTableSettingsView(model: model)
            Section {
                ConstantTableShareButton(
                    isWorking: isExporting,
                    isDisabled: model.isLoading || model.sections.isEmpty || model.isPending,
                    onShare: beginShare
                )
                .listRowInsets(EdgeInsets())
                .listRowBackground(Color.clear)
                .listRowSeparator(.hidden)
            }
            .listSectionSeparator(.hidden)
            if model.isLoading {
                ProgressView()
                    .frame(maxWidth: .infinity)
                    .listRowBackground(Color.clear)
            } else if model.sections.isEmpty {
                ContentUnavailableView {
                    Label(model.appliedSettings.utageOnly
                          ? .ConstantTablePage.constantTableUtageEmpty
                          : .ConstantTablePage.constantTableRangeEmpty, systemImage: "music.note.list")
                } description: {
                    Text(model.appliedSettings.utageOnly
                         ? .ConstantTablePage.constantTableUtageEmptyDescription
                         : .ConstantTablePage.constantTableRangeEmptyDescription)
                }
                .listRowBackground(Color.clear)
            } else {
                Section {
                    ConstantTablePreviewView(
                        sections: model.sections, includesScores: model.appliedSettings.includeScores,
                        songMap: model.songMap
                    )
                }
                .listSectionSeparator(.hidden)
            }
        }
        .listStyle(.grouped)
        .contentMargins(.horizontal, 16, for: .scrollContent)
        .navigationTitle("scoreQuery.export.title")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("filter.title", systemImage: "line.3.horizontal.decrease.circle") { showsFilters = true }
                    .foregroundStyle(model.preferences.settings.hasFilters ? .blue : .primary)
            }
        }
        .sheet(isPresented: $showsFilters) {
            ConstantTableFilterSheet(model: model, categories: categories, versions: versions)
        }
        .sheet(isPresented: $showsShareSheet, onDismiss: cleanShareFile) {
            if let shareURL { ShareSheetView(items: [shareURL]) }
        }
        .alert("scoreQuery.export.title", isPresented: $showsMessage) {
            Button("common.ok", role: .cancel) { }
        } message: {
            Text(message)
        }
        .task(id: sourceID) { await model.load(songs: songs, server: server, context: modelContext) }
        .task(id: isExporting) { await performExport() }
        .onChange(of: model.preferences.settings) { model.settingsDidChange() }
        .onChange(of: songs.map(\.isFavorite)) { reloadID += 1 }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiScoresDidChange)) { notification in
            if let profileID = notification.object as? UUID, profileID != activeProfile?.id { return }
            reloadID += 1
        }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiCatalogDidChange)) { _ in reloadID += 1 }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiPersonalSettingsDidRestore)) { _ in
            model.restoreSettings()
            reloadID += 1
        }
        .onDisappear { model.cancelPendingCalculation() }
    }

    private func beginShare() {
        guard !isExporting, !model.isLoading, !model.isPending, !model.sections.isEmpty else { return }
        isExporting = true
    }

    private func performExport() async {
        guard isExporting else { return }
        defer { isExporting = false }
        let sections = model.sections
        let settings = model.appliedSettings
        let exportServer = server
        let exportColorScheme = colorScheme
        let version = ServerVersionService.shared.latestVersion(for: exportServer, songs: songs)
        await Task.yield()
        guard !Task.isCancelled else { return }
        guard let image = ConstantTableExportImageView.renderCGImage(
            sections: sections, settings: settings, server: exportServer.rawValue,
            currentVersion: version, colorScheme: exportColorScheme
        ) else {
            presentMessage(String(localized: .ConstantTablePage.constantTableImageEncodingFailed))
            return
        }
        do {
            let url = try await ConstantTableImageActions.prepareShare(image: image)
            guard !Task.isCancelled else {
                ConstantTableImageActions.cleanupShareFile(url)
                return
            }
            cleanShareFile()
            shareURL = url
            showsShareSheet = true
        } catch is CancellationError {
            return
        } catch {
            presentMessage(error.localizedDescription)
        }
    }

    private func presentMessage(_ text: String) {
        message = text
        showsMessage = true
    }

    private func cleanShareFile() {
        if let shareURL { ConstantTableImageActions.cleanupShareFile(shareURL) }
        shareURL = nil
    }
}
