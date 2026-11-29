import Foundation
import Testing
@testable import maimaid

@MainActor
struct B50CacheServiceTests {
    @Test("Changing filters recalculates from all scores and identical filters reuse the cache")
    func filterChanges() async throws {
        let fixture = try B50CacheTestFixture()
        let cache = B50CacheService()
        cache.updateSongs(fixture.songs)

        #expect(await fixture.calculate(cache))
        #expect(cache.b50Result.b35.map(\.diff) == ["master"])
        let filters = BestTableFilterSettings(selectedDifficulties: ["expert"])
        #expect(await fixture.calculate(cache, filters: filters))
        #expect(cache.b50Result.b35.map(\.diff) == ["expert"])
        #expect(await fixture.calculate(cache, filters: filters) == false)
        #expect(await fixture.calculate(cache))
        #expect(cache.b50Result.b35.map(\.diff) == ["master"])
    }

    @Test("FC and FS updates invalidate a filter result without changing achievement or DX score")
    func statusOnlyChanges() async throws {
        let fixture = try B50CacheTestFixture()
        let cache = B50CacheService()
        cache.updateSongs(fixture.songs)
        let filters = BestTableFilterSettings(selectedFC: ["FC+"], selectedFS: ["FS+"])

        #expect(await fixture.calculate(cache, filters: filters))
        #expect(cache.b50Result.b35.map(\.diff) == ["expert"])
        fixture.expertScore.fc = "app"
        #expect(await fixture.calculate(cache, filters: filters))
        #expect(cache.b50Result.b35.isEmpty)
        fixture.expertScore.fc = "fcp"
        fixture.expertScore.fs = "fsdp"
        #expect(await fixture.calculate(cache, filters: filters))
        #expect(cache.b50Result.b35.isEmpty)
        fixture.expertScore.fs = "fsp"
        #expect(await fixture.calculate(cache, filters: filters))
        #expect(cache.b50Result.b35.map(\.diff) == ["expert"])
    }

    @Test("Filters remain scoped to each active profile and respect capacity changes")
    func profileAndCapacityChanges() async throws {
        let fixture = try B50CacheTestFixture()
        let cache = B50CacheService()
        cache.updateSongs(fixture.songs)
        let filters = BestTableFilterSettings(selectedFC: ["FC+"])

        #expect(await fixture.calculate(cache, filters: filters))
        #expect(cache.b50Result.b35.map(\.diff) == ["expert"])
        #expect(await fixture.calculate(cache, profile: fixture.otherProfile, filters: filters))
        #expect(cache.b50Result.b35.map(\.diff) == ["master"])
        fixture.profile.b35Count = 2
        #expect(await fixture.calculate(cache))
        #expect(cache.b50Result.b35.map(\.diff) == ["master", "expert"])
        cache.invalidateScores(for: fixture.profile.id)
        #expect(await fixture.calculate(cache))
    }

    @Test("Theoretical mode ignores filters, stored capacities, constant mode and player scores")
    func theoreticalIgnoresPlayerConfiguration() async throws {
        let fixture = try B50CacheTestFixture()
        let cache = B50CacheService()
        cache.updateSongs(fixture.songs)

        #expect(await fixture.calculate(
            cache, filters: BestTableFilterSettings(selectedDifficulties: ["basic"]), theoretical: true
        ))
        #expect(cache.b50Result.b35.map(\.diff) == ["master", "expert"])
        #expect(cache.b50Result.b35.allSatisfy { $0.achievement == 101 && $0.fc == "app" })
        fixture.profile.b35Count = 99
        fixture.expertScore.rate = 90
        #expect(await fixture.calculate(
            cache, filters: BestTableFilterSettings(selectedDifficulties: ["expert"]),
            theoretical: true, constantMode: .fitted
        ) == false)
    }
}
