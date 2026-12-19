package com.tab5a.mobile.feature.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.data.repository.CommunityRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CommunityFeedViewModel(
    private val repository: CommunityRepository = CommunityRepository(),
    private val searchDebounceMs: Long = DEFAULT_SEARCH_DEBOUNCE_MS
) : ViewModel() {

    companion object {
        const val DEFAULT_SEARCH_DEBOUNCE_MS = 280L
        const val SEARCH_PAGE_SIZE = 15
    }

    private val _uiState = MutableStateFlow(CommunityFeedUiState())
    val uiState: StateFlow<CommunityFeedUiState> = _uiState.asStateFlow()

    private var feedJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            CommunityPostSync.events.collect { event ->
                applySyncEvent(event)
            }
        }
        loadFeed(reset = true)
    }

    fun reset() {
        feedJob?.cancel()
        searchJob?.cancel()
        _uiState.value = CommunityFeedUiState()
    }

    fun ensureLoaded() {
        val state = _uiState.value
        if (state.posts.isEmpty() && !state.isLoading && state.feedLoadError == null) {
            loadFeed(reset = true)
        }
    }

    // ==================== BROWSE MODE ====================

    fun selectTab(tab: FeedTab) {
        if (_uiState.value.selectedTab == tab) return
        _uiState.update {
            it.copy(
                selectedTab = tab,
                posts = emptyList(),
                currentPage = 0,
                hasNext = false,
                feedLoadError = null
            )
        }
        loadFeed(reset = true)
    }

    fun selectTopic(topic: FeedTopic) {
        val nextTopic = if (_uiState.value.selectedTopic == topic) null else topic
        _uiState.update { it.copy(selectedTopic = nextTopic, feedLoadError = null) }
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
        if (reset) feedJob?.cancel()
        val state = _uiState.value
        val targetPage = if (reset) 0 else state.currentPage + 1
        val requestedTab = state.selectedTab
        val requestedTopic = state.selectedTopic

        _uiState.update {
            it.copy(
                isLoading = reset && !isRefresh,
                isRefreshing = isRefresh,
                isLoadingMore = !reset,
                feedLoadError = if (reset) null else it.feedLoadError,
                errorMessage = null
            )
        }

        feedJob = viewModelScope.launch {
            val category = requestedTopic?.categoryParam
            val sort = requestedTopic?.sortParam ?: "LATEST"

            val result = when (requestedTab) {
                FeedTab.FOR_YOU -> repository.getForYouFeed(
                    category = category,
                    sort = sort,
                    audience = "ALL",
                    query = null,
                    page = targetPage
                )
                FeedTab.FOLLOWING -> repository.getFollowingFeed(
                    category = category,
                    page = targetPage
                )
            }

            result.onSuccess { paged ->
                _uiState.update { current ->
                    val mergedPosts = if (reset) {
                        paged.content
                    } else {
                        val seen = current.posts.map { it.stableKey }.toHashSet()
                        current.posts + paged.content.filter { it.stableKey !in seen }
                    }
                    val updatedFollows = current.followStatusByAuthorId.toMutableMap()
                    paged.content.forEach { post ->
                        val authorId = post.author.id
                        if (authorId !in current.pendingFollowAuthorIds) {
                            val status = post.authorFollowStatus
                            if (status.isNullOrBlank()) {
                                updatedFollows.remove(authorId)
                            } else {
                                updatedFollows[authorId] = status
                            }
                        }
                    }
                    current.copy(
                        posts = mergedPosts,
                        currentPage = paged.page,
                        hasNext = paged.hasNext,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        feedLoadError = null,
                        followStatusByAuthorId = updatedFollows
                    )
                }
            }.onFailure { error ->
                val message = error.message ?: "Failed to load feed"
                _uiState.update { current ->
                    val showInline = reset && current.posts.isEmpty()
                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        feedLoadError = if (showInline) message else null,
                        errorMessage = if (showInline) null else message
                    )
                }
            }
        }
    }

    // ==================== SEARCH MODE (USERS / KITCHENS) ====================

    fun selectSearchTab(tab: CommunitySearchTab) {
        if (_uiState.value.searchTab == tab) return
        _uiState.update { it.copy(searchTab = tab, searchError = null) }
        if (_uiState.value.searchQuery.isNotBlank()) {
            searchJob?.cancel()
            executeSearch(reset = true)
        }
    }

    fun onSearchQueryChange(query: String) {
        val previousTrimmed = _uiState.value.searchQuery.trim()
        val nextTrimmed = query.trim()
        _uiState.update { it.copy(searchQuery = query) }
        if (nextTrimmed == previousTrimmed) return

        searchJob?.cancel()
        if (nextTrimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    userResults = emptyList(),
                    kitchenResults = emptyList(),
                    usersPage = 0,
                    usersHasNext = false,
                    kitchensPage = 0,
                    kitchensHasNext = false,
                    isSearching = false,
                    isLoadingMoreSearch = false,
                    searchError = null
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            executeSearch(reset = true)
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = "",
                userResults = emptyList(),
                kitchenResults = emptyList(),
                usersPage = 0,
                usersHasNext = false,
                kitchensPage = 0,
                kitchensHasNext = false,
                isSearching = false,
                isLoadingMoreSearch = false,
                searchError = null
            )
        }
    }

    fun retrySearch() {
        if (_uiState.value.searchQuery.isBlank()) return
        searchJob?.cancel()
        executeSearch(reset = true)
    }

    fun loadMoreSearch() {
        val state = _uiState.value
        if (state.isSearching || state.isLoadingMoreSearch || state.searchQuery.isBlank()) return
        val hasNext = when (state.searchTab) {
            CommunitySearchTab.USERS -> state.usersHasNext
            CommunitySearchTab.KITCHENS -> state.kitchensHasNext
        }
        if (!hasNext) return
        executeSearch(reset = false)
    }

    private fun executeSearch(reset: Boolean) {
        val state = _uiState.value
        val query = state.searchQuery.trim()
        if (query.isEmpty()) return
        val tab = state.searchTab
        val targetPage = when {
            reset -> 0
            tab == CommunitySearchTab.USERS -> state.usersPage + 1
            else -> state.kitchensPage + 1
        }

        _uiState.update {
            it.copy(
                isSearching = reset,
                isLoadingMoreSearch = !reset,
                searchError = if (reset) null else it.searchError
            )
        }

        searchJob = viewModelScope.launch {
            when (tab) {
                CommunitySearchTab.USERS -> {
                    repository.searchUsers(query = query, page = targetPage, size = SEARCH_PAGE_SIZE)
                        .onSuccess { paged ->
                            _uiState.update { current ->
                                if (current.searchQuery.trim() != query || current.searchTab != tab) return@update current
                                val merged = if (reset) {
                                    paged.content
                                } else {
                                    val seen = current.userResults.map { it.id }.toHashSet()
                                    current.userResults + paged.content.filter { it.id !in seen }
                                }
                                val follows = current.followStatusByAuthorId.toMutableMap()
                                paged.content.forEach { item ->
                                    if (!item.isMe && item.id !in current.pendingFollowAuthorIds) {
                                        val s = item.followStatusByMe
                                        if (s.isNullOrBlank()) follows.remove(item.id) else follows[item.id] = s
                                    }
                                }
                                current.copy(
                                    userResults = merged,
                                    usersPage = paged.page,
                                    usersHasNext = paged.hasNext,
                                    isSearching = false,
                                    isLoadingMoreSearch = false,
                                    searchError = null,
                                    followStatusByAuthorId = follows
                                )
                            }
                        }
                        .onFailure { error ->
                            _uiState.update { current ->
                                current.copy(
                                    isSearching = false,
                                    isLoadingMoreSearch = false,
                                    searchError = error.message ?: "Couldn't search users."
                                )
                            }
                        }
                }
                CommunitySearchTab.KITCHENS -> {
                    repository.searchKitchens(query = query, page = targetPage, size = SEARCH_PAGE_SIZE)
                        .onSuccess { paged ->
                            _uiState.update { current ->
                                if (current.searchQuery.trim() != query || current.searchTab != tab) return@update current
                                val merged = if (reset) {
                                    paged.content
                                } else {
                                    val seen = current.kitchenResults.map { it.id }.toHashSet()
                                    current.kitchenResults + paged.content.filter { it.id !in seen }
                                }
                                val follows = current.followStatusByAuthorId.toMutableMap()
                                paged.content.forEach { item ->
                                    if (!item.isOwnKitchen && item.ownerUserId !in current.pendingFollowAuthorIds) {
                                        val s = item.followStatusByMe
                                        if (s.isNullOrBlank()) follows.remove(item.ownerUserId) else follows[item.ownerUserId] = s
                                    }
                                }
                                current.copy(
                                    kitchenResults = merged,
                                    kitchensPage = paged.page,
                                    kitchensHasNext = paged.hasNext,
                                    isSearching = false,
                                    isLoadingMoreSearch = false,
                                    searchError = null,
                                    followStatusByAuthorId = follows
                                )
                            }
                        }
                        .onFailure { error ->
                            _uiState.update { current ->
                                current.copy(
                                    isSearching = false,
                                    isLoadingMoreSearch = false,
                                    searchError = error.message ?: "Couldn't search kitchens."
                                )
                            }
                        }
                }
            }
        }
    }

    // ==================== POST INTERACTIONS (SHARED & SYNCED) ====================

    fun toggleLike(postId: Long) {
        val post = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
        toggleLikeForPost(postId, post.isLikedByMe, post.likesCount)
    }

    fun toggleLikeForPost(postId: Long, currentlyLiked: Boolean, currentCount: Int) {
        if (postId in _uiState.value.pendingLikePostIds) return
        val optimisticLiked = !currentlyLiked
        val optimisticCount = (currentCount + if (optimisticLiked) 1 else -1).coerceAtLeast(0)

        _uiState.update { state ->
            state.copy(
                pendingLikePostIds = state.pendingLikePostIds + postId,
                posts = state.posts.map { p ->
                    if (p.id == postId) p.copy(isLikedByMe = optimisticLiked, likesCount = optimisticCount) else p
                }
            )
        }
        viewModelScope.launch {
            val result = if (optimisticLiked) repository.likePost(postId) else repository.unlikePost(postId)
            result
                .onSuccess { res ->
                    _uiState.update { it.copy(pendingLikePostIds = it.pendingLikePostIds - postId) }
                    CommunityPostSync.emit(
                        PostSyncEvent.InteractionUpdated(
                            postId = postId,
                            isLikedByMe = res.liked,
                            likesCount = res.likesCount
                        )
                    )
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            pendingLikePostIds = state.pendingLikePostIds - postId,
                            posts = state.posts.map { p ->
                                if (p.id == postId) p.copy(isLikedByMe = currentlyLiked, likesCount = currentCount) else p
                            },
                            errorMessage = error.message ?: "Could not update like"
                        )
                    }
                }
        }
    }

    fun toggleBookmark(postId: Long) {
        val post = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
        toggleBookmarkForPost(postId, post.isBookmarked)
    }

    fun toggleBookmarkForPost(postId: Long, currentlyBookmarked: Boolean) {
        if (postId in _uiState.value.pendingBookmarkPostIds) return
        val optimistic = !currentlyBookmarked

        _uiState.update { state ->
            state.copy(
                pendingBookmarkPostIds = state.pendingBookmarkPostIds + postId,
                posts = state.posts.map { p ->
                    if (p.id == postId) p.copy(isBookmarked = optimistic) else p
                }
            )
        }
        viewModelScope.launch {
            val result = if (optimistic) repository.bookmarkPost(postId) else repository.unbookmarkPost(postId)
            result
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pendingBookmarkPostIds = it.pendingBookmarkPostIds - postId,
                            toastMessage = if (res.bookmarked) "Saved to bookmarks" else "Removed from saved"
                        )
                    }
                    CommunityPostSync.emit(
                        PostSyncEvent.InteractionUpdated(postId = postId, isBookmarked = res.bookmarked)
                    )
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            pendingBookmarkPostIds = state.pendingBookmarkPostIds - postId,
                            posts = state.posts.map { p ->
                                if (p.id == postId) p.copy(isBookmarked = currentlyBookmarked) else p
                            },
                            errorMessage = error.message ?: "Could not update bookmark"
                        )
                    }
                }
        }
    }

    fun toggleRepost(
        postId: Long,
        currentlyReposted: Boolean,
        currentRepostsCount: Int,
        currentQuotesCount: Int
    ) {
        if (postId in _uiState.value.pendingRepostPostIds) return
        val optimistic = !currentlyReposted
        val optimisticCount = (currentRepostsCount + if (optimistic) 1 else -1).coerceAtLeast(0)

        _uiState.update { state ->
            state.copy(
                pendingRepostPostIds = state.pendingRepostPostIds + postId,
                posts = state.posts.map { p ->
                    if (p.id == postId) p.copy(isRepostedByMe = optimistic, repostsCount = optimisticCount) else p
                }
            )
        }
        viewModelScope.launch {
            val result = if (optimistic) repository.repostPost(postId) else repository.unrepostPost(postId)
            result
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pendingRepostPostIds = it.pendingRepostPostIds - postId,
                            toastMessage = if (res.reposted) "Reposted" else "Repost removed"
                        )
                    }
                    CommunityPostSync.emit(
                        PostSyncEvent.InteractionUpdated(
                            postId = postId,
                            isRepostedByMe = res.reposted,
                            repostsCount = res.repostsCount,
                            quotesCount = res.quotesCount
                        )
                    )
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            pendingRepostPostIds = state.pendingRepostPostIds - postId,
                            posts = state.posts.map { p ->
                                if (p.id == postId) {
                                    p.copy(
                                        isRepostedByMe = currentlyReposted,
                                        repostsCount = currentRepostsCount,
                                        quotesCount = currentQuotesCount
                                    )
                                } else p
                            },
                            errorMessage = error.message ?: "Could not update repost"
                        )
                    }
                }
        }
    }

    // ==================== FOLLOWS ====================

    fun syncFollowStatus(authorId: Long, status: String?) {
        _uiState.update { state ->
            val updated = if (status.isNullOrBlank()) {
                state.followStatusByAuthorId - authorId
            } else {
                state.followStatusByAuthorId + (authorId to status)
            }
            state.copy(
                followStatusByAuthorId = updated,
                userResults = state.userResults.map { if (it.id == authorId) it.copy(followStatusByMe = status) else it },
                kitchenResults = state.kitchenResults.map { if (it.ownerUserId == authorId) it.copy(followStatusByMe = status) else it }
            )
        }
    }

    fun toggleFollow(
        authorId: Long,
        currentUserId: Long? = null,
        isPrivateHint: Boolean? = null,
        onStatusChanged: (authorId: Long, status: String?) -> Unit = { _, _ -> }
    ) {
        if (currentUserId != null && authorId == currentUserId) return
        val state = _uiState.value
        if (authorId in state.pendingFollowAuthorIds) return

        val previousStatus = state.followStatusByAuthorId[authorId]
        val isFollowingOrPending = previousStatus == "ACCEPTED" || previousStatus == "PENDING"
        val isAuthorPrivate = isPrivateHint
            ?: state.posts.firstOrNull { it.author.id == authorId }?.author?.isPrivate
            ?: state.userResults.firstOrNull { it.id == authorId }?.isPrivate
            ?: false
        val optimisticStatus = when {
            isFollowingOrPending -> null
            isAuthorPrivate -> "PENDING"
            else -> "ACCEPTED"
        }

        _uiState.update { current ->
            val nextFollows = if (optimisticStatus == null) {
                current.followStatusByAuthorId - authorId
            } else {
                current.followStatusByAuthorId + (authorId to optimisticStatus)
            }
            current.copy(
                followStatusByAuthorId = nextFollows,
                pendingFollowAuthorIds = current.pendingFollowAuthorIds + authorId,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            if (isFollowingOrPending) {
                repository.unfollowUser(authorId)
                    .onSuccess {
                        _uiState.update { current ->
                            current.copy(pendingFollowAuthorIds = current.pendingFollowAuthorIds - authorId)
                        }
                        CommunityPostSync.emit(PostSyncEvent.FollowUpdated(authorId, null))
                        onStatusChanged(authorId, null)
                    }
                    .onFailure { error ->
                        _uiState.update { current ->
                            current.copy(
                                followStatusByAuthorId = current.followStatusByAuthorId + (authorId to previousStatus),
                                pendingFollowAuthorIds = current.pendingFollowAuthorIds - authorId,
                                errorMessage = error.message ?: "Unfollow failed"
                            )
                        }
                    }
            } else {
                repository.followUser(authorId)
                    .onSuccess { response ->
                        val resolved = response.status.ifBlank { optimisticStatus ?: "ACCEPTED" }
                        _uiState.update { current ->
                            current.copy(
                                followStatusByAuthorId = current.followStatusByAuthorId + (authorId to resolved),
                                pendingFollowAuthorIds = current.pendingFollowAuthorIds - authorId
                            )
                        }
                        CommunityPostSync.emit(PostSyncEvent.FollowUpdated(authorId, resolved))
                        onStatusChanged(authorId, resolved)
                    }
                    .onFailure { error ->
                        _uiState.update { current ->
                            val restored = if (previousStatus == null) {
                                current.followStatusByAuthorId - authorId
                            } else {
                                current.followStatusByAuthorId + (authorId to previousStatus)
                            }
                            current.copy(
                                followStatusByAuthorId = restored,
                                pendingFollowAuthorIds = current.pendingFollowAuthorIds - authorId,
                                errorMessage = error.message ?: "Follow failed"
                            )
                        }
                    }
            }
        }
    }

    fun deletePost(postId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess {
                    CommunityPostSync.emit(PostSyncEvent.PostDeleted(postId))
                    _uiState.update { it.copy(toastMessage = "Post deleted") }
                    onDeleted()
                }
                .onFailure { error ->
                    _uiState.update { it.copy(errorMessage = error.message ?: "Couldn't delete post.") }
                }
        }
    }

    private fun applySyncEvent(event: PostSyncEvent) {
        when (event) {
            is PostSyncEvent.InteractionUpdated -> {
                _uiState.update { state ->
                    state.copy(
                        posts = state.posts.map { p ->
                            if (p.id != event.postId) p else p.copy(
                                isLikedByMe = event.isLikedByMe ?: p.isLikedByMe,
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
            is PostSyncEvent.FollowUpdated -> syncFollowStatus(event.userId, event.status)
            is PostSyncEvent.PostUpdated -> {
                val u = event.post
                _uiState.update { state ->
                    state.copy(
                        posts = state.posts.map { p ->
                            if (p.id != u.id) p else u.copy(
                                repostedBy = p.repostedBy,
                                repostedAt = p.repostedAt,
                                feedItemKey = p.feedItemKey,
                                authorFollowStatus = p.authorFollowStatus,
                                topComment = p.topComment ?: u.topComment
                            )
                        }
                    )
                }
            }
            is PostSyncEvent.PostDeleted -> {
                _uiState.update { state ->
                    state.copy(posts = state.posts.filterNot { it.id == event.postId })
                }
            }
            PostSyncEvent.PostCreated -> refresh()
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
