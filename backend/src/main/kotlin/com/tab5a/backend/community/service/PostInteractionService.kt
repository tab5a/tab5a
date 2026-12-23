package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.BookmarkStatusResponse
import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.CreateCommentRequest
import com.tab5a.backend.community.dto.DeleteCommentResponse
import com.tab5a.backend.community.dto.LikeStatusResponse
import com.tab5a.backend.community.dto.PagedCommentsResponse
import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.dto.RepostStatusResponse
import com.tab5a.backend.community.dto.UpdateCommentRequest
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
        val sanitized = sanitizeAndValidateComment(request.content)

        var rootParentId: Long? = null
        var replyToUserId: Long? = null
        if (request.parentCommentId != null) {
            val parent = postCommentRepository.findById(request.parentCommentId).orElseThrow {
                CommunityException(
                    status = HttpStatus.BAD_REQUEST,
                    code = "INVALID_PARENT_COMMENT",
                    message = "Parent comment ${request.parentCommentId} does not exist"
                )
            }
            if (parent.postId != postId) {
                throw CommunityException(
                    status = HttpStatus.BAD_REQUEST,
                    code = "INVALID_PARENT_COMMENT",
                    message = "Parent comment ${request.parentCommentId} does not belong to post $postId"
                )
            }
            // Flatten nested replies to 1 level deep under the top-level parent comment.
            rootParentId = parent.parentCommentId ?: parent.id
            replyToUserId = parent.authorId
        }

        val author = userRepository.findById(userId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User with id $userId was not found")
        }

        val savedComment = postCommentRepository.save(
            PostComment(
                postId = postId,
                authorId = userId,
                content = sanitized,
                parentCommentId = rootParentId,
                replyToUserId = replyToUserId
            )
        )
        postRepository.incrementCommentsCount(postId)

        val replyToAuthor = replyToUserId?.let { rid ->
            if (rid == userId) authorSummaryResolver.resolveOne(author)
            else userRepository.findById(rid).orElse(null)?.let(authorSummaryResolver::resolveOne)
        }

        return postResponseMapper.toCommentResponse(
            comment = savedComment,
            author = authorSummaryResolver.resolveOne(author),
            replyToAuthor = replyToAuthor
        )
    }

    @Transactional
    fun editComment(
        userId: Long,
        commentId: Long,
        request: UpdateCommentRequest,
        expectedPostId: Long? = null
    ): CommentResponse {
        val comment = postCommentRepository.findById(commentId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "Comment $commentId not found")
        }
        if (expectedPostId != null && comment.postId != expectedPostId) {
            throw CommunityException(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "Comment $commentId not found on post $expectedPostId")
        }
        // Strict rule: ONLY the comment owner may edit (not even the post owner).
        if (comment.authorId != userId) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "COMMENT_EDIT_FORBIDDEN",
                message = "Only the author of comment $commentId can edit it"
            )
        }
        val sanitized = sanitizeAndValidateComment(request.content)
        comment.content = sanitized
        comment.editedAt = Instant.now()
        val saved = postCommentRepository.save(comment)

        val userIdsToResolve = listOfNotNull(saved.authorId, saved.replyToUserId).distinct()
        val authorsById = authorSummaryResolver.resolveAll(userIdsToResolve)
        val author = authorsById[saved.authorId]
            ?: userRepository.findById(saved.authorId).orElse(null)?.let(authorSummaryResolver::resolveOne)
            ?: throw CommunityException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User ${saved.authorId} not found")
        val replyToAuthor = saved.replyToUserId?.let { authorsById[it] }

        return postResponseMapper.toCommentResponse(
            comment = saved,
            author = author,
            replyToAuthor = replyToAuthor
        )
    }

    @Transactional(readOnly = true)
    fun getPostComments(userId: Long?, postId: Long, page: Int, size: Int): PagedCommentsResponse {
        getAccessiblePost(postId, userId)

        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val commentsPage = postCommentRepository.findAllByPostIdAndParentCommentIdIsNullOrderByCreatedAtAscIdAsc(postId, pageable)
        val topLevel = commentsPage.content
        if (topLevel.isEmpty()) {
            return PagedCommentsResponse(
                content = emptyList(),
                page = commentsPage.number,
                size = commentsPage.size,
                totalElements = commentsPage.totalElements,
                totalPages = commentsPage.totalPages,
                hasNext = commentsPage.hasNext()
            )
        }

        val parentIds = topLevel.mapNotNull { it.id }
        val replies = if (parentIds.isEmpty()) {
            emptyList()
        } else {
            postCommentRepository.findAllByParentCommentIdInOrderByCreatedAtAscIdAsc(parentIds)
        }
        val repliesByParentId = replies.groupBy { it.parentCommentId }

        val allUserIds = buildList {
            topLevel.forEach { add(it.authorId) }
            replies.forEach {
                add(it.authorId)
                it.replyToUserId?.let(::add)
            }
        }.distinct()
        val authorsById = authorSummaryResolver.resolveAll(allUserIds)

        val content = topLevel.mapNotNull { comment ->
            val cid = comment.id ?: return@mapNotNull null
            val author = authorsById[comment.authorId] ?: return@mapNotNull null
            val childDtos = repliesByParentId[cid].orEmpty().mapNotNull { reply ->
                val replyAuthor = authorsById[reply.authorId] ?: return@mapNotNull null
                postResponseMapper.toCommentResponse(
                    comment = reply,
                    author = replyAuthor,
                    replyToAuthor = reply.replyToUserId?.let { authorsById[it] }
                )
            }
            postResponseMapper.toCommentResponse(
                comment = comment,
                author = author,
                replies = childDtos
            )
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
    fun deleteComment(userId: Long, commentId: Long, expectedPostId: Long? = null): DeleteCommentResponse {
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

        // Cascade delete children first so the exact count decrement is accurate.
        val deletedReplies = if (comment.parentCommentId == null) {
            postCommentRepository.deleteByParentCommentIdReturningCount(commentId)
        } else {
            0
        }
        val deletedSelf = postCommentRepository.deleteByIdReturningCount(commentId)
        val totalDeleted = deletedSelf + deletedReplies
        if (totalDeleted > 0) {
            postRepository.decrementCommentsCountBy(comment.postId, totalDeleted)
        }
        val remaining = postRepository.findCommentsCount(comment.postId)
            ?: (post.commentsCount - totalDeleted).coerceAtLeast(0)
        return DeleteCommentResponse(
            deletedCommentId = commentId,
            deletedCount = totalDeleted,
            commentsCount = remaining
        )
    }

    private fun sanitizeAndValidateComment(raw: String): String {
        val sanitized = CommunityTextSanitizer.sanitize(raw)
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
        return sanitized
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
