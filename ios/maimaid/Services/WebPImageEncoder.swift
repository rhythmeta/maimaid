import CoreGraphics
import Foundation
import WebP

/// Shared WebP encoding and temporary-file ownership for image exports.
nonisolated enum WebPImageEncoder {
    private static let exportDirectory = URL.temporaryDirectory.appending(path: "image-exports")
    private static let filenameNamespace = "maimaid-"

    /// Drawing exports can use premultiplied BGRA or extended color; normalize before encoding.
    static func encode(image: CGImage, quality: Float) throws -> Data {
        try WebPEncoder().encode(normalizing: image, config: .preset(.picture, quality: quality))
    }

    @concurrent
    static func prepareShare(image: CGImage, quality: Float, filenamePrefix: String) async throws -> URL {
        try Task.checkCancellation()
        let data = try encode(image: image, quality: quality)
        try Task.checkCancellation()
        try FileManager.default.createDirectory(at: exportDirectory, withIntermediateDirectories: true)
        let safePrefix = filenamePrefix.filter { $0.isASCII && ($0.isLetter || $0.isNumber || $0 == "-") }
        let prefix = safePrefix.isEmpty ? "image" : String(safePrefix.prefix(64))
        let filename = "\(filenameNamespace)\(prefix)-\(UUID()).webp"
        let url = exportDirectory.appending(path: filename)
        do {
            try data.write(to: url, options: .atomic)
            try Task.checkCancellation()
            return url
        } catch {
            cleanupShareFile(url)
            throw error
        }
    }

    /// Dismissal and cancellation may only remove files with this encoder's directory and name format.
    static func cleanupShareFile(_ url: URL) {
        let stem = url.deletingPathExtension().lastPathComponent
        guard url.isFileURL,
              url.deletingLastPathComponent().standardizedFileURL == exportDirectory.standardizedFileURL,
              url.pathExtension == "webp", stem.hasPrefix(filenameNamespace),
              stem.count > filenameNamespace.count + 37,
              stem.dropLast(36).last == "-", UUID(uuidString: String(stem.suffix(36))) != nil else { return }
        try? FileManager.default.removeItem(at: url)
    }
}
