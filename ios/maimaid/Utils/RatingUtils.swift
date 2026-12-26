import Foundation
import SwiftData

// MARK: - RatingUtils Main Type

enum RatingUtils {
    // MARK: - RatingEntry

    struct RatingEntry: Identifiable, Sendable {
        let id: UUID
        let songId: Int
        let songIdentifier: String
        let songTitle: String
        let imageName: String?
        let achievement: Double
        let rating: Int
        let level: Double
        let diff: String
        let type: String
        let dxScore: Int
        let maxDxScore: Int
        let fc: String?
        let fs: String?
        /// Cabinet-reported chart play count. Nil when no source ever reported it,
        /// so the card shows no badge instead of a fabricated "PC: 0".
        let playCount: Int?

        init(
            id: UUID = UUID(),
            songId: Int,
            songIdentifier: String,
            songTitle: String,
            imageName: String?,
            achievement: Double,
            rating: Int,
            level: Double,
            diff: String,
            type: String,
            dxScore: Int = 0,
            maxDxScore: Int = 0,
            fc: String? = nil,
            fs: String? = nil,
            playCount: Int? = nil
        ) {
            self.id = id
            self.songId = songId
            self.songIdentifier = songIdentifier
            self.songTitle = songTitle
            self.imageName = imageName
            self.achievement = achievement
            self.rating = rating
            self.level = level
            self.diff = diff
            self.type = type
            self.dxScore = dxScore
            self.maxDxScore = maxDxScore
            self.fc = fc
            self.fs = fs
            self.playCount = playCount
        }
    }

    // MARK: - Rank Thresholds

    struct RankThreshold: Identifiable {
        let id = UUID()
        let rank: String
        let threshold: Double
    }

    static let rankThresholds: [RankThreshold] = [
        RankThreshold(rank: "D", threshold: 0.0),
        RankThreshold(rank: "C", threshold: 50.0),
        RankThreshold(rank: "B", threshold: 60.0),
        RankThreshold(rank: "BB", threshold: 70.0),
        RankThreshold(rank: "BBB", threshold: 75.0),
        RankThreshold(rank: "A", threshold: 80.0),
        RankThreshold(rank: "AA", threshold: 90.0),
        RankThreshold(rank: "AAA", threshold: 94.0),
        RankThreshold(rank: "S", threshold: 97.0),
        RankThreshold(rank: "S+", threshold: 98.0),
        RankThreshold(rank: "SS", threshold: 99.0),
        RankThreshold(rank: "SS+", threshold: 99.5),
        RankThreshold(rank: "SSS", threshold: 100.0),
        RankThreshold(rank: "SSS+", threshold: 100.5)
    ]

    private struct RatingBreakpoint {
        let achievement: Double
        let coefficient: Double
    }

    private static let ratingCoefficients: [RatingBreakpoint] = [
        RatingBreakpoint(achievement: 0.0, coefficient: 0.0),
        RatingBreakpoint(achievement: 10.0, coefficient: 1.6),
        RatingBreakpoint(achievement: 20.0, coefficient: 3.2),
        RatingBreakpoint(achievement: 30.0, coefficient: 4.8),
        RatingBreakpoint(achievement: 40.0, coefficient: 6.4),
        RatingBreakpoint(achievement: 50.0, coefficient: 8.0),
        RatingBreakpoint(achievement: 60.0, coefficient: 9.6),
        RatingBreakpoint(achievement: 70.0, coefficient: 11.2),
        RatingBreakpoint(achievement: 75.0, coefficient: 12.0),
        RatingBreakpoint(achievement: 79.9999, coefficient: 12.8),
        RatingBreakpoint(achievement: 80.0, coefficient: 13.6),
        RatingBreakpoint(achievement: 90.0, coefficient: 15.2),
        RatingBreakpoint(achievement: 94.0, coefficient: 16.8),
        RatingBreakpoint(achievement: 96.9999, coefficient: 17.6),
        RatingBreakpoint(achievement: 97.0, coefficient: 20.0),
        RatingBreakpoint(achievement: 98.0, coefficient: 20.3),
        RatingBreakpoint(achievement: 98.9999, coefficient: 20.6),
        RatingBreakpoint(achievement: 99.0, coefficient: 20.8),
        RatingBreakpoint(achievement: 99.5, coefficient: 21.1),
        RatingBreakpoint(achievement: 99.9999, coefficient: 21.4),
        RatingBreakpoint(achievement: 100.0, coefficient: 21.6),
        RatingBreakpoint(achievement: 100.4999, coefficient: 22.2),
        RatingBreakpoint(achievement: 100.5, coefficient: 22.4)
    ]

    static func getRatingCoefficient(for achievement: Double) -> Double {
        for index in ratingCoefficients.indices {
            if index == ratingCoefficients.count - 1
                || achievement < ratingCoefficients[index + 1].achievement {
                return ratingCoefficients[index].coefficient
            }
        }

        return 0.0
    }

    // MARK: - Song Category

    enum SongCategory: Sendable {
        case b15  // New-song bucket for the selected server version rules
        case b35  // Older-song bucket
        case excluded
    }

    // MARK: - Circle Version Check

    /// Returns true if the given version is "circle" or later in the version sequence.
    /// "circle" is identified by a case-insensitive substring match in the version sequence.
    static func isAfterCircle(version: String?) -> Bool {
        guard let version = version, !version.isEmpty else { return false }
        let sequence = UserDefaults.app.maimaiVersionSequence
        guard !sequence.isEmpty else { return false }

        // Find the index of the "circle" version entry
        guard let circleIndex = sequence.firstIndex(where: { $0.lowercased().contains("circle") }) else {
            return false
        }

        // Find the index of the given version
        let versionIndex: Int
        if let exact = sequence.firstIndex(of: version) {
            versionIndex = exact
        } else if let fuzzy = sequence.firstIndex(where: { version.contains($0) || $0.contains(version) }) {
            versionIndex = fuzzy
        } else {
            return false
        }

        return versionIndex >= circleIndex
    }

    // MARK: - Rank Calculation

    static func calculateRank(achievement: Double) -> String {
        if achievement >= 100.5 { return "SSS+" }
        if achievement >= 100.0 { return "SSS" }
        if achievement >= 99.5 { return "SS+" }
        if achievement >= 99.0 { return "SS" }
        if achievement >= 98.0 { return "S+" }
        if achievement >= 97.0 { return "S" }
        if achievement >= 94.0 { return "AAA" }
        if achievement >= 90.0 { return "AA" }
        if achievement >= 80.0 { return "A" }
        if achievement >= 75.0 { return "BBB" }
        if achievement >= 70.0 { return "BB" }
        if achievement >= 60.0 { return "B" }
        if achievement >= 50.0 { return "C" }
        return "D"
    }

    // MARK: - Rating Calculation

    /// Returns true if the fc value represents an All Perfect (AP or AP+).
    static func isAP(_ fc: String?) -> Bool {
        guard let fc = ThemeUtils.canonicalFC(fc) else { return false }
        return fc == "ap" || fc == "app"
    }

    /// Calculates rating for a sheet.
    /// - Parameters:
    ///   - internalLevel: The internal level value of the sheet.
    ///   - achievement: The achievement percentage.
    ///   - fc: The Full Combo status string (e.g. "ap", "app", "fc", etc.)
    ///   - afterCircle: Pass `true` when the current latest server version is "circle" or later.
    ///                  When `true` and the score is AP (or AP+), +1 is added to the rating.
    static func calculateRating(
        internalLevel: Double, achievement: Double, fc: String? = nil, afterCircle: Bool = false
    ) -> Int {
        guard internalLevel > 0, achievement > 0 else { return 0 }

        let coefficient = getRatingCoefficient(for: achievement)
        let rating = internalLevel * (coefficient / 100.0) * min(achievement, 100.5)
        var result = Int(floor(rating + 0.000001))

        if afterCircle && isAP(fc) {
            result += 1
        }

        return result
    }

    /// Convenience overload without fc (no AP bonus).
    static func calculateRating(internalLevel: Double, achievements: Double) -> Int {
        return calculateRating(internalLevel: internalLevel, achievement: achievements, fc: nil, afterCircle: false)
    }

    // MARK: - Song Category Determination

    /// Determines a sheet's Best 50 bucket using the selected server's version rules.
    /// - Parameter songId: Provider song id of the chart's song, used to spot the
    ///   charts the CN server synced ahead of its own version.
    static func determineSongCategory(
        songVersion: String?,
        latestServerVersion: String?,
        server: GameServer?,
        isRegionActive: Bool,
        songId: Int? = nil
    ) -> SongCategory {
        guard isRegionActive else { return .excluded }
        guard let server else { return .excluded }

        let sequence = UserDefaults.app.maimaiVersionSequence
        guard let latest = latestServerVersion, let songVer = songVersion,
              let songIndex = versionIndex(of: songVer, in: sequence),
              let latestIndex = versionIndex(of: latest, in: sequence) else {
            return .b35
        }

        let circleIndex = sequence.firstIndex {
            $0.caseInsensitiveCompare("CiRCLE") == .orderedSame
        }
        let includesPreviousVersion = circleIndex.map { latestIndex >= $0 } ?? false
        let oldestB15Index = includesPreviousVersion ? max(0, latestIndex - 1) : latestIndex

        switch server {
        case .cn:
            // CN preview charts stay in B35 until their version becomes current,
            // except the ones CN itself synced early.
            if songIndex > latestIndex {
                return CnSyncedSongPolicy.contains(songId: songId) ? .b15 : .b35
            }
            return songIndex >= oldestB15Index ? .b15 : .b35
        case .jp, .intl:
            if songIndex > latestIndex {
                return .excluded
            }
            return songIndex >= oldestB15Index ? .b15 : .b35
        }
    }

    private static func versionIndex(of version: String, in sequence: [String]) -> Int? {
        if let exactIndex = sequence.firstIndex(where: {
            $0.caseInsensitiveCompare(version) == .orderedSame
        }) {
            return exactIndex
        }

        let normalizedVersion = version.lowercased()
        return sequence.enumerated()
            .filter {
                let candidate = $0.element.lowercased()
                return normalizedVersion.contains(candidate) || candidate.contains(normalizedVersion)
            }
            .max { $0.element.count < $1.element.count }?
            .offset
    }

    // MARK: - B50 Calculation

    struct CalculationInput: Sendable {
        let songs: [SongCalculationData]
        let userProfileId: UUID?
        let server: GameServer?
        let scoreMap: [String: ScoreCalculationData]
    }

    struct SongCalculationData: Sendable {
        let songId: Int
        let songIdentifier: String
        let title: String
        let artist: String
        let imageName: String
        let version: String?
        let category: String
        let isLocked: Bool
        let sheets: [SheetCalculationData]
    }

    struct SheetCalculationData: Sendable {
        let songIdentifier: String
        let type: String
        let difficulty: String
        let version: String?
        let total: Int?
        let calculationLevel: Double?
        let isPlayable: Bool
    }

    struct ScoreCalculationData: Equatable, Sendable {
        let sheetId: String
        let rate: Double
        let rank: String
        let dxScore: Int
        let fc: String?
        let fs: String?
        /// Part of the B50 fingerprint: a play-count change refreshes the card badge.
        let playCount: Int?

        init(
            sheetId: String,
            rate: Double,
            rank: String,
            dxScore: Int,
            fc: String?,
            fs: String?,
            playCount: Int? = nil
        ) {
            self.sheetId = sheetId
            self.rate = rate
            self.rank = rank
            self.dxScore = dxScore
            self.fc = fc
            self.fs = fs
            self.playCount = playCount
        }
    }

    static func calculateB50(
        input: CalculationInput,
        b35Count: Int,
        b15Count: Int,
        latestVersion: String?, filters: BestTableFilterSettings = .init()
    ) async -> (total: Int, b35: [RatingEntry], b15: [RatingEntry]) {
        var allEntries: [(entry: RatingEntry, isNew: Bool)] = []

        // Determine if the AP+1 bonus applies for the current server version
        let afterCircle = isAfterCircle(version: latestVersion)

        for songData in input.songs {
            // Skip utage category
            if songData.category.lowercased().contains("utage") || songData.category.contains("宴") {
                continue
            }

            for sheetData in songData.sheets {
                // Skip utage sheets
                if sheetData.type.lowercased().contains("utage") { continue }

                let category = determineSheetCategory(
                    sheet: sheetData,
                    song: songData,
                    latestServerVersion: latestVersion,
                    server: input.server
                )

                guard category != .excluded else { continue }

                let sheetId = "\(sheetData.songIdentifier)_\(sheetData.type)_\(sheetData.difficulty)"
                guard let scoreData = input.scoreMap[sheetId] else { continue }

                let internalLevel = sheetData.calculationLevel ?? 0
                guard internalLevel > 0 else { continue }

                let rating = calculateRating(
                    internalLevel: internalLevel,
                    achievement: scoreData.rate,
                    fc: scoreData.fc,
                    afterCircle: afterCircle
                )

                guard rating > 0 else { continue }

                let entry = RatingEntry(
                    songId: songData.songId,
                    songIdentifier: songData.songIdentifier,
                    songTitle: songData.title,
                    imageName: songData.imageName,
                    achievement: scoreData.rate,
                    rating: rating,
                    level: internalLevel,
                    diff: sheetData.difficulty,
                    type: sheetData.type,
                    dxScore: scoreData.dxScore,
                    maxDxScore: max(sheetData.total ?? 0, 0) * 3,
                    fc: scoreData.fc,
                    fs: scoreData.fs,
                    playCount: scoreData.playCount
                )

                guard filters.matches(entry: entry, songCategory: songData.category) else { continue }
                allEntries.append((entry: entry, isNew: category == .b15))
            }
        }

        let b15Entries = allEntries
            .filter { $0.isNew }
            .sorted { Best50EntryOrder.precedes($0.entry, $1.entry) }
            .prefix(b15Count)
            .map { $0.entry }

        let b35Entries = allEntries
            .filter { !$0.isNew }
            .sorted { Best50EntryOrder.precedes($0.entry, $1.entry) }
            .prefix(b35Count)
            .map { $0.entry }

        let total = b15Entries.reduce(0) { $0 + $1.rating } + b35Entries.reduce(0) { $0 + $1.rating }

        return (total: total, b35: Array(b35Entries), b15: Array(b15Entries))
    }

    /// Re:MASTER charts follow a special rule: when the song's BASIC through
    /// MASTER charts are from an older version, its Re:MASTER is an old-song
    /// (B35) candidate even if the Re:MASTER itself was added recently.
    static func determineSheetCategory(
        sheet: SheetCalculationData,
        song: SongCalculationData,
        latestServerVersion: String?,
        server: GameServer?
    ) -> SongCategory {
        func bucket(version: String?, isPlayable: Bool) -> SongCategory {
            determineSongCategory(
                songVersion: version ?? song.version,
                latestServerVersion: latestServerVersion,
                server: server,
                isRegionActive: isPlayable,
                songId: song.songId
            )
        }

        let category = bucket(version: sheet.version, isPlayable: sheet.isPlayable)

        guard category == .b15,
              sheet.difficulty.caseInsensitiveCompare("remaster") == .orderedSame else {
            return category
        }

        let baseCategories = song.sheets
            .filter { $0.difficulty.caseInsensitiveCompare("remaster") != .orderedSame }
            .map { bucket(version: $0.version, isPlayable: $0.isPlayable) }

        return baseCategories.contains(.b35) ? .b35 : category
    }
}

// MARK: - Song Array Extension for Calculation Input

extension Array where Element == Song {
    private struct SheetExtractionData: Sendable {
        let songIdentifier: String
        let type: String
        let difficulty: String
        let version: String?
        let total: Int?
        let calculationLevel: Double?
        let isPlayable: Bool
    }

    private struct SongExtractionData: Sendable {
        let songId: Int
        let songIdentifier: String
        let title: String
        let artist: String
        let imageName: String
        let version: String?
        let category: String
        let isLocked: Bool
        let sheets: [SheetExtractionData]
    }

    @MainActor
    private func extractCalculationData(
        server: GameServer?,
        constantMode: Best50ConstantMode,
        selectedVersion: String?,
        hasVersionOverride: Bool
    ) -> [SongExtractionData] {
        var extractedSongs: [SongExtractionData] = []
        extractedSongs.reserveCapacity(count)

        for song in self {
            var extractedSheets: [SheetExtractionData] = []
            extractedSheets.reserveCapacity(song.sheets.count)

            for sheet in song.sheets {
                let metadata = server.map { ServerChartPolicy.metadata(for: sheet, on: $0) }
                let modeConstant: Double? = switch constantMode {
                case .server:
                    nil
                case .fitted:
                    ChartStatsService.shared.getStat(for: sheet)?.fitDiff
                case .version:
                    sheet.versionInternalLevelValue(for: selectedVersion)
                }

                extractedSheets.append(
                    SheetExtractionData(
                        songIdentifier: sheet.songIdentifier,
                        type: sheet.type,
                        difficulty: sheet.difficulty,
                        version: metadata?.version ?? sheet.version,
                        total: sheet.total,
                        calculationLevel: modeConstant ?? metadata?.ratingLevel,
                        isPlayable: hasVersionOverride
                            || (server.map { ServerChartPolicy.isPlayable(sheet, on: $0) } ?? false)
                    )
                )
            }

            extractedSongs.append(
                SongExtractionData(
                    songId: song.songId,
                    songIdentifier: song.songIdentifier,
                    title: song.title,
                    artist: song.artist,
                    imageName: song.imageName,
                    version: song.version,
                    category: song.category,
                    isLocked: song.isLocked,
                    sheets: extractedSheets
                )
            )
        }

        return extractedSongs
    }

    nonisolated private static func makeSongCalculationData(from extractedSongs: [SongExtractionData]) -> [RatingUtils
        .SongCalculationData] {
        extractedSongs.map { song in
            let sheets = song.sheets.map { sheet in
                RatingUtils.SheetCalculationData(
                    songIdentifier: sheet.songIdentifier,
                    type: sheet.type,
                    difficulty: sheet.difficulty,
                    version: sheet.version,
                    total: sheet.total,
                    calculationLevel: sheet.calculationLevel,
                    isPlayable: sheet.isPlayable
                )
            }

            return RatingUtils.SongCalculationData(
                songId: song.songId,
                songIdentifier: song.songIdentifier,
                title: song.title,
                artist: song.artist,
                imageName: song.imageName,
                version: song.version,
                category: song.category,
                isLocked: song.isLocked,
                sheets: sheets
            )
        }
    }

    @MainActor
    func toCalculationInput(
        userProfileId: UUID?,
        server: GameServer?,
        preloadedScores: [String: Score],
        constantMode: Best50ConstantMode = .server,
        selectedVersion: String? = nil,
        hasVersionOverride: Bool = false
    ) async -> RatingUtils.CalculationInput {
        let extractedSongs = extractCalculationData(
            server: server,
            constantMode: constantMode,
            selectedVersion: selectedVersion,
            hasVersionOverride: hasVersionOverride
        )

        var scoresData: [String: RatingUtils.ScoreCalculationData] = [:]
        scoresData.reserveCapacity(preloadedScores.count)
        for (sheetId, score) in preloadedScores {
            scoresData[sheetId] = RatingUtils.ScoreCalculationData(
                sheetId: score.sheetId,
                rate: score.rate,
                rank: score.rank,
                dxScore: score.dxScore,
                fc: score.fc,
                fs: score.fs,
                playCount: score.playCount
            )
        }

        let songsBuildTask = Task.detached(priority: .userInitiated) {
            Self.makeSongCalculationData(from: extractedSongs)
        }
        let songsData = await songsBuildTask.value

        return RatingUtils.CalculationInput(
            songs: songsData,
            userProfileId: userProfileId,
            // Historical snapshots exclude later releases, including CN previews.
            server: hasVersionOverride && server == .cn ? .jp : server,
            scoreMap: scoresData
        )
    }
}

// MARK: - RatingUtils Extension for Score Map

extension RatingUtils {
    /// 🔴 推荐使用：通过 ScoreService 获取成绩映射
    /// 确保成绩获取严格在当前用户作用域下
    static func fetchScoreMap(context: ModelContext) async -> [String: Score] {
        ScoreService.shared.scoreMap(context: context)
    }

    // 保留旧方法用于迁移兼容，但标记为废弃
    @available(*, deprecated, message: "Use fetchScoreMap(context:) instead for proper user isolation")
    static func fetchScoreMap(profileId: UUID?, context: ModelContext) -> [String: Score] {
        var scores: [Score] = []
        if let uid = profileId {
            let desc = FetchDescriptor<Score>(predicate: #Predicate { $0.userProfileId == uid })
            scores = (try? context.fetch(desc)) ?? []
        } else {
            let fallbackDesc = FetchDescriptor<Score>()
            let allScores = (try? context.fetch(fallbackDesc)) ?? []
            scores = allScores.filter { $0.userProfileId == nil }
        }

        var map: [String: Score] = [:]
        for score in scores {
            map[score.sheetId] = score
        }
        return map
    }
}
