package com.tab5a.mobile.feature.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.CommentResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.data.repository.ApiHttpException
import com.tab5a.mobile.data.repository.CommunityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostDetailUiState(
    val postId: Long = 0L,
    val post: PostResponse? = null,
    val isLoadingPost: Boolean = false,
    val isUnavailable: Boolean = false,
    val postError: String? = null,
    val comments: List<CommentResponse> = emptyList(),
    val commentsPage: Int = 0,
    val commentsHasNext: Boolean = false,
    val isLoadingComments: Boolean = false,
    val isLoadingMoreComments: Boolean = false,
    val commentsError: String? = null,
    val isSubmittingComment: Boolean = false,
    val editingCommentIds: Set<Long> = emptySet(),
    val deletingCommentIds: Set<Long> = emptySet(),
    val expandedThreadIds: Set<Long> = emptySet(),
    val isDeletingPost: Boolean = false,
    val isLikePending: Boolean = false,
    val isBookmarkPending: Boolean = false,
    val isRepostPending: Boolean = false,
    val isFollowPending: Boolean = false,
    val toastMessage: String? = null
)

class PostDetailViewModel(
    private val repository: CommunityRepository = CommunityRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PostDetailUiState())
    val uiState: StateFlow<PostDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            CommunityPostSync.events.collect { event ->
                when (event) {
                    is PostSyncEvent.InteractionUpdated -> {
                        val current = _uiState.value.post ?: return@collect
                        if (current.id != event.postId) return@collect
                        _uiState.update { state ->
                            val p = state.post ?: return@update state
                            val nextCommentsCount = event.commentsCount
                                ?: event.commentsCountDelta?.let { (p.commentsCount + it).coerceAtLeast(0) }
                                ?: p.commentsCount
                            state.copy(
                                post = p.copy(
                                    isLikedByMe = event.isLikedByMe ?: p.isLikedByMe,
                                    likesCount = event.likesCount ?: p.likesCount,
                                    isBookmarked = event.isBookmarked ?: p.isBookmarked,
                                    isRepostedByMe = event.isRepostedByMe ?: p.isRepostedByMe,
                                    repostsCount = event.repostsCount ?: p.repostsCount,
                                    quotesCount = event.quotesCount ?: p.quotesCount,
                                    commentsCount = nextCommentsCount
                                )
                            )
                        }
                    }
                    is PostSyncEvent.FollowUpdated -> {
                        val current = _uiState.value.post ?: return@collect
                        if (current.author.id == event.userId) {
                            _uiState.update { state ->
                                state.copy(post = state.post?.copy(authorFollowStatus = event.status))
                            }
                        }
                    }
                    is PostSyncEvent.PostUpdated -> {
                        val current = _uiState.value.post ?: return@collect
                        if (current.id == event.post.id) {
                            _uiState.update { state ->
                                state.copy(
                                    post = event.post.copy(
                                        authorFollowStatus = current.authorFollowStatus
                                    )
                                )
                            }
                        }
                    }
                    is PostSyncEvent.PostDeleted -> {
                        if (_uiState.value.postId == event.postId) {
                            _uiState.update { it.copy(post = null, isUnavailable = true) }
                        }
                    }
                    PostSyncEvent.PostCreated -> Unit
                }
            }
        }
    }

    fun load(postId: Long, force: Boolean = false) {
        val current = _uiState.value
        if (!force && current.postId == postId && (current.post != null || current.isLoadingPost)) return

        _uiState.value = PostDetailUiState(
            postId = postId,
            isLoadingPost = true,
            isLoadingComments = true
        )

        viewModelScope.launch {
            repository.getPostById(postId)
                .onSuccess { post ->
                    _uiState.update { it.copy(post = post, isLoadingPost = false, postError = null, isUnavailable = false) }
                    fetchComments(postId, page = 0, append = false)
                }
                .onFailure { error ->
                    val code = (error as? ApiHttpException)?.code
                    val unavailable = code == 404 || code == 410 || code == 403
                    if (code == 404 || code == 410) {
                        CommunityPostSync.emit(PostSyncEvent.PostDeleted(postId))
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingPost = false,
                            isLoadingComments = false,
                            isUnavailable = unavailable,
                            postError = if (unavailable) null else (error.message ?: "Couldn't load this post.")
                        )
                    }
                }
        }
    }

    fun loadMoreComments() {
        val state = _uiState.value
        if (state.isLoadingComments || state.isLoadingMoreComments || !state.commentsHasNext) return
        fetchComments(state.postId, page = state.commentsPage + 1, append = true)
    }

    fun retryComments() {
        val postId = _uiState.value.postId
        if (postId <= 0L) return
        fetchComments(postId, page = 0, append = false)
    }

    private fun fetchComments(postId: Long, page: Int, append: Boolean) {
        _uiState.update {
            it.copy(
                isLoadingComments = !append,
                isLoadingMoreComments = append,
                commentsError = null
            )
        }
        viewModelScope.launch {
            repository.getPostComments(postId = postId, page = page, size = COMMENTS_PAGE_SIZE)
                .onSuccess { paged ->
                    _uiState.update { state ->
                        if (state.postId != postId) return@update state
                        val merged = if (append) {
                            val seen = state.comments.map { it.id }.toHashSet()
                            state.comments + paged.content.filter { it.id !in seen }
                        } else {
                            paged.content
                        }
                        state.copy(
                            comments = merged,
                            commentsPage = paged.page,
                            commentsHasNext = paged.hasNext,
                            isLoadingComments = false,
                            isLoadingMoreComments = false,
                            commentsError = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        if (state.postId != postId) return@update state
                        state.copy(
                            isLoadingComments = false,
                            isLoadingMoreComments = false,
                            commentsError = error.message ?: "Couldn't load comments."
                        )
                    }
                }
        }
    }

    fun toggleThreadExpanded(parentCommentId: Long) {
        _uiState.update { state ->
            val next = if (parentCommentId in state.expandedThreadIds) {
                state.expandedThreadIds - parentCommentId
            } else {
                state.expandedThreadIds + parentCommentId
            }
            state.copy(expandedThreadIds = next)
        }
    }

    fun addComment(
        rawContent: String,
        parentCommentId: Long? = null,
        onSuccess: () -> Unit = {}
    ) {
        val state = _uiState.value
        val post = state.post ?: return
        if (state.isSubmittingComment) return
        val clean = rawContent.trim()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "Write a reply before sending.") }
            return
        }
        if (clean.length > MAX_COMMENT_LENGTH) {
            _uiState.update { it.copy(toastMessage = "Reply cannot exceed $MAX_COMMENT_LENGTH characters.") }
            return
        }

        _uiState.update { it.copy(isSubmittingComment = true) }
        viewModelScope.launch {
            repository.addComment(post.id, clean, parentCommentId)
                .onSuccess { created ->
                    _uiState.update { current ->
                        val p = current.post
                        val targetParentId = created.parentCommentId
                        val nextComments = if (targetParentId == null) {
                            current.comments + created
                        } else {
                            current.comments.map { parent ->
                                if (parent.id != targetParentId) parent else {
                                    val updatedReplies = parent.replies + created
                                    parent.copy(replies = updatedReplies, replyCount = updatedReplies.size)
                                }
                            }
                        }
                        val nextExpanded = if (targetParentId != null) {
                            current.expandedThreadIds + targetParentId
                        } else {
                            current.expandedThreadIds
                        }
                        current.copy(
                            isSubmittingComment = false,
                            comments = nextComments,
                            expandedThreadIds = nextExpanded,
                            post = p?.copy(commentsCount = p.commentsCount + 1)
                        )
                    }
                    CommunityPostSync.emit(
                        PostSyncEvent.InteractionUpdated(
                            postId = post.id,
                            commentsCount = _uiState.value.post?.commentsCount
                        )
                    )
                    onSuccess()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingComment = false,
                            toastMessage = error.message ?: "Couldn't post reply."
                        )
                    }
                }
        }
    }

    fun editComment(
        commentId: Long,
        rawContent: String,
        onSuccess: () -> Unit = {}
    ) {
        val state = _uiState.value
        val post = state.post ?: return
        if (commentId in state.editingCommentIds) return
        val clean = rawContent.trim()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "Comment cannot be blank.") }
            return
        }
        if (clean.length > MAX_COMMENT_LENGTH) {
            _uiState.update { it.copy(toastMessage = "Comment cannot exceed $MAX_COMMENT_LENGTH characters.") }
            return
        }

        _uiState.update { it.copy(editingCommentIds = it.editingCommentIds + commentId) }
        viewModelScope.launch {
            repository.editPostComment(post.id, commentId, clean)
                .onSuccess { updated ->
                    _uiState.update { current ->
                        val nextComments = current.comments.map { parent ->
                            when {
                                parent.id == commentId -> updated.copy(
                                    replies = parent.replies,
                                    replyCount = parent.replies.size,
                                    isEdited = true
                                )
                                parent.replies.any { it.id == commentId } -> parent.copy(
                                    replies = parent.replies.map { r ->
                                        if (r.id == commentId) updated.copy(isEdited = true) else r
                                    }
                                )
                                else -> parent
                            }
                        }
                        current.copy(
                            editingCommentIds = current.editingCommentIds - commentId,
                            comments = nextComments,
                            toastMessage = "Comment updated"
                        )
                    }
                    onSuccess()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            editingCommentIds = it.editingCommentIds - commentId,
                            toastMessage = error.message ?: "Couldn't update comment."
                        )
                    }
                }
        }
    }

    fun deleteComment(commentId: Long) {
        val state = _uiState.value
        val post = state.post ?: return
        if (commentId in state.deletingCommentIds) return

        _uiState.update { it.copy(deletingCommentIds = it.deletingCommentIds + commentId) }
        viewModelScope.launch {
            repository.deletePostComment(post.id, commentId)
                .onSuccess { res ->
                    _uiState.update { current ->
                        val p = current.post
                        val nextComments = current.comments
                            .filterNot { it.id == commentId }
                            .map { parent ->
                                if (parent.replies.none { it.id == commentId }) parent else {
                                    val filtered = parent.replies.filterNot { it.id == commentId }
                                    parent.copy(replies = filtered, replyCount = filtered.size)
                                }
                            }
                        current.copy(
                            deletingCommentIds = current.deletingCommentIds - commentId,
                            expandedThreadIds = current.expandedThreadIds - commentId,
                            comments = nextComments,
                            post = p?.copy(commentsCount = res.commentsCount.coerceAtLeast(0)),
                            toastMessage = "Comment deleted"
                        )
                    }
                    CommunityPostSync.emit(
                        PostSyncEvent.InteractionUpdated(
                            postId = post.id,
                            commentsCount = _uiState.value.post?.commentsCount
                        )
                    )
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            deletingCommentIds = it.deletingCommentIds - commentId,
                            toastMessage = error.message ?: "Couldn't delete comment."
                        )
                    }
                }
        }
    }

    fun deletePost(onDeleted: () -> Unit = {}) {
        val state = _uiState.value
        val post = state.post ?: return
        if (state.isDeletingPost) return
        _uiState.update { it.copy(isDeletingPost = true) }
        viewModelScope.launch {
            repository.deletePost(post.id)
                .onSuccess {
                    _uiState.update { it.copy(isDeletingPost = false, post = null, isUnavailable = true) }
                    CommunityPostSync.emit(PostSyncEvent.PostDeleted(post.id))
                    onDeleted()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isDeletingPost = false,
                            toastMessage = error.message ?: "Couldn't delete post."
                        )
                    }
                }
        }
    }

    fun toggleLike() {
        val state = _uiState.value
        val post = state.post ?: return
        if (state.isLikePending) return
        val wasLiked = post.isLikedByMe
        val prevCount = post.likesCount
        val optimisticLiked = !wasLiked
        val optimisticCount = (prevCount + if (optimisticLiked) 1 else -1).coerceAtLeast(0)

        _uiState.update {
            it.copy(
                isLikePending = true,
                post = post.copy(isLikedByMe = optimisticLiked, likesCount = optimisticCount)
            )
        }
        viewModelScope.launch {
            val result = if (optimisticLiked) repository.likePost(post.id) else repository.unlikePost(post.id)
            result
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isLikePending = false,
                            post = it.post?.copy(isLikedByMe = res.liked, likesCount = res.likesCount)
                        )
                    }
                    CommunityPostSync.emit(
                        PostSyncEvent.InteractionUpdated(
                            postId = post.id,
                            isLikedByMe = res.liked,
                            likesCount = res.likesCount
                        )
                    )
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLikePending = false,
                            post = it.post?.copy(isLikedByMe = wasLiked, likesCount = prevCount),
                            toastMessage = error.message ?: "Couldn't update like."
                        )
                    }
                }
        }
    }

    fun toggleBookmark() {
        val state = _uiState.value
        val post = state.post ?: return
        if (state.isBookmarkPending) return
        val wasBookmarked = post.isBookmarked
        val optimistic = !wasBookmarked

        _uiState.update {
            it.copy(isBookmarkPending = true, post = post.copy(isBookmarked = optimistic))
        }
        viewModelScope.launch {
            val result = if (optimistic) repository.bookmarkPost(post.id) else repository.unbookmarkPost(post.id)
            result
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isBookmarkPending = false,
                            post = it.post?.copy(isBookmarked = res.bookmarked),
                            toastMessage = if (res.bookmarked) "Saved to bookmarks" else "Removed from saved"
                        )
                    }
                    CommunityPostSync.emit(
                        PostSyncEvent.InteractionUpdated(postId = post.id, isBookmarked = res.bookmarked)
                    )
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBookmarkPending = false,
                            post = it.post?.copy(isBookmarked = wasBookmarked),
                            toastMessage = error.message ?: "Couldn't update bookmark."
                        )
                    }
                }
        }
    }

    fun toggleFollow(currentUserId: Long?) {
        val state = _uiState.value
        val post = state.post ?: return
        val authorId = post.author.id
        if (state.isFollowPending || (currentUserId != null && authorId == currentUserId)) return
        val prev = post.authorFollowStatus
        val unfollowing = prev == "ACCEPTED" || prev == "PENDING"
        val optimistic = when {
            unfollowing -> null
            post.author.isPrivate -> "PENDING"
            else -> "ACCEPTED"
        }

        _uiState.update {
            it.copy(isFollowPending = true, post = post.copy(authorFollowStatus = optimistic))
        }
        viewModelScope.launch {
            if (unfollowing) {
                repository.unfollowUser(authorId)
                    .onSuccess {
                        _uiState.update { it.copy(isFollowPending = false) }
                        CommunityPostSync.emit(PostSyncEvent.FollowUpdated(authorId, null))
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isFollowPending = false,
                                post = it.post?.copy(authorFollowStatus = prev),
                                toastMessage = error.message ?: "Couldn't unfollow."
                            )
                        }
                    }
            } else {
                repository.followUser(authorId)
                    .onSuccess { res ->
                        val resolved = res.status.ifBlank { optimistic ?: "ACCEPTED" }
                        _uiState.update {
                            it.copy(isFollowPending = false, post = it.post?.copy(authorFollowStatus = resolved))
                        }
                        CommunityPostSync.emit(PostSyncEvent.FollowUpdated(authorId, resolved))
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isFollowPending = false,
                                post = it.post?.copy(authorFollowStatus = prev),
                                toastMessage = error.message ?: "Couldn't follow."
                            )
                        }
                    }
            }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    companion object {
        const val COMMENTS_PAGE_SIZE = 20
        const val MAX_COMMENT_LENGTH = 1000
    }
}
