import Foundation
import Testing
import UIKit
@testable import maimaid

@MainActor
struct B50ExportProfileSnapshotTests {
    @Test("Export metadata remains tied to the captured profile")
    func capturesProfileValues() throws {
        let avatar = try avatarData()
        let profile = UserProfile(name: "Original", server: "intl", avatarData: avatar)
        let snapshot = B50ExportProfileSnapshot(profile: profile, config: nil)

        profile.name = "Changed"
        profile.server = "cn"
        profile.avatarData = nil

        #expect(snapshot.userName == "Original")
        #expect(snapshot.server == "intl")
        #expect(snapshot.avatarData == avatar)
    }

    @Test("A profile without an avatar never inherits another profile's legacy avatar")
    func activeProfileDoesNotUseLegacyMetadata() throws {
        let config = SyncConfig()
        config.userName = "Legacy"
        config.avatarData = try avatarData()
        let profile = UserProfile(name: "Current", server: "usa")

        let snapshot = B50ExportProfileSnapshot(profile: profile, config: config)

        #expect(snapshot.userName == "Current")
        #expect(snapshot.server == "usa")
        #expect(snapshot.avatarData == nil)
    }

    @Test("Unmigrated settings supply export metadata only when no profile exists")
    func usesLegacyMetadataWithoutProfile() throws {
        let config = SyncConfig()
        config.userName = "Legacy"
        config.avatarData = try avatarData()

        let snapshot = B50ExportProfileSnapshot(profile: nil, config: config)

        #expect(snapshot.userName == "Legacy")
        #expect(snapshot.server == "jp")
        #expect(snapshot.avatarData == config.avatarData)
    }

    @Test("An uncached or invalid remote avatar immediately uses the renderer fallback")
    func missingAvatarUsesFallback() throws {
        let url = try #require(URL(string: "https://example.invalid/\(UUID().uuidString).png"))
        let profile = UserProfile(avatarData: Data("invalid".utf8), avatarUrl: url.absoluteString)

        let snapshot = B50ExportProfileSnapshot(profile: profile, config: nil)

        #expect(snapshot.avatarData == nil)
        #expect(ImageDownloader.shared.cachedImage(from: url) == nil)
    }

    @Test("Export uses a cached remote avatar without requiring a request")
    func usesCachedRemoteAvatar() throws {
        let url = try #require(URL(string: "https://example.invalid/\(UUID().uuidString).png"))
        let request = imageRequest(for: url)
        let response = try #require(HTTPURLResponse(url: url, statusCode: 200, httpVersion: nil, headerFields: nil))
        let data = try avatarData()
        URLCache.shared.storeCachedResponse(CachedURLResponse(response: response, data: data), for: request)
        defer { URLCache.shared.removeCachedResponse(for: request) }

        let profile = UserProfile(avatarUrl: url.absoluteString)
        let snapshot = B50ExportProfileSnapshot(profile: profile, config: nil)

        let image = try #require(snapshot.avatarData.flatMap(UIImage.init(data:)))
        #expect(image.size == CGSize(width: 1, height: 1))
    }

    @Test("A cached HTTP error cannot become an export avatar")
    func cachedHTTPErrorUsesFallback() throws {
        let url = try #require(URL(string: "https://example.invalid/\(UUID().uuidString).png"))
        let request = imageRequest(for: url)
        let response = try #require(HTTPURLResponse(url: url, statusCode: 404, httpVersion: nil, headerFields: nil))
        URLCache.shared.storeCachedResponse(CachedURLResponse(response: response, data: try avatarData()), for: request)
        defer { URLCache.shared.removeCachedResponse(for: request) }

        #expect(ImageDownloader.shared.cachedImage(from: url) == nil)
    }

    private func avatarData() throws -> Data {
        let encoded = """
        iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=
        """
        return try #require(Data(base64Encoded: encoded))
    }

    private func imageRequest(for url: URL) -> URLRequest {
        var request = URLRequest(url: url)
        request.setValue("image/png", forHTTPHeaderField: "Accept")
        request.setValue(AppKeys.userAgent, forHTTPHeaderField: "User-Agent")
        return request
    }
}
