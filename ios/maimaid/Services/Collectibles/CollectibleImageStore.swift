import CoreGraphics
import Foundation
import ImageIO

actor CollectibleImageStore {
    static let shared = CollectibleImageStore()

    private let assets: CollectibleAssets
    private let legacyIcons: URL
    private let memory = NSCache<NSString, CGImage>()
    private var inFlight: [String: Task<CGImage, Error>] = [:]

    init(
        assets: CollectibleAssets = CollectibleAssets(),
        legacyIcons: URL = URL.documentsDirectory.appending(path: "Icons", directoryHint: .isDirectory)
    ) {
        self.assets = assets
        self.legacyIcons = legacyIcons
        memory.totalCostLimit = 48 * 1024 * 1024
    }

    func image(for path: String) async throws -> CGImage {
        try Task.checkCancellation()
        if let cached = memory.object(forKey: path as NSString) { return cached }
        if let task = inFlight[path] { return try await task.value }
        guard let url = file(for: path) else { throw URLError(.badURL) }

        // An individual cell disappearing must not cancel another consumer's download.
        let task = Task {
            if let cached = cachedImage(for: path, file: url) { return cached.image }
            let accept = path.hasSuffix(".png") ? "image/png" : "image/webp"
            let data = try await assets.download(path, accept: accept)
            guard let image = Self.decode(data) else { throw URLError(.cannotDecodeContentData) }
            try assets.write(data, to: url)
            return image
        }
        inFlight[path] = task
        defer { inFlight[path] = nil }
        let image = try await task.value
        memory.setObject(image, forKey: path as NSString, cost: image.bytesPerRow * image.height)
        return image
    }

    /// Export snapshots are synchronous and must never wait on a network request.
    nonisolated func cachedAvatarData(id: Int) -> Data? {
        let path = StaticAssetURL.presetAvatarPath(for: id)
        guard let url = file(for: path) else { return nil }
        return cachedImage(for: path, file: url)?.data
    }

    private nonisolated func cachedImage(for path: String, file: URL) -> (image: CGImage, data: Data)? {
        var candidates = [file]
        // Existing installs may have already downloaded all avatars. Reuse those PNGs in place.
        if path.hasPrefix("icon/") {
            candidates.append(legacyIcons.appending(path: String(path.dropFirst("icon/".count))))
        }
        for candidate in candidates {
            if let data = try? Data(contentsOf: candidate), let image = Self.decode(data) { return (image, data) }
        }
        return nil
    }

    private nonisolated func file(for path: String) -> URL? {
        guard let match = path.wholeMatch(of: /([a-z]+)\/([1-9][0-9]*)\.(png|webp)/),
              let kind = CollectibleKind(rawValue: String(match.1)), Int(match.2) != nil,
              match.3 == (kind == .icon ? "png" : "webp") else { return nil }
        return assets.directory.appending(path: path.replacing("/", with: "_"))
    }

    private nonisolated static func decode(_ data: Data) -> CGImage? {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              CGImageSourceGetStatus(source) == .statusComplete else { return nil }
        let options = [kCGImageSourceShouldCacheImmediately: true] as CFDictionary
        return CGImageSourceCreateImageAtIndex(source, 0, options)
    }
}
