package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CatalogRepositoryTest {
    @Test
    fun syncPreservesFirstSpellingAndProviderOrderAcrossRelatedIds() {
        val items = listOf(
            StaticBundleResponse.AliasItem(1, listOf(" First ", "FIRST", "", "別名")),
            StaticBundleResponse.AliasItem(10_001, listOf("first", " New ")),
            StaticBundleResponse.AliasItem(2, listOf("unmatched")),
        )
        val aliases = catalogAliases(items, mapOf(1 to "std", 10_001 to "dx"))
        assertEquals(
            listOf("std:First", "std:別名", "dx:First", "dx:別名", "dx:New", "std:New"),
            aliases.map { "${it.songIdentifier}:${it.alias}" },
        )
        assertEquals(3, catalogAliases(items, mapOf(1 to "song", 10_001 to "song")).size)
    }

    @Test
    fun sheetKeySeparatesTypeAndDifficulty() {
        val standard = CatalogRepository.sheetKey("song", "std", "master")
        val deluxe = CatalogRepository.sheetKey("song", "dx", "master")
        val remaster = CatalogRepository.sheetKey("song", "dx", "remaster")

        assertNotEquals(standard, deluxe)
        assertNotEquals(deluxe, remaster)
    }
}
