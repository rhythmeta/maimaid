package org.rhythmeta.maimaid.ui.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.ui.components.DifficultyFilter
import org.rhythmeta.maimaid.ui.components.ExpandableBottomSheet
import org.rhythmeta.maimaid.ui.components.FilterChipGroup
import org.rhythmeta.maimaid.ui.components.FilterSection
import org.rhythmeta.maimaid.ui.components.toSteppedLevel
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CatalogFilterDialog(
    show: Boolean,
    settings: CatalogFilterSettings,
    categories: List<String>,
    versions: List<String>,
    includeDifficultyAndType: Boolean = true,
    onSettingsChange: (CatalogFilterSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    val resetLabel = stringResource(R.string.catalog_filter_reset)
    val doneLabel = stringResource(R.string.catalog_filter_done)
    ExpandableBottomSheet(
        visible = show,
        onDismissRequest = onDismiss,
        expandActionLabel = stringResource(R.string.catalog_filter_expand),
        collapseActionLabel = stringResource(R.string.catalog_filter_collapse),
        expandedStateDescription = stringResource(R.string.catalog_filter_sheet_expanded),
        halfExpandedStateDescription = stringResource(R.string.catalog_filter_sheet_half),
        header = {
            IconButton(
                onClick = {
                    onSettingsChange(CatalogFilterSettings())
                },
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = resetLabel,
                )
            }
            Text(
                text = stringResource(R.string.catalog_filter_title),
                style = MiuixTheme.textStyles.title3,
                modifier = Modifier.align(Alignment.Center),
                maxLines = 1,
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = doneLabel,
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
            item {
                FilterSection(title = stringResource(R.string.catalog_filter_quick)) {
                    CatalogFilterToggleRow(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = stringResource(R.string.catalog_filter_favorites),
                        checked = settings.showFavoritesOnly,
                        onCheckedChange = {
                            onSettingsChange(settings.copy(showFavoritesOnly = it))
                        },
                    )
                    CatalogFilterToggleRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = stringResource(R.string.catalog_filter_hide_unavailable),
                        checked = settings.hideUnavailableSongs,
                        onCheckedChange = {
                            onSettingsChange(settings.copy(hideUnavailableSongs = it))
                        },
                    )
                    CatalogFilterToggleRow(
                        icon = Icons.Rounded.PlayCircle,
                        title = stringResource(R.string.catalog_filter_playable_only),
                        checked = settings.showPlayableSongsOnly,
                        onCheckedChange = {
                            onSettingsChange(settings.copy(showPlayableSongsOnly = it))
                        },
                    )
                }
            }

            if (includeDifficultyAndType) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterSection(title = stringResource(R.string.catalog_filter_difficulty)) {
                        DifficultyFilter(
                            selected = settings.selectedDifficulties,
                            minLevel = settings.minLevel,
                            maxLevel = settings.maxLevel,
                            onSelectionChange = { onSettingsChange(settings.copy(selectedDifficulties = it)) },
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
                FilterSection(title = stringResource(R.string.catalog_filter_category)) {
                    FilterChipGroup(
                        values = categories,
                        selectedValues = settings.selectedCategories,
                        onSelectionChange = { onSettingsChange(settings.copy(selectedCategories = it)) },
                    )
                }
            }

            item {
                FilterSection(title = stringResource(R.string.catalog_filter_version)) {
                    FilterChipGroup(
                        values = versions,
                        selectedValues = settings.selectedVersions,
                        onSelectionChange = { onSettingsChange(settings.copy(selectedVersions = it)) },
                    )
                }
            }

            if (includeDifficultyAndType) item {
                FilterSection(title = stringResource(R.string.catalog_filter_type)) {
                    FilterChipGroup(
                        values = ChartTypes,
                        selectedValues = settings.selectedTypes,
                        displayValue = { it.uppercase() },
                        colorForValue = { type ->
                            SongVisualUtils.chartTypeColor(
                                type = type,
                                darkTheme = darkTheme,
                                fallbackColor = SongVisualUtils.utageColor(darkTheme),
                            )
                        },
                        onSelectionChange = { onSettingsChange(settings.copy(selectedTypes = it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogFilterToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MiuixTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private val ChartTypes = listOf("dx", "std", "utage")
