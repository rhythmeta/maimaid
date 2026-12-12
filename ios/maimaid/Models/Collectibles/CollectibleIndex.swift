import Foundation

nonisolated struct CollectibleIndex: Codable, Sendable {
    let schemaVersion: Int
    let revision: String
    let items: [Collectible]

    func validate() throws {
        guard schemaVersion == 1, !revision.allSatisfy(\.isWhitespace),
              Set(items.map(\.kind)) == Set(CollectibleKind.allCases) else {
            throw CocoaError(.fileReadCorruptFile)
        }
        var keys = Set<String>()
        for item in items {
            guard item.id > 0, keys.insert(item.key).inserted,
                  !item.name.isEmpty || item.image != nil,
                  item.kind != .title || item.rare != nil else {
                throw CocoaError(.fileReadCorruptFile)
            }
            if let image = item.image {
                let suffix = item.kind == .icon ? "png" : "webp"
                guard image == "\(item.key).\(suffix)" else { throw CocoaError(.fileReadCorruptFile) }
            } else if item.kind != .title && item.kind != .frame {
                throw CocoaError(.fileReadCorruptFile)
            }
        }
    }
}
