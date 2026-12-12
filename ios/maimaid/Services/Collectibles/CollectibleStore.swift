import Foundation
import Observation

@MainActor
@Observable
final class CollectibleStore {
    static let shared = CollectibleStore()

    private(set) var items: [Collectible] = []
    private(set) var revision: String?
    private(set) var isLoading = false
    private(set) var failed = false

    private let assets: CollectibleAssets
    @ObservationIgnored private var pending: Task<Void, Error>?

    init(assets: CollectibleAssets = CollectibleAssets()) {
        self.assets = assets
    }

    func load() async {
        if let pending {
            _ = await pending.result
        } else if items.isEmpty {
            try? await update(.local)
        }
    }

    func refresh() async {
        try? await update(.remote)
    }

    /// Catalog sync and standalone UI requests use the same writer. A late response from an
    /// earlier load must never overwrite a newer bundle, on disk or in the observable state.
    func apply(_ index: CollectibleIndex) async throws {
        try await update(.bundle(index))
    }

    private nonisolated enum Source: Sendable {
        case local, remote, bundle(CollectibleIndex)
    }

    private func update(_ source: Source) async throws {
        while let pending {
            _ = await pending.result
        }
        isLoading = true
        failed = false
        let task = Task {
            defer {
                pending = nil
                isLoading = false
            }
            do {
                let index = try await Self.read(source, assets: assets)
                items = index.items
                revision = index.revision
            } catch {
                failed = true
                throw error
            }
        }
        pending = task
        try await task.value
    }

    @concurrent
    private static func read(_ source: Source, assets: CollectibleAssets) async throws -> CollectibleIndex {
        let url = assets.directory.appending(path: "index.json")
        let index: CollectibleIndex
        let data: Data
        switch source {
        case .bundle(let bundled):
            try bundled.validate()
            index = bundled
            data = try JSONEncoder().encode(bundled)
        case .local, .remote:
            if case .local = source,
               let cached = try? Data(contentsOf: url),
               let stored = try? decode(cached) {
                return stored
            }
            data = try await assets.download("index.json", accept: "application/json")
            index = try decode(data)
        }
        try assets.write(data, to: url)
        return index
    }

    private nonisolated static func decode(_ data: Data) throws -> CollectibleIndex {
        let index = try JSONDecoder().decode(CollectibleIndex.self, from: data)
        try index.validate()
        return index
    }
}
