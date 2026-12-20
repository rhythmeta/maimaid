package org.rhythmeta.maimaid.core.data

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.rhythmeta.maimaid.core.backup.BackupCodec
import org.rhythmeta.maimaid.core.backup.IosBackupSettings
import org.rhythmeta.backup.proto.BackupProtocol as Proto

/** Every repository in this suite uses a private temporary DataStore, never the app's preferences. */
@RunWith(AndroidJUnit4::class)
class ConstantTablePreferencesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.cacheDir, "constant-table-preferences-test-${UUID.randomUUID()}").apply { mkdirs() }
    private val storeJobs = mutableListOf<Job>()
    private val customSettings = ConstantTableSettings(
        minLevel = 13.5,
        maxLevel = 14.2,
        includeScores = true,
        selectedCategories = setOf("maimai", "POPS＆アニメ"),
        selectedVersions = setOf("PRiSM PLUS", "BUDDiES PLUS"),
        showFavoritesOnly = true,
        hideUnavailableSongs = true,
        showPlayableSongsOnly = true,
        utageOnly = true,
    )

    @After
    fun cleanup() = runBlocking {
        storeJobs.forEach { it.cancelAndJoin() }
        directory.deleteRecursively()
        Unit
    }

    @Test
    fun settingsSurviveClosingAndRecreatingTheDataStore() = runBlocking {
        val file = File(directory, "persistent.preferences_pb")
        val firstStore = newStore(file)
        AppPreferencesRepository(context, firstStore).setConstantTableSettings(customSettings)
        storeJobs.last().cancelAndJoin()

        val reopened = AppPreferencesRepository(context, newStore(file))
        assertEquals(customSettings, reopened.constantTableSettings.first())
    }

    @Test
    fun settingsAreIncludedInTheProtobufBackupRoundTrip() = runBlocking {
        val original = repository("source")
        original.setConstantTableSettings(customSettings)
        val settings = original.exportBackupSettings()
        val exported = settings.single { it.key == "android.maimaid.constant_table_settings" }
        assertEquals("string", exported.kind)
        val snapshot = Proto.Snapshot.newBuilder()
            .setMagic("RHYTHMETA_BACKUP")
            .setFormatVersion(1)
            .setGame("maimaid")
            .addProfiles(Proto.Profile.newBuilder().setId(UUID.randomUUID().toString()).setName("Test").setActive(true))
            .addAllSettings(settings)
            .build()

        val restored = repository("destination")
        restored.restoreBackupSettings(BackupCodec.decode(BackupCodec.encode(snapshot)).settingsList)
        assertEquals(customSettings, restored.constantTableSettings.first())
    }

    @Test
    fun restoresIosSettingsAndExportsAndroidValues() = runBlocking {
        // The fixture uses Foundation's binary property lists and the shared protobuf schema.
        val bytes = InstrumentationRegistry.getInstrumentation().context.assets
            .open("ios-settings-v1.backup").use { it.readBytes() }
        val snapshot = BackupCodec.decode(bytes)
        val dataStore = newStore(File(directory, "ios.preferences_pb"))
        val repository = AppPreferencesRepository(context, dataStore)
        repository.restoreBackupSettings(snapshot.settingsList)

        assertEquals(CatalogSortOption.VersionAndDate, repository.catalogSortOption.first())
        assertEquals(false, repository.catalogSortAscending.first())
        assertEquals(true, repository.catalogHideUnavailableSongs.first())
        assertEquals(true, repository.catalogShowPlayableSongsOnly.first())
        assertEquals(CatalogSortOption.Difficulty, repository.collectionsSortOption.first())
        assertEquals(false, repository.collectionsSortAscending.first())
        val gridKeys = listOf("catalog_grid_columns", "collections_grid_columns", "score_query_grid_columns")
        val stored = dataStore.data.first()
        gridKeys.forEach { assertEquals(3, stored[intPreferencesKey(it)]) }
        assertEquals(ScoreQueryDisplayMode.List, repository.scoreQueryDisplayMode.first())
        assertEquals(ScoreQuerySortMode.Achievement, repository.scoreQuerySortMode.first())
        assertEquals(true, repository.scoreQuerySortAscending.first())
        assertEquals(3, repository.scoreQuerySummaryTab.first())
        assertEquals(
            ScoreQueryFilterSettings(
                selectedDifficulties = setOf("master"), selectedVersions = setOf("BUDDiES"),
                selectedCategories = setOf("POPS＆アニメ"), selectedTypes = setOf("dx"),
                minLevel = 13.5, maxLevel = 14.2, selectedRanks = setOf("SSS+"),
                selectedDxStars = setOf(0, 5), selectedFc = setOf("AP+"), selectedFs = setOf("FDX+"),
            ),
            repository.scoreQueryFilterSettings.first(),
        )
        assertEquals(Best50ConstantMode.Fitted, repository.best50ConstantMode.first())
        assertEquals(true, repository.best50Theoretical.first())
        assertEquals(
            Best50FilterSettings(
                selectedDifficulties = setOf("expert"), selectedCategories = setOf("maimai"),
                selectedTypes = setOf("std"), minLevel = 11.5, maxLevel = 12.5, selectedRanks = setOf("SS"),
                selectedDxStars = setOf(3), selectedFc = setOf("FC+"), selectedFs = setOf("FS+"),
            ),
            repository.best50FilterSettings.first(),
        )
        assertEquals(
            customSettings.copy(selectedCategories = setOf("maimai"), selectedVersions = setOf("PRiSM PLUS")),
            repository.constantTableSettings.first(),
        )
        repository.setCatalogSortOption(CatalogSortOption.Difficulty)
        val exported = repository.exportBackupSettings()
        val carried = snapshot.settingsList.filterNot(IosBackupSettings::isPortable)
        assertEquals(listOf("ios.maimaid.autoUpload"), carried.map { it.key })
        assertEquals("Difficulty", exported.single { it.key == "android.maimaid.catalog_sort_option" }.stringValue)
        repository.restoreBackupSettings(snapshot.settingsList + exported)
        assertEquals(CatalogSortOption.Difficulty, repository.catalogSortOption.first())
        repository.restoreBackupSettings(emptyList())
        assertTrue(gridKeys.all { dataStore.data.first()[intPreferencesKey(it)] == null })
        assertEquals(Best50FilterSettings(), repository.best50FilterSettings.first())
    }

    @Test
    fun migratesExistingGridSettingsOnce() = runBlocking {
        val legacy = newStore(File(directory, "legacy-grid.preferences_pb"))
        val catalog = intPreferencesKey("catalog_grid_columns")
        legacy.edit { it[catalog] = 3 }
        val file = File(directory, "migrated-grid.preferences_pb")
        val migrations = listOf(CoverGridPreferencesMigration(context, legacy))
        val appPreferences = newStore(file, migrations)
        val repository = AppPreferencesRepository(context, appPreferences)
        assertEquals(3, appPreferences.data.first()[catalog])
        assertEquals(3L, repository.exportBackupSettings().single { it.key == "android.maimaid.catalog_grid_columns" }.integerValue)

        repository.restoreBackupSettings(emptyList())
        storeJobs.last().cancelAndJoin()
        assertEquals(null, newStore(file, migrations).data.first()[catalog])
    }

    @Test
    fun olderBackupWithoutTheKeyRestoresDefaults() = runBlocking {
        val repository = repository("legacy")
        repository.setConstantTableSettings(customSettings)

        repository.restoreBackupSettings(emptyList())

        assertEquals(ConstantTableSettings(), repository.constantTableSettings.first())
        assertTrue(repository.exportBackupSettings().none { it.key == "android.maimaid.constant_table_settings" })
    }

    @Test
    fun malformedPayloadFallsBackAndValidOutOfBoundsPayloadIsNormalized() = runBlocking {
        val repository = repository("invalid")
        repository.restoreBackupSettings(listOf(setting("{malformed")))
        assertEquals(ConstantTableSettings(), repository.constantTableSettings.first())

        repository.restoreBackupSettings(listOf(setting("""{"minLevel":-8,"maxLevel":30,"includeScores":true}""")))
        assertEquals(ConstantTableSettings(minLevel = 1.0, maxLevel = 15.0, includeScores = true), repository.constantTableSettings.first())

        repository.restoreBackupSettings(listOf(setting("""{"includeScores":true,"futureOption":true}""")))
        assertEquals(ConstantTableSettings(includeScores = true), repository.constantTableSettings.first())
    }

    @Test
    fun concurrentFieldUpdatesKeepEverySetting() = runBlocking {
        val repository = repository("atomic")
        coroutineScope {
            launch { repository.updateConstantTableSettings { it.copy(minLevel = 13.5, maxLevel = 14.2) } }
            launch { repository.updateConstantTableSettings { it.copy(includeScores = true) } }
            launch { repository.updateConstantTableSettings { it.copy(selectedCategories = customSettings.selectedCategories) } }
            launch { repository.updateConstantTableSettings { it.copy(selectedVersions = customSettings.selectedVersions) } }
            launch { repository.updateConstantTableSettings { it.copy(showFavoritesOnly = true) } }
            launch { repository.updateConstantTableSettings { it.copy(hideUnavailableSongs = true) } }
            launch { repository.updateConstantTableSettings { it.copy(showPlayableSongsOnly = true) } }
            launch { repository.updateConstantTableSettings { it.copy(utageOnly = true) } }
        }

        assertEquals(customSettings, repository.constantTableSettings.first())
    }

    private fun setting(payload: String): Proto.Setting = Proto.Setting.newBuilder()
        .setKey("android.maimaid.constant_table_settings")
        .setKind("string")
        .setStringValue(payload)
        .build()

    private fun repository(name: String): AppPreferencesRepository =
        AppPreferencesRepository(context, newStore(File(directory, "$name.preferences_pb")))

    private fun newStore(
        file: File,
        migrations: List<DataMigration<Preferences>> = emptyList(),
    ): DataStore<Preferences> {
        val job = SupervisorJob()
        storeJobs += job
        return PreferenceDataStoreFactory.create(migrations = migrations, scope = CoroutineScope(job + Dispatchers.IO)) { file }
    }
}
