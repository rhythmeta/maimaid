import CoreGraphics
import CoreText
import Foundation
import ImageIO
import SwiftUI
import Testing
import UniformTypeIdentifiers
@testable import maimaid

/// Exercises the native font/image path and leaves representative PNGs for visual comparison.
@MainActor
@Suite(.serialized)
struct B50ExportRenderTests {
    @Test("The bundled Sora face is registered instead of silently using a system font")
    func registersSoraFont() throws {
        let names = try #require(Bundle.main.object(forInfoDictionaryKey: "UIAppFonts") as? [String])
        #expect(names.contains("Sora.ttf"))
        let url = try #require(Bundle.main.url(forResource: "Sora", withExtension: "ttf"))
        let descriptors = try #require(CTFontManagerCreateFontDescriptorsFromURL(url as CFURL) as? [CTFontDescriptor])
        #expect(descriptors.isEmpty == false)

        let font = CTFontCreateWithName("Sora-Regular" as CFString, 20, nil)
        #expect(CTFontCopyPostScriptName(font) as String == "Sora-Regular")
        #expect(CTFontCopyFamilyName(font) as String == "Sora")
        let axes = try #require(CTFontCopyVariationAxes(font) as? [[String: Any]])
        let weight = try #require(axes.first {
            ($0[kCTFontVariationAxisIdentifierKey as String] as? NSNumber)?.uint32Value == 0x77676874
        })
        #expect((weight[kCTFontVariationAxisMinimumValueKey as String] as? NSNumber)?.intValue == 100)
        #expect((weight[kCTFontVariationAxisMaximumValueKey as String] as? NSNumber)?.intValue == 800)

        var canvas = try emptyCanvas()
        for requestedWeight in [700, 750, 800] {
            let renderedFont = canvas.font(size: 14, weight: requestedWeight)
            #expect(CTFontCopyFamilyName(renderedFont) as String == "Sora")
            let variation = try #require(CTFontCopyVariation(renderedFont) as? [NSNumber: NSNumber])
            let actualWeight = try #require(variation[NSNumber(value: 0x77676874)])
            #expect(actualWeight.intValue == requestedWeight)
        }
    }

    @Test("Export metadata uses the selected locale and a localized server name", arguments: [
        ("en", "China", "New songs", "Old songs"),
        ("zh-Hans", "国服", "新曲", "旧曲"),
        ("zh-Hant", "國服", "新曲", "舊曲"),
        ("ja", "中国", "新曲", "旧曲")
    ])
    func localizesMetadata(locale: String, server: String, newTitle: String, oldTitle: String) {
        let document = B50ExportDocument(
            b35: [], b15: [], totalRating: 0, userName: "  maimai player \n",
            currentVersion: "PRiSM PLUS", constantMode: .server, server: "cn",
            locale: Locale(identifier: locale), date: Self.date
        )

        #expect(document.labels.player == "maimai player")
        #expect(document.labels.version == "PRiSM PLUS · \(server)")
        #expect(document.labels.newTitle == newTitle)
        #expect(document.labels.oldTitle == oldTitle)
    }

    @Test("Server aliases use only their localized name without a code suffix", arguments: [
        ("jp", "Japan"), ("intl", "International"), ("us", "International"), ("usa", "International")
    ])
    func localizesServerAliases(server: String, expected: String) {
        for version in ["PRiSM PLUS", nil] {
            let document = B50ExportDocument(
                b35: [], b15: [], totalRating: 0, userName: nil,
                currentVersion: version, constantMode: .server, server: server,
                locale: Locale(identifier: "en"), date: Self.date
            )
            #expect(document.labels.version == (version.map { "\($0) · \(expected)" } ?? expected))
        }
    }

    @Test("Rating digits and arrows stay centered in the first and last rows of both grids", arguments: [
        (14.5, 326), (7.2, 155)
    ])
    func centersRatingGlyphsAtGridBoundaries(level: Double, rating: Int) throws {
        let fixture = try fixtureEntries()
        let image = try render(
            b35: fixture.b35.map { uniformRatingEntry($0, level: level, rating: rating) },
            b15: fixture.b15.map { uniformRatingEntry($0, level: level, rating: rating) }, dark: true
        )
        var canvas = try emptyCanvas()
        let primary = B50ExportPalette(dark: true).primary
        let line = canvas.makeLine(String(rating), size: 14, color: primary, weight: 750)
        let bounds = CTLineGetBoundsWithOptions(line, .useGlyphPathBounds)
        let arrow = canvas.makeLine("→", size: 13, color: primary, weight: 800)
        let arrowBounds = CTLineGetBoundsWithOptions(arrow, .useGlyphPathBounds)
        let levelWidth = canvas.measure(canvas.number(level, decimals: 1), size: 8, weight: 700) + 10
        let left = 146 + levelWidth + 24
        for cardTop: CGFloat in [320, 560, 768, 1488] {
            try verifyCenteredInk(image, left: left, center: cardTop + 67, bounds: bounds)
            try verifyCenteredInk(image, left: 146 + levelWidth + 7, center: cardTop + 67, bounds: arrowBounds)
        }
        try dump(image, name: level == 14.5 ? "rating-grid-boundaries" : "rating-arrow-7.2")
    }

    @Test("Real charts render at 4K in both themes, with rings extending beyond the header", arguments: [false, true])
    func rendersBest50(dark: Bool) throws {
        let fixture = try fixtureEntries()
        #expect(fixture.b15.count == 15)
        #expect(fixture.b35.count == 35)
        let image = try render(b35: fixture.b35, b15: fixture.b15, dark: dark, covers: fixture.covers)
        #expect(image.width == 3840)
        #expect(image.height == 4524)
        #expect(B50ExportLayout.height(newCount: 15, oldCount: 35) == 1720)
        let background = dark ? B50ExportTestPixel(17, 19, 22) : B50ExportTestPixel(246, 246, 246)
        #expect(try pixel(image, x: 1459, y: 1719).distance(to: background) <= 3)

        // All three reference circles intersect this strip below the 220-point header.
        var ringPixels = 0
        for positionX in 960...1090
        where try pixel(image, x: CGFloat(positionX), y: 230).distance(to: background) >= 6 {
            ringPixels += 1
        }
        #expect(ringPixels >= 3, "Decorative rings must remain visible below the header edge.")
        try dump(image, name: dark ? "best50-dark" : "best50-light")
    }

    @Test("An empty export preserves its intended height and visible guidance", arguments: [false, true])
    func rendersEmptySelection(dark: Bool) throws {
        let image = try render(b35: [], b15: [], dark: dark)
        #expect(image.width == 3840)
        #expect(image.height == 1473)
        #expect(B50ExportLayout.height(newCount: 0, oldCount: 0) == 560)
        let background = dark ? B50ExportTestPixel(17, 19, 22) : B50ExportTestPixel(246, 246, 246)
        #expect(try inkCount(image, from: 500, through: 960, y: 300, background: background) > 8)
        #expect(try inkCount(image, from: 300, through: 1160, y: 342, background: background) > 8)
        try dump(image, name: dark ? "empty-dark" : "empty-light")
    }

    @Test("A missing jacket and DX score still render, and a long title stays inside its card")
    func rendersMissingDataAndLongTitle() throws {
        let source = try #require(fixtureEntries().b15.first)
        let entry = RatingUtils.RatingEntry(
            songId: source.songId, songIdentifier: source.songIdentifier,
            songTitle: "長い曲名と絵文字 🎵 Long title with an absent jacket and no DX score — 終わりのない曲名",
            imageName: "missing-b50-jacket.jpg", achievement: source.achievement,
            rating: source.rating, level: source.level, diff: source.diff,
            type: source.type, dxScore: 0, maxDxScore: 0
        )
        let image = try render(b35: [], b15: [entry], dark: false)
        #expect(image.width == 3840)
        #expect(image.height == 1452)
        // The title baseline is 344; the next four unoccupied columns must remain clear.
        #expect(try inkCount(
            image, from: 330, through: 900, y: 338, background: B50ExportTestPixel(246, 246, 246)
        ) == 0)
        try dump(image, name: "missing-data-long-title")
    }

    @Test("Custom capacities add complete rows beyond the standard 50 charts")
    func rendersCustomCapacity() throws {
        let fixture = try fixtureEntries()
        let b15 = fixture.b15 + fixture.b15.prefix(1)
        let b35 = fixture.b35 + fixture.b35.prefix(1)
        let image = try render(b35: b35, b15: b15, dark: true, covers: fixture.covers)
        #expect(b15.count + b35.count == 52)
        #expect(B50ExportLayout.height(newCount: 16, oldCount: 36) == 1960)
        #expect(image.width == 3840)
        #expect(image.height == 5155)
        // The 36th old chart occupies a new eighth row, and its neighboring slot stays empty.
        #expect(try pixel(image, x: 280, y: 1828).distance(to: B50ExportTestPixel(29, 32, 38)) <= 3)
        #expect(try pixel(image, x: 350, y: 1828).distance(to: B50ExportTestPixel(17, 19, 22)) <= 3)
        try dump(image, name: "custom-capacity-dark")
    }

    @Test("Avatars use a centered crop and a neutral rounded mask, with an invalid-data fallback")
    func rendersAvatarWithCenterCrop() throws {
        let source = try #require(fixtureEntries().b15.first)
        let image = try render(b35: [], b15: [source], dark: false, avatar: wideAvatarData())
        #expect(try pixel(image, x: 76, y: 86).distance(to: B50ExportTestPixel(255, 0, 255)) <= 4)
        #expect(try pixel(image, x: 50, y: 86).distance(to: B50ExportTestPixel(255, 0, 255)) <= 4,
                "The wide image's blue side bands must be removed by center cropping.")
        let corner = try pixel(image, x: 44, y: 54)
        #expect(corner.distance(to: B50ExportTestPixel(255, 0, 255)) > 64)
        #expect(corner.channelSpread <= 4)
        try dump(image, name: "profile-avatar")

        let fallback = try render(b35: [], b15: [source], dark: false, avatar: Data("invalid avatar".utf8))
        #expect(try pixel(fallback, x: 76, y: 86).distance(to: B50ExportTestPixel(255, 0, 255)) > 64)
    }

    static let date = Date(timeIntervalSince1970: 1_796_000_000)

    private func render(
        b35: [RatingUtils.RatingEntry], b15: [RatingUtils.RatingEntry], dark: Bool,
        avatar: Data? = nil, covers: [String: CGImage] = [:],
        sourceLocation: SourceLocation = #_sourceLocation
    ) throws -> CGImage {
        try #require(B50ExportView.renderCGImage(
            b35: b35, b15: b15, totalRating: (b15 + b35).reduce(0) { $0 + $1.rating },
            userName: "maimai player", currentVersion: "PRiSM PLUS", colorScheme: dark ? .dark : .light,
            server: "cn", avatarData: avatar, locale: Locale(identifier: "en"),
            date: Self.date, coverImages: covers
        ), sourceLocation: sourceLocation)
    }

    private func pixel(
        _ image: CGImage, x positionX: CGFloat, y positionY: CGFloat
    ) throws -> B50ExportTestPixel {
        let scale = CGFloat(image.width) / 1460
        let cropped = try #require(image.cropping(to: CGRect(
            x: floor(positionX * scale), y: floor(positionY * scale), width: 1, height: 1
        )))
        let bytes = try rgbaBytes(cropped)
        return B50ExportTestPixel(Int(bytes[0]), Int(bytes[1]), Int(bytes[2]))
    }

    func rgbaBytes(_ image: CGImage) throws -> [UInt8] {
        var bytes = [UInt8](repeating: 0, count: image.width * image.height * 4)
        let colorSpace = try #require(CGColorSpace(name: CGColorSpace.sRGB))
        let context = try #require(CGContext(
            data: &bytes, width: image.width, height: image.height,
            bitsPerComponent: 8, bytesPerRow: image.width * 4, space: colorSpace,
            bitmapInfo: CGBitmapInfo.byteOrder32Big.rawValue | CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        context.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        return bytes
    }

    private func inkCount(
        _ image: CGImage, from start: Int, through end: Int,
        y positionY: CGFloat, background: B50ExportTestPixel
    ) throws -> Int {
        var count = 0
        for positionX in stride(from: start, through: end, by: 4)
        where try pixel(image, x: CGFloat(positionX), y: positionY).distance(to: background) > 6 {
            count += 1
        }
        return count
    }

    private func wideAvatarData() throws -> Data {
        let colorSpace = try #require(CGColorSpace(name: CGColorSpace.sRGB))
        let context = try #require(CGContext(
            data: nil, width: 192, height: 96, bitsPerComponent: 8, bytesPerRow: 192 * 4,
            space: colorSpace,
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        context.setFillColor(red: 0, green: 0, blue: 1, alpha: 1)
        context.fill(CGRect(x: 0, y: 0, width: 192, height: 96))
        context.setFillColor(red: 1, green: 0, blue: 1, alpha: 1)
        context.fill(CGRect(x: 48, y: 0, width: 96, height: 96))
        return try pngData(#require(context.makeImage()))
    }

    private func pngData(_ image: CGImage) throws -> Data {
        let data = NSMutableData()
        let destination = try #require(CGImageDestinationCreateWithData(
            data, UTType.png.identifier as CFString, 1, nil
        ))
        CGImageDestinationAddImage(destination, image, nil)
        try #require(CGImageDestinationFinalize(destination))
        return data as Data
    }

    private func dump(_ image: CGImage, name: String) throws {
        let directory = FileManager.default.temporaryDirectory
            .appending(path: "b50-render-check", directoryHint: .isDirectory)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let url = directory.appending(path: "\(name).png")
        let data = try pngData(image)
        try data.write(to: url, options: .atomic)
        #expect(data.count > 1000)
        print("Best 50 render dump: \(url.path)")
    }
}
