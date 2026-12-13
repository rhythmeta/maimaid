nonisolated struct SongFilterSnapshot: Sendable {
    struct SheetSnapshot: Sendable {
        let type: String
        let difficulty: String
        let noteDesigner: String?
        let ratingLevel: Double?
        let isPlayable: Bool
        let isPlayableOnActiveServer: Bool
    }

    let songIdentifier: String
    let songId: Int
    let category: String
    let title: String
    let artist: String
    let version: String?
    let releaseDate: String?
    let sortOrder: Int
    let isFavorite: Bool
    let searchKeywords: String?
    let aliases: [String]
    let providerSongIds: Set<Int>
    let sheets: [SheetSnapshot]
    let maxDifficulty: Double
}
