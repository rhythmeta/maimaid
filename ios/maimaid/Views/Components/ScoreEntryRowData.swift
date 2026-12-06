struct ScoreEntryRowData {
    let songTitle: String
    let imageName: String
    let achievement: Double?
    let rating: Int
    let level: Double
    let difficulty: String
    let type: String
    let dxScore: Int
    let maxDxScore: Int
    let fc: String?
    let fs: String?
    /// Cabinet-reported play count. Nil hides the badge instead of showing "PC: 0".
    var playCount: Int? = nil
}
