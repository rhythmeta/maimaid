import Foundation
import CoreGraphics
import ImageIO

/// Decode each jacket once at its exported size rather than retaining full-resolution originals.
struct B50ExportImages {
    let covers: [String: CGImage]
    let avatar: CGImage?

    init(entries: [RatingUtils.RatingEntry], avatarData: Data?, covers: [String: CGImage]? = nil) {
        if let covers {
            self.covers = covers
        } else {
            var loaded: [String: CGImage] = [:]
            for name in Set(entries.compactMap(\.imageName)) {
                guard ImageDownloader.shared.imageExists(imageName: name) else { continue }
                let url = ImageDownloader.shared.getCoverUrl(for: name)
                guard let source = CGImageSourceCreateWithURL(url as CFURL, nil),
                      let image = Self.thumbnail(source, size: 256) else { continue }
                loaded[name] = image
            }
            self.covers = loaded
        }
        if let avatarData, let source = CGImageSourceCreateWithData(avatarData as CFData, nil) {
            avatar = Self.thumbnail(source, size: 256)
        } else {
            avatar = nil
        }
    }

    private static func thumbnail(_ source: CGImageSource, size: Int) -> CGImage? {
        guard CGImageSourceGetCount(source) > 0 else { return nil }
        return CGImageSourceCreateThumbnailAtIndex(source, 0, [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: size,
            kCGImageSourceShouldCacheImmediately: true
        ] as CFDictionary)
    }
}
