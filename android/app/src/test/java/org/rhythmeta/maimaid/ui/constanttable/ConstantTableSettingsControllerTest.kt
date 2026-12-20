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
import org.rhythmeta.maimaid.core.data.ConstantTableEntry
import org.rhythmeta.maimaid.core.data.ConstantTableSettings
import org.rhythmeta.maimaid.ui.catalog.CatalogFilterSettings

@OptIn(ExperimentalCoroutinesApi::class)
class ConstantTableSettingsControllerTest {
    private fun chart(level: Double, index: Int) = ConstantTableEntry(
        id = "chart-$index", songIdentifier = "song", songTitle = "Song", imageName = "",
        difficulty = "master", type = "dx", level = level, rank = null, fc = null, fs = null,
        category = if (level < 10) "sparse" else "dense",
    )

    private val uniform = (10..150).map { chart(it / 10.0, it) }

    @Test
    fun restoredRangesAndFilterChangesRespectTheCatalogBudget() = runTest {
        val stored = MutableStateFlow(ConstantTableSettings(1.0, 15.0))
        val controller = ConstantTableSettingsController(backgroundScope, stored) { update ->
            stored.value = update(stored.value)
        }
        runCurrent()
        val charts = listOf(1.0, 4.0, 7.0, 13.0, 13.0, 14.0, 14.1).mapIndexed { index, level -> chart(level, index) }
        controller.setEntries(charts + chart(13.0, 8).copy(isUtage = true))
        runCurrent()
        assertEquals(12.9, stored.value.maxLevel, 0.0)
        controller.setFilterSettings(CatalogFilterSettings(selectedCategories = setOf("sparse")))
        controller.setMaximumLevel(15.0)
        controller.finishConstantRangeChange()
        runCurrent()
        assertEquals(1.0..15.0, stored.value.minLevel..stored.value.maxLevel)
        controller.setFilterSettings(CatalogFilterSettings())
        runCurrent()
        assertEquals(12.9, stored.value.maxLevel, 0.0)
        assertEquals(stored.value, controller.appliedSettings.value)
    }

    @Test
    fun waitsForSavedSettingsAndNeverWritesDefaultsDuringLoading() = runTest {
        val stored = MutableSharedFlow<ConstantTableSettings>()
        var writes = 0
        val controller = ConstantTableSettingsController(backgroundScope, stored) { writes++ }
        runCurrent()
        assertNull(controller.requestedSettings.value)
        controller.setConstantRange(12.5, 13.2)
        controller.setMinimumLevel(12.5)
        controller.setMaximumLevel(13.2)
        controller.setIncludeScores(true)
        controller.setUtageOnly(true)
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
    fun independentEndpointsFollowAcrossCrossingsExactValuesAndBoundaries() = runTest {
        val cases = listOf(
            EndpointCase(true, 13.7..14.2, 14.6, 14.6..14.6),
            EndpointCase(false, 13.7..14.2, 13.3, 13.3..13.3),
            EndpointCase(true, 14.0..15.0, 12.7, 12.7..13.7),
            EndpointCase(false, 13.7..14.2, 14.9, 13.9..14.9),
            EndpointCase(true, 14.0..15.0, 1.0, 1.0..2.0),
            EndpointCase(false, 1.0..2.0, 15.0, 14.0..15.0),
            EndpointCase(true, 1.0..2.0, 15.0, 15.0..15.0),
            EndpointCase(false, 14.0..15.0, 1.0, 1.0..1.0),
            EndpointCase(true, 14.2..14.2, 14.2, 14.2..14.2),
            EndpointCase(false, 14.2..14.2, 14.2, 14.2..14.2),
            EndpointCase(true, 13.7..14.2, 13.94, 13.9..14.2),
            EndpointCase(false, 13.7..14.2, 14.06, 13.7..14.1),
        )
        cases.forEach { case ->
            val saved = ConstantTableSettings(minLevel = case.original.start, maxLevel = case.original.endInclusive)
            val stored = MutableStateFlow(saved)
            val controller = ConstantTableSettingsController(backgroundScope, stored) { update ->
                stored.value = update(stored.value)
            }
            runCurrent()

            controller.setEntries(uniform)
            if (case.isMinimum) controller.setMinimumLevel(case.requested)
            else controller.setMaximumLevel(case.requested)

            assertEquals(case.expected.start, controller.requestedSettings.value?.minLevel)
            assertEquals(case.expected.endInclusive, controller.requestedSettings.value?.maxLevel)
            assertEquals(saved, controller.appliedSettings.value)
            assertEquals(saved, stored.value)
            controller.finishConstantRangeChange()
            runCurrent()
            assertEquals(case.expected.start, controller.appliedSettings.value?.minLevel)
            assertEquals(case.expected.endInclusive, controller.appliedSettings.value?.maxLevel)
            assertEquals(case.expected.start, stored.value.minLevel, 0.0)
            assertEquals(case.expected.endInclusive, stored.value.maxLevel, 0.0)
        }
    }

    @Test
    fun consecutiveEndpointChangesKeepFollowingAndDebounceTheLastSelection() = runTest {
        val stored = MutableStateFlow(ConstantTableSettings())
        var writes = 0
        val controller = ConstantTableSettingsController(backgroundScope, stored) { update ->
            writes++
            stored.value = update(stored.value)
        }
        runCurrent()
        controller.setEntries(uniform)
        controller.setMinimumLevel(13.0)
        controller.setMinimumLevel(12.9)
        controller.setMinimumLevel(12.8)
        runCurrent()
        assertEquals(12.8, controller.requestedSettings.value?.minLevel)
        assertEquals(13.8, controller.requestedSettings.value?.maxLevel)
        advanceTimeBy(179)
        assertEquals(14.0, controller.appliedSettings.value?.minLevel)
        assertEquals(0, writes)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(12.8, controller.appliedSettings.value?.minLevel)
        assertEquals(13.8, controller.appliedSettings.value?.maxLevel)
        assertEquals(1, writes)

        controller.setMaximumLevel(14.0)
        controller.setMaximumLevel(14.1)
        controller.setMaximumLevel(14.2)
        assertEquals(13.2, controller.requestedSettings.value?.minLevel)
        assertEquals(14.2, controller.requestedSettings.value?.maxLevel)
        controller.finishConstantRangeChange()
        runCurrent()
        assertEquals(13.2, stored.value.minLevel, 0.0)
        assertEquals(14.2, stored.value.maxLevel, 0.0)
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
        controller.setUtageOnly(true)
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
        assertEquals(true, controller.requestedSettings.value?.utageOnly)
        assertEquals(setOf("POPS"), controller.requestedSettings.value?.selectedCategories)
        advanceTimeBy(400)
        runCurrent()
        assertEquals(12.5, stored.value.minLevel, 0.0)
        assertEquals(13.5, stored.value.maxLevel, 0.0)
        assertEquals(true, stored.value.includeScores)
        assertEquals(true, stored.value.utageOnly)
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
        controller.setUtageOnly(true)
        controller.setUtageOnly(false)
        controller.setFilterSettings(CatalogFilterSettings(showFavoritesOnly = true))
        controller.setFilterSettings(CatalogFilterSettings())
        runCurrent()
        advanceTimeBy(180)
        runCurrent()
        val restored = ConstantTableSettings(11.0, 11.0, true, selectedVersions = setOf("PRiSM"), utageOnly = true)
        stored.value = restored
        runCurrent()
        assertEquals(restored, controller.requestedSettings.value)
        assertEquals(restored, controller.appliedSettings.value)
    }

    private data class EndpointCase(
        val isMinimum: Boolean,
        val original: ClosedFloatingPointRange<Double>,
        val requested: Double,
        val expected: ClosedFloatingPointRange<Double>,
    )
}
