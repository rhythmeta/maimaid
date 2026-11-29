import Foundation
import SwiftData
import Testing
@testable import maimaid

@MainActor
struct ConstantTableBackupTests {
    @Test("Constant-table settings and foreign Android settings survive protobuf replacement restore")
    func settingsRoundTripAndLegacyRestore() throws {
        let name = UUID().uuidString
        let directory = URL.temporaryDirectory.appending(path: name)
        let defaults = try #require(UserDefaults(suiteName: name))
        defer {
            defaults.removePersistentDomain(forName: name)
            try? FileManager.default.removeItem(at: directory)
        }
        let environment = CloudSnapshotStore.Environment(
            directory: directory, defaults: defaults, notifyChanges: false
        )
        let container = try makeContainer()
        let context = container.mainContext
        let fixture = try CloudBackupCodec.decode(BackupFixture.compressed)
        let song = Song(
            songIdentifier: "Test", category: "test", title: "Test", artist: "Test", imageName: "",
            sortOrder: 0, isNew: false, isLocked: false
        )
        song.sheets = [Sheet(songIdentifier: "Test", type: "dx", difficulty: "master", level: "14")]
        context.insert(song)
        context.insert(UserProfile(name: "Before", server: "jp", isActive: true))
        try context.save()
        try CloudSnapshotStore.restore(fixture, context: context, environment: environment)

        let preferences = ConstantTablePreferences(defaults: defaults)
        let saved = ConstantTableSettings(
            minLevel: 13.7, maxLevel: 14.2, includeScores: true,
            selectedCategories: ["maimai"], selectedVersions: ["BUDDiES"],
            showFavoritesOnly: true, hideUnavailableSongs: true, showPlayableSongsOnly: true, utageOnly: true
        )
        preferences.settings = saved
        let exported = try CloudSnapshotStore.export(context: context, environment: environment)
        #expect(exported.settings.contains { $0.key == "ios.maimaid.constantTable.settings" })
        let roundTripped = try CloudBackupCodec.decode(CloudBackupCodec.encode(exported))
        defaults.removeObject(forKey: ConstantTablePreferences.settingsKey)
        try CloudSnapshotStore.restore(roundTripped, context: context, environment: environment)
        preferences.reload()
        #expect(preferences.settings == saved)
        let restored = try CloudSnapshotStore.export(context: context, environment: environment)
        #expect(restored.settings.contains { $0.key == "android.maimaid.catalog_sort_ascending" && $0.boolValue })

        try CloudSnapshotStore.restore(fixture, context: context, environment: environment)
        preferences.reload()
        #expect(preferences.settings == ConstantTableSettings())
    }

    private func makeContainer() throws -> ModelContainer {
        let schema = Schema([
            Song.self, Sheet.self, Score.self, PlayRecord.self, UserProfile.self, SongCollection.self,
            SongCollectionItem.self, SyncConfig.self
        ])
        return try ModelContainer(for: schema, configurations: ModelConfiguration(isStoredInMemoryOnly: true))
    }
}
