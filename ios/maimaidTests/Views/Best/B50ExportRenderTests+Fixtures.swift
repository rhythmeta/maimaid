import CoreGraphics
import Foundation
import ImageIO
import Testing
@testable import maimaid

extension B50ExportRenderTests {
    func fixtureEntries() throws -> B50ExportTestFixture {
        let data = try Data(contentsOf: fixtureURL("songs", extension: "json"))
        let songs = try #require(try JSONSerialization.jsonObject(with: data) as? [[String: Any]])
        var b35: [RatingUtils.RatingEntry] = []
        var b15: [RatingUtils.RatingEntry] = []
        var covers: [String: CGImage] = [:]
        let achievements = [100.8, 100.25, 99.8, 99.2, 98.7]
        let dxRates = [0.88, 0.91, 0.94, 0.96, 0.99]
        let fullCombos = ["fc", "fcp", "ap", "app", nil]
        let fullSyncs = ["fs", "fsp", "fsd", "fsdp", nil]
        for (songIndex, song) in songs.enumerated() {
            let title = try #require(song["title"] as? String)
            let isNew = try #require(song["isNew"] as? Bool)
            let imageName = try #require(song["image"] as? String)
            let charts = try #require(song["charts"] as? [[String: Any]])
            let imageURL = try fixtureURL(String(imageName.dropLast(4)), extension: "jpg")
            let imageSource = try #require(CGImageSourceCreateWithURL(imageURL as CFURL, nil))
            covers[imageName] = try #require(CGImageSourceCreateImageAtIndex(imageSource, 0, nil))
            for (chartIndex, chart) in charts.enumerated() {
                let songID = try #require(chart["id"] as? Int)
                let level = try #require(chart["level"] as? Double)
                let difficulty = try #require(chart["difficulty"] as? String)
                let type = try #require(chart["type"] as? String)
                let maximum = try #require(chart["notes"] as? Int) * 3
                let index = chartIndex % achievements.count
                let entry = RatingUtils.RatingEntry(
                    songId: songID, songIdentifier: "render-fixture-\(songIndex)", songTitle: title,
                    imageName: imageName, achievement: achievements[index],
                    rating: RatingUtils.calculateRating(internalLevel: level, achievement: achievements[index]),
                    level: level, diff: difficulty, type: type,
                    dxScore: Int(Double(maximum) * dxRates[index]), maxDxScore: maximum,
                    fc: fullCombos[index], fs: fullSyncs[index]
                )
                if isNew { b15.append(entry) } else { b35.append(entry) }
            }
        }
        return B50ExportTestFixture(b35: b35, b15: b15, covers: covers)
    }

    private func fixtureURL(_ name: String, extension fileExtension: String) throws -> URL {
        let testBundle = Bundle.allBundles.first { $0.bundleURL.lastPathComponent == "maimaidTests.xctest" }
        if let url = testBundle?.url(forResource: name, withExtension: fileExtension) { return url }
        // Match the existing chart-fixture fallback when running from the source checkout.
        let directory = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
            .appending(path: "../../Fixtures/Best50", directoryHint: .isDirectory)
        let url = directory.appending(path: fileExtension == "jpg" ? "covers/\(name).jpg" : "\(name).\(fileExtension)")
            .standardizedFileURL
        try #require(FileManager.default.fileExists(atPath: url.path), "Missing Best 50 fixture: \(url.path)")
        return url
    }

}
