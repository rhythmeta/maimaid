import Foundation
import Testing
@testable import maimaid

@MainActor
struct ConstantTableSettingsTests {
    @Test("Restored ranges clamp, snap, sort and retain at most eleven groups", arguments: [
        (-2.0, 20.0, 1.0, 2.0), (14.9, 14.2, 14.2, 14.9), (13.94, 14.06, 13.9, 14.1),
        (15.0, 15.0, 15.0, 15.0), (Double.nan, 13.0, 14.0, 15.0)
    ])
    func normalizedBounds(lower: Double, upper: Double, expectedLower: Double, expectedUpper: Double) {
        let settings = ConstantTableSettings(minLevel: lower, maxLevel: upper).normalized()

        #expect(settings.minLevel == expectedLower)
        #expect(settings.maxLevel == expectedUpper)
    }

    @Test("Moving either endpoint keeps it and makes the opposite endpoint follow")
    func followingEndpoint() {
        let original = ConstantTableSettings(minLevel: 13, maxLevel: 14)
        let down = original.adjustingRange(minLevel: 12.7, maxLevel: 14)
        let upward = original.adjustingRange(minLevel: 13, maxLevel: 14.3)

        #expect(down.range == 12.7...13.7)
        #expect(upward.range == 13.3...14.3)
        #expect(upward.adjustingRange(minLevel: 13, maxLevel: 14.3, previousRequestedRange: 13...14.3) == upward)
    }

    @Test("All visible settings survive encoding and Catalog filter conversion")
    func roundTrip() throws {
        let settings = ConstantTableSettings(
            minLevel: 13.7, maxLevel: 14.2, includeScores: true,
            selectedCategories: ["maimai"], selectedVersions: ["BUDDiES"],
            showFavoritesOnly: true, hideUnavailableSongs: true, showPlayableSongsOnly: true, utageOnly: true
        )
        let decoded = try JSONDecoder().decode(ConstantTableSettings.self, from: JSONEncoder().encode(settings))
        var converted = ConstantTableSettings(minLevel: 13.7, maxLevel: 14.2, includeScores: true, utageOnly: true)
        converted.updateFilters(settings.filterSettings)

        #expect(decoded == settings)
        #expect(converted == settings)
        #expect(try JSONDecoder().decode(ConstantTableSettings.self, from: Data("{}".utf8)) == .init())
    }

    @Test("A saved selection loads before any write and replacement changes can be reloaded")
    func preferencesLoadAndReload() throws {
        let name = UUID().uuidString
        let defaults = try #require(UserDefaults(suiteName: name))
        defer { defaults.removePersistentDomain(forName: name) }
        let saved = ConstantTableSettings(minLevel: 13.7, maxLevel: 13.7, includeScores: true)
        let data = try JSONEncoder().encode(saved)
        defaults.set(data, forKey: ConstantTablePreferences.settingsKey)

        let preferences = ConstantTablePreferences(defaults: defaults)
        #expect(preferences.settings == saved)
        #expect(defaults.data(forKey: ConstantTablePreferences.settingsKey) == data)
        preferences.settings.showFavoritesOnly = true
        #expect(ConstantTablePreferences(defaults: defaults).settings.showFavoritesOnly)

        defaults.removeObject(forKey: ConstantTablePreferences.settingsKey)
        preferences.reload()
        #expect(preferences.settings == ConstantTableSettings())
    }
}
