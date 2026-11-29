import Foundation
import Observation

/// The page's settings are loaded synchronously, so its initial values cannot overwrite a saved selection.
@MainActor
@Observable
final class ConstantTablePreferences {
    static let settingsKey = "constantTable.settings"

    private let defaults: UserDefaults
    private var storedSettings: ConstantTableSettings

    var settings: ConstantTableSettings {
        get { storedSettings }
        set {
            let normalized = newValue.normalized()
            guard storedSettings != normalized else { return }
            storedSettings = normalized
            guard let data = try? JSONEncoder().encode(normalized) else { return }
            defaults.set(data, forKey: Self.settingsKey)
        }
    }

    init(defaults: UserDefaults = .app) {
        self.defaults = defaults
        storedSettings = Self.readSettings(from: defaults)
    }

    /// Called by the page after a replacement restore, including backups predating this setting.
    func reload() {
        storedSettings = Self.readSettings(from: defaults)
    }

    private static func readSettings(from defaults: UserDefaults) -> ConstantTableSettings {
        guard let data = defaults.data(forKey: settingsKey),
              let saved = try? JSONDecoder().decode(ConstantTableSettings.self, from: data) else {
            return ConstantTableSettings()
        }
        return saved.normalized()
    }
}
