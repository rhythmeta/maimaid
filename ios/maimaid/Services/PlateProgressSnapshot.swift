struct PlateProgressSnapshot {
    struct Selection: Equatable {
        static let difficulties = ["basic", "advanced", "expert", "master", "remaster"]

        let group: VersionPlateGroup
        let difficulty: String
        let plate: PlateType

        init(group: VersionPlateGroup, difficulty: String = "master", plate: PlateType = .sho) {
            self.group = group
            self.difficulty = Self.difficulties.contains(difficulty) ? group.supportedDifficulty(difficulty) : "master"
            self.plate = group.supportedPlate(plate)
        }

        var availableDifficulties: [String] {
            Self.difficulties.filter { group.supportedDifficulty($0) == $0 }
        }

        var availablePlates: [PlateType] {
            PlateType.allCases.filter { group.supportedPlate($0) == $0 }
        }

        static func difficultyLabel(_ difficulty: String) -> String {
            difficulty == "remaster" ? "Re:MASTER" : difficulty.uppercased()
        }
    }

    let groups: [VersionPlateGroup]
    let sections: [String: [Sheet]]
    let achieved: [String: Bool]
}
