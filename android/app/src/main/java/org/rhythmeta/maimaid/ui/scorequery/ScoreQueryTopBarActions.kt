package org.rhythmeta.maimaid.ui.scorequery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.ScoreQueryDisplayMode
import org.rhythmeta.maimaid.core.data.ScoreQuerySortMode
import org.rhythmeta.maimaid.ui.components.DisplayModeAction
import org.rhythmeta.maimaid.ui.components.FilterAction
import org.rhythmeta.maimaid.ui.components.SortMenuAction

@Composable
internal fun ScoreQueryTopBarActions(
    displayMode: ScoreQueryDisplayMode,
    sortMode: ScoreQuerySortMode,
    sortAscending: Boolean,
    filterActive: Boolean,
    onDisplayModeChange: (ScoreQueryDisplayMode) -> Unit,
    onSortModeChange: (ScoreQuerySortMode) -> Unit,
    onSortAscendingChange: (Boolean) -> Unit,
    onShowFilter: () -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val grid = displayMode == ScoreQueryDisplayMode.Grid
    DisplayModeAction(
        grid = grid,
        label = stringResource(if (grid) R.string.score_query_display_list else R.string.score_query_display_grid),
    ) {
        onDisplayModeChange(if (grid) ScoreQueryDisplayMode.List else ScoreQueryDisplayMode.Grid)
    }
    SortMenuAction(
        title = stringResource(R.string.score_query_sort_title),
        options = ScoreQuerySortMode.entries,
        selected = sortMode,
        label = { sortModeLabel(it) },
        ascending = sortAscending,
        directionLabel = stringResource(
            if (sortAscending) R.string.score_query_sort_ascending else R.string.score_query_sort_descending,
        ),
        onSelect = onSortModeChange,
        onAscendingChange = onSortAscendingChange,
        expanded = sortMenuExpanded,
        onExpandedChange = { sortMenuExpanded = it },
    )
    FilterAction(filterActive, stringResource(R.string.score_query_filter_title)) {
        sortMenuExpanded = false
        onShowFilter()
    }
}

@Composable
private fun sortModeLabel(mode: ScoreQuerySortMode): String = stringResource(
    when (mode) {
        ScoreQuerySortMode.Rating -> R.string.score_query_sort_rating
        ScoreQuerySortMode.Achievement -> R.string.score_query_sort_achievement
        ScoreQuerySortMode.Level -> R.string.score_query_sort_level
    },
)
