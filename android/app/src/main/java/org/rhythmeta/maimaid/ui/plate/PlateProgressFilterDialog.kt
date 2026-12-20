package org.rhythmeta.maimaid.ui.plate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.PlateProgressResponse
import org.rhythmeta.maimaid.core.data.PlateType
import org.rhythmeta.maimaid.core.data.VersionPlateGroup
import org.rhythmeta.maimaid.ui.components.ExpandableBottomSheet
import org.rhythmeta.maimaid.ui.components.FilterSection
import org.rhythmeta.maimaid.ui.components.PreferenceIcon
import org.rhythmeta.maimaid.ui.components.SingleSelectFilterChipGroup
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PlateProgressFilterDialog(
    show: Boolean,
    response: PlateProgressResponse,
    remainingOnly: Boolean,
    sortByProgress: Boolean,
    onSortByProgressChange: (Boolean) -> Unit,
    difficulties: List<String>,
    difficultyLabels: List<String>,
    plateTypes: List<PlateType>,
    plateTypeLabels: List<String>,
    onRemainingOnlyChange: (Boolean) -> Unit,
    onSelectGroup: (VersionPlateGroup) -> Unit,
    onSelectDifficulty: (String) -> Unit,
    onSelectPlateType: (PlateType) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val group = response.selectedGroup
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    val canReset = !sortByProgress || remainingOnly ||
        response.difficulty != "master" ||
        response.plateType != PlateType.Sho ||
        group?.id != response.chronologicalGroups.firstOrNull()?.id
    ExpandableBottomSheet(
        visible = show,
        onDismissRequest = onDismiss,
        expandActionLabel = stringResource(R.string.catalog_filter_expand),
        collapseActionLabel = stringResource(R.string.catalog_filter_collapse),
        expandedStateDescription = stringResource(R.string.catalog_filter_sheet_expanded),
        halfExpandedStateDescription = stringResource(R.string.catalog_filter_sheet_half),
        header = {
            IconButton(onClick = onReset, enabled = canReset, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = stringResource(R.string.catalog_filter_reset),
                    tint = if (canReset) {
                        MiuixTheme.colorScheme.onSurface
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                )
            }
            Text(
                text = stringResource(R.string.plate_filters),
                style = MiuixTheme.textStyles.title3,
                modifier = Modifier.align(Alignment.Center),
                maxLines = 1,
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.catalog_filter_done),
                    tint = MiuixTheme.colorScheme.primary,
                )
            }
        },
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = topInset + 12.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                FilterSection(
                    title = stringResource(R.string.catalog_filter_quick),
                    insideMargin = PaddingValues(0.dp),
                    spacing = 0.dp,
                ) {
                    SwitchPreference(
                        title = stringResource(R.string.plate_remaining_only),
                        startAction = {
                            PreferenceIcon(Icons.Rounded.PendingActions, tint = MiuixTheme.colorScheme.primary)
                        },
                        checked = remainingOnly,
                        onCheckedChange = onRemainingOnlyChange,
                    )
                    WindowDropdownPreference(
                        title = stringResource(R.string.plate_version_sort),
                        startAction = {
                            PreferenceIcon(Icons.AutoMirrored.Rounded.Sort, tint = MiuixTheme.colorScheme.primary)
                        },
                        items = listOf(
                            stringResource(R.string.plate_sort_progress),
                            stringResource(R.string.catalog_sort_default),
                        ),
                        selectedIndex = if (sortByProgress) 0 else 1,
                        onSelectedIndexChange = { onSortByProgressChange(it == 0) },
                    )
                }
            }
            item {
                FilterSection(title = stringResource(R.string.plate_version)) {
                    SingleSelectFilterChipGroup(
                        values = if (sortByProgress) response.groups else response.newestFirstGroups,
                        selected = group,
                        displayValue = { it.displayName },
                        onSelect = onSelectGroup,
                    )
                }
            }
            item {
                FilterSection(title = stringResource(R.string.plate_difficulty)) {
                    SingleSelectFilterChipGroup(
                        values = difficulties,
                        selected = difficulties.firstOrNull { it == response.difficulty },
                        displayValue = { difficultyLabels[difficulties.indexOf(it)] },
                        colorForValue = {
                            SongVisualUtils.difficultyColor(
                                difficulty = it,
                                darkTheme = darkTheme,
                                brightenDark = true,
                                fallbackColor = MiuixTheme.colorScheme.primary,
                            )
                        },
                        onSelect = onSelectDifficulty,
                    )
                }
            }
            item {
                FilterSection(title = stringResource(R.string.plate_type)) {
                    SingleSelectFilterChipGroup(
                        values = plateTypes,
                        selected = plateTypes.firstOrNull { it == response.plateType },
                        displayValue = { plateTypeLabels[plateTypes.indexOf(it)] },
                        colorForValue = { plateColor(it) },
                        onSelect = onSelectPlateType,
                    )
                }
            }
        }
    }
}
