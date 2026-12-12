import CoreGraphics
import Foundation
import Testing
@testable import maimaid

@MainActor
struct CollectibleImageStoreTests {
    private let directory = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)

    @Test("Avatar URLs use the collections worker and recognize migrated presets")
    func avatarURLs() {
        let avatar = MaimaiIcon.avatarURL(for: 123)
        #expect(avatar == "https://maimaid-assets.rhythmeta.org/collections/icon/123.png")
        for url in [
            avatar, "\(avatar)?v=1", "https://assets2.lxns.net/maimai/icon/123.png",
            "https://maimaid-assets.rhythmeta.org/lxns-icons/123.png",
            "https://maimaid-assets.rhythmeta.org/cdn-cgi/image/format=png/lxns-icons/123.png"
        ] {
            #expect(StaticAssetURL.presetAvatarID(from: url) == 123)
        }
        for url in [
            "https://other.example/collections/icon/123.png", "http://assets2.lxns.net/maimai/icon/123.png",
            "https://api.example.org/profile/123.png", "https://maimaid-assets.rhythmeta.org/collections/icon/-1.png"
        ] {
            #expect(!MaimaiIcon.isPresetAvatarURL(url))
        }
    }

    @Test("Concurrent consumers share a request, and the B50 snapshot can read its bytes offline")
    func downloadsOnceAndPersists() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let data = try png()
        try await confirmation("worker request") { requestMade in
            let assets = CollectibleAssets(directory: directory) { request in
                requestMade()
                let url = try #require(request.url)
                #expect(url.path() == "/collections/icon/17.png")
                #expect(request.value(forHTTPHeaderField: "Accept") == "image/png")
                let response = try #require(
                    HTTPURLResponse(url: url, statusCode: 200, httpVersion: nil, headerFields: nil)
                )
                return (data, response)
            }
            let images = CollectibleImageStore(assets: assets, legacyIcons: directory)
            async let first = images.image(for: "icon/17.png")
            async let second = images.image(for: "icon/17.png")
            let (one, two) = try await (first, second)
            #expect(one === two)
            let relaunched = CollectibleImageStore(assets: assets, legacyIcons: directory)
            let image = try await relaunched.image(for: "icon/17.png")
            #expect(image.width == 1)
            let profile = UserProfile(avatarUrl: "https://assets2.lxns.net/maimai/icon/17.png")
            let snapshot = B50ExportProfileSnapshot(profile: profile, config: nil, images: relaunched)
            #expect(snapshot.avatarData == data)
        }
    }

    @Test("Previously downloaded icons are available without another copy or download")
    func legacyImages() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let assets = CollectibleAssets(directory: directory) { _ in
            Issue.record("The legacy avatar is already on disk")
            throw URLError(.notConnectedToInternet)
        }
        let data = try png()
        try assets.write(data, to: directory.appending(path: "17.png"))
        let images = CollectibleImageStore(assets: assets, legacyIcons: directory)
        let image = try await images.image(for: "icon/17.png")
        #expect(image.width == 1)
        #expect(images.cachedAvatarData(id: 17) == data)
    }

    @Test("Only canonical worker image paths may access the disk or network", arguments: [
        "../17.png", "icon/../17.png", "icon/17.png?v=1", "icon/17.webp", "icon/-17.png",
        "https://example.invalid/17.png", "plate/1.png", "other/1.webp"
    ])
    func rejectsInvalidPath(_ path: String) async {
        let assets = CollectibleAssets(directory: directory) { _ in
            Issue.record("Invalid paths must fail before requesting data")
            throw URLError(.notConnectedToInternet)
        }
        let images = CollectibleImageStore(assets: assets, legacyIcons: directory)
        await #expect(throws: URLError.self) { try await images.image(for: path) }
    }

    @Test("HTTP failures and invalid images never enter the cache", arguments: [404, 200])
    func rejectsInvalidDownloads(status: Int) async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let bytes = status == 404 ? try png() : Data("not an image".utf8)
        await confirmation("retry after failure", expectedCount: 2) { requestMade in
            let assets = CollectibleAssets(directory: directory) { request in
                requestMade()
                let url = try #require(request.url)
                let http = HTTPURLResponse(url: url, statusCode: status, httpVersion: nil, headerFields: nil)
                return (bytes, try #require(http))
            }
            let images = CollectibleImageStore(assets: assets, legacyIcons: directory)
            for _ in 0..<2 {
                await #expect(throws: URLError.self) { try await images.image(for: "icon/17.png") }
            }
            #expect(images.cachedAvatarData(id: 17) == nil)
        }
    }

    private func png() throws -> Data {
        let base64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        return try #require(Data(base64Encoded: base64))
    }
}
