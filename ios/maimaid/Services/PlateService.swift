import Foundation
import SwiftData

enum PlateType: String, CaseIterable, Identifiable {
    case kiwami = "极牌"
    case sho = "将牌"
    case shin = "神牌"
    case maimai = "舞舞牌"

    var id: String { self.rawValue }

    var localizedName: String {
        String(localized: LocalizedStringResource(stringLiteral: rawValue))
    }

    var shortName: String {
        switch self {
        case .kiwami: return "极"
        case .sho: return "将"
        case .shin: return "神"
        case .maimai: return "舞舞"
        }
    }

    var color: String {
        switch self {
        case .kiwami: return "#36bf63" // Green
        case .sho: return "#fca13b"    // Orange
        case .shin: return "#f7536a"   // Red
        case .maimai: return "#a34ee4" // Purple
        }
    }

    /// 检查给定成绩是否达成该牌类型要求
    func isAchieved(score: Score?) -> Bool {
        guard let score = score else { return false }
        let fc = ThemeUtils.canonicalFC(score.fc)
        let fs = score.fs?.lowercased()

        switch self {
        case .kiwami:
            if let fc, ["fc", "fcp", "ap", "app"].contains(fc) { return true }
        case .sho:
            if score.rate >= 100.0 { return true }
        case .shin:
            if let fc, ["ap", "app"].contains(fc) { return true }
        case .maimai:
            if let fs, ["fsd", "fsdp"].contains(fs) { return true }
        }
        return false
    }
}

struct VersionPlateGroup: Identifiable, Hashable {
    let id = UUID()
    let name: String
    let platePrefix: String
    let versions: [String]
    let isOldFrame: Bool
    let hasSho: Bool
    // Re:MASTER is the official chart difficulty name.
    // swiftlint:disable:next inclusive_language
    let includeReMasterByDefault: Bool

    var displayName: String {
        name == "舞代" ? name : platePrefix
    }

    var preferenceID: String {
        name == "舞代" ? "old-frame" : "\(platePrefix):\(versions.first ?? "")"
    }

    func supportedDifficulty(_ difficulty: String) -> String {
        difficulty == "remaster" && !includeReMasterByDefault ? "master" : difficulty
    }

    func supportedPlate(_ plate: PlateType) -> PlateType {
        plate == .sho && !hasSho ? .kiwami : plate
    }

    func hash(into hasher: inout Hasher) {
        hasher.combine(name)
        hasher.combine(platePrefix)
    }

    static func == (lhs: VersionPlateGroup, rhs: VersionPlateGroup) -> Bool {
        lhs.name == rhs.name && lhs.platePrefix == rhs.platePrefix
    }
}

@MainActor
class PlateService {
    static let shared = PlateService()

    private var cachedGroups: [VersionPlateGroup]?
    private var cachedVersionData: Data?

    private init() {}

    func getVersionGroups() -> [VersionPlateGroup] {
        guard let data = UserDefaults.app.maimaiVersionsData else { return [] }
        if data == cachedVersionData, let cachedGroups { return cachedGroups }
        guard let versionsInfo = try? JSONDecoder().decode([ThemeUtils.AppVersion].self, from: data) else { return [] }

        let groups = buildVersionGroups(from: versionsInfo)
        cachedGroups = groups
        cachedVersionData = data
        return groups
    }

    func newestFirst(_ groups: [VersionPlateGroup]) -> [VersionPlateGroup] {
        var ordered = Array(groups.reversed())
        // The aggregate heads the classic versions, immediately after the earliest DX release.
        if ordered.last?.preferenceID == "old-frame", let boundary = ordered.firstIndex(where: \.isOldFrame) {
            let aggregate = ordered.removeLast()
            ordered.insert(aggregate, at: boundary)
        }
        return ordered
    }

    private func buildVersionGroups(from versionsInfo: [ThemeUtils.AppVersion]) -> [VersionPlateGroup] {
        var groups: [VersionPlateGroup] = []
        var currentAbbr: String?
        var currentVersions: [String] = []

        let dxVersionIndex = versionsInfo.firstIndex {
            $0.version.localizedCaseInsensitiveContains("でらっくす") || $0.version.localizedCaseInsensitiveContains(" DX")
        } ?? versionsInfo.count

        let greenVersionIndex = versionsInfo.firstIndex {
            $0.version.localizedCaseInsensitiveContains("GreeN")
        } ?? versionsInfo.count

        for vInfo in versionsInfo {
            if vInfo.abbr != currentAbbr {
                if let abbr = currentAbbr {
                    groups.append(makeGroup(
                        abbr: abbr,
                        versions: currentVersions,
                        versionsInfo: versionsInfo,
                        dxVersionIndex: dxVersionIndex,
                        greenVersionIndex: greenVersionIndex
                    ))
                }

                currentAbbr = vInfo.abbr
                currentVersions = [vInfo.version]
            } else {
                currentVersions.append(vInfo.version)
            }
        }

        if let abbr = currentAbbr {
            groups.append(makeGroup(
                abbr: abbr,
                versions: currentVersions,
                versionsInfo: versionsInfo,
                dxVersionIndex: dxVersionIndex,
                greenVersionIndex: greenVersionIndex
            ))
        }

        // Add "舞代" special group
        let oldFrameVersions = groups.filter { $0.isOldFrame }.flatMap { $0.versions }
        if !oldFrameVersions.isEmpty {
            groups.insert(VersionPlateGroup(
                name: "舞代",
                platePrefix: "舞",
                versions: oldFrameVersions,
                isOldFrame: true,
                hasSho: true,
                includeReMasterByDefault: true
            ), at: 0)
        }

        return groups
    }

    private func makeGroup(
        abbr: String,
        versions: [String],
        versionsInfo: [ThemeUtils.AppVersion],
        dxVersionIndex: Int,
        greenVersionIndex: Int
    ) -> VersionPlateGroup {
        let name = (versions.first ?? "")
            .replacingOccurrences(of: "maimai ", with: "", options: .caseInsensitive)
            .replacingOccurrences(of: "でらっくす", with: "", options: .caseInsensitive)
            .trimmingCharacters(in: .whitespaces)
        let firstVersionIndex = versionsInfo.firstIndex { $0.version == versions.first } ?? 0
        let isOld = firstVersionIndex < dxVersionIndex
        let isMaimaiOriginal = firstVersionIndex < greenVersionIndex && isOld
        let hasShoPlate = abbr != "真" && !isMaimaiOriginal

        return VersionPlateGroup(
            name: name.isEmpty ? "maimai" : name,
            platePrefix: abbr,
            versions: versions,
            isOldFrame: isOld,
            hasSho: hasShoPlate,
            includeReMasterByDefault: false
        )
    }

    func isAchieved(plateType: PlateType, sheet: Sheet, context: ModelContext) -> Bool {
        let score = ScoreService.shared.score(for: sheet, context: context)
        return plateType.isAchieved(score: score)
    }

    func isSongIncluded(_ song: Song, in group: VersionPlateGroup) -> Bool {
        guard let songVersion = song.version else { return false }
        return group.versions.contains(songVersion)
    }

    func calculateProgress(
        songs: [Song],
        groups: [VersionPlateGroup],
        selection: PlateProgressSnapshot.Selection,
        server: GameServer,
        scores: [String: Score]
    ) -> PlateProgressSnapshot {
        let selectedGroupID = selection.group.preferenceID
        let groupsByVersion = Dictionary(grouping: groups.flatMap { group in
            group.versions.map { (version: $0, group: group) }
        }, by: \.version)
        var counts: [String: (completed: Int, total: Int)] = [:]
        var sections: [String: [Sheet]] = [:]
        var achievements: [String: Bool] = [:]
        let eligibleDifficulties = Set(groups.map { $0.supportedDifficulty(selection.difficulty) })

        for song in songs where !song.category.lowercased().contains("utage") && !song.category.contains("宴") {
            for sheet in song.sheets {
                let difficulty = sheet.difficulty.lowercased()
                guard eligibleDifficulties.contains(difficulty),
                      !sheet.type.lowercased().contains("utage"),
                      ServerChartPolicy.isPlayable(sheet, on: server) else { continue }
                let metadata = ServerChartPolicy.metadata(for: sheet, on: server)
                guard let version = metadata.version ?? song.version, !version.isEmpty,
                      let memberships = groupsByVersion[version] else { continue }
                let scoreKey = BackendSyncShared.canonicalScoreSheetId(for: sheet)

                for (_, group) in memberships where group.supportedDifficulty(selection.difficulty) == difficulty {
                    let groupID = group.preferenceID
                    let achieved = group.supportedPlate(selection.plate).isAchieved(score: scores[scoreKey])
                    counts[groupID, default: (0, 0)].total += 1
                    if achieved { counts[groupID, default: (0, 0)].completed += 1 }
                    if groupID == selectedGroupID {
                        sections[metadata.displayLevel, default: []].append(sheet)
                        achievements[scoreKey] = achieved
                    }
                }
            }
        }

        let completion = counts.mapValues { Double($0.completed) / Double($0.total) }
        let rankedGroups = groups.sorted { (completion[$0.preferenceID] ?? 0) > (completion[$1.preferenceID] ?? 0) }
        return PlateProgressSnapshot(groups: rankedGroups, sections: sections, achieved: achievements)
    }
}
