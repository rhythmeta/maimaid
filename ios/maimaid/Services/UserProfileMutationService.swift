import Foundation
import SwiftData

struct UserProfileFormValues: Sendable {
    let name: String
    let plate: String
    let server: GameServer
    let avatarData: Data?
    let avatarURL: String?
    var gameVersion: String?
}

enum UserProfileMutationError: LocalizedError {
    case profileNotFound
    case activeProfileCannotBeDeleted

    var errorDescription: String? {
        switch self {
        case .profileNotFound:
            String(localized: "userProfile.error.profileNotFound")
        case .activeProfileCannotBeDeleted:
            String(localized: "userProfile.error.activeDelete")
        }
    }
}

@MainActor
enum UserProfileMutationService {
    static func save(
        profileId: UUID?,
        values: UserProfileFormValues,
        context: ModelContext
    ) throws {
        let profiles = try context.fetch(
            FetchDescriptor<UserProfile>(sortBy: [SortDescriptor(\UserProfile.createdAt)])
        )
        let profile: UserProfile

        if let profileId {
            guard let existing = profiles.first(where: { $0.id == profileId }) else {
                throw UserProfileMutationError.profileNotFound
            }
            profile = existing
        } else {
            profile = UserProfile(isActive: profiles.isEmpty)
            context.insert(profile)
        }

        profile.name = values.name.trimmingCharacters(in: .whitespacesAndNewlines)
        // A collectible title can be an intentional full-width space. Preserve it on unrelated edits.
        if profile.plate != values.plate {
            profile.plate = values.plate.trimmingCharacters(in: .whitespacesAndNewlines).nilIfEmpty
        }
        profile.server = values.server.rawValue
        profile.gameVersion = values.gameVersion
        profile.avatarData = values.avatarData
        profile.avatarUrl = values.avatarURL

        enforceSingleActiveProfile(in: profiles + (profileId == nil ? [profile] : []))
        ensureSyncConfig(context: context)
        try context.save()

        ScoreService.shared.notifyActiveProfileChanged()
    }

    static func apply(_ item: Collectible, context: ModelContext) throws {
        guard item.kind == .title || item.kind == .icon else { return }
        guard let profile = ScoreService.shared.currentActiveProfile(context: context) else {
            throw UserProfileMutationError.profileNotFound
        }
        let previous = (profile.plate, profile.avatarData, profile.avatarUrl)
        if item.kind == .title {
            profile.plate = item.name
        } else {
            profile.avatarData = nil
            profile.avatarUrl = MaimaiIcon.avatarURL(for: item.id)
        }
        do {
            try context.save()
        } catch {
            (profile.plate, profile.avatarData, profile.avatarUrl) = previous
            throw error
        }
    }

    static func activate(profileId: UUID, context: ModelContext) throws {
        let profiles = try context.fetch(FetchDescriptor<UserProfile>())
        guard let target = profiles.first(where: { $0.id == profileId }) else {
            throw UserProfileMutationError.profileNotFound
        }
        guard !target.isActive || profiles.count(where: \UserProfile.isActive) != 1 else {
            return
        }

        let previousActiveIDs = Set(profiles.filter(\.isActive).map(\.id))
        for profile in profiles {
            profile.isActive = profile.id == profileId
        }
        let insertedConfig = ensureSyncConfig(context: context)
        do {
            try context.save()
        } catch {
            for profile in profiles {
                profile.isActive = previousActiveIDs.contains(profile.id)
            }
            if let insertedConfig { context.delete(insertedConfig) }
            throw error
        }
        ScoreService.shared.notifyActiveProfileChanged()
    }

    static func delete(profileId: UUID, context: ModelContext) throws {
        let descriptor = FetchDescriptor<UserProfile>(
            predicate: #Predicate<UserProfile> { $0.id == profileId }
        )
        guard let profile = try context.fetch(descriptor).first else {
            return
        }
        guard !profile.isActive else {
            throw UserProfileMutationError.activeProfileCannotBeDeleted
        }

        try removeLocalData(profileId: profileId, context: context)
        ensureSyncConfig(context: context)
        try context.save()
        ProfileCredentialStore.shared.clearCredentials(for: profileId)
        ScoreService.shared.notifyScoresChanged(for: profileId)
        ScoreService.shared.notifyActiveProfileChanged()
    }

    private static func enforceSingleActiveProfile(in profiles: [UserProfile]) {
        guard !profiles.isEmpty else { return }
        let selected = profiles.first(where: \UserProfile.isActive) ?? profiles[0]
        for profile in profiles {
            profile.isActive = profile.id == selected.id
        }
    }

    private static func removeLocalData(profileId: UUID, context: ModelContext) throws {
        let scores = try context.fetch(
            FetchDescriptor<Score>(predicate: #Predicate<Score> { $0.userProfileId == profileId })
        )
        let records = try context.fetch(
            FetchDescriptor<PlayRecord>(predicate: #Predicate<PlayRecord> { $0.userProfileId == profileId })
        )
        let profiles = try context.fetch(
            FetchDescriptor<UserProfile>(predicate: #Predicate<UserProfile> { $0.id == profileId })
        )

        for score in scores {
            context.delete(score)
        }
        for record in records {
            context.delete(record)
        }
        for profile in profiles {
            context.delete(profile)
        }
    }

    @discardableResult
    private static func ensureSyncConfig(context: ModelContext) -> SyncConfig? {
        guard (try? context.fetch(FetchDescriptor<SyncConfig>()).first) == nil else { return nil }
        let config = SyncConfig()
        context.insert(config)
        return config
    }
}

private extension String {
    var nilIfEmpty: String? {
        isEmpty ? nil : self
    }
}
