import Foundation
import SwiftData
import Testing
@testable import maimaid

@MainActor
struct ConstantTableViewModelTests {
    @Test("Independent sliders preserve the dragged endpoint, including crossing and boundary values", arguments: [
        (true, 13.7...14.2, 14.6, 14.6...14.6),
        (false, 13.7...14.2, 13.3, 13.3...13.3),
        (true, 14.0...15.0, 12.7, 12.7...15),
        (false, 13.7...14.2, 14.9, 13.7...14.9),
        (true, 14.0...15.0, 1.0, 1.0...15.0),
        (false, 1.0...2.0, 15.0, 1.0...15.0),
        (true, 1.0...2.0, 15.0, 15.0...15.0),
        (false, 14.0...15.0, 1.0, 1.0...1.0),
        (true, 14.2...14.2, 14.2, 14.2...14.2),
        (false, 14.2...14.2, 14.2, 14.2...14.2),
        (true, 13.7...14.2, 13.94, 13.9...14.2),
        (false, 13.7...14.2, 14.06, 13.7...14.1)
    ])
    func independentSliderEndpoints(
        movesMinimum: Bool, original: ClosedRange<Double>, requested: Double, expected: ClosedRange<Double>
    ) throws {
        let name = UUID().uuidString
        let defaults = try #require(UserDefaults(suiteName: name))
        defer { defaults.removePersistentDomain(forName: name) }
        let preferences = ConstantTablePreferences(defaults: defaults)
        preferences.settings = ConstantTableSettings(minLevel: original.lowerBound, maxLevel: original.upperBound)
        let model = ConstantTableViewModel(preferences: preferences)

        if movesMinimum {
            model.minimumLevel = requested
        } else {
            model.maximumLevel = requested
        }

        #expect(model.minimumLevel == expected.lowerBound)
        #expect(model.maximumLevel == expected.upperBound)
        #expect(model.appliedSettings.range == original)
        model.finishRangeChange(editing: false)
        #expect(model.appliedSettings == preferences.settings)
        #expect(model.isPending == false)
    }

    @Test("Range feedback stays immediate while calculation waits until the drag ends")
    func rangeChangesAndRelease() throws {
        let name = UUID().uuidString
        let defaults = try #require(UserDefaults(suiteName: name))
        defer { defaults.removePersistentDomain(forName: name) }
        let preferences = ConstantTablePreferences(defaults: defaults)
        let model = ConstantTableViewModel(preferences: preferences)
        defer { model.cancelPendingCalculation() }

        model.setRange(minimum: 12.7, maximum: 15)
        model.settingsDidChange()
        #expect(preferences.settings.range == 12.7...15)
        #expect(model.appliedSettings.range == 14...15)
        #expect(model.isPending)
        model.finishRangeChange(editing: true)
        #expect(model.isPending)
        model.finishRangeChange(editing: false)
        #expect(model.appliedSettings.range == 12.7...15)
        #expect(model.isPending == false)

        preferences.settings.includeScores = true
        model.settingsDidChange()
        #expect(model.isPending)
        defaults.removeObject(forKey: ConstantTablePreferences.settingsKey)
        model.restoreSettings()
        #expect(model.appliedSettings == ConstantTableSettings())
        #expect(preferences.settings == ConstantTableSettings())
        #expect(model.isPending == false)
    }

    @Test("Restoring and changing filters enforce the server chart budget")
    func chartCountLimit() async throws {
        let name = UUID().uuidString
        let defaults = try #require(UserDefaults(suiteName: name))
        defer {
            defaults.removePersistentDomain(forName: name)
            ScoreService.shared.invalidateAllCaches()
        }
        let container = try makeContainer()
        let context = container.mainContext
        _ = insertProfiles(in: context)
        let songs = [1.0, 4, 7, 13, 13, 14, 14.1].enumerated().map { index, level in
            let song = makeSong("song-\(index)", category: index < 3 ? "sparse" : "dense")
            song.sheets[0].intlInternalLevelValue = level
            context.insert(song)
            return song
        }
        try context.save()
        let preferences = ConstantTablePreferences(defaults: defaults)
        preferences.settings = ConstantTableSettings(minLevel: 1, maxLevel: 15)
        let model = ConstantTableViewModel(preferences: preferences)
        await model.load(songs: songs, server: .intl, context: context)
        #expect(model.appliedSettings.range == 1...12.9)
        #expect(model.chartCount == 3)
        model.maximumLevel = 15
        #expect(model.minimumLevel == 13.1)
        model.filters = FilterSettings(selectedCategories: ["sparse"])
        model.minimumLevel = 1
        model.applyImmediately()
        #expect(model.appliedSettings.range == 1...15)
        #expect(model.chartCount == 3)
        model.filters = FilterSettings()
        model.applyImmediately()
        #expect(model.appliedSettings.range == 1...12.9)
    }

    @Test("Loading uses current-server constants and only the active profile's scores")
    func profileAndServerIsolation() async throws {
        let name = UUID().uuidString
        let defaults = try #require(UserDefaults(suiteName: name))
        defer {
            defaults.removePersistentDomain(forName: name)
            ScoreService.shared.invalidateAllCaches()
        }
        let container = try makeContainer()
        let context = container.mainContext
        let (firstProfile, secondProfile) = insertProfiles(in: context)
        let played = makeSong("played")
        let unplayed = makeSong("unplayed")
        let utage = makeSong("utage", category: "宴会場")
        let unavailable = makeSong("unavailable")
        unavailable.sheets[0].regionIntl = false
        for song in [played, unplayed, utage, unavailable] { context.insert(song) }
        context.insert(Score(
            sheetId: "played_dx_master", rate: 99, rank: "SS", fc: "fc", userProfileId: firstProfile.id
        ))
        context.insert(Score(
            sheetId: "played_dx_master", rate: 100.5, rank: "SSS+", fc: "app", userProfileId: secondProfile.id
        ))
        context.insert(Score(
            sheetId: "unplayed_dx_master", rate: 95, rank: "AAA", userProfileId: secondProfile.id
        ))
        try context.save()
        let preferences = ConstantTablePreferences(defaults: defaults)
        preferences.settings.includeScores = true
        let model = ConstantTableViewModel(preferences: preferences)
        let songs = [played, unplayed, utage, unavailable]
        ScoreService.shared.invalidateAllCaches()
        await model.load(songs: songs, server: .intl, context: context)

        #expect(model.sections.flatMap(\.entries).contains { $0.songIdentifier == "unavailable" })
        preferences.settings.showPlayableSongsOnly = true
        model.applyImmediately()
        #expect(model.sections.map(\.levelLabel) == ["14.2"])
        #expect(model.chartCount == 2)
        #expect(model.sections.flatMap(\.entries).map(\.songIdentifier) == ["played", "unplayed"])
        #expect(model.sections.flatMap(\.entries).map(\.achievement) == [99, nil])
        #expect(model.sections.flatMap(\.entries).first?.fc == "fc")
        #expect(model.isLoading == false)

        firstProfile.isActive = false
        secondProfile.isActive = true
        try context.save()
        ScoreService.shared.notifyActiveProfileChanged()
        await model.load(songs: songs, server: .intl, context: context)
        #expect(model.sections.flatMap(\.entries).map(\.achievement) == [100.5, 95])
        #expect(model.sections.flatMap(\.entries).first?.fc == "app")
    }

    @Test("Utage switching uses internal constants, server availability and active-profile scores")
    func utageLoadingAndSwitching() async throws {
        let name = UUID().uuidString
        let defaults = try #require(UserDefaults(suiteName: name))
        defer {
            defaults.removePersistentDomain(forName: name)
            ScoreService.shared.invalidateAllCaches()
        }
        let container = try makeContainer()
        let context = container.mainContext
        let (firstProfile, secondProfile) = insertProfiles(in: context)
        let regular = makeSong("regular")
        let utage = makeSong("utage")
        utage.sheets[0].type = "utage"
        utage.sheets[0].difficulty = "光"
        utage.sheets[0].intlInternalLevelValue = 14.7
        utage.sheets[0].intlLevelValue = 14
        let textConstant = makeSong("text", category: "宴会場")
        textConstant.sheets[0].intlInternalLevelValue = nil
        textConstant.sheets[0].intlInternalLevel = "10.8"
        textConstant.sheets[0].intlLevelValue = 10
        textConstant.sheets[0].levelValue = 14
        let unavailable = makeSong("unavailable", category: "宴会場")
        unavailable.sheets[0].regionIntl = false
        let songs = [regular, utage, textConstant, unavailable]
        for song in songs { context.insert(song) }
        context.insert(Score(sheetId: "utage_utage_光", rate: 99, rank: "SS", userProfileId: firstProfile.id))
        context.insert(Score(sheetId: "utage_utage_光", rate: 100.5, rank: "SSS+", userProfileId: secondProfile.id))
        try context.save()
        ScoreService.shared.invalidateAllCaches()
        let preferences = ConstantTablePreferences(defaults: defaults)
        preferences.settings.includeScores = true
        let model = ConstantTableViewModel(preferences: preferences)
        await model.load(songs: songs, server: .intl, context: context)
        #expect(model.sections.flatMap(\.entries).map(\.songIdentifier) == ["regular"])

        preferences.settings.utageOnly = true
        model.applyImmediately()
        #expect(model.sections.flatMap(\.entries).contains { $0.songIdentifier == "unavailable" })
        preferences.settings.showPlayableSongsOnly = true
        model.applyImmediately()
        #expect(model.sections.map(\.levelLabel) == ["14.7", "10.8"])
        #expect(model.sections.flatMap(\.entries).map(\.songIdentifier) == ["utage", "text"])
        #expect(model.sections.flatMap(\.entries).map(\.achievement) == [99, nil])

        firstProfile.isActive = false
        secondProfile.isActive = true
        try context.save()
        ScoreService.shared.notifyActiveProfileChanged()
        await model.load(songs: songs, server: .intl, context: context)
        #expect(model.sections.flatMap(\.entries).map(\.achievement) == [100.5, nil])
        preferences.settings.utageOnly = false
        model.applyImmediately()
        #expect(model.sections.flatMap(\.entries).map(\.songIdentifier) == ["regular"])
    }

    @Test("A superseded task cancelled before loading cannot replace state or restart the spinner")
    func preCancelledLoadPreservesState() async throws {
        let name = UUID().uuidString
        let defaults = try #require(UserDefaults(suiteName: name))
        defer {
            defaults.removePersistentDomain(forName: name)
            ScoreService.shared.invalidateAllCaches()
        }
        let container = try makeContainer()
        let context = container.mainContext
        context.insert(UserProfile(name: "Current", isActive: true))
        try context.save()
        let model = ConstantTableViewModel(preferences: ConstantTablePreferences(defaults: defaults))
        ScoreService.shared.invalidateAllCaches()
        await model.load(songs: [], server: .jp, context: context)
        #expect(model.isLoading == false)
        let song = makeSong("cancelled")
        let loading = Task { await model.load(songs: [song], server: .jp, context: context) }
        loading.cancel()
        await loading.value

        #expect(model.isLoading == false)
        #expect(model.sections.isEmpty)
        #expect(model.songMap.isEmpty)
    }

    private func insertProfiles(in context: ModelContext) -> (UserProfile, UserProfile) {
        let firstProfile = UserProfile(name: "First", server: "intl", isActive: true)
        let secondProfile = UserProfile(name: "Second", server: "intl")
        context.insert(firstProfile)
        context.insert(secondProfile)
        return (firstProfile, secondProfile)
    }

    private func makeContainer() throws -> ModelContainer {
        let schema = Schema([Song.self, Sheet.self, Score.self, PlayRecord.self, UserProfile.self])
        return try ModelContainer(for: schema, configurations: ModelConfiguration(isStoredInMemoryOnly: true))
    }

    private func makeSong(_ identifier: String, category: String = "maimai") -> Song {
        let song = Song(
            songIdentifier: identifier, category: category, title: identifier, artist: "Test", imageName: "",
            sortOrder: 0, isNew: false, isLocked: false
        )
        let sheet = Sheet(
            songIdentifier: identifier, type: "dx", difficulty: "master", level: "14+", internalLevelValue: 14.6
        )
        sheet.regionIntl = true
        sheet.intlInternalLevelValue = 14.2
        song.sheets = [sheet]
        return song
    }
}
