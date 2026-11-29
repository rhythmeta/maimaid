package org.rhythmeta.maimaid.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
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
        assertEquals(ConstantTableSettings(minLevel = 1.0, maxLevel = 2.0, includeScores = true), repository.constantTableSettings.first())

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

    private fun newStore(file: File): DataStore<Preferences> {
        val job = SupervisorJob()
        storeJobs += job
        return PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file }
    }
}
