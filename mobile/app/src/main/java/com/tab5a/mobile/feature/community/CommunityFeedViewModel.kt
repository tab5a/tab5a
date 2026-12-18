package com.tab5a.mobile.feature.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.data.repository.CommunityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.tab5a.mobile.core.network.PostImageInput
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.core.network.UpdatePostRequest


class CommunityFeedViewModel(
    private val repository: CommunityRepository = CommunityRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CommunityFeedUiState())
    val uiState: StateFlow<CommunityFeedUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadFeed(reset = true)
    }

    fun selectTab(tab: FeedTab) {
        if (_uiState.value.selectedTab == tab) return
        _uiState.update { it.copy(selectedTab = tab) }
        loadFeed(reset = true)
    }

    fun selectTopic(topic: FeedTopic) {
        val nextTopic = if (_uiState.value.selectedTopic == topic) null else topic
        _uiState.update { it.copy(selectedTopic = nextTopic) }
        loadFeed(reset = true)
    }

    fun refresh() {
        loadFeed(reset = true, isRefresh = true)
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasNext) return
        loadFeed(reset = false)
    }

    private fun loadFeed(reset: Boolean, isRefresh: Boolean = false) {
        val state = _uiState.value
        val targetPage = if (reset) 0 else state.currentPage + 1

        _uiState.update {
            it.copy(
                isLoading = reset && !isRefresh,
                isRefreshing = isRefresh,
                isLoadingMore = !reset,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val category = state.selectedTopic?.categoryParam
            val sort = state.selectedTopic?.sortParam ?: "LATEST"

            val result = when (state.selectedTab) {
                FeedTab.FOR_YOU -> repository.getForYouFeed(
                    category = category,
                    sort = sort,
                    page = targetPage
                )
                FeedTab.FOLLOWING -> repository.getFollowingFeed(
                    category = category,
                    page = targetPage
                )
            }

            result.onSuccess { paged ->
                _uiState.update { current ->
                    val mergedPosts = if (reset) paged.content else current.posts + paged.content
                    val loadedFollowStatuses = paged.content
                        .mapNotNull { post ->
                            post.followStatus?.let { status -> post.author.id to status }
                        }
                        .toMap()
                    val mergedFollowStatuses = if (reset) {
                        loadedFollowStatuses
                    } else {
                        current.followStatusByAuthorId + loadedFollowStatuses
                    }
                    current.copy(
                        posts = mergedPosts,
                        followStatusByAuthorId = mergedFollowStatuses,
                        currentPage = paged.page,
                        hasNext = paged.hasNext,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = error.message ?: "Failed to load feed"
                    )
                }
            }
        }
    }

    fun toggleLike(postId: Long) {
        val previousPosts = _uiState.value.posts
        _uiState.update { state ->
            state.copy(
                posts = state.posts.map { post ->
                    if (post.id == postId) {
                        val nowLiked = !post.isLikedByMe
                        post.copy(
                            isLikedByMe = nowLiked,
                            likesCount = (post.likesCount + if (nowLiked) 1 else -1).coerceAtLeast(0)
                        )
                    } else post
                }
            )
        }

        viewModelScope.launch {
            repository.toggleLike(postId)
                .onSuccess { response ->
                    _uiState.update { state ->
                        state.copy(
                            posts = state.posts.map { post ->
                                if (post.id == postId) {
                                    post.copy(
                                        isLikedByMe = response.liked,
                                        likesCount = response.likesCount
                                    )
                                } else post
                            }
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            posts = previousPosts,
                            errorMessage = error.message ?: "Could not update like"
                        )
                    }
                }
        }
    }

    fun toggleBookmark(postId: Long) {
        val previousPosts = _uiState.value.posts
        _uiState.update { state ->
            state.copy(
                posts = state.posts.map { post ->
                    if (post.id == postId) post.copy(isBookmarked = !post.isBookmarked) else post
                }
            )
        }

        viewModelScope.launch {
            repository.toggleBookmark(postId)
                .onSuccess { response ->
                    _uiState.update { state ->
                        state.copy(
                            posts = state.posts.map { post ->
                                if (post.id == postId) post.copy(isBookmarked = response.bookmarked) else post
                            }
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            posts = previousPosts,
                            errorMessage = error.message ?: "Could not update bookmark"
                        )
                    }
                }
        }
    }

    fun toggleFollow(authorId: Long) {
        val currentStatus = _uiState.value.followStatusByAuthorId[authorId]
        viewModelScope.launch {
            if (currentStatus != null) {
                repository.unfollowUser(authorId)
                    .onSuccess {
                        _uiState.update { state ->
                            state.copy(followStatusByAuthorId = state.followStatusByAuthorId - authorId)
                        }
                    }
                    .onFailure { error ->
                        _uiState.update { it.copy(errorMessage = error.message ?: "Unfollow failed") }
                    }
            } else {
                repository.followUser(authorId)
                    .onSuccess { response ->
                        _uiState.update { state ->
                            state.copy(
                                followStatusByAuthorId = state.followStatusByAuthorId + (authorId to response.status)
                            )
                        }
                    }
                    .onFailure { error ->
                        _uiState.update { it.copy(errorMessage = error.message ?: "Follow failed") }
                    }
            }
        }
    }

    fun openComments(postId: Long) {
        _uiState.update {
            it.copy(
                activeCommentsPostId = postId,
                comments = emptyList(),
                isCommentsLoading = true
            )
        }

        viewModelScope.launch {
            repository.getPostComments(postId)
                .onSuccess { paged ->
                    _uiState.update {
                        it.copy(comments = paged.content, isCommentsLoading = false)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isCommentsLoading = false,
                            errorMessage = error.message ?: "Failed to load comments"
                        )
                    }
                }
        }
    }

    fun closeComments() {
        _uiState.update {
            it.copy(activeCommentsPostId = null, comments = emptyList())
        }
    }

    fun addComment(content: String) {
        val postId = _uiState.value.activeCommentsPostId ?: return
        val clean = content.trim()
        if (clean.isEmpty()) return

        _uiState.update { it.copy(isSendingComment = true) }

        viewModelScope.launch {
            repository.addComment(postId, clean)
                .onSuccess { newComment ->
                    _uiState.update { state ->
                        state.copy(
                            comments = listOf(newComment) + state.comments,
                            isSendingComment = false,
                            posts = state.posts.map { post ->
                                if (post.id == postId) {
                                    post.copy(
                                        commentsCount = post.commentsCount + 1,
                                        topComment = newComment
                                    )
                                } else post
                            }
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSendingComment = false,
                            errorMessage = error.message ?: "Failed to post comment"
                        )
                    }
                }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun openSearch() {
        _uiState.update { it.copy(isSearchOpen = true) }
    }

    fun closeSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                isSearchOpen = false,
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false,
                searchError = null
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query, searchError = null) }
        triggerSearch(query, _uiState.value.searchType)
    }

    fun onSearchTypeChange(type: String) {
        if (_uiState.value.searchType == type) return
        _uiState.update { it.copy(searchType = type, searchResults = emptyList(), searchError = null) }
        triggerSearch(_uiState.value.searchQuery, type)
    }

    private fun triggerSearch(query: String, type: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }

        searchJob = viewModelScope.launch {
            delay(300L)
            _uiState.update { it.copy(isSearching = true, searchError = null) }
            repository.searchCommunity(query = trimmed, type = type)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(searchResults = results, isSearching = false)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchError = error.message ?: "Search failed"
                        )
                    }
                }
        }
    }

    fun updatePost(
        post: PostResponse,
        newCaption: String,
        newPrepTime: String?,
        newIsRecommended: Boolean?,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val request = UpdatePostRequest(
            category = post.category,
            caption = newCaption.trim().ifBlank { null },
            isPublic = post.isPublic,
            prepTimeBadge = newPrepTime?.trim()?.ifBlank { null },
            kitchenId = post.kitchenId,
            isRecommended = if (post.category == "REVIEWS") newIsRecommended else post.isRecommended,
            images = post.images.map {
                PostImageInput(imageKey = it.imageKey, thumbnailKey = it.thumbnailKey)
            },
            mentionedUserIds = post.mentionedUserIds,
            mentionedKitchenIds = post.mentionedKitchenIds
        )

        viewModelScope.launch {
            repository.updatePost(post.id, request)
                .onSuccess { updated ->
                    _uiState.update { state ->
                        state.copy(
                            posts = state.posts.map { existing ->
                                if (existing.id == post.id) {
                                    updated.copy(
                                        isLikedByMe = existing.isLikedByMe,
                                        isBookmarked = existing.isBookmarked,
                                        followStatus = existing.followStatus,
                                        topComment = existing.topComment
                                    )
                                } else existing
                            }
                        )
                    }
                    onComplete(true)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Failed to update post")
                    }
                    onComplete(false)
                }
        }
    }

    fun deletePost(
        postId: Long,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(posts = state.posts.filterNot { it.id == postId })
                    }
                    onComplete(true)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Failed to delete post")
                    }
                    onComplete(false)
                }
        }
    }


}
