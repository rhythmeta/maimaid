import Foundation

enum BackendSyncShared {
    nonisolated static func canonicalScoreSheetId(for sheet: Sheet) -> String {
        "\(sheet.songIdentifier)_\(sheet.type)_\(sheet.difficulty)"
    }

    nonisolated static func canonicalRecordSheetId(for sheet: Sheet) -> String {
        "\(sheet.songIdentifier)-\(sheet.type)-\(sheet.difficulty)"
    }

    nonisolated static func buildSheetMap(for sheets: [Sheet], separators: [String]) -> [String: Sheet] {
        var map: [String: Sheet] = [:]
        for sheet in sheets {
            let chartType = canonicalChartType(sheet.type)
            let difficulty = canonicalDifficulty(sheet.difficulty)
            guard !chartType.isEmpty, !difficulty.isEmpty else {
                continue
            }
            for identifier in songIdentifiers(for: sheet) {
                for separator in separators {
                    map[
                        sheetKey(
                            identifier: identifier,
                            separator: separator,
                            chartType: chartType,
                            difficulty: difficulty
                        )] =
                        sheet
                }
            }
        }
        return map
    }

    nonisolated static func resolveSheet(for existingSheetId: String, sheetMap: [String: Sheet]) -> Sheet? {
        let key = existingSheetId.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if let sheet = sheetMap[key] {
            return sheet
        }
        let swapped = key.contains("_")
            ? key.replacing("_", with: "-")
            : key.replacing("-", with: "_")
        return sheetMap[swapped]
    }

    nonisolated private static func songIdentifiers(for sheet: Sheet) -> Set<String> {
        var ids: Set<String> = []
        if let normalized = normalizeIdentifier(sheet.songIdentifier), !normalized.isEmpty {
            ids.insert(normalized)
        }
        if sheet.songId > 0 {
            ids.insert(String(sheet.songId))
        }
        if let song = sheet.song {
            if let normalized = normalizeIdentifier(song.songIdentifier), !normalized.isEmpty {
                ids.insert(normalized)
            }
            if song.songId > 0 {
                ids.insert(String(song.songId))
            }
        }
        return ids
    }

    nonisolated private static func normalizeIdentifier(_ value: String) -> String? {
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            return nil
        }
        return trimmed.lowercased()
    }

    nonisolated private static func canonicalChartType(_ value: String) -> String {
        let normalized = value.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if normalized == "standard" || normalized == "std" || normalized == "sd" {
            return "std"
        }
        if normalized == "dx" {
            return "dx"
        }
        if normalized == "utage" {
            return "utage"
        }
        return normalized
    }

    nonisolated private static func canonicalDifficulty(_ value: String) -> String {
        let lowered = value.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let normalized = lowered
            .replacing(" ", with: "")
            .replacing("_", with: "")
            .replacing(":", with: "")
        if normalized == "remaster" {
            return "remaster"
        }
        return normalized
    }

    nonisolated private static func sheetKey(
        identifier: String,
        separator: String,
        chartType: String,
        difficulty: String
    ) -> String {
        "\(identifier)\(separator)\(chartType)\(separator)\(difficulty)".lowercased()
    }
}
