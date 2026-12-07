package org.rhythmeta.maimaid.core.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.legacyCoverGridDataStore by preferencesDataStore(name = "cover_grid_preferences")

internal class CoverGridPreferencesMigration(
    context: Context,
    private val legacy: DataStore<Preferences> = context.legacyCoverGridDataStore,
) : DataMigration<Preferences> {
    private val migrated = booleanPreferencesKey("cover_grid_preferences_migrated")

    override suspend fun shouldMigrate(currentData: Preferences): Boolean = currentData[migrated] != true

    override suspend fun migrate(currentData: Preferences): Preferences {
        val previous = legacy.data.first()
        return currentData.toMutablePreferences().apply {
            for (name in listOf("catalog_grid_columns", "score_query_grid_columns", "collections_grid_columns")) {
                val key = intPreferencesKey(name)
                previous[key]?.let { set(key, it) }
            }
            this[migrated] = true
        }
    }

    override suspend fun cleanUp() = Unit
}
