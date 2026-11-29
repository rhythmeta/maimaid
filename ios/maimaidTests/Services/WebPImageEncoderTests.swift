import CoreGraphics
import Foundation
import Testing
import WebP
@testable import maimaid

struct WebPImageEncoderTests {
    @Test("Both export qualities reach libwebp's picture preset unchanged", arguments: [Float(80), Float(90)])
    func usesRequestedQuality(quality: Float) throws {
        let image = try patternedImage()

        let actual = try WebPImageEncoder.encode(image: image, quality: quality)
        let expected = try WebPEncoder().encode(normalizing: image, config: .preset(.picture, quality: quality))
        let otherQuality: Float = quality == 80 ? 90 : 80
        let different = try WebPImageEncoder.encode(image: image, quality: otherQuality)

        #expect(actual == expected)
        #expect(actual != different)
        let features = try WebPImageInspector.inspect(actual)
        #expect(features.width == image.width)
        #expect(features.height == image.height)
    }

    @Test("Normalization preserves BGRA channel order, transparency, and vertical orientation")
    func normalizesDrawingPixels() throws {
        let width = 64
        let height = 96
        var bytes = Data()
        for row in 0..<height {
            for _ in 0..<width {
                bytes.append(contentsOf: row < height / 2 ? [0, 0, 128, 128] : [128, 0, 0, 128])
            }
        }
        let provider = try #require(CGDataProvider(data: bytes as CFData))
        let image = try #require(CGImage(
            width: width, height: height, bitsPerComponent: 8, bitsPerPixel: 32, bytesPerRow: width * 4,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGBitmapInfo(rawValue:
                CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue
            ),
            provider: provider, decode: nil, shouldInterpolate: false, intent: .defaultIntent
        ))

        let data = try WebPImageEncoder.encode(image: image, quality: 90)
        let pixels = try WebPDecoder().decode(data, options: WebPDecoderOptions(), format: .rgba)
        let upper = (16 * width + 32) * 4
        let lower = (80 * width + 32) * 4
        #expect(pixels[upper] > 240)
        #expect(pixels[upper + 1] < 15)
        #expect(pixels[upper + 2] < 15)
        #expect(abs(Int(pixels[upper + 3]) - 128) <= 1)
        #expect(pixels[lower] < 15)
        #expect(pixels[lower + 1] < 15)
        #expect(pixels[lower + 2] > 240)
        #expect(abs(Int(pixels[lower + 3]) - 128) <= 1)
    }

    @Test("Share files stay inside the owned directory even with a path-like caller prefix")
    func sanitizesFilenameAndCleansOwnedFile() async throws {
        let image = try patternedImage()
        let url = try await WebPImageEncoder.prepareShare(image: image, quality: 90, filenamePrefix: "../b50/..")
        defer { WebPImageEncoder.cleanupShareFile(url) }

        let expectedDirectory = URL.temporaryDirectory.appending(path: "image-exports")
        #expect(url.deletingLastPathComponent().standardizedFileURL.path == expectedDirectory.standardizedFileURL.path)
        #expect(url.pathExtension == "webp")
        #expect(url.lastPathComponent.hasPrefix("maimaid-b50-"))
        let data = try Data(contentsOf: url)
        #expect(String(bytes: data.prefix(4), encoding: .utf8) == "RIFF")
        #expect(String(bytes: data.dropFirst(8).prefix(4), encoding: .utf8) == "WEBP")
        #expect(data == (try WebPImageEncoder.encode(image: image, quality: 90)))

        WebPImageEncoder.cleanupShareFile(url)
        #expect(!FileManager.default.fileExists(atPath: url.path))
    }

    @Test("Cleanup preserves files without the encoder's ownership marker")
    func preservesUnownedFileInsideExportDirectory() throws {
        let directory = URL.temporaryDirectory.appending(path: "image-exports")
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let url = directory.appending(path: "unrelated-\(UUID()).webp")
        try Data([1, 2, 3]).write(to: url)
        defer { try? FileManager.default.removeItem(at: url) }

        WebPImageEncoder.cleanupShareFile(url)

        #expect(FileManager.default.fileExists(atPath: url.path))
    }

    private func patternedImage() throws -> CGImage {
        let context = try #require(CGContext(
            data: nil, width: 64, height: 48, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        for row in 0..<48 {
            for column in 0..<64 {
                let red = CGFloat((row * 37 + column * 19) % 256) / 255
                let green = CGFloat((row * 13 + column * 47) % 256) / 255
                let blue = CGFloat((row * 53 + column * 7) % 256) / 255
                context.setFillColor(CGColor(red: red, green: green, blue: blue, alpha: 1))
                context.fill(CGRect(x: column, y: row, width: 1, height: 1))
            }
        }
        return try #require(context.makeImage())
    }
}
