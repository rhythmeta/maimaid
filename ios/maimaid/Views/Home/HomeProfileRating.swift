import Foundation

struct HomeProfileRating {
    let profileID: UUID
    let total: Int

    static func display(profileID: UUID, reported: Int, calculated: Self?) -> Int {
        if let calculated, calculated.profileID == profileID {
            return max(calculated.total, reported)
        }
        return max(0, reported)
    }
}
