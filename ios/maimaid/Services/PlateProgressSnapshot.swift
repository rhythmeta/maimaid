struct PlateProgressSnapshot {
    struct Selection {
        let group: VersionPlateGroup
        let difficulty: String
        let plate: PlateType
    }

    let groups: [VersionPlateGroup]
    let sections: [String: [Sheet]]
    let achieved: [String: Bool]
}
