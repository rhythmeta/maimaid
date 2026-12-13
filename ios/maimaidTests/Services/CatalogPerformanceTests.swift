import Foundation
import Testing
@testable import maimaid

@MainActor
struct CatalogPerformanceTests {
    @Test func cachedSearchMatchesUncachedSearch() {
        var cache = CatalogSearchCache()
        let values = ["樂 曲", "Étoile 42", "別名", "ＡＢＣ", "テスト", "abc", ""]
        for query in ["乐曲", "etoile42", "别名", "a bc", "テス", "absent", " "] {
            let normalized = SearchTextNormalizer.normalized(query)
            let compact = SearchTextNormalizer.compact(query)
            for value in values {
                let expected = SearchTextNormalizer.matches(value, normalizedQuery: normalized, compactQuery: compact)
                let actual = cache.matches(value, query: normalized, compactQuery: compact)
                #expect(actual == expected)
            }
        }
    }

    @Test func syncPreservesBlankTitlesAndFirstAliasSpelling() {
        #expect(MaimaiDataFetcher.normalizeSongLookupTitle("  \t") == " ")
        #expect(MaimaiDataFetcher.normalizeSongLookupTitle("") == "")
        #expect(MaimaiDataFetcher.normalizeSongLookupTitle(" É Ａ\nB ") == "eab")
        let existing = ["Song", "原名"]
        #expect(MaimaiDataFetcher.mergingAliases([], into: existing) == existing)
        let updated = MaimaiDataFetcher.mergingAliases([" song ", " 新名 ", "新名", ""], into: existing)
        #expect(updated == ["Song", "原名", "新名"])
    }
}
