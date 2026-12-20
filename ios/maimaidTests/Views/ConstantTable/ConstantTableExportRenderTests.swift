import CoreGraphics
import Foundation
import ImageIO
import SwiftUI
import Testing
import UniformTypeIdentifiers
@testable import maimaid

@MainActor
@Suite(.serialized)
struct ConstantTableExportRenderTests {
    @Test("The poster uses the selected range, localized labels, and stable descending scores")
    func snapshotsMetadataAndOrder() {
        var settings = ConstantTableSettings()
        settings.minLevel = 14.2
        settings.maxLevel = 14.8
        settings.includeScores = true
        let entries = [entry("unplayed"), entry("tie-a", score: 100), entry("best", score: 100.5),
                       entry("tie-b", score: 100)]
        let document = document(entries: entries, settings: settings)
        #expect(document.rangeLabel == "14.2–14.8")
        #expect(document.entries.map(\.id) == ["best", "tie-a", "tie-b", "unplayed"])
        #expect(document.labels.title == "定数表")
        #expect(document.labels.version == "PRiSM PLUS · 国服")
        #expect(document.date.count == 10)
        #expect(document.headerHeight == 248)
        #expect(document.filterLines.isEmpty)
        settings.showFavoritesOnly = true
        #expect(self.document(entries: entries, settings: settings).headerHeight == 304)
        settings.minLevel = 14.8
        #expect(self.document(entries: entries, settings: settings).rangeLabel == "14.8")
    }

    @Test("Long selections wrap without omitting criteria")
    func wrapsFilters() {
        var settings = ConstantTableSettings()
        settings.selectedVersions = Set((0..<40).map { "VERSION \($0) PRiSM PLUS" })
        let document = document(entries: [], settings: settings)
        #expect(document.filterLines.count > 1)
        for selection in settings.selectedVersions {
            #expect(document.filterLines.joined().contains(selection))
        }
        #expect(document.headerHeight == 304 + CGFloat(document.filterLines.count - 1) * 19)
    }

    @Test("Normal exports stay at 4K and long exports fit WebP and bitmap memory limits")
    func boundsOutputSize() {
        #expect(ConstantTableExportLayout.outputSize(height: 1000).width == 3840)
        let size = ConstantTableExportLayout.outputSize(height: 80_000)
        #expect(size.height <= 16383)
        #expect(size.width * size.height <= 56_010_000)
        #expect(ConstantTableExportLayout.sectionHeight(count: 13, includesScores: true) == 358)
        #expect(ConstantTableExportLayout.sectionHeight(count: 12, includesScores: true) == 193)
    }

    @Test("Utage export titles are localized", arguments: [
        ("en", "Utage constant table"), ("zh-Hans", "宴谱定数表"),
        ("zh-Hant", "宴譜定數表"), ("ja", "宴譜面定数表")
    ])
    func localizedUtageTitle(identifier: String, expected: String) {
        let labels = ConstantTableExportLabels(
            server: "jp", version: nil, played: 0, total: 0,
            locale: Locale(identifier: identifier), utageOnly: true
        )
        #expect(labels.title == expected)
    }

    @Test("Utage variants remain identifiable, including category-only legacy charts")
    func utageVariants() {
        let variant = entry("variant", difficulty: "蛸", type: "utage")
        let legacy = entry("legacy", category: "宴会場")
        #expect(variant.isUtage)
        #expect(variant.utageKind == "蛸")
        #expect(legacy.isUtage)
        #expect(legacy.utageKind == "宴")
        #expect(entry("regular").isUtage == false)
    }

    @Test("Utage badges remove catalog brackets without changing the kanji", arguments: [
        ("[光]", "光"), ("【協】", "協"), ("［蛸］", "蛸"), (" [多人] \n", "多人"), ("[]", "宴")
    ])
    func utageKindBrackets(difficulty: String, expected: String) {
        #expect(entry("variant", difficulty: difficulty, type: "utage").utageKind == expected)
    }

    @Test("Utage export ranges reflect the exported charts rather than the inactive sliders")
    func utageActualRange() {
        let settings = ConstantTableSettings(minLevel: 14, maxLevel: 15, utageOnly: true)
        let entries = [entry("low", type: "utage", level: 8.1),
                       entry("high", type: "utage", level: 14.8)]
        #expect(document(entries: entries, settings: settings).rangeLabel == "8.1–14.8")
        #expect(document(entries: [entries[0]], settings: settings).rangeLabel == "8.1")
    }

    @Test("Utage posters use a separate legend and variant badge without covering score strips",
          arguments: [false, true], [false, true])
    func rendersUtagePoster(dark: Bool, includeScores: Bool) throws {
        let coverContext = try #require(CGContext(
            data: nil, width: 8, height: 8, bitsPerComponent: 8, bytesPerRow: 32,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        coverContext.setFillColor(CGColor(red: 1, green: 0, blue: 1, alpha: 1))
        coverContext.fill(CGRect(x: 0, y: 0, width: 8, height: 8))
        let cover = try #require(coverContext.makeImage())
        var settings = ConstantTableSettings()
        settings.includeScores = includeScores
        settings.utageOnly = true
        let entries = [entry("played", score: 100.5, difficulty: "[蛸]", type: "utage"),
                       entry("unplayed", difficulty: "【協】", type: "utage")]
        let document = document(entries: entries, settings: settings)
        let canvas = ConstantTableExportCanvas(
            context: coverContext, document: document,
            images: ConstantTableExportImages(entries: entries, covers: ["cover": cover]),
            palette: B50ExportPalette(dark: dark)
        )
        #expect(document.labels.title == "宴谱定数表")
        #expect(document.rangeLabel == "14.5")
        #expect(canvas.typeBuckets().map(\.label) == ["宴谱"])
        #expect(canvas.typeBuckets().map(\.count) == [2])
        let image = try #require(ConstantTableExportImageView.renderCGImage(
            sections: document.sections, settings: settings,
            server: "cn", currentVersion: "PRiSM PLUS", colorScheme: dark ? .dark : .light,
            locale: Locale(identifier: "zh-Hans"), coverImages: ["cover": cover]
        ))
        try dump(image, name: "constant-utage-\(dark ? "dark" : "light")-\(includeScores ? "scores" : "plain")")
        #expect(image.width == 3840)
        let glow = try pixel(image, x: 1212, y: 155)
        #expect(glow[0] > glow[1] + 8 && glow[2] > glow[1] + 4,
                "Utage posters retain the pink radial glow below the header rings in both themes: \(glow)")
        let jacketY = document.sectionTop + 22
        let badge = try pixel(image, x: 172 + 88, y: jacketY + 6)
        #expect(zip(badge, [71, 28, 62]).allSatisfy { abs($0 - $1) <= 6 },
                "Utage badge matches Android's translucent dark plum over the magenta cover: \(badge)")
        let played = try pixel(image, x: 172 + 5, y: jacketY + 85)
        #expect(includeScores ? played[0] < 100 : played[0] > 240)
        let unplayed = try pixel(image, x: 172 + 104.5 + 5, y: jacketY + 85)
        #expect(unplayed[0] > 240 && unplayed[2] > 240)
    }

    @Test("DX, STD and Kanji badges fit their rendered text instead of sharing a fixed width")
    func chartTypeBadgeWidths() throws {
        let context = try #require(CGContext(
            data: nil, width: 8, height: 8, bitsPerComponent: 8, bytesPerRow: 32,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        context.setFillColor(CGColor(red: 1, green: 0, blue: 1, alpha: 1))
        context.fill(CGRect(x: 0, y: 0, width: 8, height: 8))
        let cover = try #require(context.makeImage())
        let entries = [entry("dx", type: "dx"), entry("std", type: "std"),
                       entry("utage", difficulty: "蛸", type: "utage")]
        let settings = ConstantTableSettings()
        let document = document(entries: entries, settings: settings)
        let image = try #require(ConstantTableExportImageView.renderCGImage(
            sections: document.sections, settings: settings, server: "cn", currentVersion: nil,
            colorScheme: .light, coverImages: ["cover": cover]
        ))
        var widths: [Int] = []
        for index in entries.indices {
            var darkPixels: [Int] = []
            for offset in 40...90 {
                let color = try pixel(image, x: 172 + CGFloat(index) * 104.5 + CGFloat(offset),
                                      y: document.sectionTop + 22 + 5)
                if color[0] < 150 && color[2] < 150 { darkPixels.append(offset) }
            }
            let first = try #require(darkPixels.first)
            let last = try #require(darkPixels.last)
            widths.append(last - first + 1)
        }
        #expect(widths[1] > widths[0])
        #expect(widths[0] > widths[2])
    }

    @Test("Jackets stay visible for unplayed charts and rings cross both header heights", arguments: [false, true])
    func rendersPoster(dark: Bool) throws {
        let coverContext = try #require(CGContext(
            data: nil, width: 8, height: 8, bitsPerComponent: 8, bytesPerRow: 32,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        coverContext.setFillColor(CGColor(red: 1, green: 0, blue: 1, alpha: 1))
        coverContext.fill(CGRect(x: 0, y: 0, width: 8, height: 8))
        let cover = try #require(coverContext.makeImage())
        for filtered in [false, true] {
            var settings = ConstantTableSettings()
            settings.includeScores = true
            settings.showFavoritesOnly = filtered
            let entries = [entry("unplayed"), entry("played", score: 100.5)]
            let document = self.document(entries: entries, settings: settings)
            let image = try #require(ConstantTableExportImageView.renderCGImage(
                sections: [
                    ConstantTableSection(levelLabel: "14.5", entries: entries),
                    ConstantTableSection(levelLabel: "14.4", entries: [entry("next", score: 99, level: 14.4)])
                ], settings: settings,
                server: "cn", currentVersion: "PRiSM PLUS", colorScheme: dark ? .dark : .light,
                locale: Locale(identifier: "zh-Hans"), coverImages: ["cover": cover]
            ))
            try dump(image, name: "constant-\(dark ? "dark" : "light")-\(filtered ? "filters" : "plain")")
            #expect(image.width == 3840)
            let positionY = document.sectionTop + 22 + 85
            let unplayed = try pixel(image, x: 172 + 104.5 + 5, y: positionY)
            let unplayedTop = try pixel(image, x: 172 + 104.5 + 5, y: document.sectionTop + 22 + 30)
            #expect(zip(unplayed, unplayedTop).allSatisfy { abs($0 - $1) <= 3 },
                    "Unplayed jacket bottom \(unplayed) must match its unobscured top \(unplayedTop)")
            #expect(unplayed[0] > unplayed[1] + 150 && unplayed[2] > unplayed[1] + 150,
                    "Unplayed jacket retains its magenta artwork, sampled RGB \(unplayed)")
            let played = try pixel(image, x: 172 + 5, y: positionY)
            #expect(played[0] < 100 && played[2] < 100, "Played rank strip sampled RGB \(played)")
            let nextX: CGFloat = 172 + 358.5 + 5
            let nextCover = try pixel(image, x: nextX, y: document.sectionTop + 22 + 30)
            let nextRank = try pixel(image, x: nextX, y: positionY)
            #expect(nextCover[0] > 240 && nextCover[2] > 240)
            #expect(nextRank[0] < 100 && nextRank[2] < 100)
            #expect(image.height == Int(ConstantTableExportLayout.outputSize(height: document.height).height))
            let background = dark ? [17, 19, 22] : [246, 246, 246]
            var ringPixels = 0
            for positionX in 970...1280 {
                let color = try pixel(image, x: CGFloat(positionX), y: document.headerHeight + 5)
                if zip(color, background).map({ abs($0 - $1) }).max() ?? 0 >= 2 { ringPixels += 1 }
            }
            #expect(ringPixels > 2)
        }
    }

    private func document(
        entries: [ConstantTableEntry], settings: ConstantTableSettings
    ) -> ConstantTableExportDocument {
        ConstantTableExportDocument(
            sections: [ConstantTableSection(levelLabel: "14.5", entries: entries)], settings: settings,
            server: "cn", currentVersion: "PRiSM PLUS", locale: Locale(identifier: "zh-Hans")
        )
    }

    private func entry(
        _ id: String, score: Double? = nil, difficulty: String = "master",
        type: String = "dx", category: String = "maimai", level: Double = 14.5
    ) -> ConstantTableEntry {
        ConstantTableEntry(
            id: id, songIdentifier: id, songTitle: id == "played" ? "PANDORA PARADOXXX" : "系ぎて",
            imageName: "cover", difficulty: difficulty, type: type, level: level, category: category,
            version: "PRiSM PLUS", isFavorite: false, rank: nil, fc: score == nil ? nil : "app",
            fs: score == nil ? nil : "fsdp", achievement: score
        )
    }

    private func pixel(_ image: CGImage, x positionX: CGFloat, y positionY: CGFloat) throws -> [Int] {
        let scale = CGFloat(image.width) / 1460
        let cropped = try #require(image.cropping(to: CGRect(
            x: (positionX * scale).rounded(.down), y: (positionY * scale).rounded(.down), width: 1, height: 1
        )))
        var bytes = [UInt8](repeating: 0, count: 4)
        try bytes.withUnsafeMutableBytes { buffer in
            let context = try #require(CGContext(
                data: buffer.baseAddress, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4,
                space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            ))
            context.draw(cropped, in: CGRect(x: 0, y: 0, width: 1, height: 1))
        }
        return bytes.prefix(3).map(Int.init)
    }

    func dump(_ image: CGImage, name: String) throws {
        let directory = URL.temporaryDirectory.appending(
            path: "maimaid-constant-table-renders", directoryHint: .isDirectory
        )
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let url = directory.appending(path: "\(name).png")
        print("Constant table render: \(url.path)")
        let destination = try #require(CGImageDestinationCreateWithURL(
            url as CFURL, UTType.png.identifier as CFString, 1, nil
        ))
        CGImageDestinationAddImage(destination, image, nil)
        #expect(CGImageDestinationFinalize(destination))
    }
}
