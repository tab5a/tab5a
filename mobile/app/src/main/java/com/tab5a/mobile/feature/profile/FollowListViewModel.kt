package com.tab5a.mobile.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.FollowUserDto
import com.tab5a.mobile.data.repository.FollowRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class FollowTabState(
    val items: List<FollowUserDto> = emptyList(),
    val page: Int = 0,
    val hasNext: Boolean = false,
    val totalElements: Long = 0L,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null
)

data class FollowListUiState(
    val userId: Long = 0L,
    val isOwnProfile: Boolean = false,
    val isPrivate: Boolean = false,
    val selectedTab: FollowListTab = FollowListTab.FOLLOWERS,
    val searchQuery: String = "",
    val isPrivateLocked: Boolean = false,
    val followers: FollowTabState = FollowTabState(),
    val following: FollowTabState = FollowTabState(),
    val requests: FollowTabState = FollowTabState(),
    val pendingActionUserIds: Set<Long> = emptySet(),
    val actionMessage: String? = null,
    val hasMutated: Boolean = false
) {
    val showRequestsTab: Boolean
        get() = isOwnProfile && (isPrivate || requests.totalElements > 0L || requests.items.isNotEmpty() || selectedTab == FollowListTab.REQUESTS)

    fun stateFor(tab: FollowListTab): FollowTabState = when (tab) {
        FollowListTab.FOLLOWERS -> followers
        FollowListTab.FOLLOWING -> following
        FollowListTab.REQUESTS -> requests
    }
}

class FollowListViewModel(
    private val repository: FollowRepository = FollowRepository(ApiClient.followApi),
    private val searchDebounceMs: Long = DEFAULT_SEARCH_DEBOUNCE_MS
) : ViewModel() {

    companion object {
        const val PAGE_SIZE = 20
        const val DEFAULT_SEARCH_DEBOUNCE_MS = 300L
        const val FOLLOW_ERROR_MESSAGE = "Couldn't update follow. Try again."
    }

    private val _uiState = MutableStateFlow(FollowListUiState())
    val uiState: StateFlow<FollowListUiState> = _uiState.asStateFlow()

    private var initialized = false
    private var searchJob: Job? = null
    private val activeJobs = mutableMapOf<FollowListTab, Job>()
    private var generation = 0L

    fun loadIfNeeded(
        userId: Long,
        initialTab: FollowListTab,
        isOwnProfile: Boolean,
        isPrivate: Boolean,
        initialFollowersCount: Int,
        initialFollowingCount: Int
    ) {
        if (initialized && _uiState.value.userId == userId) return
        initialized = true
        generation++
        cancelJobs()
        val effectiveTab = if (!isOwnProfile && initialTab == FollowListTab.REQUESTS) {
            FollowListTab.FOLLOWERS
        } else {
            initialTab
        }
        _uiState.value = FollowListUiState(
            userId = userId,
            isOwnProfile = isOwnProfile,
            isPrivate = isPrivate,
            selectedTab = effectiveTab,
            followers = FollowTabState(totalElements = initialFollowersCount.toLong().coerceAtLeast(0L)),
            following = FollowTabState(totalElements = initialFollowingCount.toLong().coerceAtLeast(0L))
        )
        fetchTab(effectiveTab, page = 0, append = false)
        if (isOwnProfile && effectiveTab != FollowListTab.REQUESTS) {
            fetchTab(FollowListTab.REQUESTS, page = 0, append = false)
        }
    }

    fun selectTab(tab: FollowListTab) {
        val current = _uiState.value
        if (current.selectedTab == tab) return
        if (tab == FollowListTab.REQUESTS && !current.isOwnProfile) return
        _uiState.update { it.copy(selectedTab = tab) }
        val tabState = _uiState.value.stateFor(tab)
        if (!tabState.loaded && !tabState.isLoading && !_uiState.value.isPrivateLocked) {
            fetchTab(tab, page = 0, append = false)
        }
    }

    fun onSearchQueryChange(query: String) {
        val current = _uiState.value
        if (current.searchQuery == query) return
        _uiState.update {
            it.copy(
                searchQuery = query,
                followers = it.followers.copy(loaded = false),
                following = it.following.copy(loaded = false)
            )
        }
        searchJob?.cancel()
        if (current.selectedTab == FollowListTab.REQUESTS) return
        searchJob = viewModelScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            fetchTab(_uiState.value.selectedTab, page = 0, append = false)
        }
    }

    fun retry() {
        val tab = _uiState.value.selectedTab
        _uiState.update { it.copy(isPrivateLocked = false) }
        fetchTab(tab, page = 0, append = false)
    }

    fun loadMore() {
        val state = _uiState.value
        val tab = state.selectedTab
        val tabState = state.stateFor(tab)
        if (state.isPrivateLocked || !tabState.hasNext || tabState.isLoading || tabState.isLoadingMore) return
        fetchTab(tab, page = tabState.page + 1, append = true)
    }

    fun followUser(targetUserId: Long) {
        val snapshot = _uiState.value
        if (targetUserId in snapshot.pendingActionUserIds) return
        val token = generation

        _uiState.update {
            it.withUserStatusUpdated(targetUserId, "ACCEPTED")
                .copy(pendingActionUserIds = it.pendingActionUserIds + targetUserId)
        }

        viewModelScope.launch {
            try {
                val response = repository.followUser(targetUserId)
                if (token != generation) return@launch
                val resolvedStatus = response.status.ifBlank { "ACCEPTED" }
                _uiState.update {
                    val updated = it.withUserStatusUpdated(targetUserId, resolvedStatus)
                        .copy(
                            pendingActionUserIds = it.pendingActionUserIds - targetUserId,
                            hasMutated = true
                        )
                    if (updated.isOwnProfile && resolvedStatus == "ACCEPTED") {
                        updated.copy(
                            following = updated.following.copy(
                                totalElements = updated.following.totalElements + 1L,
                                loaded = false
                            )
                        )
                    } else updated
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    snapshot.copy(
                        pendingActionUserIds = it.pendingActionUserIds - targetUserId,
                        actionMessage = FOLLOW_ERROR_MESSAGE
                    )
                }
            }
        }
    }

    fun unfollowUser(targetUserId: Long) {
        val snapshot = _uiState.value
        if (targetUserId in snapshot.pendingActionUserIds) return
        val token = generation

        _uiState.update { state ->
            val updated = state.withUserStatusUpdated(targetUserId, null)
            val nextFollowing = if (state.isOwnProfile) {
                val wasInFollowing = updated.following.items.any { it.user.id == targetUserId }
                val wasAcceptedFollower = state.followers.items.any {
                    it.user.id == targetUserId && it.followStatusByMe == "ACCEPTED"
                }
                val shouldDecrement = wasInFollowing || wasAcceptedFollower
                updated.following.copy(
                    items = updated.following.items.filterNot { it.user.id == targetUserId },
                    totalElements = if (shouldDecrement) (updated.following.totalElements - 1L).coerceAtLeast(0L) else updated.following.totalElements
                )
            } else updated.following
            updated.copy(
                following = nextFollowing,
                pendingActionUserIds = state.pendingActionUserIds + targetUserId
            )
        }

        viewModelScope.launch {
            try {
                repository.unfollowUser(targetUserId)
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        pendingActionUserIds = it.pendingActionUserIds - targetUserId,
                        hasMutated = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    snapshot.copy(
                        pendingActionUserIds = it.pendingActionUserIds - targetUserId,
                        actionMessage = FOLLOW_ERROR_MESSAGE
                    )
                }
            }
        }
    }

    fun removeFollower(followerId: Long) {
        val snapshot = _uiState.value
        if (!snapshot.isOwnProfile || followerId in snapshot.pendingActionUserIds) return
        val token = generation

        _uiState.update { state ->
            val existed = state.followers.items.any { it.user.id == followerId }
            state.copy(
                followers = state.followers.copy(
                    items = state.followers.items.filterNot { it.user.id == followerId },
                    totalElements = if (existed) (state.followers.totalElements - 1L).coerceAtLeast(0L) else state.followers.totalElements
                ),
                following = state.following.copy(
                    items = state.following.items.map { item ->
                        if (item.user.id == followerId) item.copy(followsMe = false) else item
                    }
                ),
                pendingActionUserIds = state.pendingActionUserIds + followerId
            )
        }

        viewModelScope.launch {
            try {
                repository.removeFollower(followerId)
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        pendingActionUserIds = it.pendingActionUserIds - followerId,
                        hasMutated = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    snapshot.copy(
                        pendingActionUserIds = it.pendingActionUserIds - followerId,
                        actionMessage = "Couldn't remove follower. Try again."
                    )
                }
            }
        }
    }

    fun acceptRequest(followerId: Long) {
        val snapshot = _uiState.value
        if (!snapshot.isOwnProfile || followerId in snapshot.pendingActionUserIds) return
        val token = generation

        _uiState.update { state ->
            state.copy(
                requests = state.requests.copy(
                    items = state.requests.items.filterNot { it.user.id == followerId },
                    totalElements = (state.requests.totalElements - 1L).coerceAtLeast(0L)
                ),
                pendingActionUserIds = state.pendingActionUserIds + followerId
            )
        }

        viewModelScope.launch {
            try {
                repository.acceptFollowRequest(followerId)
                if (token != generation) return@launch
                _uiState.update { state ->
                    state.copy(
                        followers = state.followers.copy(
                            totalElements = state.followers.totalElements + 1L,
                            loaded = false
                        ),
                        pendingActionUserIds = state.pendingActionUserIds - followerId,
                        hasMutated = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    snapshot.copy(
                        pendingActionUserIds = it.pendingActionUserIds - followerId,
                        actionMessage = FOLLOW_ERROR_MESSAGE
                    )
                }
            }
        }
    }

    fun rejectRequest(followerId: Long) {
        val snapshot = _uiState.value
        if (!snapshot.isOwnProfile || followerId in snapshot.pendingActionUserIds) return
        val token = generation

        _uiState.update { state ->
            state.copy(
                requests = state.requests.copy(
                    items = state.requests.items.filterNot { it.user.id == followerId },
                    totalElements = (state.requests.totalElements - 1L).coerceAtLeast(0L)
                ),
                pendingActionUserIds = state.pendingActionUserIds + followerId
            )
        }

        viewModelScope.launch {
            try {
                repository.rejectFollowRequest(followerId)
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        pendingActionUserIds = it.pendingActionUserIds - followerId,
                        hasMutated = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    snapshot.copy(
                        pendingActionUserIds = it.pendingActionUserIds - followerId,
                        actionMessage = FOLLOW_ERROR_MESSAGE
                    )
                }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun cancelJobs() {
        searchJob?.cancel()
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }

    private fun fetchTab(tab: FollowListTab, page: Int, append: Boolean) {
        val token = generation
        val userId = _uiState.value.userId
        val query = _uiState.value.searchQuery.trim().takeIf { it.isNotEmpty() && tab != FollowListTab.REQUESTS }

        activeJobs[tab]?.cancel()
        activeJobs[tab] = viewModelScope.launch {
            updateTab(tab) {
                it.copy(
                    isLoading = !append,
                    isLoadingMore = append,
                    error = if (!append) null else it.error
                )
            }
            try {
                val response = when (tab) {
                    FollowListTab.FOLLOWERS -> repository.getFollowers(userId, query, page, PAGE_SIZE)
                    FollowListTab.FOLLOWING -> repository.getFollowing(userId, query, page, PAGE_SIZE)
                    FollowListTab.REQUESTS -> repository.getPendingFollowRequests(page, PAGE_SIZE)
                }
                if (token != generation) return@launch
                updateTab(tab) {
                    val merged = if (append) (it.items + response.content).distinctBy { row -> row.user.id } else response.content
                    it.copy(
                        items = merged,
                        page = response.page,
                        hasNext = response.hasNext,
                        totalElements = response.totalElements,
                        isLoading = false,
                        isLoadingMore = false,
                        loaded = true,
                        error = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (token != generation) return@launch
                if (e.code() == 403) {
                    _uiState.update { it.copy(isPrivateLocked = true) }
                    updateTab(tab) { it.copy(isLoading = false, isLoadingMore = false, loaded = true, error = null) }
                } else {
                    updateTab(tab) {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            error = "Couldn't load this list. Please try again."
                        )
                    }
                }
            } catch (_: Exception) {
                if (token != generation) return@launch
                updateTab(tab) {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = "Couldn't load this list. Please try again."
                    )
                }
            }
        }
    }

    private fun updateTab(tab: FollowListTab, transform: (FollowTabState) -> FollowTabState) {
        _uiState.update { state ->
            when (tab) {
                FollowListTab.FOLLOWERS -> state.copy(followers = transform(state.followers))
                FollowListTab.FOLLOWING -> state.copy(following = transform(state.following))
                FollowListTab.REQUESTS -> state.copy(requests = transform(state.requests))
            }
        }
    }

    private fun FollowListUiState.withUserStatusUpdated(userId: Long, status: String?): FollowListUiState {
        fun List<FollowUserDto>.patch() = map { row ->
            if (row.user.id == userId) row.copy(followStatusByMe = status) else row
        }
        return copy(
            followers = followers.copy(items = followers.items.patch()),
            following = following.copy(items = following.items.patch()),
            requests = requests.copy(items = requests.items.patch())
        )
    }
}
