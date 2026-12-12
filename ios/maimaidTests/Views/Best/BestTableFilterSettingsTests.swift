import Foundation
import Testing
@testable import maimaid

@MainActor
struct BestTableFilterSettingsTests {
    @Test("Selected difficulties apply Catalog's default constant bounds", arguments: [
        (0.99, false), (1.0, true), (15.0, true), (15.01, false)
    ])
    func defaultLevelRange(level: Double, matches: Bool) {
        let settings = BestTableFilterSettings(selectedDifficulties: ["master"])

        #expect(settings.matches(entry: entry(dxScore: 0, level: level), songCategory: nil) == matches)
    }

    @Test("No star selection allows every star count", arguments: [0, 2_550, 2_700, 2_790, 2_850, 2_910])
    func emptySelection(dxScore: Int) {
        let settings = BestTableFilterSettings()

        #expect(settings.isEmpty)
        #expect(settings.matches(entry: entry(dxScore: dxScore), songCategory: nil))
    }

    @Test("Star selections match exact counts", arguments: [
        (0, 0), (2_549, 0), (2_550, 1), (2_699, 1),
        (2_700, 2), (2_789, 2), (2_790, 3), (2_849, 3),
        (2_850, 4), (2_909, 4), (2_910, 5), (3_000, 6)
    ])
    func exactStarCounts(dxScore: Int, expectedStars: Int) {
        let entry = entry(dxScore: dxScore)

        for stars in 0...6 {
            let settings = BestTableFilterSettings(selectedDXStars: [stars])
            #expect(settings.isEmpty == false)
            #expect(settings.matches(entry: entry, songCategory: nil) == (stars == expectedStars))
        }
    }

    @Test("Zero stars include missing DX data", arguments: [(0, 3_000), (3_000, 0)])
    func missingDXData(dxScore: Int, maxDxScore: Int) {
        let entry = entry(dxScore: dxScore, maxDxScore: maxDxScore)
        let zeroStars = BestTableFilterSettings(selectedDXStars: [0])
        let positiveStars = BestTableFilterSettings(selectedDXStars: [1, 2, 3, 4, 5])

        #expect(zeroStars.matches(entry: entry, songCategory: nil))
        #expect(positiveStars.matches(entry: entry, songCategory: nil) == false)
    }

    @Test("Multiple stars combine with the other filter dimensions")
    func combinedFilters() {
        let settings = BestTableFilterSettings(
            selectedDifficulties: ["master"],
            selectedCategories: ["maimai"],
            selectedTypes: ["dx"],
            selectedRanks: ["SSS+"],
            selectedDXStars: [0, 5],
            selectedFC: ["AP+"],
            selectedFS: ["FDX+"]
        )

        #expect(settings.matches(entry: entry(dxScore: 0), songCategory: "maimai"))
        #expect(settings.matches(entry: entry(dxScore: 2_910), songCategory: "maimai"))
        #expect(settings.matches(entry: entry(dxScore: 2_550), songCategory: "maimai") == false)
        #expect(settings.matches(entry: entry(dxScore: 2_910, achievement: 99), songCategory: "maimai") == false)
        #expect(settings.matches(entry: entry(dxScore: 2_910), songCategory: "GAME & VARIETY") == false)
    }

    @Test("Legacy saved filters retain their selections")
    func legacySettings() throws {
        let data = Data("""
        {
            "selectedDifficulties": ["master"],
            "selectedCategories": ["maimai"],
            "selectedTypes": ["dx"],
            "selectedRanks": ["SSS+"],
            "selectedFC": ["AP+"],
            "selectedFS": ["FDX+"]
        }
        """.utf8)

        let decoded = try JSONDecoder().decode(BestTableFilterSettings.self, from: data)

        #expect(decoded == BestTableFilterSettings(
            selectedDifficulties: ["master"],
            selectedCategories: ["maimai"],
            selectedTypes: ["dx"],
            selectedRanks: ["SSS+"],
            selectedFC: ["AP+"],
            selectedFS: ["FDX+"]
        ))
        #expect(decoded.minLevel == 1)
        #expect(decoded.maxLevel == 15)
        #expect(decoded.hasLevelRangeFilter == false)
    }

    @Test("Constant range boundaries are inclusive", arguments: [
        (13.6, false), (13.7, true), (13.9, true), (14.0, true), (14.1, false)
    ])
    func inclusiveLevelRange(level: Double, matches: Bool) {
        let settings = BestTableFilterSettings(selectedDifficulties: ["master"], minLevel: 13.7, maxLevel: 14)

        #expect(settings.hasLevelRangeFilter)
        #expect(settings.matches(entry: entry(dxScore: 0, level: level), songCategory: nil) == matches)
    }

    @Test("Equal range endpoints match only that constant", arguments: [(13.9, false), (14.0, true), (14.1, false)])
    func exactLevel(level: Double, matches: Bool) {
        let settings = BestTableFilterSettings(selectedDifficulties: ["master"], minLevel: 14, maxLevel: 14)

        #expect(settings.matches(entry: entry(dxScore: 0, level: level), songCategory: nil) == matches)
    }

    @Test("Decimal slider endpoints include the same stored chart constant", arguments: [13.7, 13.9, 14.2])
    func sliderEndpointPrecision(level: Double) {
        let endpoint = RangeSlider.snappedValue(level, step: 0.1)
        let settings = BestTableFilterSettings(
            selectedDifficulties: ["master"], minLevel: endpoint, maxLevel: endpoint
        )

        #expect(endpoint == level)
        #expect(settings.matches(entry: entry(dxScore: 0, level: level), songCategory: nil))
        #expect(settings.matches(entry: entry(dxScore: 0, level: level + 0.001), songCategory: nil) == false)
        #expect(settings.matches(entry: entry(dxScore: 0, level: level - 0.001), songCategory: nil) == false)
    }

    @Test("A stored range is dormant without selected difficulties")
    func dormantLevelRange() {
        var settings = BestTableFilterSettings(minLevel: 13.7, maxLevel: 13.7)
        let candidate = entry(dxScore: 0, level: 14)

        #expect(settings.isEmpty)
        #expect(settings.hasLevelRangeFilter == false)
        #expect(settings.matches(entry: candidate, songCategory: nil))
        settings.selectedDifficulties = ["master"]
        #expect(settings.isEmpty == false)
        #expect(settings.hasLevelRangeFilter)
        #expect(settings.matches(entry: candidate, songCategory: nil) == false)
        settings.selectedDifficulties = []
        #expect(settings.minLevel == 13.7)
        #expect(settings.maxLevel == 13.7)
        #expect(settings.matches(entry: candidate, songCategory: nil))
    }

    @Test("Saved ranges survive round trips and reset restores defaults")
    func levelRangePersistence() throws {
        let settings = BestTableFilterSettings(selectedDifficulties: ["master"], minLevel: 13.7, maxLevel: 14.3)
        let data = try JSONEncoder().encode(settings)

        #expect(try JSONDecoder().decode(BestTableFilterSettings.self, from: data) == settings)
        let defaults = BestTableFilterSettings()
        #expect(defaults.minLevel == 1)
        #expect(defaults.maxLevel == 15)
        #expect(defaults.hasLevelRangeFilter == false)
        #expect(defaults.isEmpty)
    }

    @Test("Saved settings preserve zero and multiple selected stars")
    func roundTrip() throws {
        let settings = BestTableFilterSettings(selectedRanks: ["SSS+"], selectedDXStars: [0, 1, 5])
        let data = try JSONEncoder().encode(settings)
        let decoded = try JSONDecoder().decode(BestTableFilterSettings.self, from: data)

        #expect(decoded == settings)
    }

    private func entry(
        dxScore: Int,
        maxDxScore: Int = 3_000,
        achievement: Double = 100.5,
        level: Double = 14
    ) -> RatingUtils.RatingEntry {
        RatingUtils.RatingEntry(
            songId: 1,
            songIdentifier: "song",
            songTitle: "Song",
            imageName: nil,
            achievement: achievement,
            rating: 300,
            level: level,
            diff: "master",
            type: "dx",
            dxScore: dxScore,
            maxDxScore: maxDxScore,
            fc: "app",
            fs: "fsdp"
        )
    }
}
