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

    private func entry(
        _ name: String, level: Double = 14, achievement: Double? = nil,
        category: String = "maimai", version: String? = nil, favorite: Bool = false
    ) -> ConstantTableEntry {
        ConstantTableEntry(
            id: name, songIdentifier: name, songTitle: name, imageName: "", difficulty: "master",
            type: "dx", level: level, category: category, version: version, isFavorite: favorite,
            rank: achievement.map { RatingUtils.calculateRank(achievement: $0) }, fc: nil, fs: nil,
            achievement: achievement
        )
    }
}
