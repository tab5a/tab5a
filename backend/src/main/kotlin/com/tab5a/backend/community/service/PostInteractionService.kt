package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.BookmarkStatusResponse
import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.CreateCommentRequest
import com.tab5a.backend.community.dto.LikeStatusResponse
import com.tab5a.backend.community.dto.PagedCommentsResponse
import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.dto.RepostStatusResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostComment
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostRepostRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class PostInteractionService(
    private val postRepository: PostRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val postRepostRepository: PostRepostRepository,
    private val postCommentRepository: PostCommentRepository,
    private val userFollowRepository: UserFollowRepository,
    private val userRepository: UserRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val postHydrator: PostHydrator,
    private val postResponseMapper: PostResponseMapper
) {

    // ==================== LIKES ====================

    @Transactional
    fun likePost(userId: Long, postId: Long): LikeStatusResponse {
        val post = getAccessiblePost(postId, userId)
        val inserted = postLikeRepository.insertIgnore(userId, postId, Instant.now())
        val likesCount = if (inserted > 0) {
            postRepository.incrementLikesCount(postId)
            postRepository.findLikesCount(postId) ?: (post.likesCount + 1)
        } else {
            postRepository.findLikesCount(postId) ?: post.likesCount
        }
        return LikeStatusResponse(postId = postId, liked = true, likesCount = likesCount)
    }

    @Transactional
    fun unlikePost(userId: Long, postId: Long): LikeStatusResponse {
        // Allow unliking even if the author later went private or removed the viewer.
        val deleted = postLikeRepository.deletePair(userId, postId)
        if (deleted > 0) {
            postRepository.decrementLikesCount(postId)
        }
        val likesCount = postRepository.findLikesCount(postId) ?: 0
        return LikeStatusResponse(postId = postId, liked = false, likesCount = likesCount)
    }

    // ==================== BOOKMARKS ====================

    @Transactional
    fun bookmarkPost(userId: Long, postId: Long): BookmarkStatusResponse {
        getAccessiblePost(postId, userId)
        postBookmarkRepository.insertIgnore(userId, postId, Instant.now())
        return BookmarkStatusResponse(postId = postId, bookmarked = true)
    }

    @Transactional
    fun unbookmarkPost(userId: Long, postId: Long): BookmarkStatusResponse {
        // Allow removing a bookmark even if the author later went private.
        postBookmarkRepository.deletePair(userId, postId)
        return BookmarkStatusResponse(postId = postId, bookmarked = false)
    }

    @Transactional(readOnly = true)
    fun getBookmarkedPosts(userId: Long, page: Int, size: Int): PagedFeedResponse {
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val postsPage = postBookmarkRepository.findVisibleBookmarkedPosts(userId, pageable)
        val content = postHydrator.hydrate(
            entries = postsPage.content.map { PostFeedEntry(it) },
            viewerUserId = userId,
            includeTopComment = true,
            includeFollowStatus = true,
            allBookmarked = true
        )
        return PagedFeedResponse(
            content = content,
            page = postsPage.number,
            size = postsPage.size,
            totalElements = postsPage.totalElements,
            totalPages = postsPage.totalPages,
            hasNext = postsPage.hasNext()
        )
    }

    // ==================== REPOSTS ====================

    @Transactional
    fun repostPost(userId: Long, postId: Long): RepostStatusResponse {
        val post = getAccessiblePost(postId, userId)
        val inserted = postRepostRepository.insertIgnore(userId, postId, Instant.now())
        if (inserted > 0) {
            postRepository.incrementRepostsCount(postId)
        }
        val repostsCount = postRepository.findRepostsCount(postId) ?: (post.repostsCount + if (inserted > 0) 1 else 0)
        val quotesCount = postRepository.findQuotesCount(postId) ?: post.quotesCount
        return RepostStatusResponse(
            postId = postId,
            reposted = true,
            repostsCount = repostsCount,
            quotesCount = quotesCount
        )
    }

    @Transactional
    fun unrepostPost(userId: Long, postId: Long): RepostStatusResponse {
        val deleted = postRepostRepository.deletePair(userId, postId)
        if (deleted > 0) {
            postRepository.decrementRepostsCount(postId)
        }
        val repostsCount = postRepository.findRepostsCount(postId) ?: 0
        val quotesCount = postRepository.findQuotesCount(postId) ?: 0
        return RepostStatusResponse(
            postId = postId,
            reposted = false,
            repostsCount = repostsCount,
            quotesCount = quotesCount
        )
    }

    // ==================== COMMENTS ====================

    @Transactional
    fun addComment(userId: Long, postId: Long, request: CreateCommentRequest): CommentResponse {
        getAccessiblePost(postId, userId)
        val sanitized = CommunityTextSanitizer.sanitize(request.content)
        if (sanitized.isEmpty()) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "COMMENT_CONTENT_BLANK",
                message = "Comment content cannot be blank"
            )
        }
        if (sanitized.length > MAX_COMMENT_LENGTH) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "COMMENT_CONTENT_TOO_LONG",
                message = "Comment cannot exceed $MAX_COMMENT_LENGTH characters"
            )
        }

        val author = userRepository.findById(userId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User with id $userId was not found")
        }

        val savedComment = postCommentRepository.save(
            PostComment(
                postId = postId,
                authorId = userId,
                content = sanitized
            )
        )
        postRepository.incrementCommentsCount(postId)

        return postResponseMapper.toCommentResponse(savedComment, author)
    }

    @Transactional(readOnly = true)
    fun getPostComments(userId: Long?, postId: Long, page: Int, size: Int): PagedCommentsResponse {
        getAccessiblePost(postId, userId)

        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val commentsPage = postCommentRepository.findAllByPostIdOrderByCreatedAtAscIdAsc(postId, pageable)
        val comments = commentsPage.content
        if (comments.isEmpty()) {
            return PagedCommentsResponse(
                content = emptyList(),
                page = commentsPage.number,
                size = commentsPage.size,
                totalElements = commentsPage.totalElements,
                totalPages = commentsPage.totalPages,
                hasNext = commentsPage.hasNext()
            )
        }

        val authorsById = authorSummaryResolver.resolveAll(comments.map { it.authorId }.distinct())
        val content = comments.mapNotNull { comment ->
            authorsById[comment.authorId]?.let { author ->
                postResponseMapper.toCommentResponse(comment, author)
            }
        }

        return PagedCommentsResponse(
            content = content,
            page = commentsPage.number,
            size = commentsPage.size,
            totalElements = commentsPage.totalElements,
            totalPages = commentsPage.totalPages,
            hasNext = commentsPage.hasNext()
        )
    }

    @Transactional
    fun deleteComment(userId: Long, commentId: Long, expectedPostId: Long? = null) {
        val comment = postCommentRepository.findById(commentId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "Comment $commentId not found")
        }
        if (expectedPostId != null && comment.postId != expectedPostId) {
            throw CommunityException(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "Comment $commentId not found on post $expectedPostId")
        }

        val post = postRepository.findById(comment.postId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "Post ${comment.postId} not found")
        }

        if (comment.authorId != userId && post.authorId != userId) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "COMMENT_DELETE_FORBIDDEN",
                message = "You do not have permission to delete comment $commentId"
            )
        }

        val deleted = postCommentRepository.deleteByIdReturningCount(commentId)
        if (deleted > 0) {
            postRepository.decrementCommentsCount(comment.postId)
        }
    }

    // ==================== HELPER ====================

    private fun getAccessiblePost(postId: Long, currentUserId: Long?): Post {
        val post = postRepository.findById(postId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "Post $postId not found")
        }

        val author = userRepository.findById(post.authorId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "Post $postId not found")
        }

        if (author.isDeleted || author.isBanned) {
            throw CommunityException(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "Post $postId not found")
        }

        val canView = post.isPublic ||
            !author.isPrivate ||
            (currentUserId != null && (post.authorId == currentUserId ||
                userFollowRepository.existsByFollowerIdAndFollowingIdAndStatus(
                    followerId = currentUserId,
                    followingId = post.authorId,
                    status = FollowStatus.ACCEPTED
                )))

        if (!canView) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "POST_ACCESS_FORBIDDEN",
                message = "You do not have permission to access post $postId"
            )
        }

        return post
    }

    companion object {
        private const val MAX_PAGE_SIZE = 50
        private const val MAX_COMMENT_LENGTH = 1000
    }
}
