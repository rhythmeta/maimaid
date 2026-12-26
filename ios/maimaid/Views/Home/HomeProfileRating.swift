import Foundation

struct HomeProfileRating {
    let profileID: UUID
    let total: Int

    static func display(profileID: UUID, calculated: Self?) -> Int {
        guard let calculated, calculated.profileID == profileID else { return 0 }
        return calculated.total
    }
}
