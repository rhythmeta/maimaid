package org.rhythmeta.maimaid.ui.plate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.PlateProgressResponse
import org.rhythmeta.maimaid.core.data.PlateType
import org.rhythmeta.maimaid.core.data.VersionPlateGroup

data class PlateProgressUiState(
    val isLoading: Boolean = true,
    val response: PlateProgressResponse = PlateProgressResponse(),
    val remainingOnly: Boolean = false,
    val sortByProgress: Boolean = true,
)

class PlateProgressViewModel(
    container: AppContainer,
) : ViewModel() {
    private val preferences = container.appPreferencesRepository

    val state = combine(
        container.plateProgressRepository.observePlateProgress(preferences.plateProgressSelection),
        preferences.plateProgressRemainingOnly,
        preferences.plateProgressSortByProgress,
    ) { response, remainingOnly, sortByProgress ->
        PlateProgressUiState(
            isLoading = false,
            response = response,
            remainingOnly = remainingOnly,
            sortByProgress = sortByProgress,
        )
    }
        .onStart { emit(PlateProgressUiState()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlateProgressUiState(),
        )

    fun selectGroup(group: VersionPlateGroup) {
        viewModelScope.launch { preferences.setPlateProgressGroup(group) }
    }

    fun selectDifficulty(difficulty: String) {
        viewModelScope.launch { preferences.setPlateProgressDifficulty(difficulty) }
    }

    fun selectPlateType(plateType: PlateType) {
        viewModelScope.launch { preferences.setPlateProgressType(plateType) }
    }

    fun setRemainingOnly(remainingOnly: Boolean) {
        viewModelScope.launch { preferences.setPlateProgressRemainingOnly(remainingOnly) }
    }

    fun setSortByProgress(enabled: Boolean) {
        viewModelScope.launch { preferences.setPlateProgressSortByProgress(enabled) }
    }

    fun resetFilters() {
        viewModelScope.launch { preferences.resetPlateProgressFilters() }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(PlateProgressViewModel::class.java))
            return PlateProgressViewModel(container) as T
        }
    }
}
