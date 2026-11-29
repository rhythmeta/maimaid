import Foundation
import Testing
@testable import maimaid

@MainActor
struct Best50FilterCalculationTests {
    init() {
        UserDefaults.app.maimaiVersionSequence = Best50EntryOrderTestFixtures.versions
    }

    @Test("Matching scores below the original B35 and B15 cutoffs remain candidates")
    func fillsFromTheWholeCandidatePool() async {
        let result = await RatingUtils.calculateB50(
            input: Best50EntryOrderTestFixtures.cutoffInput(),
            b35Count: 35,
            b15Count: 15,
            latestVersion: "PRiSM PLUS",
            filters: BestTableFilterSettings(selectedDXStars: [2, 4])
        )

        #expect(result.b35.map(\.songIdentifier) == ["old-z-higher-percentage", "old-b-higher-raw-dx"])
        #expect(result.b15.map(\.songIdentifier) == ["new-z-higher-percentage", "new-b-higher-raw-dx"])
        #expect(result.total == (result.b35 + result.b15).reduce(0) { $0 + $1.rating })
    }

    @Test("Every filter dimension applies before the capacity limit", arguments: [
        BestTableFilterSettings(selectedDifficulties: ["expert"]),
        BestTableFilterSettings(selectedDifficulties: ["master", "expert"], minLevel: 14, maxLevel: 14),
        BestTableFilterSettings(selectedCategories: ["niconico"]),
        BestTableFilterSettings(selectedTypes: ["std"]),
        BestTableFilterSettings(selectedRanks: ["SS+"]),
        BestTableFilterSettings(selectedDXStars: [4]),
        BestTableFilterSettings(selectedFC: ["FC+"]),
        BestTableFilterSettings(selectedFS: ["FS+"]),
        BestTableFilterSettings(
            selectedDifficulties: ["expert"], selectedCategories: ["niconico"],
            selectedTypes: ["std"], selectedRanks: ["SS+"], selectedDXStars: [4],
            selectedFC: ["FC+"], selectedFS: ["FS+"]
        )
    ])
    func filtersBeforeCapacity(filters: BestTableFilterSettings) async {
        let result = await RatingUtils.calculateB50(
            input: input(), b35Count: 1, b15Count: 1,
            latestVersion: "PRiSM PLUS", filters: filters
        )

        #expect(result.b35.map(\.songIdentifier) == ["old-matching"])
        #expect(result.b15.map(\.songIdentifier) == ["new-matching"])
    }

    @Test("An empty filter preserves the original highest-rated entries")
    func noFilters() async {
        let result = await RatingUtils.calculateB50(
            input: input(), b35Count: 1, b15Count: 1, latestVersion: "PRiSM PLUS"
        )

        #expect(result.b35.map(\.songIdentifier) == ["old-unmatched"])
        #expect(result.b15.map(\.songIdentifier) == ["new-unmatched"])
    }

    @Test("Constant bounds do not restrict candidates when no difficulty is selected")
    func dormantLevelRange() async {
        let result = await RatingUtils.calculateB50(
            input: input(), b35Count: 1, b15Count: 1, latestVersion: "PRiSM PLUS",
            filters: BestTableFilterSettings(minLevel: 13, maxLevel: 14)
        )

        #expect(result.b35.map(\.songIdentifier) == ["old-unmatched"])
        #expect(result.b15.map(\.songIdentifier) == ["new-unmatched"])
    }

    @Test("No matching scores produces empty buckets and zero total")
    func noMatches() async {
        let result = await RatingUtils.calculateB50(
            input: input(), b35Count: 1, b15Count: 1, latestVersion: "PRiSM PLUS",
            filters: BestTableFilterSettings(selectedDifficulties: ["basic"])
        )

        #expect(result.b35.isEmpty)
        #expect(result.b15.isEmpty)
        #expect(result.total == 0)
    }

    private func input() -> RatingUtils.CalculationInput {
        var songs: [RatingUtils.SongCalculationData] = []
        var scores: [String: RatingUtils.ScoreCalculationData] = [:]
        for (prefix, version) in [("old", "PRiSM"), ("new", "PRiSM PLUS")] {
            for (suffix, level) in [("unmatched", 15.0), ("matching", 14.0), ("lower", 13.0)] {
                let matching = suffix != "unmatched"
                let identifier = "\(prefix)-\(suffix)"
                let type = matching ? "std" : "dx"
                let difficulty = matching ? "expert" : "master"
                let sheetID = "\(identifier)_\(type)_\(difficulty)"
                songs.append(RatingUtils.SongCalculationData(
                    songId: 1, songIdentifier: identifier, title: identifier, artist: "", imageName: "",
                    version: version, category: matching ? "niconico" : "maimai", isLocked: false,
                    sheets: [RatingUtils.SheetCalculationData(
                        songIdentifier: identifier, type: type, difficulty: difficulty, version: version,
                        total: 1_000, calculationLevel: level, isPlayable: true
                    )]
                ))
                scores[sheetID] = RatingUtils.ScoreCalculationData(
                    sheetId: sheetID, rate: matching ? 99.5 : 100.5, rank: matching ? "SS+" : "SSS+",
                    dxScore: matching ? 2_850 : 3_000, fc: matching ? "fcp" : "app",
                    fs: matching ? "fsp" : "fsdp"
                )
            }
        }
        return RatingUtils.CalculationInput(songs: songs, userProfileId: nil, server: .jp, scoreMap: scores)
    }
}
