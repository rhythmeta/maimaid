import Foundation
import SwiftData

enum GameServer: String, CaseIterable, Identifiable, Codable, Sendable {
    case jp
    case intl
    case cn

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .jp:   return String(localized: "server.jp")
        case .intl: return String(localized: "server.intl")
        case .cn:   return String(localized: "server.cn")
        }
    }
}

@MainActor
class ServerVersionService {
    static let shared = ServerVersionService()

    private init() {}

    func cutoffDate(for server: GameServer) -> String {
        let months: Int
        switch server {
        case .jp: return "9999-12-31"
        case .cn: months = -15
        case .intl: months = -4
        }
        let now = Date.now
        let date = Calendar.current.date(byAdding: .month, value: months, to: now) ?? now
        let style = Date.ISO8601FormatStyle(timeZone: .current).year().month().day().dateSeparator(.dash)
        return date.formatted(style)
    }

    func latestVersion(for server: GameServer, songs: [Song]) -> String {
        let sequence = UserDefaults.app.maimaiVersionSequence
        let snapshots = songs.map(ServerVersionSongSnapshot.from)
        return ServerVersionCalculator.latestVersion(
            for: server.rawValue,
            songs: snapshots,
            sequence: sequence,
            cutoff: cutoffDate(for: server),
            versionReleaseDates: ServerVersionCalculator.releaseDates(from: UserDefaults.app.maimaiVersionsData),
            fallback: ThemeUtils.latestVersion
        )
    }

    /// Returns the active user profile, or nil if none exists
    func activeProfile(context: ModelContext) -> UserProfile? {
        let descriptor = FetchDescriptor<UserProfile>(predicate: #Predicate { $0.isActive == true })
        return try? context.fetch(descriptor).first
    }
}
