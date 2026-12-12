import Foundation

nonisolated enum CollectibleKind: String, Codable, CaseIterable, Sendable {
    case title, icon, plate, frame, chara, partner

    var label: LocalizedStringResource {
        switch self {
        case .title: "collectible_title"
        case .icon: "collectible_icon"
        case .plate: "collectible_plate"
        case .frame: "collectible_frame"
        case .chara: "collectible_chara"
        case .partner: "collectible_partner"
        }
    }
}
