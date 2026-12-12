import Foundation

enum PlateCollectibleMatcher {
    /// The catalog may include an arcade abbreviation in parentheses, e.g. "DX (熊)".
    static func platePrefix(for group: VersionPlateGroup) -> String {
        let prefix = group.platePrefix.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let match = prefix.firstMatch(of: /\(([^)]+)\)/) else { return prefix }
        let abbreviation = match.1.trimmingCharacters(in: .whitespacesAndNewlines)
        return abbreviation.isEmpty ? prefix : abbreviation
    }

    static func match(group: VersionPlateGroup, plate: PlateType, items: [Collectible]) -> Collectible? {
        // Arcade names are not localized: in particular, the catalog uses 極 rather than 极.
        let suffix = switch plate {
        case .kiwami: "極"
        case .sho: "将"
        case .shin: "神"
        case .maimai: "舞舞"
        }
        let name = platePrefix(for: group) + suffix
        return items.first { $0.kind == .plate && $0.name == name }
    }
}
