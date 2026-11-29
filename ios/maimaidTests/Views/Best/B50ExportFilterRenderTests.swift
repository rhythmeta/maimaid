import CoreGraphics
import Foundation
import ImageIO
import SwiftUI
import Testing
import UniformTypeIdentifiers
@testable import maimaid

@MainActor
@Suite(.serialized)
struct B50ExportFilterRenderTests {
    @Test("Filtered exports keep neutral separators and colored values in both themes", arguments: [false, true])
    func rendersNeutralSeparators(dark: Bool) throws {
        let filters = BestTableFilterSettings(
            selectedDifficulties: ["basic", "master"], minLevel: 13.7, maxLevel: 14.5,
            selectedFC: ["AP", "FC"], selectedFS: ["FDX", "FS"]
        )
        let document = document(filters: filters)
        let summary = try #require(document.filterSummary)
        let image = try render(filters: filters, dark: dark)
        #expect(image.width == 3840)
        #expect(image.height == Int((document.height * scale).rounded()))
        #expect(summary.backgroundBottom == 292)
        #expect(summary.texts.contains { $0.text == "13.7 – 14.5" && $0.tone == .primary })
        let background = dark ? B50ExportTestPixel(17, 19, 22) : B50ExportTestPixel(246, 246, 246)
        let card = dark ? B50ExportTestPixel(29, 32, 38) : B50ExportTestPixel(255, 255, 255)
        let primary = dark ? B50ExportTestPixel(238, 240, 242) : B50ExportTestPixel(41, 41, 41)
        #expect(try pixels(image, in: CGRect(x: 390, y: 228, width: 20, height: 1))
            .contains { $0.distance(to: background) >= 7 })
        #expect(try pixels(image, in: CGRect(x: 280, y: document.sectionTop + 84, width: 1, height: 1))
            .allSatisfy { $0.distance(to: card) <= 4 })

        let separators = summary.texts.filter { $0.text.hasPrefix(" / ") }
        #expect(separators.count == 3)
        var typography = B50ExportTypography()
        for run in separators {
            let prefixWidth = typography.measure(" / ", size: run.size, weight: run.weight)
            let separatorPixels = try pixels(image, in: CGRect(
                x: run.x, y: run.baseline - run.size, width: prefixWidth, height: run.size + 2
            ))
            #expect(separatorPixels.contains { $0.distance(to: primary) <= 8 },
                    "The separator before \(run.text) must use the theme's primary text color.")
            let value = String(run.text.dropFirst(3))
            let valueWidth = typography.measure(value, size: run.size, weight: run.weight)
            let valuePixels = try pixels(image, in: CGRect(
                x: run.x + prefixWidth, y: run.baseline - run.size, width: valueWidth, height: run.size + 2
            ))
            #expect(valuePixels.contains { $0.channelSpread >= 25 }, "The option must retain its color.")
        }
        try dump(image, name: dark ? "filters-dark" : "filters-light")
    }

    @Test("Dense filters render all seven localized groups and wrap before the score cards", arguments: [
        ("en", "Filtered scores"), ("zh-Hans", "筛选成绩"),
        ("zh-Hant", "篩選成績"), ("ja", "絞り込み結果")
    ])
    func rendersLocalizedDenseFilters(locale: String, title: String) throws {
        let document = document(filters: denseFilters(), locale: locale)
        let summary = try #require(document.filterSummary)
        #expect(document.labels.filterTitle == title)
        #expect(summary.texts.filter { $0.size == 9.5 }.count == 8)
        #expect(summary.texts.contains { $0.text == "13.7 – 14.5" })
        #expect(summary.backgroundBottom >= 314)
        #expect(document.sectionTop == summary.backgroundBottom + 24)
        let image = try render(filters: denseFilters(), locale: locale)
        let headerPixels = try pixels(image, in: CGRect(x: 58, y: 237, width: 130, height: 16))
        #expect(headerPixels.contains { $0.distance(to: B50ExportTestPixel(41, 41, 41)) <= 8 })
        #expect(image.height == Int((document.height * scale).rounded()))
        try dump(image, name: "filters-\(locale)")
    }

    @Test("Long category filters expand the image without clipping the last line")
    func rendersWrappedCategory() throws {
        let filters = BestTableFilterSettings(selectedCategories: [String(repeating: "日本語分类音楽", count: 80)])
        let document = document(filters: filters)
        let summary = try #require(document.filterSummary)
        #expect(summary.backgroundBottom > 336)
        #expect((summary.backgroundBottom - 292).truncatingRemainder(dividingBy: 22) == 0)
        let last = try #require(summary.texts.last)
        let image = try render(filters: filters, dark: true)
        #expect(image.height == Int((document.height * scale).rounded()))
        let lastLine = try pixels(image, in: CGRect(x: last.x, y: last.baseline - 12, width: 100, height: 14))
        #expect(lastLine.contains { $0.distance(to: B50ExportTestPixel(238, 240, 242)) <= 8 })
        try dump(image, name: "filters-wrapped-category")
    }

    @Test("Theoretical exports ignore stored filters and consistently use version constants")
    func rendersTheoreticalConfiguration() throws {
        let document = document(filters: denseFilters(), theoretical: true, mode: .fitted)
        let summary = try #require(document.filterSummary)
        #expect(summary.backgroundBottom == 267)
        #expect(summary.texts.map(\.text) == [document.labels.theoreticalTitle, document.labels.versionConstant])
        let actual = try render(filters: denseFilters(), theoretical: true, mode: .fitted)
        let reference = try render(theoretical: true, mode: .version)
        #expect(actual.width == reference.width)
        #expect(actual.height == reference.height)
        let actualBytes = try #require(actual.dataProvider?.data) as Data
        let referenceBytes = try #require(reference.dataProvider?.data) as Data
        #expect(actualBytes == referenceBytes)
        try dump(actual, name: "filters-theoretical")
    }

    private let scale = B50ExportLayout.outputWidth / B50ExportLayout.width
    private let date = Date(timeIntervalSince1970: 1_796_000_000)
    private let entry = RatingUtils.RatingEntry(
        songId: 1, songIdentifier: "filter-render-fixture", songTitle: "Filter render fixture",
        imageName: nil, achievement: 100.5, rating: 315, level: 14,
        diff: "master", type: "dx", dxScore: 999, maxDxScore: 1000, fc: "app", fs: "fsdp"
    )

    private func denseFilters() -> BestTableFilterSettings {
        BestTableFilterSettings(
            selectedDifficulties: ["basic", "advanced", "expert", "master", "remaster"],
            minLevel: 13.7, maxLevel: 14.5,
            selectedCategories: ["POPS＆アニメ", "niconico＆ボーカロイド", "東方Project", "ゲーム＆バラエティ", "maimai"],
            selectedTypes: ["dx", "std"],
            selectedRanks: ["SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D"],
            selectedDXStars: [0, 1, 2, 3, 4, 5], selectedFC: ["AP+", "AP", "FC+", "FC"],
            selectedFS: ["FDX+", "FDX", "FS+", "FS", "SYNC"]
        )
    }

    private func document(
        filters: BestTableFilterSettings = BestTableFilterSettings(), theoretical: Bool = false,
        mode: Best50ConstantMode = .server, locale: String = "en"
    ) -> B50ExportDocument {
        B50ExportDocument(
            b35: [entry], b15: [entry], totalRating: 630, userName: "Filter player",
            currentVersion: "PRiSM PLUS", constantMode: mode, server: "cn", filters: filters,
            theoretical: theoretical, locale: Locale(identifier: locale), date: date
        )
    }

    private func render(
        filters: BestTableFilterSettings = BestTableFilterSettings(), dark: Bool = false,
        theoretical: Bool = false, mode: Best50ConstantMode = .server, locale: String = "en"
    ) throws -> CGImage {
        try #require(B50ExportView.renderCGImage(
            b35: [entry], b15: [entry], totalRating: 630, userName: "Filter player",
            currentVersion: "PRiSM PLUS", constantMode: mode, colorScheme: dark ? .dark : .light,
            server: "cn", filters: filters, theoretical: theoretical,
            locale: Locale(identifier: locale), date: date, coverImages: [:]
        ))
    }

    private func pixels(_ image: CGImage, in rect: CGRect) throws -> [B50ExportTestPixel] {
        let crop = try #require(image.cropping(to: CGRect(
            x: rect.minX * scale, y: rect.minY * scale, width: rect.width * scale, height: rect.height * scale
        ).integral))
        var bytes = [UInt8](repeating: 0, count: crop.width * crop.height * 4)
        let colorSpace = try #require(CGColorSpace(name: CGColorSpace.sRGB))
        let context = try #require(CGContext(
            data: &bytes, width: crop.width, height: crop.height, bitsPerComponent: 8,
            bytesPerRow: crop.width * 4, space: colorSpace,
            bitmapInfo: CGBitmapInfo.byteOrder32Big.rawValue | CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        context.draw(crop, in: CGRect(x: 0, y: 0, width: crop.width, height: crop.height))
        return stride(from: 0, to: bytes.count, by: 4).map {
            B50ExportTestPixel(Int(bytes[$0]), Int(bytes[$0 + 1]), Int(bytes[$0 + 2]))
        }
    }

    private func dump(_ image: CGImage, name: String) throws {
        let directory = FileManager.default.temporaryDirectory
            .appending(path: "b50-render-check", directoryHint: .isDirectory)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let url = directory.appending(path: "\(name).png")
        let data = NSMutableData()
        let destination = try #require(CGImageDestinationCreateWithData(
            data, UTType.png.identifier as CFString, 1, nil
        ))
        CGImageDestinationAddImage(destination, image, nil)
        try #require(CGImageDestinationFinalize(destination))
        try (data as Data).write(to: url, options: .atomic)
        print("Best 50 filter render dump: \(url.path)")
    }
}
