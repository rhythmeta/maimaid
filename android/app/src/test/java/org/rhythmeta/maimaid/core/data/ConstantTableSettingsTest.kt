package org.rhythmeta.maimaid.core.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ConstantTableSettingsTest {
    @Test
    fun `normalization rounds orders and caps restored bounds at eleven groups`() {
        assertEquals(
            ConstantTableSettings(minLevel = 13.4, maxLevel = 14.4),
            ConstantTableSettings(minLevel = 14.89, maxLevel = 13.36).normalized(),
        )
        assertEquals(
            ConstantTableSettings(minLevel = 1.0, maxLevel = 2.0),
            ConstantTableSettings(minLevel = -10.0, maxLevel = 30.0).normalized(),
        )
        assertEquals(
            ConstantTableSettings(minLevel = 14.5, maxLevel = 14.5),
            ConstantTableSettings(minLevel = 14.5, maxLevel = 14.5).normalized(),
        )
    }

    @Test
    fun `invalid numeric bounds fall back while preserving other settings`() {
        val settings = ConstantTableSettings(
            minLevel = Double.NaN,
            maxLevel = Double.POSITIVE_INFINITY,
            includeScores = true,
            selectedCategories = setOf("maimai"),
            selectedVersions = setOf("PRiSM PLUS"),
            showFavoritesOnly = true,
            hideUnavailableSongs = true,
            showPlayableSongsOnly = true,
        )

        assertEquals(settings.copy(minLevel = 14.0, maxLevel = 15.0), settings.normalized())
    }

    @Test
    fun `missing fields in an older settings object use defaults`() {
        assertEquals(
            ConstantTableSettings(includeScores = true),
            Json.decodeFromString<ConstantTableSettings>("""{"includeScores":true}"""),
        )
    }
}
