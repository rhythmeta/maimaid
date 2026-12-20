import Observation
import SwiftData
import SwiftUI

@MainActor
@Observable
final class ConstantTableViewModel {
    let preferences: ConstantTablePreferences
    private(set) var sections: [ConstantTableSection] = []
    private(set) var songMap: [String: Song] = [:]
    private(set) var appliedSettings: ConstantTableSettings
    private(set) var isLoading = true
    private var catalogLimit = ConstantTableRangeLimit(levels: [])
    private var rangeLimit = ConstantTableRangeLimit(levels: [])
    private var entries: [ConstantTableEntry] = []
    @ObservationIgnored private var calculationTask: Task<Void, Never>?

    var isPending: Bool { preferences.settings != appliedSettings }
    var chartCount: Int { sections.reduce(0) { $0 + $1.entries.count } }

    var minimumLevel: Double {
        get { preferences.settings.minLevel }
        set {
            guard newValue.isFinite else { return }
            setRange(minimum: newValue, maximum: max(newValue, maximumLevel))
        }
    }

    var maximumLevel: Double {
        get { preferences.settings.maxLevel }
        set {
            guard newValue.isFinite else { return }
            setRange(minimum: min(minimumLevel, newValue), maximum: newValue)
        }
    }

    var filters: FilterSettings {
        get { preferences.settings.filterSettings }
        set {
            var settings = preferences.settings
            settings.updateFilters(newValue)
            preferences.settings = settings
            updateRangeLimit()
        }
    }

    init(preferences: ConstantTablePreferences = ConstantTablePreferences()) {
        self.preferences = preferences
        appliedSettings = preferences.settings
    }

    func setRange(minimum: Double, maximum: Double) {
        preferences.settings = preferences.settings.adjustingRange(
            minLevel: minimum, maxLevel: maximum, limit: rangeLimit
        )
    }

    func settingsDidChange() {
        cancelPendingCalculation()
        guard isPending else { return }
        calculationTask = Task { [weak self] in
            do {
                try await Task.sleep(for: .milliseconds(180))
            } catch {
                return
            }
            self?.applyImmediately()
        }
    }

    func finishRangeChange(editing: Bool) {
        if !editing { applyImmediately() }
    }

    func applyImmediately() {
        cancelPendingCalculation()
        let current = preferences.settings
        let settings = current.adjustingRange(minLevel: current.minLevel, maxLevel: current.maxLevel, limit: rangeLimit)
        preferences.settings = settings
        sections = ConstantTableCalculator.sections(entries: entries, settings: settings)
        appliedSettings = settings
    }

    func cancelPendingCalculation() {
        calculationTask?.cancel()
        calculationTask = nil
    }

    func restoreSettings() {
        preferences.reload()
        updateRangeLimit()
        applyImmediately()
    }

    func load(songs: [Song], server: GameServer, context: ModelContext) async {
        guard !Task.isCancelled else { return }
        isLoading = true
        cancelPendingCalculation()
        let scoreMap = ScoreService.shared.scoreMap(context: context)
        var loadedEntries: [ConstantTableEntry] = []
        var loadedSongs: [String: Song] = [:]

        for (index, song) in songs.enumerated() {
            if index.isMultiple(of: 32) {
                await Task.yield()
                guard !Task.isCancelled else { return }
            }
            loadedSongs[song.songIdentifier] = song
            let isAvailableAnywhere = song.sheets.contains {
                $0.regionJp || $0.regionIntl || $0.regionCn
            }
            for sheet in song.sheets {
                guard let level = Self.constantLevel(for: sheet, server: server),
                      level.isFinite, level > 0 else { continue }
                let score = Self.score(for: sheet, in: scoreMap)
                loadedEntries.append(ConstantTableEntry(
                    id: "\(sheet.songIdentifier)_\(sheet.type)_\(sheet.difficulty)",
                    songIdentifier: song.songIdentifier, songTitle: song.title, imageName: song.imageName,
                    difficulty: sheet.difficulty, type: sheet.type, level: level,
                    category: song.category, version: song.version, isFavorite: song.isFavorite,
                    rank: score.map { RatingUtils.calculateRank(achievement: $0.rate) },
                    fc: score?.fc, fs: score?.fs, achievement: score?.rate,
                    isPlayableOnActiveServer: ServerChartPolicy.isPlayable(sheet, on: server),
                    isAvailableAnywhere: isAvailableAnywhere
                ))
            }
        }
        guard !Task.isCancelled else { return }
        entries = loadedEntries
        catalogLimit = ConstantTableRangeLimit(levels: entries.compactMap { $0.isUtage ? nil : $0.level })
        updateRangeLimit()
        songMap = loadedSongs
        applyImmediately()
        isLoading = false
    }

    private func updateRangeLimit() {
        let settings = preferences.settings
        guard settings.hasFilters else {
            rangeLimit = catalogLimit
            return
        }
        let levels = entries.compactMap { entry in
            !entry.isUtage && ConstantTableCalculator.matchesFilters(entry, settings: settings) ? entry.level : nil
        }
        rangeLimit = ConstantTableRangeLimit(levels: levels, maximumCharts: catalogLimit.maximumCharts)
    }

    private static func constantLevel(for sheet: Sheet, server: GameServer) -> Double? {
        // Resolve explicit internal constants before the policy's display-level fallback.
        let internalLevel: Double?
        switch server {
        case .jp:
            internalLevel = sheet.internalLevelValue ?? sheet.internalLevel.flatMap(Double.init)
        case .intl:
            internalLevel = sheet.intlInternalLevelValue ?? sheet.intlInternalLevel.flatMap(Double.init)
        case .cn:
            internalLevel = sheet.cnInternalLevelValue ?? sheet.cnInternalLevel.flatMap(Double.init)
        }
        let metadata = ServerChartPolicy.metadata(for: sheet, on: server)
        return internalLevel ?? metadata.internalLevelValue ?? metadata.internalLevel.flatMap(Double.init)
            ?? metadata.levelValue ?? Double(metadata.level)
    }

    private static func score(for sheet: Sheet, in scores: [String: Score]) -> Score? {
        let identifiers: [String?] = [
            sheet.songIdentifier, sheet.song.map { String($0.songId) }, sheet.song?.songIdentifier,
            sheet.songId == 0 ? nil : String(sheet.songId)
        ]
        for identifier in identifiers {
            guard let identifier, !identifier.isEmpty, identifier != "0" else { continue }
            for separator in ["_", "-"] {
                if let score = scores["\(identifier)\(separator)\(sheet.type)\(separator)\(sheet.difficulty)"] {
                    return score
                }
            }
        }
        return nil
    }

    isolated deinit {
        calculationTask?.cancel()
    }
}
