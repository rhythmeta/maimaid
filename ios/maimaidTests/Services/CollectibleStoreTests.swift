import Foundation
import Testing
@testable import maimaid

@MainActor
struct CollectibleStoreTests {
    private let directory = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)

    @Test("Bundles import collectible_index without the old LXNS list and update visible data")
    func bundleAndDiskLoad() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let assets = CollectibleAssets(directory: directory) { _ in
            Issue.record("Neither importing a bundle nor reading it back should contact the worker")
            throw URLError(.notConnectedToInternet)
        }
        let store = CollectibleStore(assets: assets)
        let data = try JSONEncoder().encode(["collectible_index": index("a")])
        let resources = try JSONDecoder().decode(BackendStaticBundleResources.self, from: data)
        let bundled = try #require(resources.collectibleIndex)
        try await store.apply(bundled)
        #expect(store.items == bundled.items)
        let next = index("b")
        try await store.apply(next)
        #expect(store.items == next.items)
        #expect(store.revision == "b")
        let relaunched = CollectibleStore(assets: assets)
        await relaunched.load()
        #expect(relaunched.items == next.items)
        #expect(relaunched.revision == "b")
        #expect(!relaunched.isLoading && !relaunched.failed)
    }

    @Test("An old bundle or damaged index falls back to the worker, and refresh bypasses local data")
    func upgradeAndRefresh() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let legacy = Data(#"{"lxns_icon_list":{"icons":[]}}"#.utf8)
        let resources = try JSONDecoder().decode(BackendStaticBundleResources.self, from: legacy)
        #expect(resources.collectibleIndex == nil)
        let expected = index("remote")
        let bytes = try JSONEncoder().encode(expected)
        try await confirmation("worker requests", expectedCount: 2) { requestMade in
            let assets = CollectibleAssets(directory: directory) { request in
                requestMade()
                let url = try #require(request.url)
                #expect(url.path() == "/collections/index.json")
                #expect(request.cachePolicy == .reloadIgnoringLocalCacheData)
                let response = try #require(
                    HTTPURLResponse(url: url, statusCode: 200, httpVersion: nil, headerFields: nil)
                )
                return (bytes, response)
            }
            try assets.write(legacy, to: directory.appending(path: "index.json"))
            let store = CollectibleStore(assets: assets)
            await store.load()
            #expect(store.items == expected.items)
            try await store.apply(index("bundled"))
            await store.load()
            #expect(store.revision == "bundled")
            await store.refresh()
            #expect(store.revision == "remote")
            #expect(!store.failed)
        }
    }

    @Test("Invalid or missing data does not overwrite the last valid catalog")
    func failedUpdatePreservesData() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let invalid = CollectibleIndex(schemaVersion: 1, revision: "bad", items: [])
        let bytes = try JSONEncoder().encode(invalid)
        let assets = CollectibleAssets(directory: directory) { request in
            let url = try #require(request.url)
            let response = try #require(HTTPURLResponse(url: url, statusCode: 200, httpVersion: nil, headerFields: nil))
            return (bytes, response)
        }
        let store = CollectibleStore(assets: assets)
        await store.load()
        #expect(store.failed && store.items.isEmpty)
        let original = index("original")
        try await store.apply(original)
        #expect(!store.failed)
        await store.refresh()
        #expect(store.failed && !store.isLoading)
        #expect(store.items == original.items)
        await #expect(throws: CocoaError.self) { try await store.apply(invalid) }
        let relaunched = CollectibleStore(assets: assets)
        await relaunched.load()
        #expect(relaunched.items == original.items)
    }

    private func index(_ revision: String) -> CollectibleIndex {
        let items = CollectibleKind.allCases.map { kind in
            let suffix = kind == .icon ? "png" : "webp"
            return Collectible(
                kind: kind, id: 1, name: revision,
                rare: kind == .title ? .normal : nil,
                image: kind == .title ? nil : "\(kind.rawValue)/1.\(suffix)"
            )
        }
        return CollectibleIndex(schemaVersion: 1, revision: revision, items: items)
    }
}
