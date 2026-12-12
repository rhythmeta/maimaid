import Foundation
import UIKit

@MainActor
class ImageDownloader {
    static let shared = ImageDownloader()
    private let fileManager = FileManager.default
    private static let imageAcceptHeader = "image/png"
    private let remoteImageCache: NSCache<NSURL, UIImage> = {
        let cache = NSCache<NSURL, UIImage>()
        cache.countLimit = 128
        return cache
    }()
    private let avatarCache: NSCache<NSData, UIImage> = {
        let cache = NSCache<NSData, UIImage>()
        cache.countLimit = 32
        cache.totalCostLimit = 24 * 1024 * 1024
        return cache
    }()
    private var inFlightImageRequests: [URL: Task<UIImage, Error>] = [:]

    private lazy var coversDirectory: URL = {
        let dir = URL.documentsDirectory.appending(path: "Covers", directoryHint: .isDirectory)
        ensureDirectoryExists(at: dir)
        return dir
    }()

    func getCoverUrl(for imageName: String) -> URL {
        let cleanName = imageName.trimmingCharacters(in: .whitespacesAndNewlines)
        return coversDirectory.appending(path: cleanName)
    }

    private func isValidImageName(_ name: String) -> Bool {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        if clean.isEmpty || clean.lowercased() == "n/a" || clean.lowercased() == "n/a " {
            return false
        }
        return true
    }

    func imageExists(imageName: String) -> Bool {
        guard isValidImageName(imageName) else { return false }
        let url = getCoverUrl(for: imageName)
        return fileManager.fileExists(atPath: url.path)
    }

    func downloadImage(from urls: [URL], as imageName: String) async throws -> URL {
        guard isValidImageName(imageName) else {
            throw URLError(.badURL)
        }

        let destinationUrl = getCoverUrl(for: imageName)
        return try await downloadAndSave(from: urls, to: destinationUrl)
    }

    private func downloadAndSave(from urls: [URL], to destinationUrl: URL) async throws -> URL {
        if fileManager.fileExists(atPath: destinationUrl.path) {
            return destinationUrl
        }

        var lastError: Error = URLError(.badURL)
        for url in urls {
            do {
                return try await downloadAndSave(from: url, to: destinationUrl)
            } catch is CancellationError {
                throw CancellationError()
            } catch {
                lastError = error
            }
        }

        throw lastError
    }

    private func downloadAndSave(from url: URL, to destinationUrl: URL) async throws -> URL {
        let (data, _) = try await fetchImageData(from: url)

        try data.write(to: destinationUrl)

        return destinationUrl
    }

    func fetchImage(from url: URL) async throws -> UIImage {
        if let cachedImage = remoteImageCache.object(forKey: url as NSURL) {
            return cachedImage
        }
        if let request = inFlightImageRequests[url] {
            return try await request.value
        }

        let request = Task {
            let (_, image) = try await self.fetchImageData(from: url)
            return image
        }
        inFlightImageRequests[url] = request

        do {
            let image = try await request.value
            remoteImageCache.setObject(image, forKey: url as NSURL)
            inFlightImageRequests[url] = nil
            return image
        } catch {
            inFlightImageRequests[url] = nil
            throw error
        }
    }

    /// Returns an already available remote image without starting or waiting for a request.
    func cachedImage(from url: URL) -> UIImage? {
        if let image = remoteImageCache.object(forKey: url as NSURL) {
            return image
        }

        guard let response = URLCache.shared.cachedResponse(for: imageRequest(for: url)) else {
            return nil
        }
        if let httpResponse = response.response as? HTTPURLResponse, httpResponse.statusCode != 200 {
            return nil
        }
        guard let image = UIImage(data: response.data) else { return nil }

        remoteImageCache.setObject(image, forKey: url as NSURL)
        return image
    }

    private func fetchImageData(from url: URL) async throws -> (Data, UIImage) {
        let (data, response) = try await URLSession.shared.data(for: imageRequest(for: url))

        if let httpResponse = response as? HTTPURLResponse, httpResponse.statusCode != 200 {
            throw URLError(.badServerResponse)
        }

        guard let image = UIImage(data: data) else {
            throw URLError(.cannotDecodeContentData)
        }

        return (data, image)
    }

    private func imageRequest(for url: URL) -> URLRequest {
        var request = URLRequest(url: url)
        request.setValue(Self.imageAcceptHeader, forHTTPHeaderField: "Accept")
        request.setValue(AppKeys.userAgent, forHTTPHeaderField: "User-Agent")
        return request
    }

    // Utility to get image synchronously if it exists, useful for SwiftUI or UIImage(contentsOfFile:)
    func loadImage(imageName: String) -> UIImage? {
        guard isValidImageName(imageName) else { return nil }
        let url = getCoverUrl(for: imageName)
        return UIImage(contentsOfFile: url.path)
    }

    func preparedAvatar(imageData: Data?, presetID: Int?) async -> UIImage? {
        if let imageData {
            let key = imageData as NSData
            if let cached = avatarCache.object(forKey: key) { return cached }
            if let photo = await Self.decodeAvatar(imageData), !Task.isCancelled {
                let cost = photo.cgImage.map { $0.bytesPerRow * $0.height } ?? 0
                avatarCache.setObject(photo, forKey: key, cost: cost)
                return photo
            }
        }
        guard let presetID, !Task.isCancelled else { return nil }
        let path = StaticAssetURL.presetAvatarPath(for: presetID)
        guard let image = try? await CollectibleImageStore.shared.image(for: path) else { return nil }
        return UIImage(cgImage: image)
    }

    @concurrent
    private static func decodeAvatar(_ data: Data) async -> UIImage? {
        guard let image = UIImage(data: data) else { return nil }
        return await image.byPreparingForDisplay() ?? image
    }

    private func ensureDirectoryExists(at directory: URL) {
        guard !fileManager.fileExists(atPath: directory.path) else {
            return
        }
        try? fileManager.createDirectory(at: directory, withIntermediateDirectories: true)
    }
}
