import Foundation

/// Values written by Android's DataStore that have a matching iOS preference.
@MainActor
extension CloudSnapshotStore {
  private struct AndroidPreference {
    let iosKey: String
    let kind: String
    var enumValues: [String: String]?
  }

  private static let catalogSortValues = [
    "DefaultOrder": SortOption.defaultOrder.rawValue,
    "VersionAndDate": SortOption.versionAndDate.rawValue,
    "Difficulty": SortOption.difficulty.rawValue
  ]

  private static let androidPreferences: [String: AndroidPreference] = [
    "catalog_sort_option": .init(iosKey: AppStorageKeys.songsSortOption, kind: "string", enumValues: catalogSortValues),
    "catalog_sort_ascending": .init(iosKey: AppStorageKeys.songsSortAscending, kind: "bool"),
    "catalog_grid_columns": .init(iosKey: AppStorageKeys.songsGridColumns, kind: "int"),
    "catalog_hide_unavailable_songs": .init(iosKey: UserDefaultsKeys.hideDeletedSongs, kind: "bool"),
    "catalog_show_playable_songs_only": .init(iosKey: UserDefaultsKeys.showOnlyPlayableSongs, kind: "bool"),
    "collections_sort_option": .init(
      iosKey: AppStorageKeys.collectionsSortOption, kind: "string", enumValues: catalogSortValues),
    "collections_sort_ascending": .init(iosKey: AppStorageKeys.collectionsSortAscending, kind: "bool"),
    "collections_grid_columns": .init(iosKey: AppStorageKeys.collectionsGridColumns, kind: "int"),
    "score_query_display_mode": .init(iosKey: AppStorageKeys.scoreQueryDisplayMode, kind: "string", enumValues: [
      "Grid": "grid", "List": "list"
    ]),
    "score_query_grid_columns": .init(iosKey: AppStorageKeys.scoreQueryGridColumns, kind: "int"),
    "score_query_sort_mode": .init(iosKey: AppStorageKeys.scoreQuerySortMode, kind: "string", enumValues: [
      "Rating": "rating", "Achievement": "achievement", "Level": "level"
    ]),
    "score_query_sort_ascending": .init(iosKey: AppStorageKeys.scoreQuerySortAscending, kind: "bool"),
    "score_query_filter_settings": .init(iosKey: ScoreQueryPreferences.filtersKey, kind: "string"),
    "score_query_summary_tab": .init(iosKey: AppStorageKeys.scoreQuerySummaryTab, kind: "int"),
    "best50_constant_mode": .init(iosKey: AppStorageKeys.best50ConstantMode, kind: "string", enumValues: [
      "Server": Best50ConstantMode.server.rawValue, "Fitted": Best50ConstantMode.fitted.rawValue,
      "Version": Best50ConstantMode.version.rawValue
    ]),
    "best50_filter_settings": .init(iosKey: BestTablePreferences.filtersKey, kind: "string"),
    "best50_theoretical": .init(iosKey: BestTablePreferences.theoreticalKey, kind: "bool"),
    "constant_table_settings": .init(iosKey: ConstantTablePreferences.settingsKey, kind: "string"),
    "plate_progress_group": .init(iosKey: AppStorageKeys.plateProgressGroup, kind: "string"),
    "plate_progress_difficulty": .init(iosKey: AppStorageKeys.plateProgressDifficulty, kind: "string"),
    "plate_progress_type": .init(iosKey: AppStorageKeys.plateProgressType, kind: "string", enumValues: [
      "Kiwami": PlateType.kiwami.rawValue, "Sho": PlateType.sho.rawValue,
      "Shin": PlateType.shin.rawValue, "Maimai": PlateType.maimai.rawValue
    ]),
    "plate_progress_sort_by_progress": .init(iosKey: AppStorageKeys.plateProgressSortByProgress, kind: "bool"),
    "plate_progress_remaining_only": .init(iosKey: AppStorageKeys.plateProgressRemainingOnly, kind: "bool")
  ]

  private static func androidPreference(for key: String) -> AndroidPreference? {
    let prefix = "android.maimaid."
    guard key.hasPrefix(prefix) else { return nil }
    return androidPreferences[String(key.dropFirst(prefix.count))]
  }

  static func isPortableAndroidSetting(_ setting: RHYSetting) -> Bool {
    androidPreference(for: setting.key) != nil
  }

  static func importAndroidSettings(_ items: [RHYSetting], into settings: inout [String: Any]) {
    // Older exports can include a copy carried over from the other platform.
    for item in items {
      guard let preference = androidPreference(for: item.key), settings[preference.iosKey] == nil else { continue }
      guard item.kind == preference.kind else { continue }
      let value: Any?
      switch item.kind {
      case "bool": value = item.boolValue
      case "int": value = Int(exactly: item.integerValue)
      default:
        if let enumValues = preference.enumValues {
          value = enumValues[item.stringValue]
        } else if [AppStorageKeys.plateProgressGroup, AppStorageKeys.plateProgressDifficulty]
          .contains(preference.iosKey) {
          value = item.stringValue
        } else {
          value = try? androidFilterData(item.stringValue, forKey: preference.iosKey)
        }
      }
      settings[preference.iosKey] = value
    }
  }

  private static func androidFilterData(_ json: String, forKey key: String) throws -> Data {
    let data = Data(json.utf8)
    let decoder = JSONDecoder()
    if key == ConstantTablePreferences.settingsKey {
      _ = try decoder.decode(ConstantTableSettings.self, from: data)
      return data
    }
    guard var fields = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
      throw CloudBackupError.invalid("Invalid filter setting.")
    }
    let filterKeys = [
      ("selectedDxStars", "selectedDXStars"), ("selectedFc", "selectedFC"), ("selectedFs", "selectedFS")
    ]
    for (android, ios) in filterKeys {
      if let value = fields.removeValue(forKey: android) { fields[ios] = value }
    }
    let translated = try JSONSerialization.data(withJSONObject: fields)
    if key == ScoreQueryPreferences.filtersKey {
      _ = try decoder.decode(ScoreQueryFilterSettings.self, from: translated)
    } else {
      _ = try decoder.decode(BestTableFilterSettings.self, from: translated)
    }
    return translated
  }
}
