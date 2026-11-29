package org.rhythmeta.maimaid.ui.best

import org.rhythmeta.maimaid.core.data.Best50ConstantMode
import org.rhythmeta.maimaid.core.data.Best50FilterSettings

/** Calculation and filter options captured alongside the exported scores. */
internal data class Best50ExportConfiguration(
    val theoretical: Boolean = false,
    val constantMode: Best50ConstantMode = Best50ConstantMode.Server,
    val filters: Best50FilterSettings = Best50FilterSettings(),
)
