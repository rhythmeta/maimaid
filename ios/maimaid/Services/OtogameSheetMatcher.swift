import Foundation

@MainActor
struct OtogameSheetMatcher {
    private let sheetsByTitle: [String: [Sheet]]

    init(songs: [Song], sheets: [Sheet]) {
        let songsByIdentifier = Dictionary(
            songs.map { ($0.songIdentifier, $0) }, uniquingKeysWith: { first, _ in first }
        )
        var normalizedTitles: [String: String] = [:]
        var index: [String: [Sheet]] = [:]
        for sheet in sheets where sheet.regionJp {
            guard let title = sheet.song?.title ?? songsByIdentifier[sheet.songIdentifier]?.title else { continue }
            let key = normalizedTitles[title] ?? Self.normalizeTitle(title)
            normalizedTitles[title] = key
            // Keep collisions until chart type, difficulty and Utage kanji disambiguate them.
            index[key, default: []].append(sheet)
        }
        sheetsByTitle = index
    }

    func match(_ playlog: OtogamePlaylog) -> Sheet? {
        match(
            music: playlog.music,
            difficultyCode: OtogameImportPolicy.difficultyCode(for: playlog),
            expectedType: OtogameImportPolicy.chartType(for: playlog)
        )
    }

    func match(_ entry: OtogameRatingEntry) -> Sheet? {
        match(
            music: entry.music,
            difficultyCode: entry.levelInfo.difficulty,
            expectedType: entry.music.isDeluxe ? "dx" : "standard"
        )
    }

    private func match(music: OtogameMusic, difficultyCode: Int, expectedType: String) -> Sheet? {
        guard let difficulty = OtogameImportPolicy.difficulty(for: difficultyCode) else { return nil }
        let title = Self.normalizeTitle(music.name)
        guard !title.isEmpty, let candidates = sheetsByTitle[title] else { return nil }

        var result: Sheet?
        for sheet in candidates {
            guard chartType(sheet.type) == expectedType,
                  difficultyMatches(sheet, expected: difficulty, utageKanji: music.utageKanjiName) else { continue }
            guard result == nil else { return nil }
            result = sheet
        }
        return result
    }

    private func chartType(_ value: String) -> String {
        switch value.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
        case "std", "standard": "standard"
        case "utage": "utage"
        default: value.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        }
    }

    private func difficultyMatches(_ sheet: Sheet, expected: String, utageKanji: String?) -> Bool {
        if expected != "utage" {
            return sheet.difficulty.localizedCaseInsensitiveCompare(expected) == .orderedSame
        }
        let expectedKanji = normalizeUtageKanji(utageKanji ?? "")
        return expectedKanji.isEmpty || normalizeUtageKanji(sheet.difficulty) == expectedKanji
    }

    private static func normalizeTitle(_ value: String) -> String {
        let compatible = value.precomposedStringWithCompatibilityMapping
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let withoutPrefix = removingUtagePrefix(from: compatible)
        return withoutPrefix.lowercased().unicodeScalars.reduce(into: "") { result, scalar in
            if scalar.properties.isAlphabetic || scalar.properties.numericType != nil {
                result.unicodeScalars.append(scalar)
            }
        }
    }

    private func normalizeUtageKanji(_ value: String) -> String {
        value.precomposedStringWithCompatibilityMapping.unicodeScalars.reduce(into: "") { result, scalar in
            if scalar.properties.isAlphabetic || scalar.properties.numericType != nil {
                result.unicodeScalars.append(scalar)
            }
        }
    }

    private static func removingUtagePrefix(from value: String) -> String {
        guard let first = value.first else {
            return value
        }
        let closingCharacter: Character? = switch first {
        case "[": "]"
        case "【": "】"
        case "［": "］"
        default: nil
        }
        guard let closingCharacter,
              let closingIndex = value.firstIndex(of: closingCharacter) else {
            return value
        }
        return String(value[value.index(after: closingIndex)...])
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
