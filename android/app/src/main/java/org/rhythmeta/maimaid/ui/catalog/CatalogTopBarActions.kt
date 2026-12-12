package org.rhythmeta.maimaid.ui.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.CatalogSortOption
import org.rhythmeta.maimaid.ui.components.DisplayModeAction
import org.rhythmeta.maimaid.ui.components.FilterAction
import org.rhythmeta.maimaid.ui.components.SortMenuAction

@Composable
internal fun CatalogTopBarActions(
    displayMode: CatalogDisplayMode,
    sortOption: CatalogSortOption,
    sortAscending: Boolean,
    filterActive: Boolean,
    onDisplayModeChange: (CatalogDisplayMode) -> Unit,
    onSortOptionChange: (CatalogSortOption) -> Unit,
    onSortAscendingChange: (Boolean) -> Unit,
    onShowFilter: () -> Unit,
) {
    val grid = displayMode == CatalogDisplayMode.Grid
    DisplayModeAction(
        grid = grid,
        label = stringResource(if (grid) R.string.catalog_display_list else R.string.catalog_display_grid),
    ) {
        onDisplayModeChange(if (grid) CatalogDisplayMode.List else CatalogDisplayMode.Grid)
    }
    CatalogSortTopBarAction(
        sortOption = sortOption,
        sortAscending = sortAscending,
        onSortOptionChange = onSortOptionChange,
        onSortAscendingChange = onSortAscendingChange,
    )

    FilterAction(filterActive, stringResource(R.string.catalog_filter_title), onShowFilter)
}

@Composable
internal fun CatalogSortTopBarAction(
    sortOption: CatalogSortOption,
    sortAscending: Boolean,
    onSortOptionChange: (CatalogSortOption) -> Unit,
    onSortAscendingChange: (Boolean) -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    SortMenuAction(
        title = stringResource(R.string.catalog_sort_title),
        options = CatalogSortOption.entries,
        selected = sortOption,
        label = { sortOptionLabel(it) },
        ascending = sortAscending,
        directionLabel = stringResource(
            if (sortAscending) R.string.catalog_sort_ascending else R.string.catalog_sort_descending,
        ),
        onSelect = onSortOptionChange,
        onAscendingChange = onSortAscendingChange,
        expanded = sortMenuExpanded,
        onExpandedChange = { sortMenuExpanded = it },
    )
}

@Composable
private fun sortOptionLabel(option: CatalogSortOption): String = stringResource(
    when (option) {
        CatalogSortOption.DefaultOrder -> R.string.catalog_sort_default
        CatalogSortOption.VersionAndDate -> R.string.catalog_sort_version_date
        CatalogSortOption.Difficulty -> R.string.catalog_sort_difficulty
    },
)
