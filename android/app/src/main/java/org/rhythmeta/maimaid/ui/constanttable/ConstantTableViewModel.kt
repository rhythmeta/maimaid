package org.rhythmeta.maimaid.ui.constanttable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.ConstantTableResponse
import org.rhythmeta.maimaid.core.data.ConstantTableSection
import org.rhythmeta.maimaid.ui.catalog.CatalogFilterSettings

data class ConstantTableUiState(
    val isLoading: Boolean = true,
    val response: ConstantTableResponse = ConstantTableResponse(),
    val selectedMinLevel: Double = 14.0,
    val selectedMaxLevel: Double = 15.0,
    val availableMinLevel: Double = 1.0,
    val availableMaxLevel: Double = 15.0,
    val includeScores: Boolean = false,
    val utageOnly: Boolean = false,
    val filterSettings: CatalogFilterSettings = CatalogFilterSettings(),
    val sections: List<ConstantTableSection> = emptyList(),
    val isRangePending: Boolean = false,
) {
    val chartCount: Int get() = sections.sumOf { it.entries.size }
}

class ConstantTableViewModel(
    container: AppContainer,
) : ViewModel() {
    private val settingsController = ConstantTableSettingsController(
        scope = viewModelScope,
        storedSettings = container.appPreferencesRepository.constantTableSettings,
        updateSettings = container.appPreferencesRepository::updateConstantTableSettings,
    )

    private val calculatedState = combine(
        container.constantTableRepository.observeConstantTable()
            .map<ConstantTableResponse, ConstantTableResponse?> { it }
            .onStart { emit(null) },
        settingsController.appliedSettings,
    ) { response, settings ->
        val selectedRange = (settings?.minLevel ?: 14.0)..(settings?.maxLevel ?: 15.0)
        val scoresIncluded = settings?.includeScores ?: false
        val utageOnly = settings?.utageOnly ?: false
        val filters = settings?.catalogFilters() ?: CatalogFilterSettings()
        if (response == null || settings == null) {
            ConstantTableUiState(
                selectedMinLevel = selectedRange.start,
                selectedMaxLevel = selectedRange.endInclusive,
                includeScores = scoresIncluded,
                utageOnly = utageOnly,
                filterSettings = filters,
            )
        } else {
            val filteredResponse = response.copy(
                entries = response.entries.filter { entry ->
                    entry.isUtage == utageOnly &&
                        (filters.showFavoritesOnly.not() || entry.isFavorite) &&
                        (filters.selectedCategories.isEmpty() || entry.category in filters.selectedCategories) &&
                        (filters.selectedVersions.isEmpty() || entry.version in filters.selectedVersions) &&
                        (filters.hideUnavailableSongs.not() || entry.isAvailableAnywhere) &&
                        (filters.showPlayableSongsOnly.not() || entry.isPlayableOnActiveServer)
                },
            )
            ConstantTableUiState(
                isLoading = false,
                selectedMinLevel = selectedRange.start,
                selectedMaxLevel = selectedRange.endInclusive,
                includeScores = scoresIncluded,
                utageOnly = utageOnly,
                filterSettings = filters,
                response = filteredResponse,
                sections = filteredResponse.sections(selectedRange.start, selectedRange.endInclusive, scoresIncluded, utageOnly),
            )
        }
    }

    // Only the applied range triggers chart filtering and sorting; thumb feedback stays immediate.
    val state = combine(calculatedState, settingsController.requestedSettings) { calculated, settings ->
        val selectedRange = (settings?.minLevel ?: 14.0)..(settings?.maxLevel ?: 15.0)
        calculated.copy(
            selectedMinLevel = selectedRange.start,
            selectedMaxLevel = selectedRange.endInclusive,
            isRangePending = !calculated.utageOnly && (selectedRange.start != calculated.selectedMinLevel ||
                selectedRange.endInclusive != calculated.selectedMaxLevel),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ConstantTableUiState(),
    )

    fun setConstantRange(minLevel: Double, maxLevel: Double) {
        settingsController.setConstantRange(minLevel, maxLevel)
    }

    fun setMinimumLevel(level: Double) {
        settingsController.setMinimumLevel(level)
    }

    fun setMaximumLevel(level: Double) {
        settingsController.setMaximumLevel(level)
    }

    fun finishConstantRangeChange() {
        settingsController.finishConstantRangeChange()
    }

    fun setIncludeScores(include: Boolean) {
        settingsController.setIncludeScores(include)
    }

    fun setUtageOnly(utageOnly: Boolean) {
        settingsController.setUtageOnly(utageOnly)
    }

    fun setFilterSettings(settings: CatalogFilterSettings) {
        settingsController.setFilterSettings(settings)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(ConstantTableViewModel::class.java))
            return ConstantTableViewModel(container) as T
        }
    }
}
