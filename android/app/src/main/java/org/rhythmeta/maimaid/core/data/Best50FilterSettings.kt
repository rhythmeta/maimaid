package org.rhythmeta.maimaid.core.data

import kotlinx.serialization.Serializable

/**
 * Quick filters applied to all candidates before Best 50 selection, shared by the list,
 * rating summary, and exported image. The theoretical list ignores these settings.
 * An empty set means "no restriction" for that dimension.
 */
@Serializable
data class Best50FilterSettings(
    val selectedDifficulties: Set<String> = emptySet(),
    val selectedCategories: Set<String> = emptySet(),
    val selectedTypes: Set<String> = emptySet(),
    val selectedRanks: Set<String> = emptySet(),
    val selectedDxStars: Set<Int> = emptySet(),
    val selectedFc: Set<String> = emptySet(),
    val selectedFs: Set<String> = emptySet(),
) {
    val isEmpty: Boolean
        get() = selectedDifficulties.isEmpty() &&
            selectedCategories.isEmpty() &&
            selectedTypes.isEmpty() &&
            selectedRanks.isEmpty() &&
            selectedDxStars.isEmpty() &&
            selectedFc.isEmpty() &&
            selectedFs.isEmpty()
}
