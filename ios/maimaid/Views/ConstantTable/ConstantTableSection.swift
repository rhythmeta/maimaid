import Foundation

struct ConstantTableSection: Identifiable, Sendable {
    let levelLabel: String
    let entries: [ConstantTableEntry]

    var id: String { levelLabel }
}
