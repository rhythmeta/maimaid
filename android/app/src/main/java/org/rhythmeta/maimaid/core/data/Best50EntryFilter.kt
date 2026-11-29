package org.rhythmeta.maimaid.core.data

import java.util.Locale

/** Filters the full candidate pool without changing its stable input order. */
internal fun List<RatingUtils.Entry>.filteredBy(
    settings: Best50FilterSettings,
): List<RatingUtils.Entry> {
    if (settings.isEmpty) return this
    return filter { entry ->
        (settings.selectedDifficulties.isEmpty() ||
            entry.difficulty.lowercase(Locale.ROOT) in settings.selectedDifficulties) &&
            (settings.selectedDifficulties.isEmpty() || entry.level in settings.minLevel..settings.maxLevel) &&
            (settings.selectedCategories.isEmpty() || entry.category in settings.selectedCategories) &&
            (settings.selectedTypes.isEmpty() || entry.type.normalizedChartType() in settings.selectedTypes) &&
            (settings.selectedRanks.isEmpty() || RatingUtils.rank(entry.achievement) in settings.selectedRanks) &&
            (settings.selectedDxStars.isEmpty() ||
                ScoreRules.dxStars(entry.dxScore, entry.maxDxScore) in settings.selectedDxStars) &&
            ScoreRules.displayFc(entry.fc).matchesSelection(settings.selectedFc) &&
            ScoreRules.displayFs(entry.fs).matchesSelection(settings.selectedFs)
    }
}

private fun String?.matchesSelection(selection: Set<String>): Boolean =
    selection.isEmpty() || (this != null && this in selection)

private fun String.normalizedChartType(): String = when (lowercase(Locale.ROOT)) {
    "std", "standard" -> "std"
    "dx" -> "dx"
    else -> lowercase(Locale.ROOT)
}
