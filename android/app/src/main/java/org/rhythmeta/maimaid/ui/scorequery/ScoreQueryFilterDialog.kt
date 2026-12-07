package org.rhythmeta.maimaid.ui.scorequery

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.util.Locale
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.ScoreQueryFilterSettings
import org.rhythmeta.maimaid.ui.components.ExpandableBottomSheet
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.RangeSlider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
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
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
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
                    ScoreQueryFilterSection(stringResource(R.string.score_query_filter_difficulty)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DifficultyOptions.forEach { difficulty ->
                                ScoreQueryFilterChip(
                                    title = difficulty.displayName(),
                                    selected = difficulty in settings.selectedDifficulties,
                                    color = SongVisualUtils.difficultyColor(
                                        difficulty = difficulty,
                                        darkTheme = darkTheme,
                                        brightenDark = true,
                                    ),
                                    onClick = {
                                        onSettingsChange(
                                            settings.copy(
                                                selectedDifficulties = settings.selectedDifficulties
                                                    .toggled(difficulty),
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                        ScoreQueryFilterDivider()
                        val levelRangeEnabled = settings.selectedDifficulties.isNotEmpty()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.catalog_filter_level_range),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = formatLevelRange(settings.minLevel, settings.maxLevel),
                                style = MiuixTheme.textStyles.body1,
                                color = if (levelRangeEnabled) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                },
                            )
                        }
                        RangeSlider(
                            value = settings.minLevel.toFloat()..settings.maxLevel.toFloat(),
                            onValueChange = { range ->
                                onSettingsChange(
                                    settings.copy(
                                        minLevel = range.start.toSteppedLevel(),
                                        maxLevel = range.endInclusive.toSteppedLevel(),
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = levelRangeEnabled,
                            valueRange = 1f..15f,
                            steps = 139,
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
                ScoreQueryFilterSection(stringResource(R.string.score_query_filter_category)) {
                    ScoreQueryFilterChipGroup(
                        values = categories,
                        selectedValues = settings.selectedCategories,
                        onToggle = { category ->
                            onSettingsChange(
                                settings.copy(
                                    selectedCategories = settings.selectedCategories.toggled(category),
                                ),
                            )
                        },
                    )
                }
            }
            item {
                ScoreQueryFilterSection(stringResource(R.string.score_query_filter_version)) {
                    ScoreQueryFilterChipGroup(
                        values = versions,
                        selectedValues = settings.selectedVersions,
                        onToggle = { version ->
                            onSettingsChange(
                                settings.copy(
                                    selectedVersions = settings.selectedVersions.toggled(version),
                                ),
                            )
                        },
                    )
                }
            }
            item {
                ScoreQueryFilterSection(stringResource(R.string.score_query_filter_type)) {
                    ScoreQueryFilterChipGroup(
                        values = ChartTypeOptions,
                        selectedValues = settings.selectedTypes,
                        displayValue = { it.uppercase() },
                        colorForValue = { type ->
                            if (type == "dx") ChartTypeDxColor else MiuixTheme.colorScheme.primary
                        },
                        onToggle = { type ->
                            onSettingsChange(
                                settings.copy(selectedTypes = settings.selectedTypes.toggled(type)),
                            )
                        },
                    )
                }
            }
            item {
                ScoreQueryFilterSection(stringResource(R.string.score_query_filter_rank)) {
                    ScoreQueryFilterChipGroup(
                        values = RankOptions,
                        selectedValues = settings.selectedRanks,
                        colorForValue = { rank ->
                            ScoreStatusColors.rank(rank) ?: MiuixTheme.colorScheme.primary
                        },
                        onToggle = { rank ->
                            onSettingsChange(
                                settings.copy(selectedRanks = settings.selectedRanks.toggled(rank)),
                            )
                        },
                    )
                }
            }
            item {
                ScoreQueryFilterSection(stringResource(R.string.best50_stats_stars)) {
                    ScoreQueryFilterChipGroup(
                        values = DxStarOptions,
                        selectedValues = settings.selectedDxStars,
                        displayValue = { "${it}★" },
                        colorForValue = { ScoreStatusColors.dxStar(it, highContrastOnLight = true) },
                        onToggle = { stars ->
                            onSettingsChange(settings.copy(selectedDxStars = settings.selectedDxStars.toggled(stars)))
                        },
                    )
                }
            }
            item {
                ScoreQueryFilterSection(stringResource(R.string.score_query_filter_fc)) {
                    ScoreQueryFilterChipGroup(
                        values = FcOptions,
                        selectedValues = settings.selectedFc,
                        colorForValue = { fc -> ScoreStatusColors.combo(fc) ?: MiuixTheme.colorScheme.primary },
                        onToggle = { fc ->
                            onSettingsChange(settings.copy(selectedFc = settings.selectedFc.toggled(fc)))
                        },
                    )
                }
            }
            item {
                ScoreQueryFilterSection(stringResource(R.string.score_query_filter_fs)) {
                    ScoreQueryFilterChipGroup(
                        values = FsOptions,
                        selectedValues = settings.selectedFs,
                        colorForValue = { fs -> ScoreStatusColors.sync(fs) ?: MiuixTheme.colorScheme.primary },
                        onToggle = { fs ->
                            onSettingsChange(settings.copy(selectedFs = settings.selectedFs.toggled(fs)))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreQueryFilterSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun <T> ScoreQueryFilterChipGroup(
    values: List<T>,
    selectedValues: Set<T>,
    onToggle: (T) -> Unit,
    displayValue: (T) -> String = { it.toString() },
    colorForValue: @Composable (T) -> Color = { MiuixTheme.colorScheme.primary },
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        values.forEach { value ->
            ScoreQueryFilterChip(
                title = displayValue(value),
                selected = value in selectedValues,
                color = colorForValue(value),
                onClick = { onToggle(value) },
            )
        }
    }
}

@Composable
private fun ScoreQueryFilterDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
    )
}

@Composable
private fun ScoreQueryFilterChip(
    title: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        if (selected) color else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f),
        label = "score-query-filter-background",
    )
    val border by animateColorAsState(
        if (selected) color.copy(alpha = 0.45f) else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.09f),
        label = "score-query-filter-border",
    )
    val contentColor by animateColorAsState(
        if (selected) Color.White else MiuixTheme.colorScheme.onSurface,
        label = "score-query-filter-content",
    )
    Box(
        modifier = Modifier
            .squircleSurface(background, 50.dp, extension = SquircleExtension)
            .border(1.dp, border, CircleShape)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = title, style = MiuixTheme.textStyles.footnote1, color = contentColor, maxLines = 1)
    }
}

@Composable
private fun String.displayName(): String = when (this) {
    "basic" -> stringResource(R.string.catalog_filter_basic)
    "advanced" -> stringResource(R.string.catalog_filter_advanced)
    "expert" -> stringResource(R.string.catalog_filter_expert)
    "master" -> stringResource(R.string.catalog_filter_master)
    "remaster" -> stringResource(R.string.catalog_filter_remaster)
    else -> uppercase()
}

private fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value

private fun Float.toSteppedLevel(): Double = kotlin.math.round(this * 10f).toInt() / 10.0

/** 定数区间标签固定一位小数，避免跟随系统 Locale 的小数分隔符变化。 */
private fun formatLevelRange(minLevel: Double, maxLevel: Double): String =
    String.format(Locale.ROOT, "%.1f - %.1f", minLevel, maxLevel)

/** DX 谱面用橙色，和曲库筛选保持一致；STD 沿用主题主色。 */
private val ChartTypeDxColor = Color(0xFFFF9500)

private val DifficultyOptions = listOf("basic", "advanced", "expert", "master", "remaster")
private val RankOptions = listOf("SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D")
private val DxStarOptions = (0..5).toList()
private val FcOptions = listOf("AP+", "AP", "FC+", "FC")
private val FsOptions = listOf("FDX+", "FDX", "FS+", "FS")
private val ChartTypeOptions = listOf("dx", "std")
