package org.rhythmeta.maimaid.core.data

/** Shared selection order, also preserved by the Best 50 list and image export. */
internal val Best50EntryOrder: Comparator<RatingUtils.Entry> =
    compareByDescending<RatingUtils.Entry> { it.rating }
        .thenByDescending { it.achievement }
        .thenByDescending { entry ->
            if (entry.dxScore > 0 && entry.maxDxScore > 0) {
                entry.dxScore.toDouble() / entry.maxDxScore
            } else {
                0.0
            }
        }
