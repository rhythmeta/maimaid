package org.rhythmeta.maimaid.ui.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.CommunityAliasModeration
import org.rhythmeta.maimaid.core.data.CommunityAliasApprovedItem
import org.rhythmeta.maimaid.core.data.CommunityAliasVotingBoardItem

data class CommunityAliasBoardUiState(
    val isConfigured: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = true,
    val items: List<CommunityAliasVotingBoardItem> = emptyList(),
    /** Published approved aliases with their approval time; public, so they load without a session. */
    val approvedItems: List<CommunityAliasApprovedItem> = emptyList(),
    /** Candidate ids submitted by the signed-in user, used to mark their own approvals. */
    val myCandidateIds: Set<String> = emptySet(),
    val isApprovedLoading: Boolean = true,
    val inFlightCandidateId: String? = null,
    val message: String? = null,
    val moderationError: String? = null,
)

class CommunityAliasBoardViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        CommunityAliasBoardUiState(
            isConfigured = container.communityAliasService.isConfigured,
            isAuthenticated = container.communityAliasService.isAuthenticated,
        ),
    )
    val state = mutableState.asStateFlow()

    private var boardRevision = 0

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            container.backendSessionManager.state
                .map { it.user?.id }
                .distinctUntilChanged()
                .collect { accountId ->
                    mutableState.update {
                        it.copy(isAuthenticated = accountId != null, items = emptyList(), myCandidateIds = emptySet())
                    }
                    refresh()
                }
        }
    }

    /** Reloads both tabs; [force] bypasses the approved-alias sync throttle for a manual refresh. */
    fun refresh(force: Boolean = false) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val service = container.communityAliasService
            val configured = service.isConfigured
            val authenticated = service.isAuthenticated
            mutableState.update {
                it.copy(
                    isConfigured = configured,
                    isAuthenticated = authenticated,
                    isLoading = configured && authenticated,
                    isApprovedLoading = configured,
                    message = null,
                )
            }
            if (!configured) {
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        isApprovedLoading = false,
                        items = emptyList(),
                        approvedItems = emptyList(),
                        myCandidateIds = emptySet(),
                    )
                }
                return@launch
            }
            // Approved aliases are public, so the approved tab works without signing in.
            try {
                service.syncApprovedAliasesIfNeeded(force = force)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                // Keep the previously synced list; an offline session can still browse it.
            }
            ensureActive()
            val myCandidateIds = if (authenticated) service.fetchMyCandidateIds() else emptySet()
            ensureActive()
            mutableState.update {
                it.copy(
                    approvedItems = service.approvedItems.value,
                    myCandidateIds = myCandidateIds,
                    isApprovedLoading = false,
                )
            }
            if (!authenticated) {
                mutableState.update { it.copy(isLoading = false, items = emptyList()) }
                return@launch
            }
            val revision = boardRevision
            runCatching { service.fetchVotingBoard() }
                .onSuccess { items ->
                    ensureActive()
                    mutableState.update { it.copy(isLoading = false, items = if (revision == boardRevision) items else it.items) }
                }
                .onFailure { error ->
                    ensureActive()
                    mutableState.update {
                        it.copy(isLoading = false, message = error.message.orEmpty())
                    }
                }
        }
    }

    fun vote(candidateId: String, support: Boolean) {
        if (mutableState.value.inFlightCandidateId != null) return
        viewModelScope.launch {
            mutableState.update { it.copy(inFlightCandidateId = candidateId, message = null) }
            runCatching { container.communityAliasService.vote(candidateId, support) }
                .onSuccess { result ->
                    mutableState.update { current ->
                        current.copy(
                            inFlightCandidateId = null,
                            message = "",
                            items = current.items.map { item ->
                                if (item.candidateId == result.candidateId) {
                                    item.copy(
                                        supportCount = result.supportCount,
                                        opposeCount = result.opposeCount,
                                        myVote = result.myVote,
                                    )
                                } else {
                                    item
                                }
                            },
                        )
                    }
                }
                .onFailure { error ->
                    mutableState.update {
                        it.copy(inFlightCandidateId = null, message = error.message.orEmpty())
                    }
                }
        }
    }

    fun moderate(candidateId: String, decision: CommunityAliasModeration) {
        if (container.backendSessionManager.state.value.user?.isAdmin != true ||
            mutableState.value.inFlightCandidateId != null
        ) return
        viewModelScope.launch {
            mutableState.update { it.copy(inFlightCandidateId = candidateId, moderationError = null) }
            try {
                container.communityAliasService.moderate(candidateId, decision)
                boardRevision++
                mutableState.update { current ->
                    current.copy(items = current.items.filterNot { it.candidateId == candidateId })
                }
                refresh(force = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update { it.copy(moderationError = error.localizedMessage.orEmpty()) }
            } finally {
                mutableState.update { it.copy(inFlightCandidateId = null) }
            }
        }
    }

    fun consumeMessage() {
        mutableState.update { it.copy(message = null, moderationError = null) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CommunityAliasBoardViewModel::class.java))
            return CommunityAliasBoardViewModel(container) as T
        }
    }
}
