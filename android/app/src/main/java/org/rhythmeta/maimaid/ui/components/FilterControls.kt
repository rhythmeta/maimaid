package org.rhythmeta.maimaid.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.RangeSlider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun FilterSection(
    title: String,
    contentModifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    insideMargin: PaddingValues = PaddingValues(16.dp),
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
            insideMargin = insideMargin,
        ) {
            Column(
                modifier = contentModifier,
                verticalArrangement = Arrangement.spacedBy(spacing),
                content = content,
            )
        }
    }
}

@Composable
internal fun <T> FilterChipGroup(
    values: List<T>,
    selectedValues: Set<T>,
    onSelectionChange: (Set<T>) -> Unit,
    displayValue: @Composable (T) -> String = { it.toString() },
    colorForValue: @Composable (T) -> Color = { MiuixTheme.colorScheme.primary },
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        values.forEach { value ->
            FilterChip(
                title = displayValue(value),
                selected = value in selectedValues,
                color = colorForValue(value),
                onClick = {
                    onSelectionChange(if (value in selectedValues) selectedValues - value else selectedValues + value)
                },
            )
        }
    }
}

@Composable
private fun FilterDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
    )
}

@Composable
private fun FilterChip(
    title: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    role: Role = Role.Checkbox,
) {
    val background by animateColorAsState(
        if (selected) color else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f),
        label = "filter-background",
    )
    val border by animateColorAsState(
        if (selected) color.copy(alpha = 0.45f) else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.09f),
        label = "filter-border",
    )
    val contentColor by animateColorAsState(
        if (selected) Color.White else MiuixTheme.colorScheme.onSurface,
        label = "filter-content",
    )
    Box(
        modifier = Modifier
            .squircleSurface(background, 50.dp, extension = SquircleExtension)
            .border(1.dp, border, CircleShape)
            .toggleable(
                value = selected,
                role = role,
                onValueChange = { onClick() },
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = title, style = MiuixTheme.textStyles.footnote1, color = contentColor, maxLines = 1)
    }
}

/**
 * Single-choice chips: exactly one value stays selected, so tapping the selected chip keeps it
 * instead of clearing the group.
 */
@Composable
internal fun <T> SingleSelectFilterChipGroup(
    values: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    displayValue: @Composable (T) -> String = { it.toString() },
    colorForValue: @Composable (T) -> Color = { MiuixTheme.colorScheme.primary },
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        values.forEach { value ->
            FilterChip(
                title = displayValue(value),
                selected = value == selected,
                color = colorForValue(value),
                onClick = { onSelect(value) },
                role = Role.RadioButton,
            )
        }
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

@Composable
internal fun DifficultyFilter(
    selected: Set<String>,
    minLevel: Double,
    maxLevel: Double,
    onSelectionChange: (Set<String>) -> Unit,
    onRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    rangeLabel: String = "$minLevel - $maxLevel",
) {
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    FilterChipGroup(
        values = DifficultyOptions,
        selectedValues = selected,
        displayValue = { it.displayName() },
        colorForValue = { SongVisualUtils.difficultyColor(it, darkTheme = darkTheme, brightenDark = true) },
        onSelectionChange = onSelectionChange,
    )
    FilterDivider()
    val enabled = selected.isNotEmpty()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.catalog_filter_level_range),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = rangeLabel,
            style = MiuixTheme.textStyles.body1,
            color = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
    RangeSlider(
        value = minLevel.toFloat()..maxLevel.toFloat(),
        onValueChange = onRangeChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        valueRange = 1f..15f,
        steps = 139,
    )
}

internal fun Float.toSteppedLevel(): Double = kotlin.math.round(this * 10f).toInt() / 10.0

private val DifficultyOptions = listOf("basic", "advanced", "expert", "master", "remaster")
internal val RankOptions = listOf("SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D")
internal val DxStarOptions = ScoreRules.dxStarLevels.toList()
internal val FcOptions = listOf("AP+", "AP", "FC+", "FC")
internal val FsOptions = listOf("FDX+", "FDX", "FS+", "FS")
internal val ChartTypeOptions = listOf("dx", "std")
