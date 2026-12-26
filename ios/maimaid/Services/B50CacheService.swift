import Foundation
import SwiftData
import SwiftUI

@MainActor
@Observable
final class B50CacheService {
    static let shared = B50CacheService()

    var b50Result: (total: Int, b35: [RatingUtils.RatingEntry], b15: [RatingUtils.RatingEntry]) = (0, [], [])
    var isLoading = false
    var isFirstLoad = true

    private var lastCalculationParams: B50CalculationParameters?
    private var currentCalculationID: UUID?
    private var songMap: [String: Song] = [:]
    private var allSongs: [Song] = []

    private var currentCalculationTask:
        Task<(total: Int, b35: [RatingUtils.RatingEntry], b15: [RatingUtils.RatingEntry]), Never>?

    init() {}

    /// Pre-warm the song map to make lookups O(1)
    func updateSongs(_ songs: [Song]) {
        if songs.count == allSongs.count && !allSongs.isEmpty {
            return
        }
        self.allSongs = songs
        self.songMap = Dictionary(uniqueKeysWithValues: songs.map { ($0.songIdentifier, $0) })
    }

    func getSong(identifier: String) -> Song? {
        return songMap[identifier]
    }

    // MARK: - Score Snapshot

    private func buildScoreSnapshot(
        modelContext: ModelContext,
        profileId: UUID?
    ) async -> (fingerprint: [String: RatingUtils.ScoreCalculationData], scoreMap: [String: Score]) {
        let scores: [Score]
        if let profileId {
            let descriptor = FetchDescriptor<Score>(
                predicate: #Predicate<Score> { $0.userProfileId == profileId }
            )
            scores = (try? modelContext.fetch(descriptor)) ?? []
        } else {
            let descriptor = FetchDescriptor<Score>(
                predicate: #Predicate<Score> { $0.userProfileId == nil }
            )
            scores = (try? modelContext.fetch(descriptor)) ?? []
        }

        var scoreMap: [String: Score] = [:]
        scoreMap.reserveCapacity(scores.count)

        var fingerprint: [String: RatingUtils.ScoreCalculationData] = [:]
        fingerprint.reserveCapacity(scores.count)

        for (index, score) in scores.enumerated() {
            if index.isMultiple(of: 200) {
                await Task.yield()
            }
            scoreMap[score.sheetId] = score
            fingerprint[score.sheetId] = RatingUtils.ScoreCalculationData(
                sheetId: score.sheetId,
                rate: score.rate,
                rank: score.rank,
                dxScore: score.dxScore,
                fc: score.fc,
                fs: score.fs,
                playCount: score.playCount
            )
        }
        return (fingerprint, scoreMap)
    }

    /// Triggers calculation if parameters have changed or if forced.
    /// Returns true if a calculation was performed.
    @discardableResult
    // swiftlint:disable:next function_body_length
    func calculateIfNeeded(
        modelContext: ModelContext,
        activeProfile: UserProfile?,
        configs: [SyncConfig],
        overriddenVersion: String?,
        constantMode: Best50ConstantMode = .server,
        theoretical: Bool = false,
        filters: BestTableFilterSettings = .init(),
        force: Bool = false
    ) async -> Bool {
        let profileId = activeProfile?.id
        let b35Limit = theoretical ? 35 : (activeProfile?.b35Count ?? configs.first?.b35Count ?? 35)
        let b15Limit = theoretical ? 15 : (activeProfile?.b15Count ?? configs.first?.b15Count ?? 15)
        let songs = allSongs
        let server = activeProfile.flatMap { GameServer(rawValue: $0.server) }
        let latestVersion: String?
        let versionOverride = overriddenVersion ?? activeProfile?.preferredVersion
        if let overriddenVersion = versionOverride {
            latestVersion = overriddenVersion
        } else if let server {
            latestVersion = ServerVersionService.shared.latestVersion(for: server, songs: songs)
        } else {
            latestVersion = nil
        }

        // Single score fetch instead of fetchCount + latest fetch + scoreMap rebuild.
        // Theoretical mode never reads the player's scores.
        let snapshot: (fingerprint: [String: RatingUtils.ScoreCalculationData], scoreMap: [String: Score])
        if theoretical {
            snapshot = ([:], [:])
        } else {
            snapshot = await buildScoreSnapshot(modelContext: modelContext, profileId: profileId)
        }

        guard !Task.isCancelled else { return false }
        let params = B50CalculationParameters(
            profileID: profileId,
            server: server,
            songCount: songs.count,
            b35Limit: b35Limit,
            b15Limit: b15Limit,
            version: latestVersion,
            hasVersionOverride: versionOverride != nil,
            constantMode: theoretical ? .version : constantMode,
            theoretical: theoretical,
            filters: theoretical ? .init() : filters,
            scores: snapshot.fingerprint
        )

        if !force && params == lastCalculationParams && !isFirstLoad && !isLoading {
            return false
        }

        lastCalculationParams = params
        let calculationID = UUID()
        currentCalculationID = calculationID
        isLoading = true
        defer {
            finishCalculation(id: calculationID, cancelled: Task.isCancelled)
        }

        currentCalculationTask?.cancel()

        let input = await songs.toCalculationInput(
            userProfileId: profileId,
            server: server,
            preloadedScores: snapshot.scoreMap,
            constantMode: theoretical ? .version : constantMode,
            selectedVersion: latestVersion,
            hasVersionOverride: params.hasVersionOverride
        )

        guard !Task.isCancelled, currentCalculationID == calculationID else { return false }

        let task = Task<(total: Int, b35: [RatingUtils.RatingEntry], b15: [RatingUtils.RatingEntry]), Never> {
            if theoretical {
                return RatingUtils.calculateTheoreticalB50(
                    input: input,
                    b35Count: b35Limit,
                    b15Count: b15Limit,
                    latestVersion: latestVersion
                )
            }
            return await RatingUtils.calculateB50(
                input: input,
                b35Count: b35Limit,
                b15Count: b15Limit,
                latestVersion: latestVersion,
                filters: params.filters
            )
        }

        currentCalculationTask = task
        let result = await task.value

        guard !Task.isCancelled else { return false }
        guard currentCalculationTask?.isCancelled != true else { return false }

        // Ensure no newer params replaced this calculation while awaiting
        if currentCalculationID != calculationID {
            return false
        }

        self.b50Result = result
        self.isLoading = false
        self.isFirstLoad = false

        return true
    }

    private func finishCalculation(id: UUID, cancelled: Bool) {
        guard currentCalculationID == id else { return }
        currentCalculationTask = nil
        currentCalculationID = nil
        isLoading = false
        if cancelled {
            lastCalculationParams = nil
        }
    }

    // MARK: - Manual invalidation

    func discardTemporaryResult() {
        invalidate()
        b50Result = (0, [], [])
        isFirstLoad = true
    }

    func invalidate() {
        currentCalculationTask?.cancel()
        currentCalculationTask = nil
        currentCalculationID = nil
        lastCalculationParams = nil
        isLoading = false
    }

    func invalidateScores(for profileId: UUID?) {
        if lastCalculationParams?.profileID == profileId {
            invalidate()
        }
    }
}
