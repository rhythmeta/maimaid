import Foundation

struct ScoreQueryFilterSettings: Codable, Equatable, Sendable {
    var selectedDifficulties: Set<String> = []
    var selectedVersions: Set<String> = []
    var selectedCategories: Set<String> = []
    /// 谱面类型，取值 `dx` / `std`。
    var selectedTypes: Set<String> = []
    var minLevel: Double = 1.0
    var maxLevel: Double = 15.0
    var selectedRanks: Set<String> = []
    var selectedDXStars: Set<Int> = []
    var selectedFC: Set<String> = []
    var selectedFS: Set<String> = []

    /// 区间是否偏离全量区间；仅用于滑杆高亮。
    var hasLevelRange: Bool {
        minLevel > 1.0 || maxLevel < 15.0
    }

    /// 和曲库/Best 表一致：定数区间挂在难度上，没选难度时不参与筛选。
    var isLevelRangeActive: Bool {
        !selectedDifficulties.isEmpty && hasLevelRange
    }

    var isEmpty: Bool {
        selectedDifficulties.isEmpty
            && selectedVersions.isEmpty
            && selectedCategories.isEmpty
            && selectedTypes.isEmpty
            && !isLevelRangeActive
            && selectedRanks.isEmpty
            && selectedDXStars.isEmpty
            && selectedFC.isEmpty
            && selectedFS.isEmpty
    }
}

extension ScoreQueryFilterSettings {
    init(from decoder: any Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        selectedDifficulties = try container.decode(Set<String>.self, forKey: .selectedDifficulties)
        selectedVersions = try container.decode(Set<String>.self, forKey: .selectedVersions)
        selectedCategories = try container.decode(Set<String>.self, forKey: .selectedCategories)
        selectedTypes = try container.decode(Set<String>.self, forKey: .selectedTypes)
        minLevel = try container.decode(Double.self, forKey: .minLevel)
        maxLevel = try container.decode(Double.self, forKey: .maxLevel)
        selectedRanks = try container.decode(Set<String>.self, forKey: .selectedRanks)
        selectedDXStars = try container.decodeIfPresent(Set<Int>.self, forKey: .selectedDXStars) ?? []
        selectedFC = try container.decode(Set<String>.self, forKey: .selectedFC)
        selectedFS = try container.decode(Set<String>.self, forKey: .selectedFS)
    }
}
