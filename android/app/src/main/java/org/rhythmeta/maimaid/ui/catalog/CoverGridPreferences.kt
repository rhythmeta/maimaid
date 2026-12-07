package org.rhythmeta.maimaid.ui.catalog

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import org.rhythmeta.maimaid.core.data.appPreferencesDataStore

enum class CoverGridPage(internal val preferenceKey: String) {
    Catalog("catalog_grid_columns"),
    ScoreQuery("score_query_grid_columns"),
    Collections("collections_grid_columns"),
}

internal class CoverGridPreferences(context: Context, page: CoverGridPage) {
    private val store = context.applicationContext.appPreferencesDataStore
    private val key = intPreferencesKey(page.preferenceKey)

    val columns = store.data.map { it[key]?.takeIf { count -> count == 3 || count == 5 } ?: 5 }
        .distinctUntilChanged()

    suspend fun saveColumns(columns: Int) {
        require(columns == 3 || columns == 5)
        store.edit { it[key] = columns }
    }
}

@Composable
fun rememberCatalogPhotoGridState(page: CoverGridPage): CatalogPhotoGridState {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context, page) { CoverGridPreferences(context, page) }
    val state = rememberSaveable(page, saver = CatalogPhotoGridState.Saver) { CatalogPhotoGridState() }
    LaunchedEffect(state, preferences) {
        preferences.columns.collectLatest { columns ->
            snapshotFlow { state.transforming }.first { !it }
            state.restoreColumns(columns)
        }
    }
    LaunchedEffect(state, preferences) {
        state.columnSelections.receiveAsFlow().collect { preferences.saveColumns(it) }
    }
    return state
}
