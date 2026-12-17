package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.*
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.*
import com.tab5a.backend.community.repository.*
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class PostInteractionService(
    private val postRepository: PostRepository,
    private val postImageRepository: PostImageRepository,
    private val postMentionRepository: PostMentionRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val postCommentRepository: PostCommentRepository,
    private val userFollowRepository: UserFollowRepository,
    private val userRepository: UserRepository,
    private val postResponseMapper: PostResponseMapper,
    private val imageStorageService: ImageStorageService
) {

    // ==================== LIKES ====================

    @Transactional
    fun likePost(userId: Long, postId: Long): LikeStatusResponse {
        val post = getAccessiblePost(postId, userId)

        if (!postLikeRepository.existsByUserIdAndPostId(userId, postId)) {
            postLikeRepository.save(PostLike(userId = userId, postId = postId))
            post.likesCount += 1
            postRepository.save(post)
        }

        return LikeStatusResponse(postId = postId, liked = true, likesCount = post.likesCount)
    }

    @Transactional
    fun unlikePost(userId: Long, postId: Long): LikeStatusResponse {
        val post = getAccessiblePost(postId, userId)

        val existing = postLikeRepository.findByUserIdAndPostId(userId, postId)
        if (existing != null) {
            postLikeRepository.delete(existing)
            post.likesCount = (post.likesCount - 1).coerceAtLeast(0)
            postRepository.save(post)
        }

        return LikeStatusResponse(postId = postId, liked = false, likesCount = post.likesCount)
    }

    @Transactional
    fun bookmarkPost(userId: Long, postId: Long): BookmarkStatusResponse {
        getAccessiblePost(postId, userId)

        if (!postBookmarkRepository.existsByUserIdAndPostId(userId, postId)) {
            postBookmarkRepository.save(PostBookmark(userId = userId, postId = postId))
        }

        return BookmarkStatusResponse(postId = postId, bookmarked = true)
    }

    @Transactional
    fun unbookmarkPost(userId: Long, postId: Long): BookmarkStatusResponse {
        val existing = postBookmarkRepository.findByUserIdAndPostId(userId, postId)
        if (existing != null) {
            postBookmarkRepository.delete(existing)
        }

        return BookmarkStatusResponse(postId = postId, bookmarked = false)
    }

    @Transactional(readOnly = true)
    fun getBookmarkedPosts(userId: Long, page: Int, size: Int): PagedFeedResponse {
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 50))
        val postsPage = postBookmarkRepository.findBookmarkedPostsByUserId(userId, pageable)

        if (postsPage.isEmpty) {
            return PagedFeedResponse(
                content = emptyList(),
                page = postsPage.number,
                size = postsPage.size,
                totalElements = postsPage.totalElements,
                totalPages = postsPage.totalPages,
                hasNext = postsPage.hasNext()
            )
        }

        val content = postsPage.content.map { post ->
            val id = checkNotNull(post.id) { "Loaded Post has null ID" }
            val author = userRepository.findById(post.authorId).orElseThrow {
                CommunityException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Author with id ${post.authorId} was not found")
            }
            val images = postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(id)
            val mentions = postMentionRepository.findAllByPostId(id)

            val isLikedByMe = postLikeRepository.existsByUserIdAndPostId(userId, id)
            val latestComment = postCommentRepository.findFirstByPostIdOrderByCreatedAtDesc(id)
            val topComment = latestComment?.let { comment ->
                userRepository.findById(comment.authorId).orElse(null)?.let { commentAuthor ->
                    postResponseMapper.toCommentResponse(comment, commentAuthor)
                }
            }

            postResponseMapper.toPostResponse(
                post = post,
                author = author,
                images = images,
                mentions = mentions,
                isLikedByMe = isLikedByMe,
                isBookmarked = true,
                topComment = topComment
            )
        }

        return PagedFeedResponse(
            content = content,
            page = postsPage.number,
            size = postsPage.size,
            totalElements = postsPage.totalElements,
            totalPages = postsPage.totalPages,
            hasNext = postsPage.hasNext()
        )
    }


    // ==================== COMMENTS ====================

    @Transactional
    fun addComment(userId: Long, postId: Long, request: CreateCommentRequest): CommentResponse {
        val post = getAccessiblePost(postId, userId)
        val author = userRepository.findById(userId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User with id $userId was not found")
        }

        val savedComment = postCommentRepository.save(
            PostComment(
                postId = postId,
                authorId = userId,
                content = request.content.trim()
            )
        )

        post.commentsCount += 1
        postRepository.save(post)

        return CommentResponse(
            id = checkNotNull(savedComment.id) { "Comment ID cannot be null" },
            postId = savedComment.postId,
            author = PostAuthorResponse(
                id = author.id,
                name = author.name,
                profileImageUrl = imageStorageService.resolveUrl(author.profileImageKey),
                isVerified = author.isVerified,
                isPrivate = author.isPrivate
            ),
            content = savedComment.content,
            createdAt = savedComment.createdAt
        )
    }

    @Transactional(readOnly = true)
    fun getPostComments(userId: Long?, postId: Long, page: Int, size: Int): PagedCommentsResponse {
        getAccessiblePost(postId, userId)

        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 50))
        val commentsPage = postCommentRepository.findAllByPostIdOrderByCreatedAtDesc(postId, pageable)

        val content = commentsPage.content.map { comment ->
            val author = userRepository.findById(comment.authorId).orElseThrow {
                CommunityException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Author with id ${comment.authorId} was not found")
            }

            CommentResponse(
                id = checkNotNull(comment.id) { "Comment ID cannot be null" },
                postId = comment.postId,
                author = PostAuthorResponse(
                    id = author.id,
                    name = author.name,
                    profileImageUrl = imageStorageService.resolveUrl(author.profileImageKey),
                    isVerified = author.isVerified,
                    isPrivate = author.isPrivate
                ),
                content = comment.content,
                createdAt = comment.createdAt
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
    fun deleteComment(userId: Long, commentId: Long) {
        val comment = postCommentRepository.findById(commentId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "Comment $commentId not found")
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

        postCommentRepository.delete(comment)

        post.commentsCount = (post.commentsCount - 1).coerceAtLeast(0)
        postRepository.save(post)
    }


    // ==================== HELPER ====================

    private fun getAccessiblePost(postId: Long, currentUserId: Long?): Post {
        val post = postRepository.findById(postId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "Post $postId not found")
        }

        val author = userRepository.findById(post.authorId).orElseThrow {
            CommunityException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Author ${post.authorId} not found")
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
}
