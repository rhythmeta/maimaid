import CoreGraphics
import Foundation

/// Encodes the fixed-size export away from the main actor and owns its temporary share files.
nonisolated enum ConstantTableImageActions {
    static let webPQuality: Float = 80

    static func prepareShare(image: CGImage) async throws -> URL {
        try await WebPImageEncoder.prepareShare(image: image, quality: webPQuality, filenamePrefix: "constant-table")
    }

    /// Call when the share sheet finishes or is dismissed. Only files created by this feature qualify.
    static func cleanupShareFile(_ url: URL) {
        WebPImageEncoder.cleanupShareFile(url)
    }
}
