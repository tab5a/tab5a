package com.tab5a.backend.community.mapper

import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.PostAuthorResponse
import com.tab5a.backend.community.dto.PostImageResponse
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostComment
import com.tab5a.backend.community.model.PostImage
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.stereotype.Component

@Component
class PostResponseMapper(
    private val imageStorageService: ImageStorageService
) {
    fun toAuthorResponse(user: User): PostAuthorResponse = PostAuthorResponse(
        id = user.id,
        name = user.name,
        profileImageUrl = imageStorageService.resolveUrl(user.profileImageKey),
        isVerified = user.isVerified,
        isPrivate = user.isPrivate
    )

    fun toCommentResponse(comment: PostComment, author: User): CommentResponse = CommentResponse(
        id = checkNotNull(comment.id) { "Comment ID cannot be null" },
        postId = comment.postId,
        author = toAuthorResponse(author),
        content = comment.content,
        createdAt = comment.createdAt
    )

    fun toPostResponse(
        post: Post,
        author: User,
        images: List<PostImage>,
        mentions: List<PostMention>,
        isLikedByMe: Boolean = false,
        isBookmarked: Boolean = false,
        topComment: CommentResponse? = null
    ): PostResponse = toPostResponse(
        post = post,
        author = author,
        images = images,
        mentionedUserIds = mentions.mapNotNull { it.mentionedUserId },
        mentionedKitchenIds = mentions.mapNotNull { it.mentionedKitchenId },
        isLikedByMe = isLikedByMe,
        isBookmarked = isBookmarked,
        topComment = topComment
    )

    fun toPostResponse(
        post: Post,
        author: User,
        images: List<PostImage>,
        mentionedUserIds: List<Long>,
        mentionedKitchenIds: List<Long>,
        isLikedByMe: Boolean = false,
        isBookmarked: Boolean = false,
        topComment: CommentResponse? = null
    ): PostResponse {
        val postId = checkNotNull(post.id) { "Post ID cannot be null" }

        return PostResponse(
            id = postId,
            author = toAuthorResponse(author),
            category = post.category,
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
            topComment = topComment
        )
    }
}
