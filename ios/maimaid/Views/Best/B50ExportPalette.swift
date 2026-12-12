import CoreGraphics

struct B50ExportPalette {
    nonisolated static let colorSpace = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()

    let dark: Bool
    let background: CGColor
    let header: CGColor
    let card: CGColor
    let primary: CGColor
    let secondary: CGColor
    let subtle: CGColor
    let line: CGColor
    let accent: CGColor
    let wash: CGColor

    static let newAccent = color("cb907d")
    static let oldAccent = color("75a18e")
    static let rankColors = [
        "c28a9e", "c3a164", "a08abb", "829fc0", "74a79d", "94a57b", "b39c83",
        "9d99ad", "879aa8", "a3978f", "99929e", "878592", "7d8087", "686c74"
    ].map(color)
    static let starColors = ["8a909b", "829eb9", "77a8ac", "a1ad7c", "c4a465", "cb936e", "cb936e"].map(color)

    init(dark: Bool) {
        self.dark = dark
        background = Self.color(dark ? "111316" : "f6f6f6")
        header = Self.color(dark ? "181b20" : "f1f1f1")
        card = Self.color(dark ? "1d2026" : "ffffff")
        primary = Self.color(dark ? "eef0f2" : "292929")
        secondary = Self.color(dark ? "9a9fa9" : "898989")
        subtle = Self.color(dark ? "5d646f" : "b6b6b6")
        line = Self.color(dark ? "2c3139" : "e0e0e0")
        accent = Self.color(dark ? "b0bbc6" : "777777")
        wash = Self.color(dark ? "242931" : "e9e9e9")
    }

    nonisolated static func color(_ hex: String) -> CGColor {
        let value = UInt32(hex, radix: 16) ?? 0
        let red = CGFloat((value >> 16) & 255) / 255
        let green = CGFloat((value >> 8) & 255) / 255
        let blue = CGFloat(value & 255) / 255
        return CGColor(colorSpace: colorSpace, components: [red, green, blue, 1])
            ?? CGColor(red: red, green: green, blue: blue, alpha: 1)
    }

    static func difficulty(_ name: String) -> CGColor {
        let name = name.lowercased()
        let hex: String
        if name.contains("remaster") || name.contains("re:master") {
            hex = "b09acb"
        } else if name.contains("master") {
            hex = "9d7bcc"
        } else if name.contains("expert") {
            hex = "e27782"
        } else if name.contains("advanced") {
            hex = "e2a142"
        } else {
            hex = "4eae79"
        }
        return color(hex)
    }

    func ratingColors(_ rating: Int) -> [CGColor] {
        let values: [String]
        switch rating {
        case 15000...: values = ["d4808d", "c5a76b", "91af70", "71aaa0", "7f9db9", "ab8eae"]
        case 14500...: values = dark ? ["d8e3dc", "f6fbf5", "9eafa6"] : ["7b958e", "abbfb0", "6f8d82"]
        case 14000...: values = ["b7944c", "d2b478", "ae8b41"]
        default:
            let hex = Self.standardRatingColor(rating)
            values = [hex, hex]
        }
        return values.map(Self.color)
    }

    private static func standardRatingColor(_ rating: Int) -> String {
        switch rating {
        case 13000...: "9aa9b2"
        case 12000...: "bc8f70"
        case 10000...: "a08ac4"
        case 7000...: "d48c86"
        case 4000...: "c1ab5e"
        case 2000...: "76a98d"
        case 1000...: "7da1c1"
        default: "9fa9a4"
        }
    }
}
