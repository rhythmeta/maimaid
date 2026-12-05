package org.rhythmeta.maimaid.ui.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.rhythmeta.maimaid.ui.components.ZoomableCoverGrid

@RunWith(AndroidJUnit4::class)
class CatalogScrollStateTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun transfersTheFirstVisibleSongInBothDirections() {
        val songs = List(100) { "song-$it" }
        val scrollState = CatalogScrollState(LazyListState(), CatalogPhotoGridState())
        val displayMode = mutableStateOf(CatalogDisplayMode.List)
        compose.setContent {
            Box(Modifier.size(240.dp)) {
                when (displayMode.value) {
                    CatalogDisplayMode.List -> LazyColumn(
                        state = scrollState.list,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(songs.size) { Spacer(Modifier.height(48.dp)) }
                    }

                    CatalogDisplayMode.Grid -> ZoomableCoverGrid(
                        modifier = Modifier.fillMaxSize(),
                        contentTopPadding = 0.dp,
                        items = songs,
                        state = scrollState.grid,
                        itemKey = { it },
                    ) { _, _, _, _ -> Spacer(Modifier.fillMaxSize()) }
                }
            }
        }

        runBlocking { withContext(Dispatchers.Main) { scrollState.list.scrollToItem(15) } }
        compose.runOnIdle {
            scrollState.transferTo(CatalogDisplayMode.Grid)
            displayMode.value = CatalogDisplayMode.Grid
        }
        compose.runOnIdle {
            assertEquals(15, scrollState.grid.firstVisibleItemIndex)
            scrollState.grid.requestScrollToItem(40)
        }
        compose.runOnIdle {
            assertEquals(40, scrollState.grid.firstVisibleItemIndex)
            scrollState.transferTo(CatalogDisplayMode.List)
            displayMode.value = CatalogDisplayMode.List
        }
        compose.runOnIdle { assertEquals(40, scrollState.list.firstVisibleItemIndex) }
    }
}
