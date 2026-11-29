import CoreGraphics
import CoreText
import Foundation

/// Uses the same font metrics for annotation layout and final image drawing.
struct B50ExportTypography {
    private var fonts: [String: CTFont] = [:]

    mutating func font(size: CGFloat, weight: Int) -> CTFont {
        let key = "\(size)-\(weight)"
        if let font = fonts[key] { return font }
        let descriptor = CTFontDescriptorCreateWithAttributes([
            kCTFontNameAttribute: "Sora-Regular",
            kCTFontVariationAttribute: [NSNumber(value: 0x77676874): NSNumber(value: weight)]
        ] as CFDictionary)
        let font = CTFontCreateWithFontDescriptor(descriptor, size, nil)
        fonts[key] = font
        return font
    }

    mutating func measure(_ value: String, size: CGFloat, weight: Int) -> CGFloat {
        let attributes: [NSAttributedString.Key: Any] = [
            NSAttributedString.Key(kCTFontAttributeName as String): font(size: size, weight: weight),
            NSAttributedString.Key(kCTKernAttributeName as String): 0
        ]
        let line = CTLineCreateWithAttributedString(NSAttributedString(string: value, attributes: attributes))
        return CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil))
    }
}
