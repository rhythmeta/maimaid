package org.rhythmeta.maimaid.ui.constanttable

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.rhythmeta.maimaid.core.data.ConstantTableEntry
import org.rhythmeta.maimaid.core.data.ConstantTableRange
import org.rhythmeta.maimaid.core.data.ConstantTableSettings
import org.rhythmeta.maimaid.ui.catalog.CatalogFilterSettings

/** Keeps slider feedback immediate while chart calculation and disk writes wait for a pause. */
internal class ConstantTableSettingsController(
    private val scope: CoroutineScope,
    storedSettings: Flow<ConstantTableSettings>,
    private val updateSettings: suspend ((ConstantTableSettings) -> ConstantTableSettings) -> Unit,
) {
    private val requested = MutableStateFlow<ConstantTableSettings?>(null)
    private val applied = MutableStateFlow<ConstantTableSettings?>(null)
    val requestedSettings = requested.asStateFlow()
    val appliedSettings = applied.asStateFlow()

    private var regularEntries = emptyList<ConstantTableEntry>()
    private var catalogRange = ConstantTableRange(emptyList())
    private var rangeLimit = catalogRange
    private var indexedFilters: CatalogFilterSettings? = null

    private val writeMutex = Mutex()
    private var rangeUpdateJob: Job? = null
    private var previousRequestedRange: ClosedFloatingPointRange<Double> = 14.0..15.0
    private var rangeRevision = 0L
    private var pendingRange: ClosedFloatingPointRange<Double>? = null
    private var pendingIncludeScores: Boolean? = null
    private var pendingUtageOnly: Boolean? = null
    private var pendingFilters: CatalogFilterSettings? = null
    private var lastStoredSettings: ConstantTableSettings? = null

    init {
        scope.launch {
            storedSettings.collect { saved ->
                val normalized = saved.normalized()
                lastStoredSettings = normalized
                val current = requested.value
                val storedRange = normalized.minLevel..normalized.maxLevel
                val storedFilters = normalized.catalogFilters()
                if (current == null) {
                    requested.value = normalized
                    applied.value = normalized
                    previousRequestedRange = storedRange
                } else {
                    // A previous range write may finish after a new drag has already begun.
                    // Acknowledge only the latest local value for each independent setting.
                    if (pendingRange == storedRange) pendingRange = null
                    if (pendingIncludeScores == normalized.includeScores) pendingIncludeScores = null
                    if (pendingUtageOnly == normalized.utageOnly) pendingUtageOnly = null
                    if (pendingFilters == storedFilters) pendingFilters = null
                    val range = pendingRange ?: storedRange
                    val filters = pendingFilters ?: storedFilters
                    val next = normalized.copy(
                        minLevel = range.start,
                        maxLevel = range.endInclusive,
                        includeScores = pendingIncludeScores ?: normalized.includeScores,
                        utageOnly = pendingUtageOnly ?: normalized.utageOnly,
                    ).withCatalogFilters(filters)
                    requested.value = next
                    val appliedRange = if (pendingRange == null) range else {
                        val currentApplied = checkNotNull(applied.value)
                        currentApplied.minLevel..currentApplied.maxLevel
                    }
                    applied.value = next.copy(
                        minLevel = appliedRange.start,
                        maxLevel = appliedRange.endInclusive,
                    )
                    if (pendingRange == null) previousRequestedRange = range
                }
                reconcileRange()
            }
        }
    }

    fun setEntries(entries: List<ConstantTableEntry>) {
        regularEntries = entries.filterNot(ConstantTableEntry::isUtage)
        catalogRange = ConstantTableRange(regularEntries.map(ConstantTableEntry::level))
        indexedFilters = null
        reconcileRange()
    }

    private fun reconcileRange() {
        val current = requested.value ?: return
        if (current.utageOnly) return
        val filters = current.catalogFilters()
        if (filters != indexedFilters) {
            indexedFilters = filters
            rangeLimit = if (filters == CatalogFilterSettings()) catalogRange else {
                val levels = regularEntries.mapNotNull { if (filters.matchesChart(it)) it.level else null }
                ConstantTableRange(levels, catalogRange.maximumCharts)
            }
        }
        val range = current.minLevel..current.maxLevel
        val constrained = rangeLimit.adjust(range, current.minLevel, current.maxLevel)
        if (constrained != range) {
            rangeUpdateJob?.cancel()
            previousRequestedRange = constrained
            pendingRange = constrained
            requested.value = current.copy(minLevel = constrained.start, maxLevel = constrained.endInclusive)
            applyAndStoreRange(constrained, ++rangeRevision)
        }
    }

    fun setMinimumLevel(level: Double) {
        val current = requested.value ?: return
        if (!level.isFinite()) return
        // Independent sliders send the adjusted opposite endpoint on every callback.
        previousRequestedRange = current.minLevel..current.maxLevel
        setConstantRange(level, maxOf(level, current.maxLevel))
    }

    fun setMaximumLevel(level: Double) {
        val current = requested.value ?: return
        if (!level.isFinite()) return
        previousRequestedRange = current.minLevel..current.maxLevel
        setConstantRange(minOf(current.minLevel, level), level)
    }

    fun setConstantRange(minLevel: Double, maxLevel: Double) {
        val current = requested.value ?: return
        if (!minLevel.isFinite() || !maxLevel.isFinite()) return
        val currentRange = current.minLevel..current.maxLevel
        val range = rangeLimit.adjust(currentRange, minLevel, maxLevel, previousRequestedRange)
        previousRequestedRange = minLevel..maxLevel
        if (range == currentRange) return
        val revision = ++rangeRevision
        pendingRange = range
        requested.value = current.copy(minLevel = range.start, maxLevel = range.endInclusive)
        rangeUpdateJob?.cancel()
        rangeUpdateJob = scope.launch {
            delay(180)
            applyAndStoreRange(range, revision)
        }
    }

    fun finishConstantRangeChange() {
        val current = requested.value ?: return
        rangeUpdateJob?.cancel()
        rangeUpdateJob = null
        val range = current.minLevel..current.maxLevel
        previousRequestedRange = range
        applied.value = current
        if (pendingRange != null) applyAndStoreRange(range, rangeRevision)
    }

    private fun applyAndStoreRange(range: ClosedFloatingPointRange<Double>, revision: Long) {
        if (rangeRevision != revision) return
        applied.value = requested.value
        // Persistence has its own job, so a later thumb movement cannot cancel an in-flight edit.
        scope.launch {
            writeMutex.withLock {
                if (rangeRevision != revision || pendingRange != range) return@withLock
                updateSettings { it.copy(minLevel = range.start, maxLevel = range.endInclusive) }
                // DataStore does not emit when a drag returns to the already stored value.
                val stored = lastStoredSettings
                if (rangeRevision == revision && stored != null &&
                    stored.minLevel == range.start && stored.maxLevel == range.endInclusive
                ) {
                    pendingRange = null
                }
            }
        }
    }

    fun setIncludeScores(include: Boolean) {
        val current = requested.value ?: return
        if (current.includeScores == include) return
        pendingIncludeScores = include
        requested.value = current.copy(includeScores = include)
        applied.value = checkNotNull(applied.value).copy(includeScores = include)
        scope.launch {
            writeMutex.withLock {
                if (pendingIncludeScores == include) {
                    updateSettings { it.copy(includeScores = include) }
                    if (pendingIncludeScores == include && lastStoredSettings?.includeScores == include) {
                        pendingIncludeScores = null
                    }
                }
            }
        }
    }

    fun setFilterSettings(filters: CatalogFilterSettings) {
        val current = requested.value ?: return
        val updated = current.withCatalogFilters(filters)
        val supportedFilters = updated.catalogFilters()
        if (current.catalogFilters() == supportedFilters) return
        pendingFilters = supportedFilters
        requested.value = updated
        applied.value = checkNotNull(applied.value).withCatalogFilters(supportedFilters)
        reconcileRange()
        scope.launch {
            writeMutex.withLock {
                if (pendingFilters == supportedFilters) {
                    updateSettings { it.withCatalogFilters(supportedFilters) }
                    if (pendingFilters == supportedFilters && lastStoredSettings?.catalogFilters() == supportedFilters) {
                        pendingFilters = null
                    }
                }
            }
        }
    }

    fun setUtageOnly(utageOnly: Boolean) {
        val current = requested.value ?: return
        if (current.utageOnly == utageOnly) return
        pendingUtageOnly = utageOnly
        requested.value = current.copy(utageOnly = utageOnly)
        applied.value = checkNotNull(applied.value).copy(utageOnly = utageOnly)
        reconcileRange()
        scope.launch {
            writeMutex.withLock {
                if (pendingUtageOnly == utageOnly) {
                    updateSettings { it.copy(utageOnly = utageOnly) }
                    if (pendingUtageOnly == utageOnly && lastStoredSettings?.utageOnly == utageOnly) {
                        pendingUtageOnly = null
                    }
                }
            }
        }
    }
}

internal fun ConstantTableSettings.catalogFilters(): CatalogFilterSettings = CatalogFilterSettings(
    selectedCategories = selectedCategories,
    selectedVersions = selectedVersions,
    showFavoritesOnly = showFavoritesOnly,
    hideUnavailableSongs = hideUnavailableSongs,
    showPlayableSongsOnly = showPlayableSongsOnly,
)

private fun ConstantTableSettings.withCatalogFilters(filters: CatalogFilterSettings): ConstantTableSettings = copy(
    selectedCategories = filters.selectedCategories,
    selectedVersions = filters.selectedVersions,
    showFavoritesOnly = filters.showFavoritesOnly,
    hideUnavailableSongs = filters.hideUnavailableSongs,
    showPlayableSongsOnly = filters.showPlayableSongsOnly,
)

internal fun CatalogFilterSettings.matchesChart(entry: ConstantTableEntry): Boolean =
    (!showFavoritesOnly || entry.isFavorite) &&
        (selectedCategories.isEmpty() || entry.category in selectedCategories) &&
        (selectedVersions.isEmpty() || entry.version in selectedVersions) &&
        (!hideUnavailableSongs || entry.isAvailableAnywhere) &&
        (!showPlayableSongsOnly || entry.isPlayableOnActiveServer)
