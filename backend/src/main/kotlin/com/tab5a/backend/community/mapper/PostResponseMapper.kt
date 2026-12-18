package com.tab5a.backend.community.mapper

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.PostImageResponse
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.QuotedPostSummaryDto
import java.time.Instant
import com.tab5a.backend.community.service.AuthorSummaryResolver
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostComment
import com.tab5a.backend.community.model.PostImage
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.stereotype.Component

@Component
class PostResponseMapper(
    private val imageStorageService: ImageStorageService,
    private val authorSummaryResolver: AuthorSummaryResolver
) {
    fun toAuthorResponse(user: User): AuthorSummaryDto = authorSummaryResolver.resolveOne(user)

    fun toCommentResponse(comment: PostComment, author: User): CommentResponse =
        toCommentResponse(comment, toAuthorResponse(author))

    fun toCommentResponse(comment: PostComment, author: AuthorSummaryDto): CommentResponse = CommentResponse(
        id = checkNotNull(comment.id) { "Comment ID cannot be null" },
        postId = comment.postId,
        author = author,
        content = comment.content,
        createdAt = comment.createdAt
    )

    fun toQuotedPostSummary(
        post: Post,
        author: AuthorSummaryDto?,
        images: List<PostImage>
    ): QuotedPostSummaryDto {
        val first = images.minByOrNull { it.displayOrder }
        val thumbKey = first?.thumbnailKey?.takeIf { it.isNotBlank() } ?: first?.imageKey
        return QuotedPostSummaryDto(
            id = checkNotNull(post.id) { "Quoted Post ID cannot be null" },
            authorId = post.authorId,
            author = author,
            category = post.category,
            title = post.title,
            caption = post.caption,
            isPublic = post.isPublic,
            thumbnailUrl = imageStorageService.resolveUrl(thumbKey),
            imageCount = images.size,
            createdAt = post.createdAt
        )
    }

    fun toPostResponse(
        post: Post,
        author: AuthorSummaryDto?,
        images: List<PostImage>,
        mentions: List<PostMention>,
        isLikedByMe: Boolean = false,
        isBookmarked: Boolean = false,
        topComment: CommentResponse? = null,
        authorFollowStatus: String? = null,
        isRepostedByMe: Boolean = false,
        quotedPost: QuotedPostSummaryDto? = null,
        repostedBy: AuthorSummaryDto? = null,
        repostedAt: Instant? = null
    ): PostResponse = buildPostResponse(
        post = post,
        author = author,
        images = images,
        mentionedUserIds = mentions.mapNotNull { it.mentionedUserId },
        mentionedKitchenIds = mentions.mapNotNull { it.mentionedKitchenId },
        isLikedByMe = isLikedByMe,
        isBookmarked = isBookmarked,
        topComment = topComment,
        authorFollowStatus = authorFollowStatus,
        isRepostedByMe = isRepostedByMe,
        quotedPost = quotedPost,
        repostedBy = repostedBy,
        repostedAt = repostedAt
    )

    fun toPostResponse(
        post: Post,
        author: User,
        images: List<PostImage>,
        mentions: List<PostMention>,
        isLikedByMe: Boolean = false,
        isBookmarked: Boolean = false,
        topComment: CommentResponse? = null,
        quotedPost: QuotedPostSummaryDto? = null
    ): PostResponse = buildPostResponse(
        post = post,
        author = toAuthorResponse(author),
        images = images,
        mentionedUserIds = mentions.mapNotNull { it.mentionedUserId },
        mentionedKitchenIds = mentions.mapNotNull { it.mentionedKitchenId },
        isLikedByMe = isLikedByMe,
        isBookmarked = isBookmarked,
        topComment = topComment,
        authorFollowStatus = null,
        isRepostedByMe = false,
        quotedPost = quotedPost,
        repostedBy = null,
        repostedAt = null
    )

    fun toPostResponse(
        post: Post,
        author: User,
        images: List<PostImage>,
        mentionedUserIds: List<Long>,
        mentionedKitchenIds: List<Long>,
        isLikedByMe: Boolean = false,
        isBookmarked: Boolean = false,
        topComment: CommentResponse? = null,
        authorFollowStatus: String? = null
    ): PostResponse = buildPostResponse(
        post = post,
        author = toAuthorResponse(author),
        images = images,
        mentionedUserIds = mentionedUserIds,
        mentionedKitchenIds = mentionedKitchenIds,
        isLikedByMe = isLikedByMe,
        isBookmarked = isBookmarked,
        topComment = topComment,
        authorFollowStatus = authorFollowStatus
    )

    private fun buildPostResponse(
        post: Post,
        author: AuthorSummaryDto?,
        images: List<PostImage>,
        mentionedUserIds: List<Long>,
        mentionedKitchenIds: List<Long>,
        isLikedByMe: Boolean,
        isBookmarked: Boolean,
        topComment: CommentResponse?,
        authorFollowStatus: String?,
        isRepostedByMe: Boolean = false,
        quotedPost: QuotedPostSummaryDto? = null,
        repostedBy: AuthorSummaryDto? = null,
        repostedAt: Instant? = null
    ): PostResponse {
        val postId = checkNotNull(post.id) { "Post ID cannot be null" }
        val key = if (repostedBy != null) "repost_${repostedBy.id}_$postId" else "post_$postId"

        return PostResponse(
            id = postId,
            authorId = post.authorId,
            author = author,
            category = post.category,
            title = post.title,
            caption = post.caption,
            isPublic = post.isPublic,
            prepTimeBadge = post.prepTimeBadge,
            kitchenId = post.kitchenId,
            isRecommended = post.isRecommended,
            likesCount = post.likesCount,
            commentsCount = post.commentsCount,
            images = images.map { img ->
                PostImageResponse(
                    id = checkNotNull(img.id) { "PostImage ID cannot be null" },
                    imageKey = img.imageKey,
                    thumbnailKey = img.thumbnailKey,
                    imageUrl = imageStorageService.resolveUrl(img.imageKey),
                    thumbnailUrl = imageStorageService.resolveUrl(img.thumbnailKey),
                    displayOrder = img.displayOrder
                )
            },
            mentionedUserIds = mentionedUserIds,
            mentionedKitchenIds = mentionedKitchenIds,
            createdAt = post.createdAt,
            isLikedByMe = isLikedByMe,
            isBookmarked = isBookmarked,
            topComment = topComment,
            authorFollowStatus = authorFollowStatus,
            repostsCount = post.repostsCount,
            quotesCount = post.quotesCount,
            isRepostedByMe = isRepostedByMe,
            hasQuotedPost = post.hasQuotedPost,
            quotedPost = quotedPost,
            repostedBy = repostedBy,
            repostedAt = repostedAt,
            feedItemKey = key
        )
    }
}
