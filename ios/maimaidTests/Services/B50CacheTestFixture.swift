import Foundation
import SwiftData
import Testing
@testable import maimaid

@MainActor
struct B50CacheTestFixture {
    let container: ModelContainer
    let profile: UserProfile
    let otherProfile: UserProfile
    let songs: [Song]
    let expertScore: Score

    init() throws {
        UserDefaults.app.maimaiVersionSequence = Best50EntryOrderTestFixtures.versions
        container = try ModelContainer(
            for: Song.self, Sheet.self, Score.self, PlayRecord.self, UserProfile.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
        let context = container.mainContext
        profile = UserProfile(name: "Current", server: "jp", b35Count: 1, b15Count: 1)
        otherProfile = UserProfile(name: "Other", server: "jp", b35Count: 1, b15Count: 1)
        context.insert(profile)
        context.insert(otherProfile)
        var fixtures: [Song] = []
        var expert: Score?
        for (difficulty, level) in [("master", 15.0), ("expert", 13.0)] {
            let song = Song(
                songIdentifier: difficulty, category: "maimai", title: difficulty, artist: "", imageName: "",
                version: "PRiSM", sortOrder: 0, isNew: false, isLocked: false
            )
            let sheet = Sheet(
                songIdentifier: difficulty, type: "dx", difficulty: difficulty, version: "PRiSM",
                level: "13", internalLevelValue: level, total: 1_000
            )
            sheet.multiverInternalLevelValue = ["PRiSM PLUS": level]
            context.insert(song)
            context.insert(sheet)
            song.sheets = [sheet]
            let score = Score(
                sheetId: "\(difficulty)_dx_\(difficulty)", rate: 100.5, rank: "SSS+", dxScore: 2_850,
                fc: difficulty == "expert" ? "fcp" : "app", fs: "fsp", userProfileId: profile.id
            )
            context.insert(score)
            sheet.scores = [score]
            if difficulty == "expert" {
                expert = score
            }
            fixtures.append(song)
        }
        let otherScore = Score(
            sheetId: "master_dx_master", rate: 100, rank: "SSS", dxScore: 3_000,
            fc: "fcp", fs: "fsp", userProfileId: otherProfile.id
        )
        context.insert(otherScore)
        songs = fixtures
        expertScore = try #require(expert)
        try context.save()
    }

    func calculate(
        _ cache: B50CacheService,
        profile selectedProfile: UserProfile? = nil,
        filters: BestTableFilterSettings = .init(),
        theoretical: Bool = false,
        constantMode: Best50ConstantMode = .server
    ) async -> Bool {
        await cache.calculateIfNeeded(
            modelContext: container.mainContext, activeProfile: selectedProfile ?? profile, configs: [],
            overriddenVersion: "PRiSM PLUS", constantMode: constantMode,
            theoretical: theoretical, filters: filters
        )
    }
}
