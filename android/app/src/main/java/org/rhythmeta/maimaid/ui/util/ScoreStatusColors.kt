package org.rhythmeta.maimaid.ui.util

import androidx.compose.ui.graphics.Color
import org.rhythmeta.maimaid.core.data.ScoreRules

object ScoreStatusColors {
    val FullCombo = Color(0xFF33BF33)
    val AllPerfect = Color(0xFFFF9900)
    val FullSync = Color(0xFF4D80FF)
    val FullSyncDx = Color(0xFFFFD700)

    /** Cabinet chart play count badge, teal like the iOS score badges. */
    val PlayCount = Color(0xFF30B0C7)

    private val RankSss = Color(0xFFFFD900)
    private val RankSs = Color(0xFFFFBF00)
    private val RankS = Color(0xFFFF9900)
    private val RankAaa = Color(0xFFCC99FF)
    private val RankAa = Color(0xFF99CCFF)
    private val RankA = Color(0xFF80E680)

    fun dxStar(stars: Int, highContrastOnLight: Boolean): Color = when (stars) {
        in 1..2 -> if (highContrastOnLight) Color(0xFF196839) else FullCombo
        in 3..4 -> if (highContrastOnLight) Color(0xFFA14600) else AllPerfect
        in 5..6 -> if (highContrastOnLight) Color(0xFF715900) else FullSyncDx
        else -> if (highContrastOnLight) Color(0xFF61646B) else Color(0xFFB0B3BA)
    }

    fun combo(value: String?): Color? = when (ScoreRules.canonicalFc(value)) {
        "fc", "fcp" -> FullCombo
        "ap", "app" -> AllPerfect
        else -> null
    }

    fun sync(value: String?): Color? = when (ScoreRules.canonicalFs(value)) {
        "sync", "fs", "fsp" -> FullSync
        "fsd", "fsdp" -> FullSyncDx
        else -> null
    }

    fun rank(value: String?, highContrastOnLight: Boolean = false): Color? = when (value?.trim()?.uppercase()) {
        "SSS+", "SSS" -> if (highContrastOnLight) Color(0xFF8C5400) else RankSss
        "SS+", "SS" -> if (highContrastOnLight) Color(0xFF975000) else RankSs
        "S+", "S" -> if (highContrastOnLight) Color(0xFFA14600) else RankS
        "AAA" -> if (highContrastOnLight) Color(0xFF7133AD) else RankAaa
        "AA" -> if (highContrastOnLight) Color(0xFF205D9F) else RankAa
        "A" -> if (highContrastOnLight) Color(0xFF196839) else RankA
        else -> null
    }
}
