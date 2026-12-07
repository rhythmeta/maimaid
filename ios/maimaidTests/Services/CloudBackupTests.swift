import Foundation
import SwiftData
import Testing

@testable import maimaid

struct CloudBackupCodecTests {
  @Test func decodesAndroidWireFixtureAndRoundTrips() throws {
    let value = try CloudBackupCodec.decode(BackupFixture.compressed)
    #expect(value.profiles.first?.name == "Test 玩家")
    #expect(value.scores.first?.chartKey == "4:Test|dx|master")
    #expect(value.scores.first?.achievement == 100.1234)
    #expect(try CloudBackupCodec.decode(CloudBackupCodec.encode(value)) == value)
  }
  @Test func roundTripsCabinetPlayCount() throws {
    var value = try CloudBackupCodec.decode(BackupFixture.compressed)
    value.scores[0].playCount = 42
    let decoded = try CloudBackupCodec.decode(CloudBackupCodec.encode(value))
    #expect(decoded.scores[0].playCount == 42)
  }

  @Test func rejectsTruncationWrongGameAndDanglingProfile() throws {
    #expect(throws: (any Error).self) {
      try CloudBackupCodec.decode(BackupFixture.compressed.dropLast(5))
    }
    var value = try CloudBackupCodec.decode(BackupFixture.compressed)
    value.game = "chunithmd"
    #expect(throws: (any Error).self) { try CloudBackupCodec.validate(value) }
    value.game = "maimaid"
    value.scores[0].profileID = UUID().uuidString
    #expect(throws: (any Error).self) { try CloudBackupCodec.validate(value) }
  }
}

@MainActor
struct CloudSnapshotStoreTests {
  @Test func replacementPreservesCatalogAndReplacesPersonalRowsWithSameIDs() throws {
    let id = UUID().uuidString
    let directory = URL.temporaryDirectory.appending(path: id)
    let defaults = try #require(UserDefaults(suiteName: id))
    defer {
      defaults.removePersistentDomain(forName: id)
      try? FileManager.default.removeItem(at: directory)
    }
    let environment = CloudSnapshotStore.Environment(
      directory: directory, defaults: defaults, notifyChanges: false)
    let container = try makeContainer()
    let context = container.mainContext
    let song = Song(
      songIdentifier: "Test", category: "test", title: "Test", artist: "Test", imageName: "",
      sortOrder: 0, isNew: false, isLocked: false)
    let sheet = Sheet(songIdentifier: "Test", type: "dx", difficulty: "master", level: "14")
    song.sheets = [sheet]
    context.insert(song)
    let fixture = try CloudBackupCodec.decode(BackupFixture.compressed)
    let profileID = try #require(UUID(uuidString: fixture.profiles[0].id))
    context.insert(UserProfile(id: profileID, name: "Before", server: "jp", isActive: true))
    context.insert(
      Score(
        sheetId: "Test_dx_master", rate: 80, rank: "a", playCount: 12, userProfileId: profileID))
    context.insert(SongCollection(name: "Old collection"))
    context.insert(SyncConfig(isAutoUploadEnabled: true))
    try context.save()
    defaults.set(false, forKey: "songs.sortAscending")
    try CloudSnapshotStore.restore(fixture, context: context, environment: environment)
    let restored = try CloudSnapshotStore.export(context: context, environment: environment)
    #expect(restored.settings.first { $0.key == "ios.maimaid.autoUpload" }?.boolValue == false)
    #expect(restored.profiles.count == 1)
    #expect(restored.profiles[0].name == "Test 玩家")
    #expect(restored.scores.count == 1)
    #expect(restored.scores[0].achievement == 100.1234)
    #expect(restored.collections.isEmpty)
    #expect(
      restored.settings.contains {
        $0.key == "ios.maimaid.songs.sortAscending" && $0.kind == "bytes"
      })
    #expect(try context.fetchCount(FetchDescriptor<Song>()) == 1)
    #expect(try context.fetchCount(FetchDescriptor<Sheet>()) == 1)
    #expect(defaults.bool(forKey: "songs.sortAscending"))
    #expect(FileManager.default.fileExists(atPath: environment.journalURL.path) == false)
    // Simulate process death after a partial replacement: the durable journal must win.
    try Data([1]).write(to: environment.journalURL)
    try CloudSnapshotStore.recover(context: context, environment: environment)
    let recovered = try CloudSnapshotStore.export(context: context, environment: environment)
    #expect(recovered.settings.first { $0.key == "ios.maimaid.autoUpload" }?.boolValue == true)
    #expect(recovered.profiles[0].name == "Before")
    #expect(recovered.scores[0].achievement == 80)
    #expect(recovered.scores[0].playCount == 12)
    #expect(recovered.collections.count == 1)
    #expect(defaults.bool(forKey: "songs.sortAscending") == false)
    #expect(FileManager.default.fileExists(atPath: environment.journalURL.path) == false)
  }
  @Test func importsAndroidViewSettingsAndExportsTheCurrentValues() throws {
    let name = UUID().uuidString
    let defaults = try #require(UserDefaults(suiteName: name))
    let directory = URL.temporaryDirectory.appending(path: name)
    defer {
      defaults.removePersistentDomain(forName: name)
      try? FileManager.default.removeItem(at: directory)
    }
    let environment = CloudSnapshotStore.Environment(directory: directory, defaults: defaults, notifyChanges: false)
    let container = try makeContainer()
    let context = container.mainContext
    context.insert(UserProfile(name: "Before", server: "jp", isActive: true))
    let bestPreferences = BestTablePreferences(defaults: defaults)
    let constantPreferences = ConstantTablePreferences(defaults: defaults)
    var snapshot = try CloudSnapshotStore.export(context: context, environment: environment)
    snapshot.settings = androidViewSettings()
    let decoded = try CloudBackupCodec.decode(CloudBackupCodec.encode(snapshot))
    try CloudSnapshotStore.restore(decoded, context: context, environment: environment)
    try expectAndroidViewSettings(in: defaults, best: bestPreferences, constantTable: constantPreferences)

    defaults.removeObject(forKey: AppStorageKeys.songsSortOption)
    let exported = try CloudSnapshotStore.export(context: context, environment: environment)
    let foreignKeys = exported.settings.filter { $0.key.hasPrefix("android.maimaid.") }.map(\.key)
    #expect(foreignKeys == ["android.maimaid.enable_blur"])
    #expect(exported.settings.contains { $0.key == "ios.maimaid.best50.filters" })
    #expect(exported.settings.contains { $0.key == "ios.maimaid.best50.theoretical" })
    try CloudSnapshotStore.restore(exported, context: context, environment: environment)
    #expect(defaults.object(forKey: AppStorageKeys.songsSortOption) == nil)
  }

  private func androidViewSettings() -> [RHYSetting] {
    let scoreFilter = """
      {"selectedDifficulties":["master"],"selectedVersions":["BUDDiES"],"selectedCategories":["POPS＆アニメ"],
      "selectedTypes":["dx"],"minLevel":13.5,"maxLevel":14.2,"selectedRanks":["SSS+"],
      "selectedDxStars":[0,5],"selectedFc":["AP+"],"selectedFs":["FDX+"]}
      """
    let bestFilter = """
      {"selectedDifficulties":["expert"],"selectedCategories":["maimai"],"selectedTypes":["std"],
      "minLevel":11.5,"maxLevel":12.5,"selectedRanks":["SS"],
      "selectedDxStars":[3],"selectedFc":["FC+"],"selectedFs":["FS+"]}
      """
    let strings = [
      "catalog_sort_option": "VersionAndDate", "collections_sort_option": "Difficulty",
      "score_query_display_mode": "List", "score_query_sort_mode": "Achievement",
      "score_query_filter_settings": scoreFilter,
      "best50_constant_mode": "Fitted", "best50_filter_settings": bestFilter,
      "constant_table_settings": #"{"minLevel":13.5,"maxLevel":14.2,"selectedCategories":["maimai"],"utageOnly":true}"#
    ]
    let booleans = [
      "catalog_sort_ascending": false, "catalog_hide_unavailable_songs": true, "catalog_show_playable_songs_only": true,
      "collections_sort_ascending": false, "score_query_sort_ascending": true, "best50_theoretical": true,
      "enable_blur": true
    ]
    let integers: [String: Int64] = [
      "catalog_grid_columns": 3, "collections_grid_columns": 3,
      "score_query_grid_columns": 3, "score_query_summary_tab": 3
    ]
    return strings.map { key, value in
      var setting = androidSetting(key, kind: "string")
      setting.stringValue = value
      return setting
    } + booleans.map { key, value in
      var setting = androidSetting(key, kind: "bool")
      setting.boolValue = value
      return setting
    } + integers.map { key, value in
      var setting = androidSetting(key, kind: "int")
      setting.integerValue = value
      return setting
    }
  }

  private func expectAndroidViewSettings(
    in defaults: UserDefaults, best bestPreferences: BestTablePreferences, constantTable: ConstantTablePreferences
  ) throws {
    #expect(defaults.string(forKey: AppStorageKeys.songsSortOption) == SortOption.versionAndDate.rawValue)
    #expect(defaults.object(forKey: AppStorageKeys.songsSortAscending) as? Bool == false)
    #expect(defaults.bool(forKey: UserDefaultsKeys.hideDeletedSongs))
    #expect(defaults.bool(forKey: UserDefaultsKeys.showOnlyPlayableSongs))
    #expect(defaults.string(forKey: AppStorageKeys.collectionsSortOption) == SortOption.difficulty.rawValue)
    #expect(defaults.object(forKey: AppStorageKeys.collectionsSortAscending) as? Bool == false)
    #expect(defaults.string(forKey: AppStorageKeys.scoreQueryDisplayMode) == "list")
    #expect(defaults.string(forKey: AppStorageKeys.scoreQuerySortMode) == "achievement")
    #expect(defaults.bool(forKey: AppStorageKeys.scoreQuerySortAscending))
    #expect(defaults.integer(forKey: AppStorageKeys.songsGridColumns) == 3)
    #expect(defaults.integer(forKey: AppStorageKeys.collectionsGridColumns) == 3)
    #expect(defaults.integer(forKey: AppStorageKeys.scoreQueryGridColumns) == 3)
    #expect(defaults.integer(forKey: AppStorageKeys.scoreQuerySummaryTab) == 3)
    #expect(defaults.string(forKey: AppStorageKeys.best50ConstantMode) == Best50ConstantMode.fitted.rawValue)
    let filterData = try #require(defaults.data(forKey: ScoreQueryPreferences.filtersKey))
    let filters = try JSONDecoder().decode(ScoreQueryFilterSettings.self, from: filterData)
    #expect(filters == ScoreQueryFilterSettings(
      selectedDifficulties: ["master"], selectedVersions: ["BUDDiES"], selectedCategories: ["POPS＆アニメ"],
      selectedTypes: ["dx"], minLevel: 13.5, maxLevel: 14.2, selectedRanks: ["SSS+"],
      selectedDXStars: [0, 5], selectedFC: ["AP+"], selectedFS: ["FDX+"]))
    bestPreferences.reload()
    constantTable.reload()
    #expect(bestPreferences.theoretical)
    #expect(bestPreferences.filters == BestTableFilterSettings(
      selectedDifficulties: ["expert"], minLevel: 11.5, maxLevel: 12.5, selectedCategories: ["maimai"],
      selectedTypes: ["std"], selectedRanks: ["SS"], selectedDXStars: [3], selectedFC: ["FC+"], selectedFS: ["FS+"]))
    #expect(constantTable.settings == ConstantTableSettings(
      minLevel: 13.5, maxLevel: 14.2, selectedCategories: ["maimai"], utageOnly: true))
  }

  private func androidSetting(_ key: String, kind: String) -> RHYSetting {
    var setting = RHYSetting()
    setting.key = "android.maimaid.\(key)"
    setting.kind = kind
    return setting
  }

  private func makeContainer() throws -> ModelContainer {
    let schema = Schema([
      Song.self, Sheet.self, Score.self, PlayRecord.self, UserProfile.self, SongCollection.self,
      SongCollectionItem.self, SyncConfig.self
    ])
    return try ModelContainer(
      for: schema, configurations: ModelConfiguration(isStoredInMemoryOnly: true))
  }
}
