import CoreGraphics
import Foundation
import Testing
import WebP
@testable import maimaid

struct ConstantTableImageActionsTests {
    @Test("The constant table shares real WebP at quality 80 and preserves the complete canvas")
    func shareFilePreservesImage() async throws {
        let context = try #require(CGContext(
            data: nil, width: 28, height: 17, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        context.setFillColor(CGColor(red: 0.3, green: 0.6, blue: 0.9, alpha: 1))
        context.fill(CGRect(x: 0, y: 0, width: 28, height: 17))
        let image = try #require(context.makeImage())

        let url = try await ConstantTableImageActions.prepareShare(image: image)
        defer { ConstantTableImageActions.cleanupShareFile(url) }
        let data = try Data(contentsOf: url)
        let features = try WebPImageInspector.inspect(data)
        #expect(url.pathExtension == "webp")
        #expect(String(bytes: data.prefix(4), encoding: .utf8) == "RIFF")
        #expect(String(bytes: data.dropFirst(8).prefix(4), encoding: .utf8) == "WEBP")
        #expect(features.width == 28)
        #expect(features.height == 17)
        #expect(data == (try WebPEncoder().encode(normalizing: image, config: .preset(.picture, quality: 80))))

        ConstantTableImageActions.cleanupShareFile(url)
        #expect(!FileManager.default.fileExists(atPath: url.path))
    }

    @Test("Share cleanup preserves unrelated temporary files")
    func cleanupIsScopedToOwnedFiles() throws {
        let url = URL.temporaryDirectory.appending(path: "maimaid-constant-table-\(UUID()).webp")
        try Data([1, 2, 3]).write(to: url)
        defer { try? FileManager.default.removeItem(at: url) }

        ConstantTableImageActions.cleanupShareFile(url)

        #expect(FileManager.default.fileExists(atPath: url.path))
    }
}
