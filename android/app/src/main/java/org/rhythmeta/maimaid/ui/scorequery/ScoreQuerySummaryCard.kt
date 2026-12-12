package org.rhythmeta.maimaid.ui.scorequery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.ScoreQueryDistribution
import org.rhythmeta.maimaid.core.data.ScoreQueryDistributionCalculator
import org.rhythmeta.maimaid.core.data.ScoreQueryDistributionDimension
import org.rhythmeta.maimaid.core.data.ScoreQueryEntry
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 成绩查询顶部的汇总卡：分段标签切换「评级 / 星数 / 连击 / 同步」，
 * 下方是该维度的色块分布条和分档计数。仅展示，不参与筛选。
 */
@Composable
internal fun ScoreQuerySummaryCard(
    entries: List<ScoreQueryEntry>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val distribution = remember(entries) { ScoreQueryDistributionCalculator.build(entries) }
    val dimensions = ScoreQueryDistributionDimension.entries
    val dimension = dimensions[selectedTab.coerceIn(dimensions.indices)]
    val tabs = listOf(
        stringResource(R.string.score_query_summary_tab_rank),
        stringResource(R.string.score_query_summary_tab_star),
        stringResource(R.string.score_query_summary_tab_combo),
        stringResource(R.string.score_query_summary_tab_sync),
    )
    val counts = distribution.counts(dimension)
    val colors = bucketColors(dimension)
    val labels = bucketLabels(dimension)

    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TabRowWithContour(
                tabs = tabs,
                selectedTabIndex = selectedTab,
                onTabSelected = onTabSelected,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.score_query_summary_total, distribution.total),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            ScoreQueryDistributionBar(
                counts = counts,
                colors = colors,
                empty = distribution.total == 0,
            )
            ScoreQueryDistributionLegend(
                counts = counts,
                colors = colors,
                labels = labels,
            )
        }
    }
}

@Composable
private fun ScoreQueryDistributionBar(
    counts: List<Int>,
    colors: List<Color>,
    empty: Boolean,
) {
    val spacing = BarSegmentSpacing
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(BarHeight),
    ) {
        if (empty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .squircleSurface(
                        color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        cornerRadius = 4.dp,
                        extension = SquircleExtension,
                    ),
            )
            return@BoxWithConstraints
        }
        val visibleCount = counts.count { it > 0 }
        val available = (maxWidth - spacing * (visibleCount - 1).coerceAtLeast(0)).coerceAtLeast(0.dp)
        val widths = distributeSegmentWidths(counts, available, BarSegmentMinWidth)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
            counts.forEachIndexed { index, count ->
                if (count <= 0) return@forEachIndexed
                Box(
                    modifier = Modifier
                        .width(widths[index])
                        .fillMaxHeight()
                        .squircleSurface(
                            color = colors[index],
                            cornerRadius = 4.dp,
                            extension = SquircleExtension,
                        ),
                )
            }
        }
    }
}

/**
 * 按数量分配色块宽度，但每个非空档至少 [minWidth]，避免占比很小的档被压成细线。
 * 先给不足最小宽度的档固定宽度，再把剩下的空间按比例分给其余档，必要时迭代几轮。
 */
internal fun distributeSegmentWidths(
    counts: List<Int>,
    available: Dp,
    minWidth: Dp,
): List<Dp> {
    val total = counts.sum()
    val visible = counts.indices.filter { counts[it] > 0 }
    if (total <= 0 || visible.isEmpty()) return List(counts.size) { 0.dp }

    val minimum = minWidth.coerceAtMost(available / visible.size)
    val widths = MutableList(counts.size) { 0.dp }
    var remaining = available
    var pool = visible
    while (pool.isNotEmpty()) {
        val poolTotal = pool.sumOf { counts[it] }.toFloat()
        val tooNarrow = pool.filter { remaining * (counts[it] / poolTotal) < minimum }
        if (tooNarrow.isEmpty()) {
            pool.forEach { index -> widths[index] = remaining * (counts[index] / poolTotal) }
            break
        }
        tooNarrow.forEach { index ->
            widths[index] = minimum
            remaining -= minimum
        }
        pool = pool - tooNarrow.toSet()
    }
    return widths
}

@Composable
private fun ScoreQueryDistributionLegend(
    counts: List<Int>,
    colors: List<Color>,
    labels: List<String>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .squircleSurface(
                                color = colors[index],
                                cornerRadius = 3.5.dp,
                                extension = SquircleExtension,
                            ),
                    )
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = counts.getOrElse(index) { 0 }.toString(),
                    style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun bucketLabels(dimension: ScoreQueryDistributionDimension): List<String> = when (dimension) {
    ScoreQueryDistributionDimension.Rank -> listOf(
        "SSS+",
        "SSS",
        "SS+",
        "SS",
        stringResource(R.string.score_query_summary_rank_below),
    )
    ScoreQueryDistributionDimension.DxStar -> ScoreRules.dxStarLevels.reversed().map { "$it★" }
    ScoreQueryDistributionDimension.Combo -> listOf(
        "AP+",
        "AP",
        "FC+",
        "FC",
        stringResource(R.string.common_none),
    )
    ScoreQueryDistributionDimension.Sync -> listOf(
        "FDX+",
        "FDX",
        "FS+",
        "FS",
        "SYNC",
        stringResource(R.string.common_none),
    )
}

/**
 * 分档配色沿用 App 内已有的档位色：颜色相同的相邻档位（如 SSS+/SSS）给低的一档减淡一档；
 * 星数、连击、同步按用户约定各用金 / 橙 / 绿 / 蓝，"无" 统一用中性灰。
 */
private fun bucketColors(dimension: ScoreQueryDistributionDimension): List<Color> = when (dimension) {
    ScoreQueryDistributionDimension.Rank -> RankBucketColors
    ScoreQueryDistributionDimension.DxStar -> DxStarBucketColors
    ScoreQueryDistributionDimension.Combo -> ComboBucketColors
    ScoreQueryDistributionDimension.Sync -> SyncBucketColors
}

/** 评级的 SSS+/SSS、SS+/SS 在游戏里同色，这里给低的一档减淡；S+ 及以下用 S 档的橙色。 */
private val RankBucketColors = listOf(
    Color(0xFFFFD900),
    Color(0xFFFFE766),
    Color(0xFFFFBF00),
    Color(0xFFFFD966),
    Color(0xFFFF9900),
)

/** 6★/5★ 金、4★/3★ 两种橙、2★/1★ 两种绿、0★ 灰。 */
private val DxStarBucketColors = listOf(
    Color(0xFFFFD700),
    Color(0xFFFFD700),
    Color(0xFFFF9900),
    Color(0xFFFFB340),
    Color(0xFF33BF33),
    Color(0xFF66D966),
    Neutrals.Gray,
)

/** AP+/AP 两种金、FC+/FC 两种绿、无灰。 */
private val ComboBucketColors = listOf(
    Color(0xFFFFC400),
    Color(0xFFFFDD77),
    Color(0xFF33BF33),
    Color(0xFF7FD97F),
    Neutrals.Gray,
)

/** FDX+/FDX 两种金、FS+/FS/SYNC 三种蓝、无灰。 */
private val SyncBucketColors = listOf(
    Color(0xFFFFD700),
    Color(0xFFFFE766),
    Color(0xFF4D80FF),
    Color(0xFF7FA3FF),
    Color(0xFFB3C7FF),
    Neutrals.Gray,
)

private val BarHeight = 14.dp
private val BarSegmentSpacing = 3.dp

/** 色块最小宽度：占比再小的档也至少这么宽，保证可见。 */
private val BarSegmentMinWidth = 8.dp

private object Neutrals {
    val Gray = Color(0xFFC7C7CC)
}
