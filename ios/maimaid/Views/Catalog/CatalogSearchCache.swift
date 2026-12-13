import Foundation

/// Cached only for the lifetime of a catalog snapshot. Each search runs on its own value copy.
nonisolated struct CatalogSearchCache: Sendable {
    private var fields: [String: (normalized: String, compact: String)] = [:]

    mutating func matches(_ value: String, query: String, compactQuery: String) -> Bool {
        let field: (normalized: String, compact: String)
        if let cached = fields[value] {
            field = cached
        } else {
            let text = SearchTextNormalizer.normalized(value)
            field = (text, text.filter { !$0.isWhitespace })
            fields[value] = field
        }
        if field.normalized.localizedStandardContains(query) { return true }
        guard field.normalized != field.compact || query != compactQuery else { return false }
        return field.compact.localizedStandardContains(compactQuery)
    }
}
