import Foundation
import Observation

/// Persisted Best 50 page options: the theoretical-mode switch and the quick filters.
@MainActor
@Observable
final class BestTablePreferences {
    static let theoreticalKey = "best50.theoretical"
    static let filtersKey = "best50.filters"

    private let defaults: UserDefaults
    private var isReloading = false

    var theoretical: Bool {
        didSet {
            guard !isReloading, theoretical != oldValue else { return }
            defaults.set(theoretical, forKey: Self.theoreticalKey)
        }
    }

    var filters: BestTableFilterSettings {
        didSet {
            guard !isReloading, filters != oldValue else { return }
            saveFilters()
        }
    }

    init(defaults: UserDefaults = .app) {
        self.defaults = defaults
        theoretical = defaults.bool(forKey: Self.theoreticalKey)
        filters = Self.readFilters(from: defaults)
    }

    func reload() {
        isReloading = true
        defer { isReloading = false }
        theoretical = defaults.bool(forKey: Self.theoreticalKey)
        filters = Self.readFilters(from: defaults)
    }

    private static func readFilters(from defaults: UserDefaults) -> BestTableFilterSettings {
        guard let data = defaults.data(forKey: filtersKey),
              let decoded = try? JSONDecoder().decode(BestTableFilterSettings.self, from: data) else {
            return BestTableFilterSettings()
        }
        return decoded
    }

    private func saveFilters() {
        guard let data = try? JSONEncoder().encode(filters) else { return }
        defaults.set(data, forKey: Self.filtersKey)
    }
}
