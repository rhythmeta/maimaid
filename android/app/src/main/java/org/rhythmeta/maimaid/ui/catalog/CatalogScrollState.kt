package org.rhythmeta.maimaid.ui.catalog

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember

@Stable
internal class CatalogScrollState(
    val list: LazyListState,
    val grid: CatalogPhotoGridState,
) {
    fun transferTo(displayMode: CatalogDisplayMode) {
        when (displayMode) {
            CatalogDisplayMode.List -> list.requestScrollToItem(grid.firstVisibleItemIndex)
            CatalogDisplayMode.Grid -> grid.requestScrollToItem(list.firstVisibleItemIndex)
        }
    }
}

@Composable
internal fun rememberCatalogScrollState(grid: CatalogPhotoGridState): CatalogScrollState {
    val list = rememberLazyListState()
    return remember(list, grid) { CatalogScrollState(list, grid) }
}
