package org.rhythmeta.maimaid.core.data

import java.text.Normalizer
import java.util.Locale
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity

internal class OtogameSheetMatcher(
    songs: List<SongEntity>,
    sheets: List<SheetEntity>,
) {
    private val sheetsByTitle: Map<String, List<SheetEntity>>

    init {
        val titles = songs.associate { it.songIdentifier to normalizeTitle(it.title) }
        sheetsByTitle = sheets.filter { it.regionJp && !it.isRemoved }
            .groupBy { titles[it.songIdentifier].orEmpty() }
    }

    fun match(playlog: OtogamePlaylog): SheetEntity? {
        val difficulty = OtogameImportPolicy.difficulty(OtogameImportPolicy.difficultyCode(playlog)) ?: return null
        return match(playlog.music, difficulty, OtogameImportPolicy.chartType(playlog))
    }

    fun match(entry: OtogameRatingEntry): SheetEntity? {
        val difficulty = OtogameImportPolicy.difficulty(entry.levelInfo.difficulty) ?: return null
        val chartType = if (entry.music.isDeluxe) "dx" else "standard"
        return match(entry.music, difficulty, chartType)
    }

    private fun match(music: OtogameMusic, difficulty: String, chartType: String): SheetEntity? {
        val title = normalizeTitle(music.name)
        if (title.isEmpty()) return null
        val candidates = sheetsByTitle[title] ?: return null
        return candidates.filter { sheet ->
            typeMatches(sheet, chartType) && difficultyMatches(sheet, difficulty, music.utageKanjiName)
        }.distinctBy(SheetEntity::sheetKey).singleOrNull()
    }

    private fun typeMatches(sheet: SheetEntity, chartType: String): Boolean =
        canonicalChartType(sheet.type) == canonicalChartType(chartType)

    private fun canonicalChartType(value: String): String = when (value.trim().lowercase(Locale.ROOT)) {
        "standard", "std", "sd" -> "std"
        "deluxe", "dx" -> "dx"
        "utage" -> "utage"
        else -> value.trim().lowercase(Locale.ROOT)
    }

    private fun difficultyMatches(sheet: SheetEntity, difficulty: String, utageKanji: String?): Boolean {
        if (difficulty != "utage") return sheet.difficulty.equals(difficulty, ignoreCase = true)
        val expectedKanji = normalizeUtageKanji(utageKanji.orEmpty())
        return expectedKanji.isEmpty() || normalizeUtageKanji(sheet.difficulty) == expectedKanji
    }

    private fun normalizeTitle(value: String): String {
        val compatible = Normalizer.normalize(value, Normalizer.Form.NFKC)
        val title = when (compatible.firstOrNull()) {
            '[', '【', '［' -> compatible.replace(UtageTitlePrefix, "")
            else -> compatible
        }
        return title.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
    }

    private fun normalizeUtageKanji(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .filter(Char::isLetterOrDigit)

    private companion object {
        val UtageTitlePrefix = Regex("^(?:\\[[^]]+]|【[^】]+】|［[^］]+］)\\s*")
    }
}
