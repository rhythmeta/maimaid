package org.rhythmeta.maimaid.ui.constanttable

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.rhythmeta.maimaid.core.data.ConstantTableSettings
import org.rhythmeta.maimaid.ui.catalog.CatalogFilterSettings

@OptIn(ExperimentalCoroutinesApi::class)
class ConstantTableSettingsControllerTest {
    @Test
    fun waitsForSavedSettingsAndNeverWritesDefaultsDuringLoading() = runTest {
        val stored = MutableSharedFlow<ConstantTableSettings>()
        var writes = 0
        val controller = ConstantTableSettingsController(backgroundScope, stored) { writes++ }
        runCurrent()
        assertNull(controller.requestedSettings.value)
        controller.setConstantRange(12.5, 13.2)
        controller.setIncludeScores(true)
        assertEquals(0, writes)
        val saved = ConstantTableSettings(12.5, 13.2, true, setOf("POPS"), setOf("PRiSM"), true)
        stored.emit(saved)
        runCurrent()
        assertEquals(saved, controller.requestedSettings.value)
        assertEquals(saved, controller.appliedSettings.value)
        assertEquals(0, writes)
    }

    @Test
    fun debouncesRangeButFinishAppliesAndSavesImmediately() = runTest {
        val stored = MutableStateFlow(ConstantTableSettings())
        var writes = 0
        val controller = ConstantTableSettingsController(backgroundScope, stored) { update ->
            writes++
            stored.value = update(stored.value)
        }
        runCurrent()
        controller.setConstantRange(13.0, 14.0)
        runCurrent()
        advanceTimeBy(179)
        assertEquals(13.0, controller.requestedSettings.value?.minLevel)
        assertEquals(14.0, controller.appliedSettings.value?.minLevel)
        assertEquals(0, writes)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(13.0, stored.value.minLevel, 0.0)
        assertEquals(13.0, controller.appliedSettings.value?.minLevel)
        assertEquals(1, writes)

        controller.setConstantRange(12.5, 13.0)
        controller.finishConstantRangeChange()
        runCurrent()
        assertEquals(12.5, controller.appliedSettings.value?.minLevel)
        assertEquals(12.5, stored.value.minLevel, 0.0)
        assertEquals(2, writes)
    }

    @Test
    fun delayedWritesDoNotRollBackNewDragOrOverwriteOtherSettings() = runTest {
        val stored = MutableStateFlow(ConstantTableSettings())
        val controller = ConstantTableSettingsController(backgroundScope, stored) { update ->
            delay(100)
            stored.value = update(stored.value)
        }
        runCurrent()
        controller.setConstantRange(13.0, 14.0)
        controller.finishConstantRangeChange()
        runCurrent()
        controller.setConstantRange(12.5, 13.5)
        controller.setIncludeScores(true)
        controller.setFilterSettings(
            CatalogFilterSettings(
                selectedCategories = setOf("POPS"),
                selectedVersions = setOf("PRiSM"),
                showFavoritesOnly = true,
                hideUnavailableSongs = true,
                showPlayableSongsOnly = true,
            ),
        )
        runCurrent()
        advanceTimeBy(100)
        runCurrent()
        assertEquals(12.5, controller.requestedSettings.value?.minLevel)
        assertEquals(true, controller.requestedSettings.value?.includeScores)
        assertEquals(setOf("POPS"), controller.requestedSettings.value?.selectedCategories)
        advanceTimeBy(400)
        runCurrent()
        assertEquals(12.5, stored.value.minLevel, 0.0)
        assertEquals(13.5, stored.value.maxLevel, 0.0)
        assertEquals(true, stored.value.includeScores)
        assertEquals(setOf("POPS"), stored.value.selectedCategories)
        assertEquals(setOf("PRiSM"), stored.value.selectedVersions)
        assertEquals(true, stored.value.showFavoritesOnly)
        assertEquals(true, stored.value.hideUnavailableSongs)
        assertEquals(true, stored.value.showPlayableSongsOnly)
    }

    @Test
    fun observesBackupRestoresAfterReturningToAlreadySavedValues() = runTest {
        val stored = MutableStateFlow(ConstantTableSettings())
        val controller = ConstantTableSettingsController(backgroundScope, stored) { update ->
            stored.value = update(stored.value)
        }
        runCurrent()
        controller.setConstantRange(13.0, 14.0)
        controller.setConstantRange(14.0, 15.0)
        controller.setIncludeScores(true)
        controller.setIncludeScores(false)
        controller.setFilterSettings(CatalogFilterSettings(showFavoritesOnly = true))
        controller.setFilterSettings(CatalogFilterSettings())
        runCurrent()
        advanceTimeBy(180)
        runCurrent()
        val restored = ConstantTableSettings(11.0, 11.0, true, selectedVersions = setOf("PRiSM"))
        stored.value = restored
        runCurrent()
        assertEquals(restored, controller.requestedSettings.value)
        assertEquals(restored, controller.appliedSettings.value)
    }
}
