import Foundation

struct StaticAssetConfiguration: Decodable, Sendable {
    let coverBaseUrl: String
    let coverFallbackBaseUrl: String?
}
