import Foundation
import Testing
@testable import maimaid

@MainActor
struct ConstantTableCalculatorTests {
    @Test("Decimal endpoints are inclusive, precise, and grouped in descending order")
    func decimalRange() {
        let entries = [
            entry("low", level: 13.6), entry("first", level: 13.7), entry("second", level: 13.9),
            entry("high", level: 14.0), entry("outside", level: 14.1)
        ]
        let sections = ConstantTableCalculator.sections(
            entries: entries, settings: ConstantTableSettings(minLevel: 13.7, maxLevel: 14)
        )

        #expect(sections.map(\.levelLabel) == ["14.0", "13.9", "13.7"])
        let exact = ConstantTableCalculator.sections(
            entries: entries, settings: ConstantTableSettings(minLevel: 13.9, maxLevel: 13.9)
        )
        #expect(exact.flatMap(\.entries).map(\.id) == ["second"])
    }

    @Test("Scores descend by achievement with zero before unplayed and deterministic ties")
    func achievementOrdering() {
        let entries = [
            entry("Alpha", achievement: nil), entry("Beta", achievement: 100.5),
            entry("Gamma", achievement: 99), entry("Delta", achievement: 100.5),
            entry("Epsilon", achievement: 0)
        ]
        let withScores = ConstantTableCalculator.sections(
            entries: entries, settings: ConstantTableSettings(includeScores: true)
        )
        let plain = ConstantTableCalculator.sections(entries: entries, settings: ConstantTableSettings())

        #expect(withScores.flatMap(\.entries).map(\.id) == ["Beta", "Delta", "Gamma", "Epsilon", "Alpha"])
        #expect(plain.flatMap(\.entries).map(\.id) == ["Alpha", "Beta", "Delta", "Epsilon", "Gamma"])
    }

    @Test("Category, version, and favorite selections combine before grouping")
    func combinedFilters() {
        let entries = [
            entry("match", category: "maimai", version: "BUDDiES", favorite: true),
            entry("notFavorite", category: "maimai", version: "BUDDiES"),
            entry("wrongCategory", category: "GAME", version: "BUDDiES", favorite: true),
            entry("wrongVersion", category: "maimai", version: "FESTiVAL", favorite: true),
            entry("missingVersion", category: "maimai", favorite: true)
        ]
        let settings = ConstantTableSettings(
            selectedCategories: ["maimai"], selectedVersions: ["BUDDiES"], showFavoritesOnly: true
        )

        #expect(ConstantTableCalculator.sections(entries: entries, settings: settings).flatMap(\.entries).map(\.id)
            == ["match"])
    }

    @Test("Utage mode excludes regular charts and retains combined filters and score ordering")
    func utageMode() {
        let entries = [
            entry("regular", achievement: 100.5, favorite: true),
            entry("utage", achievement: 99, favorite: true, type: "utage"),
            entry("category", achievement: 100, category: "宴会場", favorite: true),
            entry("unplayed", favorite: true, type: "utage"),
            entry("notFavorite", achievement: 100.5, type: "utage")
        ]
        let regular = ConstantTableSettings(showFavoritesOnly: true)
        let utage = ConstantTableSettings(includeScores: true, showFavoritesOnly: true, utageOnly: true)

        #expect(ConstantTableCalculator.sections(entries: entries, settings: regular)
            .flatMap(\.entries).map(\.id) == ["regular"])
        #expect(ConstantTableCalculator.sections(entries: entries, settings: utage)
            .flatMap(\.entries).map(\.id) == ["category", "utage", "unplayed"])
    }

    @Test("Playable-only and hide-deleted filters are applied to the table")
    func availabilityFilters() {
        let entries = [
            entry("playable", playable: true, available: true),
            entry("unavailable", playable: false, available: true),
            entry("deleted", playable: false, available: false),
        ]
        let both = ConstantTableSettings(hideUnavailableSongs: true, showPlayableSongsOnly: true)
        let playableOnly = ConstantTableSettings(showPlayableSongsOnly: true)
        let hideDeleted = ConstantTableSettings(hideUnavailableSongs: true)
        let none = ConstantTableSettings()

        #expect(ConstantTableCalculator.sections(entries: entries, settings: both).flatMap(\.entries).map(\.id)
            == ["playable"])
        #expect(ConstantTableCalculator.sections(entries: entries, settings: playableOnly).flatMap(\.entries).map(\.id)
            == ["playable"])
        #expect(ConstantTableCalculator.sections(entries: entries, settings: hideDeleted).flatMap(\.entries).map(\.id)
            == ["playable", "unavailable"])
        #expect(ConstantTableCalculator.sections(entries: entries, settings: none).flatMap(\.entries).map(\.id)
            == ["deleted", "playable", "unavailable"])

        let utageEntries = [
            entry("utage-playable", type: "utage", playable: true, available: true),
            entry("utage-unavailable", type: "utage", playable: false, available: true),
        ]
        let utageSettings = ConstantTableSettings(showPlayableSongsOnly: true, utageOnly: true)
        #expect(ConstantTableCalculator.sections(entries: utageEntries, settings: utageSettings)
            .flatMap(\.entries).map(\.id) == ["utage-playable"])
    }

    @Test("Utage includes every constant group regardless of the retained regular-chart range")
    func utageIgnoresRange() {
        let entries = (1...15).map { level in
            entry("utage-\(level)", level: Double(level), type: "utage")
        } + [entry("regular", level: 14)]
        let settings = ConstantTableSettings(minLevel: 14, maxLevel: 14.1, utageOnly: true)
        let sections = ConstantTableCalculator.sections(entries: entries, settings: settings)

        #expect(sections.count == 15)
        #expect(sections.first?.levelLabel == "15.0")
        #expect(sections.last?.levelLabel == "1.0")
        #expect(sections.flatMap(\.entries).allSatisfy { $0.isUtage })
    }

    private func entry(
        _ name: String, level: Double = 14, achievement: Double? = nil,
        category: String = "maimai", version: String? = nil, favorite: Bool = false, type: String = "dx",
        playable: Bool = true, available: Bool = true
    ) -> ConstantTableEntry {
        ConstantTableEntry(
            id: name, songIdentifier: name, songTitle: name, imageName: "", difficulty: "master",
            type: type, level: level, category: category, version: version, isFavorite: favorite,
            rank: achievement.map { RatingUtils.calculateRank(achievement: $0) }, fc: nil, fs: nil,
            achievement: achievement,
            isPlayableOnActiveServer: playable, isAvailableAnywhere: available
        )
    }
}
