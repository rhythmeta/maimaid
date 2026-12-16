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

    func cutoffDate(for server: GameServer, now: Date = .now) -> String {
        let offset: DateComponents
        switch server {
        case .jp: return "9999-12-31"
        // CiRCLE launched on 2025-09-18 in Japan and 2026-12-16 in China.
        case .cn: offset = DateComponents(day: -454)
        case .intl: offset = DateComponents(month: -4)
        }
        let date = Calendar.current.date(byAdding: offset, to: now) ?? now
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
