package org.rhythmeta.maimaid.ui.collectibles

import java.util.Locale
import org.rhythmeta.maimaid.core.database.Collectible
import org.rhythmeta.maimaid.core.database.CollectibleTranslation

internal fun Collectible.translationFor(locale: Locale): CollectibleTranslation? {
    val key = when (locale.language) {
        "ja" -> return null
        "zh" -> when (locale.script) {
            "Hant" -> "zh-Hant"
            "Hans" -> "zh-Hans"
            else -> when (locale.country) {
                "TW", "HK", "MO" -> "zh-Hant"
                else -> "zh-Hans"
            }
        }
        else -> "en"
    }
    return translations[key]
}

internal fun Collectible.descriptionText(translation: CollectibleTranslation? = null): String =
    listOf(description to translation?.description, genre to translation?.genre)
        .filter { (source, _) -> !source.isNullOrBlank() && source != "ALL" && source != condition }
        .distinctBy { it.first }
        .mapNotNull { (source, localized) -> localized?.takeIf { it.isNotBlank() } ?: source }
        .distinct().joinToString("\n")
