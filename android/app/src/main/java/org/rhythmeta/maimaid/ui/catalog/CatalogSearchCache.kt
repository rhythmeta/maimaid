package org.rhythmeta.maimaid.ui.catalog

import org.rhythmeta.maimaid.core.data.SearchTextNormalizer

/** Owned by one catalog screen. Only fields visited by a search are normalized. */
internal class CatalogSearchCache {
    private val fields = mutableMapOf<String, Pair<String, String>>()

    fun matches(value: String, query: String, compactQuery: String): Boolean {
        val (text, compact) = fields.getOrPut(value) {
            val normalized = SearchTextNormalizer.normalize(value)
            val compactText = if (normalized.any(Char::isWhitespace)) {
                normalized.filterNot(Char::isWhitespace)
            } else normalized
            normalized to compactText
        }
        return text.contains(query) || compact.contains(compactQuery)
    }
}
