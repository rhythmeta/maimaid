import SwiftUI
import ImageIO

// MARK: - Thumbnail Cache

/// In-memory cache for downsampled song jacket thumbnails.
/// Uses ImageIO to decode at target size directly, avoiding full-resolution decode.
@MainActor
final class ThumbnailCache {
    static let shared = ThumbnailCache()

    /// Target pixel size for thumbnails. 200px covers up to ~9 columns on most devices
    /// at 3x scale (200 / 3 ≈ 66pt). Sharp enough for grid cells.
    private let maxPixelSize: Int = 200

    private let cache = NSCache<NSString, UIImage>()

    private init() {
        cache.countLimit = 600
        cache.totalCostLimit = 100 * 1024 * 1024 // ~100MB
    }

    func cachedThumbnail(for imageName: String) -> UIImage? {
        cache.object(forKey: imageName as NSString)
    }

    func thumbnail(for imageName: String) -> UIImage? {
        if let cached = cachedThumbnail(for: imageName) { return cached }
        guard let image = Self.readThumbnail(imageName, maxPixelSize: maxPixelSize) else { return nil }
        cache.setObject(image, forKey: imageName as NSString, cost: estimatedCost(image))
        return image
    }

    func prepareThumbnail(for imageName: String) async {
        guard cachedThumbnail(for: imageName) == nil,
              let image = await Self.decodeThumbnail(imageName, maxPixelSize: maxPixelSize),
              !Task.isCancelled else { return }
        cache.setObject(image, forKey: imageName as NSString, cost: estimatedCost(image))
    }

    @concurrent
    private static func decodeThumbnail(_ name: String, maxPixelSize: Int) async -> UIImage? {
        guard !Task.isCancelled else { return nil }
        return readThumbnail(name, maxPixelSize: maxPixelSize)
    }

    nonisolated private static func readThumbnail(_ name: String, maxPixelSize: Int) -> UIImage? {
        guard let url = localFileURL(for: name) else { return nil }
        return downsample(fileURL: url, maxPixelSize: maxPixelSize) ?? UIImage(contentsOfFile: url.path)
    }

    /// Evict all cached thumbnails (e.g. on memory warning).
    func evictAll() {
        cache.removeAllObjects()
    }

    // MARK: - Private

    nonisolated private static func localFileURL(for imageName: String) -> URL? {
        let clean = imageName.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return nil }

        let coverURL = URL.documentsDirectory
            .appending(path: "Covers", directoryHint: .isDirectory)
            .appending(path: clean)

        if FileManager.default.fileExists(atPath: coverURL.path) {
            return coverURL
        }

        return nil
    }

    /// Use ImageIO to decode the image directly at the target size.
    /// Much faster and uses much less memory than decoding the full image then scaling.
    nonisolated private static func downsample(fileURL: URL, maxPixelSize: Int) -> UIImage? {
        let sourceOptions: [CFString: Any] = [
            kCGImageSourceShouldCache: false
        ]

        guard let source = CGImageSourceCreateWithURL(fileURL as CFURL, sourceOptions as CFDictionary) else {
            return nil
        }

        let downsampleOptions: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixelSize
        ]

        guard let cgImage = CGImageSourceCreateThumbnailAtIndex(source, 0, downsampleOptions as CFDictionary) else {
            return nil
        }

        return UIImage(cgImage: cgImage)
    }

    private func estimatedCost(_ image: UIImage) -> Int {
        guard let cgImage = image.cgImage else { return 0 }
        return cgImage.bytesPerRow * cgImage.height
    }
}

// MARK: - SongJacketView

struct SongJacketView: View {
    let imageName: String
    var size: CGFloat = 60
    var cornerRadius: CGFloat = 12
    /// When true, uses the downsampled thumbnail cache for better grid scrolling performance.
    var useThumbnail: Bool = true
    @State private var visibleThumbnail: (name: String, image: UIImage?)?

    var body: some View {
        Group {
            if let uiImage = loadImage() {
                Image(uiImage: uiImage)
                    .resizable().scaledToFill()
            } else if useThumbnail && visibleThumbnail?.name != imageName {
                Color.primary.opacity(0.05)
            } else if let url = StaticAssetURL.coverURL(for: imageName) {
                RemoteImage(url: url) {
                    ZStack {
                        Color.primary.opacity(0.05)
                        if !useThumbnail {
                            ProgressView()
                                .scaleEffect(0.5)
                        }
                    }
                }
            } else {
                ZStack {
                    Color.primary.opacity(0.05)
                    if !useThumbnail {
                        Image(systemName: "music.note")
                            .foregroundStyle(.secondary.opacity(0.3))
                    }
                }
            }
        }
        .task(id: useThumbnail ? imageName : nil) {
            guard useThumbnail else { return }
            await ThumbnailCache.shared.prepareThumbnail(for: imageName)
            guard !Task.isCancelled else { return }
            visibleThumbnail = (imageName, ThumbnailCache.shared.cachedThumbnail(for: imageName))
        }
        .onDisappear { visibleThumbnail = nil }
        .frame(width: size, height: size)
        .clipShape(.rect(cornerRadius: cornerRadius))
        .overlay(
            RoundedRectangle(cornerRadius: cornerRadius)
                .stroke(Color.primary.opacity(0.1), lineWidth: useThumbnail ? 0.5 : 1)
        )
    }

    private func loadImage() -> UIImage? {
        if useThumbnail {
            if visibleThumbnail?.name == imageName, let image = visibleThumbnail?.image { return image }
            return ThumbnailCache.shared.cachedThumbnail(for: imageName)
        }

        // Original path: full-resolution image
        if let downloaded = ImageDownloader.shared.loadImage(imageName: imageName) {
            return downloaded
        }

        if let assetImage = UIImage(named: imageName) {
            return assetImage
        }

        return nil
    }
}
