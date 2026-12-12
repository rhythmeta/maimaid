package org.rhythmeta.maimaid.ui.scorequery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.ScoreQueryFilterSettings
import org.rhythmeta.maimaid.ui.components.ChartTypeOptions
import org.rhythmeta.maimaid.ui.components.DifficultyFilter
import org.rhythmeta.maimaid.ui.components.DxStarOptions
import org.rhythmeta.maimaid.ui.components.ExpandableBottomSheet
import org.rhythmeta.maimaid.ui.components.FcOptions
import org.rhythmeta.maimaid.ui.components.FilterChipGroup
import org.rhythmeta.maimaid.ui.components.FilterSection
import org.rhythmeta.maimaid.ui.components.FsOptions
import org.rhythmeta.maimaid.ui.components.RankOptions
import org.rhythmeta.maimaid.ui.components.toSteppedLevel
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ScoreQueryFilterDialog(
    show: Boolean,
    settings: ScoreQueryFilterSettings,
    categories: List<String>,
    versions: List<String>,
    onSettingsChange: (ScoreQueryFilterSettings) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    ExpandableBottomSheet(
        visible = show,
        onDismissRequest = onDismiss,
        expandActionLabel = stringResource(R.string.score_query_filter_expand),
        collapseActionLabel = stringResource(R.string.score_query_filter_collapse),
        expandedStateDescription = stringResource(R.string.score_query_filter_expanded),
        halfExpandedStateDescription = stringResource(R.string.score_query_filter_half),
        header = {
            IconButton(onClick = onReset, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = stringResource(R.string.score_query_filter_reset),
                    tint = if (settings.isEmpty) {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                )
            }
            Text(
                text = stringResource(R.string.score_query_filter_title),
                style = MiuixTheme.textStyles.title3,
                modifier = Modifier.align(Alignment.Center),
                maxLines = 1,
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.score_query_filter_done),
                    tint = MiuixTheme.colorScheme.primary,
                )
            }
        },
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                top = topInset + 12.dp,
                end = 20.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // 难度与定数区间同一个 section：区间挂在难度上，没选难度时禁用，说明小字放在卡片外。
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterSection(stringResource(R.string.score_query_filter_difficulty), contentModifier = Modifier.fillMaxWidth()) {
                        DifficultyFilter(
                            selected = settings.selectedDifficulties,
                            minLevel = settings.minLevel,
                            maxLevel = settings.maxLevel,
                            onSelectionChange = { onSettingsChange(settings.copy(selectedDifficulties = it)) },
                            rangeLabel = formatLevelRange(settings.minLevel, settings.maxLevel),
                            onRangeChange = { range ->
                                onSettingsChange(
                                    settings.copy(
                                        minLevel = range.start.toSteppedLevel(),
                                        maxLevel = range.endInclusive.toSteppedLevel(),
                                    ),
                                )
                            },
                        )
                    }
                    Text(
                        text = stringResource(R.string.catalog_filter_level_range_hint),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            item {
                FilterSection(stringResource(R.string.score_query_filter_category), contentModifier = Modifier.fillMaxWidth()) {
                    FilterChipGroup(
                        values = categories,
                        selectedValues = settings.selectedCategories,
                        onSelectionChange = { onSettingsChange(settings.copy(selectedCategories = it)) },
                    )
                }
            }
            item {
                FilterSection(stringResource(R.string.score_query_filter_version), contentModifier = Modifier.fillMaxWidth()) {
                    FilterChipGroup(
                        values = versions,
                        selectedValues = settings.selectedVersions,
                        onSelectionChange = { onSettingsChange(settings.copy(selectedVersions = it)) },
                    )
                }
            }
            item {
                FilterSection(stringResource(R.string.score_query_filter_type), contentModifier = Modifier.fillMaxWidth()) {
                    FilterChipGroup(
                        values = ChartTypeOptions,
                        selectedValues = settings.selectedTypes,
                        displayValue = { it.uppercase() },
                        colorForValue = { type ->
                            if (type == "dx") ChartTypeDxColor else MiuixTheme.colorScheme.primary
                        },
                        onSelectionChange = { onSettingsChange(settings.copy(selectedTypes = it)) },
                    )
                }
            }
            item {
                FilterSection(stringResource(R.string.score_query_filter_rank), contentModifier = Modifier.fillMaxWidth()) {
                    FilterChipGroup(
                        values = RankOptions,
                        selectedValues = settings.selectedRanks,
                        colorForValue = { rank ->
                            ScoreStatusColors.rank(rank) ?: MiuixTheme.colorScheme.primary
                        },
                        onSelectionChange = { onSettingsChange(settings.copy(selectedRanks = it)) },
                    )
                }
            }
            item {
                FilterSection(stringResource(R.string.best50_stats_stars), contentModifier = Modifier.fillMaxWidth()) {
                    FilterChipGroup(
                        values = DxStarOptions,
                        selectedValues = settings.selectedDxStars,
                        displayValue = { "${it}★" },
                        colorForValue = { ScoreStatusColors.dxStar(it, highContrastOnLight = true) },
                        onSelectionChange = { onSettingsChange(settings.copy(selectedDxStars = it)) },
                    )
                }
            }
            item {
                FilterSection(stringResource(R.string.score_query_filter_fc), contentModifier = Modifier.fillMaxWidth()) {
                    FilterChipGroup(
                        values = FcOptions,
                        selectedValues = settings.selectedFc,
                        colorForValue = { fc -> ScoreStatusColors.combo(fc) ?: MiuixTheme.colorScheme.primary },
                        onSelectionChange = { onSettingsChange(settings.copy(selectedFc = it)) },
                    )
                }
            }
            item {
                FilterSection(stringResource(R.string.score_query_filter_fs), contentModifier = Modifier.fillMaxWidth()) {
                    FilterChipGroup(
                        values = FsOptions,
                        selectedValues = settings.selectedFs,
                        colorForValue = { fs -> ScoreStatusColors.sync(fs) ?: MiuixTheme.colorScheme.primary },
                        onSelectionChange = { onSettingsChange(settings.copy(selectedFs = it)) },
                    )
                }
            }
        }
    }
}

/** 定数区间标签固定一位小数，避免跟随系统 Locale 的小数分隔符变化。 */
private fun formatLevelRange(minLevel: Double, maxLevel: Double): String =
    String.format(Locale.ROOT, "%.1f - %.1f", minLevel, maxLevel)

/** DX 谱面用橙色，和曲库筛选保持一致；STD 沿用主题主色。 */
private val ChartTypeDxColor = Color(0xFFFF9500)
