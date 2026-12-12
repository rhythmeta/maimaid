import SwiftUI

struct TitleRibbonPalette {
    let shadow: LinearGradient
    let rim: LinearGradient
    let face: LinearGradient

    private init(_ base: String, _ edge: String, _ top: String, _ bottom: String) {
        shadow = LinearGradient(colors: [Color(hex: base)], startPoint: .top, endPoint: .bottom)
        rim = LinearGradient(colors: [Color(hex: edge)], startPoint: .top, endPoint: .bottom)
        face = LinearGradient(stops: [
            .init(color: Color(hex: top), location: 0.51), .init(color: Color(hex: bottom), location: 0.52)
        ], startPoint: .top, endPoint: .bottom)
    }

    private init() {
        shadow = Self.stripes(["B93528", "B9782E", "B99F35", "5BA81F", "3B88B0"])
        rim = Self.stripes(["FF6D51", "FFD360", "FFED6E", "BDF341", "7ADEF9"])
        face = LinearGradient(colors: ["FAAA8B", "FAFA73", "FAFA73", "BEFAFA", "BEFAFA", "FAC5FA", "B9DBFF"]
            .map(Color.init(hex:)), startPoint: .leading, endPoint: .trailing)
    }

    private static func stripes(_ hex: [String]) -> LinearGradient {
        let colors = hex.map(Color.init(hex:))
        var stops = [Gradient.Stop]()
        for index in 0..<11 {
            let color = colors[index % colors.count]
            stops.append(.init(color: color, location: CGFloat(index) / 11))
            stops.append(.init(color: color, location: CGFloat(index + 1) / 11))
        }
        return LinearGradient(stops: stops, startPoint: .topLeading, endPoint: UnitPoint(x: 1, y: 1.1))
    }

    private static let normal = Self("5C5D66", "B8B8B8", "F9F9F9", "DADADA")
    private static let bronze = Self("81350F", "DD723E", "FB9A6A", "DD723E")
    private static let silver = Self("2336AC", "B7D2F7", "E0E3F8", "94B5E2")
    private static let gold = Self("BB3E07", "FFE468", "FFDF4B", "FABF05")
    private static let rainbow = Self()

    static func palette(for rarity: CollectibleRarity?) -> Self {
        switch rarity {
        case .bronze: bronze
        case .silver: silver
        case .gold: gold
        case .rainbow: rainbow
        default: normal
        }
    }
}
