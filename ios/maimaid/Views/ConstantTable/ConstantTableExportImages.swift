import CoreGraphics
import Foundation
import ImageIO

/// Decode each distinct jacket at its exported size, rather than retaining every original.
struct ConstantTableExportImages {
    let covers: [String: CGImage]

    init(entries: [ConstantTableEntry], covers: [String: CGImage]? = nil) {
        if let covers {
            self.covers = covers
            return
        }
        var loaded: [String: CGImage] = [:]
        for name in Set(entries.map(\.imageName)) {
            guard ImageDownloader.shared.imageExists(imageName: name) else { continue }
            let url = ImageDownloader.shared.getCoverUrl(for: name)
            guard let source = CGImageSourceCreateWithURL(url as CFURL, nil),
                  CGImageSourceGetCount(source) > 0,
                  let image = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                    kCGImageSourceCreateThumbnailFromImageAlways: true,
                    kCGImageSourceCreateThumbnailWithTransform: true,
                    kCGImageSourceThumbnailMaxPixelSize: 256,
                    kCGImageSourceShouldCacheImmediately: true
                  ] as CFDictionary) else { continue }
            loaded[name] = image
        }
        self.covers = loaded
    }
}
