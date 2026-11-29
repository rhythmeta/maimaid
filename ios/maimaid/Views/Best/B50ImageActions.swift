import CoreGraphics
import Foundation

nonisolated enum B50ImageActions {
    static let webPQuality: Float = 90

    static func prepareShare(image: CGImage) async throws -> URL {
        try await WebPImageEncoder.prepareShare(image: image, quality: webPQuality, filenamePrefix: "b50")
    }

    static func cleanupShareFile(_ url: URL) {
        WebPImageEncoder.cleanupShareFile(url)
    }
}
