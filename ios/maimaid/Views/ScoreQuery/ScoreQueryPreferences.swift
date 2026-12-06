import Foundation
import Observation

/// 成绩查询页的持久化选项：筛选设置随备份一起走（键在 `CloudSnapshotStore.settingKeys` 里）。
@MainActor
@Observable
final class ScoreQueryPreferences {
    static let filtersKey = AppStorageKeys.scoreQueryFilterSettings

    var filters: ScoreQueryFilterSettings {
        didSet {
            guard filters != oldValue else { return }
            save()
        }
    }

    init() {
        filters = Self.load()
    }

    /// 备份恢复后重新读一次本地值。
    func reload() {
        filters = Self.load()
    }

    private func save() {
        guard let data = try? JSONEncoder().encode(filters) else { return }
        UserDefaults.app.set(data, forKey: Self.filtersKey)
    }

    private static func load() -> ScoreQueryFilterSettings {
        guard let data = UserDefaults.app.data(forKey: filtersKey),
              let decoded = try? JSONDecoder().decode(ScoreQueryFilterSettings.self, from: data)
        else {
            return ScoreQueryFilterSettings()
        }
        return decoded
    }
}
