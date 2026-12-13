import Foundation

extension UserDefaults {
    static let app = UserDefaults.standard

    var maimaiVersionsData: Data? {
        get { data(forKey: UserDefaultsKeys.maimaiVersionsData) }
        set {
            if let newValue {
                set(newValue, forKey: UserDefaultsKeys.maimaiVersionsData)
            } else {
                removeObject(forKey: UserDefaultsKeys.maimaiVersionsData)
            }
        }
    }

    var maimaiVersionSequence: [String] {
        get { stringArray(forKey: UserDefaultsKeys.maimaiVersionSequence) ?? [] }
        set { set(newValue, forKey: UserDefaultsKeys.maimaiVersionSequence) }
    }

    var maimaiCategorySequence: [String] {
        get { stringArray(forKey: UserDefaultsKeys.maimaiCategorySequence) ?? [] }
        set { set(newValue, forKey: UserDefaultsKeys.maimaiCategorySequence) }
    }

    var maimaiChartStatsData: Data? {
        get { data(forKey: UserDefaultsKeys.maimaiChartStatsData) }
        set {
            if let newValue {
                set(newValue, forKey: UserDefaultsKeys.maimaiChartStatsData)
            } else {
                removeObject(forKey: UserDefaultsKeys.maimaiChartStatsData)
            }
        }
    }

    var didPerformInitialSync: Bool {
        get { bool(forKey: UserDefaultsKeys.didPerformInitialSync) }
        set { set(newValue, forKey: UserDefaultsKeys.didPerformInitialSync) }
    }

    var hideDeletedSongs: Bool {
        get { bool(forKey: UserDefaultsKeys.hideDeletedSongs) }
        set { set(newValue, forKey: UserDefaultsKeys.hideDeletedSongs) }
    }

    var showOnlyPlayableSongs: Bool {
        get { bool(forKey: UserDefaultsKeys.showOnlyPlayableSongs) }
        set { set(newValue, forKey: UserDefaultsKeys.showOnlyPlayableSongs) }
    }

    var didFixOrphanedScoresMigration: Bool {
        get { bool(forKey: UserDefaultsKeys.didFixOrphanedScoresMigration) }
        set { set(newValue, forKey: UserDefaultsKeys.didFixOrphanedScoresMigration) }
    }

    var didForceRegionSyncMigration: Bool {
        get { bool(forKey: UserDefaultsKeys.didForceRegionSyncMigration) }
        set { set(newValue, forKey: UserDefaultsKeys.didForceRegionSyncMigration) }
    }

    var didImportVersionConstants: Bool {
        get { bool(forKey: UserDefaultsKeys.didImportVersionConstants) }
        set { set(newValue, forKey: UserDefaultsKeys.didImportVersionConstants) }
    }

    var didShowOnboarding: Bool {
        get { bool(forKey: UserDefaultsKeys.didShowOnboarding) }
        set { set(newValue, forKey: UserDefaultsKeys.didShowOnboarding) }
    }

    var communityAliasApprovedSyncAt: Date? {
        get { object(forKey: UserDefaultsKeys.communityAliasApprovedSyncAt) as? Date }
        set {
            if let newValue {
                set(newValue, forKey: UserDefaultsKeys.communityAliasApprovedSyncAt)
            } else {
                removeObject(forKey: UserDefaultsKeys.communityAliasApprovedSyncAt)
            }
        }
    }

    var communityAliasLastPollAt: Date? {
        get { object(forKey: UserDefaultsKeys.communityAliasLastPollAt) as? Date }
        set {
            if let newValue {
                set(newValue, forKey: UserDefaultsKeys.communityAliasLastPollAt)
            } else {
                removeObject(forKey: UserDefaultsKeys.communityAliasLastPollAt)
            }
        }
    }

    var staticBundleMd5: String? {
        get { string(forKey: UserDefaultsKeys.staticBundleMd5) }
        set {
            if let newValue {
                set(newValue, forKey: UserDefaultsKeys.staticBundleMd5)
            } else {
                removeObject(forKey: UserDefaultsKeys.staticBundleMd5)
            }
        }
    }

    var staticBundleSchemaVersion: Int {
        get { integer(forKey: UserDefaultsKeys.staticBundleSchemaVersion) }
        set { set(newValue, forKey: UserDefaultsKeys.staticBundleSchemaVersion) }
    }
}
