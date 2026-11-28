/// Shared order for selecting B15/B35 and presenting the resulting charts in lists and exports.
enum Best50EntryOrder {
    nonisolated static func precedes(_ lhs: RatingUtils.RatingEntry, _ rhs: RatingUtils.RatingEntry) -> Bool {
        if lhs.rating != rhs.rating { return lhs.rating > rhs.rating }
        if lhs.achievement != rhs.achievement { return lhs.achievement > rhs.achievement }
        return dxRate(lhs) > dxRate(rhs)
    }

    private nonisolated static func dxRate(_ entry: RatingUtils.RatingEntry) -> Double {
        guard entry.dxScore > 0, entry.maxDxScore > 0 else { return 0 }
        return Double(entry.dxScore) / Double(entry.maxDxScore)
    }
}
