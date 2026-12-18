package com.tab5a.backend.community.mapper

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.MentionSummaryDto
import com.tab5a.backend.community.dto.PostImageResponse
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostComment
import com.tab5a.backend.community.model.PostImage
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.community.service.AuthorSummaryResolver
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.stereotype.Component

@Component
class PostResponseMapper(
    private val imageStorageService: ImageStorageService,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val userRepository: UserRepository,
    private val kitchenRepository: KitchenRepository
) {
    fun toAuthorResponse(user: User): AuthorSummaryDto = authorSummaryResolver.resolveOne(user)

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
        followStatus: FollowStatus? = null,
        topComment: CommentResponse? = null
    ): PostResponse = toPostResponse(
        post = post,
        author = author,
        images = images,
        mentionedUserIds = mentions.mapNotNull { it.mentionedUserId },
        mentionedKitchenIds = mentions.mapNotNull { it.mentionedKitchenId },
        isLikedByMe = isLikedByMe,
        isBookmarked = isBookmarked,
        followStatus = followStatus,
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
        followStatus: FollowStatus? = null,
        topComment: CommentResponse? = null
    ): PostResponse {
        val postId = checkNotNull(post.id) { "Post ID cannot be null" }

        val mentionedUsers = if (mentionedUserIds.isNotEmpty()) {
            userRepository.findAllById(mentionedUserIds.distinct()).map { user ->
                val summary = authorSummaryResolver.resolveOne(user)
                MentionSummaryDto(
                    id = summary.id,
                    name = summary.name
                )
            }
        } else {
            emptyList()
        }

        val mentionedKitchens = if (mentionedKitchenIds.isNotEmpty()) {
            kitchenRepository.findAllById(mentionedKitchenIds.distinct()).map { kitchen ->
                MentionSummaryDto(
                    id = kitchen.id,
                    name = kitchen.name
                )
            }
        } else {
            emptyList()
        }

        return PostResponse(
            id = postId,
            authorId = post.authorId,
            author = toAuthorResponse(author),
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
            mentionedUsers = mentionedUsers,
            mentionedKitchens = mentionedKitchens,
            createdAt = post.createdAt,
            isLikedByMe = isLikedByMe,
            isBookmarked = isBookmarked,
            followStatus = followStatus,
            topComment = topComment
        )
    }
}