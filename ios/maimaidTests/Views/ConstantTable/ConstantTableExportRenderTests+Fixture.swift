import CoreGraphics
import Foundation
import ImageIO
import SwiftUI
import Testing
import WebP
@testable import maimaid

extension ConstantTableExportRenderTests {
    @Test("Six sparse groups render as two rows with full-sized artwork")
    func rendersCompactPoster() throws {
        let fixture = try realisticFixture()
        let sections = zip(fixture.sections, [1, 2, 3, 3, 1, 2]).map { section, count in
            ConstantTableSection(levelLabel: section.levelLabel, entries: Array(section.entries.prefix(count)))
        }
        var settings = ConstantTableSettings()
        settings.minLevel = 14.5
        settings.includeScores = false
        let image = try #require(ConstantTableExportImageView.renderCGImage(
            sections: sections, settings: settings, server: "cn", currentVersion: "PRiSM PLUS",
            colorScheme: .dark, locale: Locale(identifier: "zh-Hans"), coverImages: fixture.covers
        ))
        let size = ConstantTableExportLayout.outputSize(height: 248 + 26 + 2 * 157 + 88)
        #expect(image.height == Int(size.height))
        try dump(image, name: "constant-compact")
    }

    @Test("Real preview songs exercise multiple rows, tall rank labels, and game metadata", arguments: [false, true])
    func rendersRealisticFixture(dark: Bool) async throws {
        let fixture = try realisticFixture()
        #expect(fixture.sections.count == 6)
        #expect(fixture.sections.contains { $0.entries.count >= 25 })
        var settings = ConstantTableSettings()
        settings.minLevel = 14.5
        settings.includeScores = true
        let image = try #require(ConstantTableExportImageView.renderCGImage(
            sections: fixture.sections, settings: settings,
            server: "cn", currentVersion: "PRiSM PLUS", colorScheme: dark ? .dark : .light,
            locale: Locale(identifier: "zh-Hans"),
            date: Date(timeIntervalSince1970: 1_796_000_000), coverImages: fixture.covers
        ))
        #expect(image.width == 3840)
        #expect(image.height > 6000 && image.height < 16384)
        try dump(image, name: "constant-realistic-\(dark ? "dark" : "light")")
        let sharedImage = try await ConstantTableImageActions.prepareShare(image: image)
        defer { ConstantTableImageActions.cleanupShareFile(sharedImage) }
        let data = try Data(contentsOf: sharedImage)
        let features = try WebPImageInspector.inspect(data)
        #expect(sharedImage.pathExtension == "webp")
        #expect(features.width == image.width && features.height == image.height)
        #expect(features.hasAnimation == false)
        let output = URL.temporaryDirectory.appending(path: "maimaid-constant-table-renders")
            .appending(path: "constant-realistic-\(dark ? "dark" : "light").webp")
        try data.write(to: output, options: .atomic)
        print("Constant table WebP export: \(output.path)")
    }

    @Test("Status aliases and surrounding whitespace match Android export normalization")
    func normalizesStatusAliases() throws {
        let graphics = try #require(CGContext(
            data: nil, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        let document = ConstantTableExportDocument(
            sections: [], settings: ConstantTableSettings(), server: "jp", currentVersion: nil
        )
        let canvas = ConstantTableExportCanvas(
            context: graphics, document: document, images: ConstantTableExportImages(entries: [], covers: [:]),
            palette: B50ExportPalette(dark: false)
        )
        for code in ["ap+", "app", " AP+ "] { #expect(canvas.comboLabel(code) == "AP+") }
        for code in ["fc+", "fcp", " FC+ "] { #expect(canvas.comboLabel(code) == "FC+") }
        for code in ["s", "sync", " SYNC "] { #expect(canvas.syncLabel(code) == "SYNC") }
        for code in ["fsdp", "fdx+", " FDX+ "] { #expect(canvas.syncLabel(code) == "FDX+") }
        for code in ["fsp", "fs+", " FS+ "] { #expect(canvas.syncLabel(code) == "FS+") }
        #expect(canvas.comboLabel(" \n") == nil)
        #expect(canvas.syncLabel(" \n") == nil)
    }

    private func realisticFixture() throws -> (sections: [ConstantTableSection], covers: [String: CGImage]) {
        // Use the approved preview's checked-in catalog and artwork without duplicating hundreds of assets.
        let directory = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
            .appending(path: "../../../../docs/previews/constant-table", directoryHint: .isDirectory)
            .standardizedFileURL
        let data = try Data(contentsOf: directory.appending(path: "data.json"))
        let snapshot = try #require(try JSONSerialization.jsonObject(with: data) as? [String: Any])
        let sourceSections = try #require(snapshot["sections"] as? [[String: Any]])
        var sections: [ConstantTableSection] = []
        var covers: [String: CGImage] = [:]
        var sequence: UInt64 = 0x4d41494d414944
        for source in sourceSections {
            guard let level = source["level"] as? Double, level >= 14.5 else { continue }
            let label = try #require(source["levelLabel"] as? String)
            let sourceEntries = try #require(source["entries"] as? [[String: Any]])
            var entries: [ConstantTableEntry] = []
            for sourceEntry in sourceEntries {
                sequence = sequence &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
                let random = Int(sequence >> 32)
                let entry = try fixtureEntry(sourceEntry, level: level, random: random)
                entries.append(entry)
                guard covers[entry.imageName] == nil else { continue }
                let url = directory.appending(path: "assets/covers/\(entry.imageName)")
                let imageSource = try #require(CGImageSourceCreateWithURL(url as CFURL, nil))
                let image = try #require(CGImageSourceCreateThumbnailAtIndex(imageSource, 0, [
                    kCGImageSourceCreateThumbnailFromImageAlways: true,
                    kCGImageSourceCreateThumbnailWithTransform: true,
                    kCGImageSourceThumbnailMaxPixelSize: 256
                ] as CFDictionary))
                covers[entry.imageName] = image
            }
            sections.append(ConstantTableSection(levelLabel: label, entries: entries))
        }
        return (sections, covers)
    }

    private func fixtureEntry(_ source: [String: Any], level: Double, random: Int) throws -> ConstantTableEntry {
        let ranks = [100.65, 100.2, 99.75, 99.2, 98.6, 97.3, 95.7, 91.2, 84.5]
        let achievement = random % 6 == 0 ? nil : ranks[(random / 6) % ranks.count] + Double(random % 1000) / 10000
        let combos = ["app", "ap", "fcp", "fc", nil]
        let syncs = ["fsdp", "fsd", "fsp", "fs", "sync", nil]
        return ConstantTableEntry(
            id: try #require(source["id"] as? String),
            songIdentifier: try #require(source["songIdentifier"] as? String),
            songTitle: try #require(source["songTitle"] as? String),
            imageName: try #require(source["imageName"] as? String),
            difficulty: try #require(source["difficulty"] as? String),
            type: try #require(source["type"] as? String), level: level,
            category: try #require(source["category"] as? String), version: source["version"] as? String,
            isFavorite: false, rank: achievement.map { RatingUtils.calculateRank(achievement: $0) },
            fc: achievement == nil ? nil : combos[(random / 7) % combos.count],
            fs: achievement == nil ? nil : syncs[(random / 11) % syncs.count], achievement: achievement
        )
    }
}
