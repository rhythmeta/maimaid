import Foundation

nonisolated struct CollectibleQuery: Codable, Equatable, Sendable {
    enum Sort: String, Codable { case id, name }

    var kind: CollectibleKind = .title {
        didSet { if kind != .title { rarity = nil } }
    }
    var text = ""
    var rarity: CollectibleRarity?
    var sort: Sort = .id
    var ascending = false

    @concurrent
    func filter(_ items: [Collectible]) async -> [Collectible] {
        let term = normalize(text)
        let exact = Int(term)
        var matches = [(item: Collectible, name: String)]()
        for item in items where item.kind == kind {
            if Task.isCancelled { return [] }
            if kind == .title, let rarity, item.rare != rarity { continue }
            let name = sort == .name || !term.isEmpty ? normalize(item.name) : ""
            guard term.isEmpty || item.id == exact || String(item.id).localizedStandardContains(term)
                    || name.localizedStandardContains(term)
                    || matchesDetails(item, term: term) else { continue }
            matches.append((item, name))
        }
        matches.sort { lhs, rhs in
            if lhs.item.id == exact || rhs.item.id == exact {
                return lhs.item.id == exact && rhs.item.id != exact
            }
            if sort == .name, lhs.name != rhs.name {
                if lhs.name.isEmpty || rhs.name.isEmpty { return rhs.name.isEmpty }
                return ascending ? lhs.name < rhs.name : lhs.name > rhs.name
            }
            return ascending ? lhs.item.id < rhs.item.id : lhs.item.id > rhs.item.id
        }
        return matches.map(\.item)
    }

    private func matchesDetails(_ item: Collectible, term: String) -> Bool {
        func matches(_ value: String?) -> Bool {
            guard let value else { return false }
            return normalize(value).localizedStandardContains(term)
        }

        if matches(item.condition) || matches(item.descriptionText()) { return true }
        guard let translations = item.translations else { return false }
        return translations.values.contains { translation in
            matches(translation.name) || matches(translation.condition)
                || matches(translation.description) || matches(translation.genre)
        }
    }

    private func normalize(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines).precomposedStringWithCompatibilityMapping.lowercased()
    }
}
