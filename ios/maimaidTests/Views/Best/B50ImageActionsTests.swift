import CoreGraphics
import Foundation
import ImageIO
import Testing
import WebP
@testable import maimaid

struct B50ImageActionsTests {
    @Test("Best 50 sharing creates a WebP file preserving the complete image dimensions")
    func sharesRealWebPImage() async throws {
        let context = try #require(CGContext(
            data: nil, width: 37, height: 23, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        context.setFillColor(CGColor(red: 0.3, green: 0.6, blue: 0.9, alpha: 1))
        context.fill(CGRect(x: 0, y: 0, width: 37, height: 23))
        context.setFillColor(CGColor(red: 0.9, green: 0.4, blue: 0.2, alpha: 1))
        context.fill(CGRect(x: 3, y: 2, width: 15, height: 12))
        let image = try #require(context.makeImage())

        let url = try await B50ImageActions.prepareShare(image: image)
        defer { B50ImageActions.cleanupShareFile(url) }
        let data = try Data(contentsOf: url)
        #expect(url.pathExtension == "webp")
        #expect(url.lastPathComponent.hasPrefix("maimaid-b50-"))
        #expect(data.starts(with: Data("RIFF".utf8)))
        #expect(data.dropFirst(8).starts(with: Data("WEBP".utf8)))
        #expect(data == (try WebPEncoder().encode(normalizing: image, config: .preset(.picture, quality: 90))))
        let features = try WebPImageInspector.inspect(data)
        #expect(features.width == 37)
        #expect(features.height == 23)
        let source = try #require(CGImageSourceCreateWithURL(url as CFURL, nil))
        let decoded = try #require(CGImageSourceCreateImageAtIndex(source, 0, nil))
        #expect(decoded.width == 37)
        #expect(decoded.height == 23)

        B50ImageActions.cleanupShareFile(url)
        #expect(FileManager.default.fileExists(atPath: url.path) == false)
    }

    @Test("Best 50 share cleanup preserves unrelated temporary files")
    func preservesUnownedFiles() throws {
        let url = URL.temporaryDirectory.appending(path: "b50-\(UUID()).webp")
        try Data([1, 2, 3]).write(to: url)
        defer { try? FileManager.default.removeItem(at: url) }

        B50ImageActions.cleanupShareFile(url)

        #expect(FileManager.default.fileExists(atPath: url.path))
    }
}
