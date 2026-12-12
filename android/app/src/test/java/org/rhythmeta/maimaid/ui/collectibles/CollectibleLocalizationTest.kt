package org.rhythmeta.maimaid.ui.collectibles

import java.util.Locale
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.rhythmeta.maimaid.core.database.Collectible
import org.rhythmeta.maimaid.core.database.CollectibleTranslation
import org.rhythmeta.maimaid.core.database.DatabaseConverters

class CollectibleLocalizationTest {
    private val item = Json.decodeFromString<Collectible>(
        """{"kind":"title","id":1,"name":"夢","genre":"実績","translations":{
            "zh-Hans":{"name":"梦","genre":"实绩"},
            "zh-Hant":{"name":"夢","genre":"實績"},
            "en":{"name":"Dream","genre":"Achievement"}}}""",
    )

    @Test
    fun languageChangesUseCachedTranslations() {
        val encoded = DatabaseConverters.encodeTranslations(item.translations)
        val cached = item.copy(translations = DatabaseConverters.decodeTranslations(encoded))
        fun genre(tag: String) = cached.descriptionText(cached.translationFor(Locale.forLanguageTag(tag)))
        assertEquals("实绩", genre("zh-CN"))
        assertEquals("實績", genre("zh-HK"))
        assertEquals("實績", genre("zh-Hant"))
        assertEquals("实绩", genre("zh-Hans-TW"))
        assertEquals("Achievement", genre("en-US"))
        assertEquals("実績", genre("ja-JP"))
        assertNull(cached.translationFor(Locale.JAPANESE))
    }

    @Test
    fun missingTranslationsAndHiddenGenresPreserveOriginalDisplay() {
        val old = item.copy(translations = DatabaseConverters.decodeTranslations("{}"))
        assertNull(old.translationFor(Locale.ENGLISH))
        val translation = CollectibleTranslation(genre = "Hidden")
        assertEquals("Original", old.copy(description = "Original", genre = "ALL").descriptionText(translation))
        assertEquals("", old.copy(condition = old.genre).descriptionText(translation))
    }
}
