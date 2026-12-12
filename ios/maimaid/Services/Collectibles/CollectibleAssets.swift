import Foundation

/// The index and artwork share the worker's relative paths. They are re-downloadable,
/// but unlike an HTTP cache should remain available across launches when offline.
nonisolated struct CollectibleAssets: Sendable {
    let directory: URL
    let fetch: @Sendable (URLRequest) async throws -> (Data, URLResponse)

    init(
        directory: URL = URL.applicationSupportDirectory.appending(path: "Collectibles", directoryHint: .isDirectory),
        fetch: @escaping @Sendable (URLRequest) async throws -> (Data, URLResponse) = {
            try await URLSession.shared.data(for: $0)
        }
    ) {
        self.directory = directory
        self.fetch = fetch
    }

    static func url(for path: String) -> URL? {
        let base = BackendConfig.staticAssetsBaseURL ?? URL(string: "https://maimaid-assets.rhythmeta.org")
        return base?.appending(path: "collections/\(path)")
    }

    func download(_ path: String, accept: String) async throws -> Data {
        guard let url = Self.url(for: path) else { throw URLError(.badURL) }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData)
        request.setValue(accept, forHTTPHeaderField: "Accept")
        request.setValue("maimaid-ios", forHTTPHeaderField: "User-Agent")
        let (data, response) = try await fetch(request)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200 else {
            throw URLError(.badServerResponse)
        }
        return data
    }

    func write(_ data: Data, to url: URL) throws {
        let manager = FileManager.default
        if !manager.fileExists(atPath: directory.path()) {
            var root = directory
            try manager.createDirectory(at: root, withIntermediateDirectories: true)
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try root.setResourceValues(values)
        }
        try data.write(to: url, options: .atomic)
    }
}
