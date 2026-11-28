import CoreGraphics
import CoreText
import Foundation
import Testing
@testable import maimaid

extension B50ExportRenderTests {
    func emptyCanvas() throws -> B50ExportCanvas {
        let document = B50ExportDocument(
            b35: [], b15: [], totalRating: 0, userName: nil, currentVersion: nil,
            constantMode: .server, server: "jp", locale: Locale(identifier: "en"), date: Self.date
        )
        let colorSpace = try #require(CGColorSpace(name: CGColorSpace.sRGB))
        let context = try #require(CGContext(
            data: nil, width: 2, height: 2, bitsPerComponent: 8, bytesPerRow: 8,
            space: colorSpace,
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        return B50ExportCanvas(
            context: context, document: document,
            images: B50ExportImages(entries: [], avatarData: nil, covers: [:]),
            palette: B50ExportPalette(dark: true)
        )
    }

    func uniformRatingEntry(
        _ source: RatingUtils.RatingEntry, level: Double, rating: Int
    ) -> RatingUtils.RatingEntry {
        RatingUtils.RatingEntry(
            songId: source.songId, songIdentifier: source.songIdentifier,
            songTitle: source.songTitle, imageName: source.imageName,
            achievement: 100.5, rating: rating, level: level, diff: source.diff, type: source.type,
            dxScore: source.dxScore, maxDxScore: source.maxDxScore
        )
    }

    func verifyCenteredInk(
        _ image: CGImage, left: CGFloat, center: CGFloat, bounds: CGRect,
        sourceLocation: SourceLocation = #_sourceLocation
    ) throws {
        let scale = CGFloat(image.width) / B50ExportLayout.width
        let region = CGRect(
            x: (left + bounds.minX - 2) * scale,
            y: (center - bounds.height / 2 - 2) * scale,
            width: (bounds.width + 4) * scale, height: (bounds.height + 4) * scale
        ).integral
        let cropped = try #require(image.cropping(to: region), sourceLocation: sourceLocation)
        let bytes = try rgbaBytes(cropped)
        let inkRows = (0..<cropped.height).filter { row in
            let start = row * cropped.width * 4
            return stride(from: start, to: start + cropped.width * 4, by: 4).contains { offset in
                Int(bytes[offset]) + Int(bytes[offset + 1]) + Int(bytes[offset + 2]) >= 384
            }
        }
        let first = try #require(inkRows.first, sourceLocation: sourceLocation)
        let last = try #require(inkRows.last, sourceLocation: sourceLocation)
        let actualHeight = CGFloat(last - first + 1)
        let actualCenter = CGFloat(first + last + 1) / 2
        #expect(abs(actualHeight - bounds.height * scale) <= 2, sourceLocation: sourceLocation)
        #expect(abs(actualCenter - CGFloat(cropped.height) / 2) <= 1, sourceLocation: sourceLocation)
        #expect(first >= 2 && last < cropped.height - 2, sourceLocation: sourceLocation)
    }

}
