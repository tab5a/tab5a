package com.tab5a.mobile.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.core.network.PublicProfileDto
import com.tab5a.mobile.data.repository.FollowRepository
import com.tab5a.mobile.data.repository.ProfileRepository
import com.tab5a.mobile.feature.community.CommunityPostSync
import com.tab5a.mobile.feature.community.PostSyncEvent
import com.tab5a.mobile.feature.community.applyUpdatedPost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class PublicProfileUiState(
    val userId: Long = 0L,
    val profile: PublicProfileDto? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val isPrivateLocked: Boolean = false,
    val posts: List<CommunityPostDto> = emptyList(),
    val postsPage: Int = 0,
    val postsHasNext: Boolean = false,
    val isLoadingPosts: Boolean = false,
    val isLoadingMorePosts: Boolean = false,
    val postsError: String? = null,
    val isUpdatingFollow: Boolean = false,
    val actionMessage: String? = null,
    val hasMutated: Boolean = false
)

class PublicProfileViewModel(
    private val profileRepository: ProfileRepository = ProfileRepository(ApiClient.profileApi),
    private val followRepository: FollowRepository = FollowRepository(ApiClient.followApi)
) : ViewModel() {

    companion object {
        const val PAGE_SIZE = 10
    }

    private val _uiState = MutableStateFlow(PublicProfileUiState())
    val uiState: StateFlow<PublicProfileUiState> = _uiState.asStateFlow()

    private var generation = 0L

    init {
        viewModelScope.launch {
            CommunityPostSync.events.collect { event ->
                when (event) {
                    is PostSyncEvent.InteractionUpdated -> {
                        _uiState.update { state ->
                            state.copy(
                                posts = state.posts.map { p ->
                                    if (p.id != event.postId) p else p.copy(
                                        isLiked = event.isLikedByMe ?: p.isLiked,
                                        likesCount = event.likesCount ?: p.likesCount,
                                        isBookmarked = event.isBookmarked ?: p.isBookmarked,
                                        isRepostedByMe = event.isRepostedByMe ?: p.isRepostedByMe,
                                        repostsCount = event.repostsCount ?: p.repostsCount,
                                        quotesCount = event.quotesCount ?: p.quotesCount,
                                        commentsCount = event.commentsCount
                                            ?: event.commentsCountDelta?.let { (p.commentsCount + it).coerceAtLeast(0) }
                                            ?: p.commentsCount
                                    )
                                }
                            )
                        }
                    }
                    is PostSyncEvent.PostUpdated -> {
                        _uiState.update { state ->
                            state.copy(
                                posts = state.posts.map { p -> if (p.id == event.post.id) p.applyUpdatedPost(event.post) else p }
                            )
                        }
                    }
                    is PostSyncEvent.PostDeleted -> {
                        _uiState.update { state ->
                            state.copy(posts = state.posts.filterNot { it.id == event.postId })
                        }
                    }
                    is PostSyncEvent.FollowUpdated -> {
                        val current = _uiState.value.profile ?: return@collect
                        if (current.id == event.userId && current.followStatusByMe != event.status) {
                            val wasAccepted = current.followStatusByMe == "ACCEPTED"
                            val nowAccepted = event.status == "ACCEPTED"
                            val delta = when {
                                !wasAccepted && nowAccepted -> 1
                                wasAccepted && !nowAccepted -> -1
                                else -> 0
                            }
                            _uiState.update { state ->
                                state.copy(
                                    profile = current.copy(
                                        followStatusByMe = event.status,
                                        followersCount = (current.followersCount + delta).coerceAtLeast(0)
                                    )
                                )
                            }
                        }
                    }
                    PostSyncEvent.PostCreated -> Unit
                }
            }
        }
    }

    fun loadIfNeeded(userId: Long) {
        val state = _uiState.value
        if (state.userId == userId && (state.profile != null || state.isLoading)) return
        load(userId, isRefresh = false)
    }

    fun load(userId: Long, isRefresh: Boolean = false) {
        val token = ++generation
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    userId = userId,
                    isLoading = !isRefresh && it.profile == null,
                    isRefreshing = isRefresh,
                    error = null
                )
            }
            val loaded = try {
                profileRepository.getPublicProfile(userId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = "Couldn't load this profile. Please try again."
                    )
                }
                return@launch
            }

            if (token != generation) return@launch
            _uiState.update {
                it.copy(
                    profile = loaded,
                    isLoading = false,
                    error = null,
                    isPrivateLocked = !loaded.canViewContent
                )
            }

            if (loaded.canViewContent && !loaded.isMe) {
                fetchPosts(userId, page = 0, append = false, token = token, endRefresh = isRefresh)
            } else {
                _uiState.update {
                    it.copy(
                        posts = emptyList(),
                        postsHasNext = false,
                        isLoadingPosts = false,
                        isRefreshing = false
                    )
                }
            }
        }
    }

    fun loadMorePosts() {
        val state = _uiState.value
        val profile = state.profile ?: return
        if (!profile.canViewContent || !state.postsHasNext || state.isLoadingPosts || state.isLoadingMorePosts) return
        val token = generation
        viewModelScope.launch {
            fetchPosts(profile.id, page = state.postsPage + 1, append = true, token = token, endRefresh = false)
        }
    }

    fun retryPosts() {
        val profile = _uiState.value.profile ?: return
        val token = generation
        viewModelScope.launch {
            fetchPosts(profile.id, page = 0, append = false, token = token, endRefresh = false)
        }
    }

    fun toggleFollow() {
        val state = _uiState.value
        val profile = state.profile ?: return
        if (profile.isMe || state.isUpdatingFollow) return
        val token = generation
        val previous = profile
        val isFollowingOrPending = profile.followStatusByMe == "ACCEPTED" || profile.followStatusByMe == "PENDING"

        if (isFollowingOrPending) {
            val wasAccepted = profile.followStatusByMe == "ACCEPTED"
            _uiState.update {
                it.copy(
                    isUpdatingFollow = true,
                    profile = profile.copy(
                        followStatusByMe = null,
                        followersCount = if (wasAccepted) (profile.followersCount - 1).coerceAtLeast(0) else profile.followersCount,
                        canViewContent = !profile.isPrivate
                    ),
                    isPrivateLocked = profile.isPrivate
                )
            }
            viewModelScope.launch {
                try {
                    followRepository.unfollowUser(profile.id)
                    if (token != generation) return@launch
                    _uiState.update {
                        it.copy(
                            isUpdatingFollow = false,
                            hasMutated = true,
                            posts = if (profile.isPrivate) emptyList() else it.posts
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (token != generation) return@launch
                    _uiState.update {
                        it.copy(
                            profile = previous,
                            isPrivateLocked = !previous.canViewContent,
                            isUpdatingFollow = false,
                            actionMessage = FollowListViewModel.FOLLOW_ERROR_MESSAGE
                        )
                    }
                }
            }
        } else {
            val optimisticStatus = if (profile.isPrivate) "PENDING" else "ACCEPTED"
            _uiState.update {
                it.copy(
                    isUpdatingFollow = true,
                    profile = profile.copy(
                        followStatusByMe = optimisticStatus,
                        followersCount = if (optimisticStatus == "ACCEPTED") profile.followersCount + 1 else profile.followersCount
                    )
                )
            }
            viewModelScope.launch {
                try {
                    val response = followRepository.followUser(profile.id)
                    if (token != generation) return@launch
                    val finalStatus = response.status.ifBlank { optimisticStatus }
                    val unlocked = !profile.isPrivate || finalStatus == "ACCEPTED"
                    _uiState.update {
                        it.copy(
                            isUpdatingFollow = false,
                            hasMutated = true,
                            profile = previous.copy(
                                followStatusByMe = finalStatus,
                                followersCount = if (finalStatus == "ACCEPTED") previous.followersCount + 1 else previous.followersCount,
                                canViewContent = unlocked
                            ),
                            isPrivateLocked = !unlocked
                        )
                    }
                    if (unlocked && !previous.canViewContent) {
                        fetchPosts(profile.id, page = 0, append = false, token = token, endRefresh = false)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (token != generation) return@launch
                    _uiState.update {
                        it.copy(
                            profile = previous,
                            isPrivateLocked = !previous.canViewContent,
                            isUpdatingFollow = false,
                            actionMessage = FollowListViewModel.FOLLOW_ERROR_MESSAGE
                        )
                    }
                }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    private suspend fun fetchPosts(
        userId: Long,
        page: Int,
        append: Boolean,
        token: Long,
        endRefresh: Boolean
    ) {
        if (token != generation) return
        _uiState.update {
            it.copy(
                isLoadingPosts = !append && !endRefresh,
                isLoadingMorePosts = append,
                postsError = if (!append) null else it.postsError
            )
        }
        try {
            val response = profileRepository.getUserPosts(userId, page = page, size = PAGE_SIZE)
            if (token != generation) return
            _uiState.update {
                val merged = if (append) (it.posts + response.content).distinctBy { p -> p.id } else response.content
                it.copy(
                    posts = merged,
                    postsPage = response.page,
                    postsHasNext = response.hasNext,
                    isLoadingPosts = false,
                    isLoadingMorePosts = false,
                    postsError = null,
                    isRefreshing = if (endRefresh) false else it.isRefreshing
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (token != generation) return
            if (e.code() == 403) {
                _uiState.update {
                    it.copy(
                        isPrivateLocked = true,
                        isLoadingPosts = false,
                        isLoadingMorePosts = false,
                        isRefreshing = if (endRefresh) false else it.isRefreshing
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoadingPosts = false,
                        isLoadingMorePosts = false,
                        postsError = "Couldn't load posts.",
                        isRefreshing = if (endRefresh) false else it.isRefreshing
                    )
                }
            }
        } catch (_: Exception) {
            if (token != generation) return
            _uiState.update {
                it.copy(
                    isLoadingPosts = false,
                    isLoadingMorePosts = false,
                    postsError = "Couldn't load posts.",
                    isRefreshing = if (endRefresh) false else it.isRefreshing
                )
            }
        }
    }
}
