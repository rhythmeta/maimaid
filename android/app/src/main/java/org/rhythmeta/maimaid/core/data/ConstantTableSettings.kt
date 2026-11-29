package org.rhythmeta.maimaid.core.data

import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class ConstantTableSettings(
    val minLevel: Double = 14.0,
    val maxLevel: Double = 15.0,
    val includeScores: Boolean = false,
    val selectedCategories: Set<String> = emptySet(),
    val selectedVersions: Set<String> = emptySet(),
    val showFavoritesOnly: Boolean = false,
    val hideUnavailableSongs: Boolean = false,
    val showPlayableSongsOnly: Boolean = false,
    val utageOnly: Boolean = false,
) {
    /** Restored settings use the lower bound as the anchor, independent of slider drag history. */
    fun normalized(): ConstantTableSettings {
        if (!minLevel.isFinite() || !maxLevel.isFinite()) return copy(minLevel = 14.0, maxLevel = 15.0)
        val first = (minLevel.coerceIn(1.0, 15.0) * 10).roundToInt()
        val second = (maxLevel.coerceIn(1.0, 15.0) * 10).roundToInt()
        val lower = minOf(first, second)
        val upper = maxOf(first, second).coerceAtMost(lower + ConstantTableRange.MaximumGroupCount - 1)
        return copy(minLevel = lower / 10.0, maxLevel = upper / 10.0)
    }
}
