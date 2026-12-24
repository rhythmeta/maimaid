import Foundation

nonisolated struct Collectible: Codable, Hashable, Sendable {
    let kind: CollectibleKind
    let id: Int
    let name: String
    var rare: CollectibleRarity?
    var image: String?
    var condition: String?
    var genre: String?
    var description: String?
    var translations: [String: CollectibleTranslation]?
    var songs: [CollectibleSong]?

    var key: String { "\(kind.rawValue)/\(id)" }

    var displayName: String {
        // A title's catalog name is shown verbatim, including a name made
        // only of a full-width space. Other blank-named kinds keep a label.
        if kind == .title || !name.allSatisfy(\.isWhitespace) { return name }
        return String(localized: "collectible_unnamed")
    }

    func translation(for locale: Locale) -> CollectibleTranslation? {
        switch locale.language.languageCode?.identifier {
        case "ja": return nil
        case "zh": return translations?[locale.language.script?.identifier == "Hant" ? "zh-Hant" : "zh-Hans"]
        default: return translations?["en"]
        }
    }

    func descriptionText(_ translation: CollectibleTranslation? = nil) -> String {
        var sources = Set<String>()
        var lines = [String]()
        for (source, translated) in [(description, translation?.description), (genre, translation?.genre)] {
            guard let source, !source.allSatisfy(\.isWhitespace), source != "ALL", source != condition,
                  sources.insert(source).inserted else { continue }
            let line = translated.flatMap { $0.allSatisfy(\.isWhitespace) ? nil : $0 } ?? source
            if !lines.contains(line) { lines.append(line) }
        }
        return lines.joined(separator: "\n")
    }

    var relatedSongs: [CollectibleSong] {
        if let songs, !songs.isEmpty { return songs }
        guard let condition, condition.contains("[") else { return [] }
        // Slashes may be part of the song title. Only chart markers end a track.
        var start = condition.startIndex
        var results = [CollectibleSong]()
        for marker in condition.matches(of: /\[(でらっくす|スタンダード)\](?:\/|$)/) {
            let title = condition[start..<marker.range.lowerBound].trimmingCharacters(in: .whitespacesAndNewlines)
            start = marker.range.upperBound
            let song = CollectibleSong(title: title, chartType: marker.1 == "でらっくす" ? "dx" : "std")
            if !title.isEmpty, !results.contains(song) { results.append(song) }
        }
        return results
    }

    func relatedCharacters(in items: [Collectible]) -> [Collectible] {
        guard kind == .title, let condition else { return [] }
        return items.filter { item in
            guard !item.name.isEmpty else { return false }
            switch item.kind {
            case .partner: return condition.contains(item.name)
            case .chara:
                guard condition.contains("覚醒"), condition.contains(item.name) else { return false }
                let pattern = NSRegularExpression.escapedPattern(for: item.name) + #"(?:のキャラクター)?を\d+回覚醒"#
                return condition.range(of: pattern, options: .regularExpression) != nil
            default: return false
            }
        }
    }
}
