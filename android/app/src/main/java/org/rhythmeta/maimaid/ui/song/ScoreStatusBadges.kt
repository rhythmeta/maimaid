package org.rhythmeta.maimaid.ui.song

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ScoreStatusBadges(
    dxScore: Int,
    maxDxScore: Int,
    fc: String?,
    fs: String?,
    modifier: Modifier = Modifier,
    showStars: Boolean = true,
    compact: Boolean = false,
    playCount: Int? = null,
    rank: String? = null,
) {
    val rankLabel = rank?.takeUnless(String::isBlank)
    val stars = if (showStars) ScoreRules.dxStars(dxScore, maxDxScore) else 0
    val combo = ScoreRules.displayFc(fc)
    val sync = ScoreRules.displayFs(fs)?.let { if (it == "S") "SYNC" else it }
    if (rankLabel == null && stars == 0 && combo == null && sync == null && playCount == null) return
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    val textHeight = with(LocalDensity.current) { 14.sp.toDp() }
    val badgeModifier = Modifier.height(textHeight + if (compact) 2.dp else 4.dp)
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        rankLabel?.let {
            val tint = ScoreStatusColors.rank(it) ?: MiuixTheme.colorScheme.onSurfaceVariantSummary
            ScoreTintBadge(
                text = it,
                color = tint,
                compact = compact,
                modifier = badgeModifier,
                textColor = ScoreStatusColors.rank(it, highContrastOnLight = !darkTheme) ?: tint,
            )
        }
        if (stars > 0) {
            ScoreTintBadge(
                text = "$stars ★",
                color = ScoreStatusColors.dxStar(stars, highContrastOnLight = !darkTheme),
                compact = compact,
                modifier = badgeModifier,
            )
        }
        combo?.let {
            val tint = ScoreStatusColors.combo(fc) ?: MiuixTheme.colorScheme.onSurfaceVariantSummary
            ScoreTintBadge(it, tint, compact, modifier = badgeModifier)
        }
        sync?.let {
            val tint = ScoreStatusColors.sync(fs) ?: MiuixTheme.colorScheme.onSurfaceVariantSummary
            ScoreTintBadge(it, tint, compact, modifier = badgeModifier)
        }
        // The cabinet play count is shown only where a source reported one, never as "PC: 0".
        playCount?.let {
            ScoreTintBadge("PC: $it", ScoreStatusColors.PlayCount, compact, modifier = badgeModifier)
        }
    }
}
