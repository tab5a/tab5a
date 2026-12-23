package com.tab5a.mobile.feature.community

import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.core.network.PostAuthorResponse
import com.tab5a.mobile.core.network.PostImageDto
import com.tab5a.mobile.core.network.PostImageResponse
import com.tab5a.mobile.core.network.PostResponse
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Lightweight in-process event bus keeping post engagement, reposts, bookmarks,
 * comments, and follow states synchronized across Community, Post Detail,
 * Profile (My Posts & Saved Posts), Public Profile, and Kitchen Details.
 */
object CommunityPostSync {

    private val _events = MutableSharedFlow<PostSyncEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<PostSyncEvent> = _events.asSharedFlow()

    fun emit(event: PostSyncEvent) {
        _events.tryEmit(event)
    }
}

sealed interface PostSyncEvent {
    data class InteractionUpdated(
        val postId: Long,
        val isLikedByMe: Boolean? = null,
        val likesCount: Int? = null,
        val isBookmarked: Boolean? = null,
        val isRepostedByMe: Boolean? = null,
        val repostsCount: Int? = null,
        val quotesCount: Int? = null,
        val commentsCountDelta: Int? = null,
        val commentsCount: Int? = null
    ) : PostSyncEvent

    data class FollowUpdated(
        val userId: Long,
        val status: String?
    ) : PostSyncEvent

    data object PostCreated : PostSyncEvent
    data class PostUpdated(val post: PostResponse) : PostSyncEvent
    data class PostDeleted(val postId: Long) : PostSyncEvent
}

fun CommunityPostDto.applyUpdatedPost(updated: PostResponse): CommunityPostDto = copy(
    category = updated.category,
    title = updated.title,
    caption = updated.caption,
    isPublic = updated.isPublic,
    prepTimeBadge = updated.prepTimeBadge,
    kitchenId = updated.kitchenId,
    isRecommended = updated.isRecommended,
    likesCount = updated.likesCount,
    commentsCount = updated.commentsCount,
    isLiked = updated.isLikedByMe,
    isBookmarked = updated.isBookmarked,
    images = updated.images.map {
        PostImageDto(
            id = it.id,
            imageKey = it.imageKey,
            thumbnailKey = it.thumbnailKey,
            imageUrl = it.imageUrl,
            thumbnailUrl = it.thumbnailUrl,
            displayOrder = it.displayOrder
        )
    },
    mentionedUserIds = updated.mentionedUserIds,
    mentionedKitchenIds = updated.mentionedKitchenIds,
    mentions = updated.mentions,
    editedAt = updated.editedAt,
    isEdited = updated.isEdited || updated.editedAt != null,
    repostsCount = updated.repostsCount,
    quotesCount = updated.quotesCount,
    isRepostedByMe = updated.isRepostedByMe,
    hasQuotedPost = updated.hasQuotedPost,
    quotedPost = updated.quotedPost
)

fun CommunityPostDto.toEditablePostResponse(): PostResponse = PostResponse(
    id = id,
    author = PostAuthorResponse(
        id = author?.id ?: authorId,
        name = author?.name.orEmpty(),
        profileImageUrl = author?.profileImageUrl,
        isVerified = author?.isVerified == true,
        isPrivate = false,
        ownedKitchen = author?.ownedKitchen,
        handle = author?.handle
    ),
    category = category,
    caption = caption,
    isPublic = isPublic,
    prepTimeBadge = prepTimeBadge,
    kitchenId = kitchenId,
    isRecommended = isRecommended,
    likesCount = likesCount,
    commentsCount = commentsCount,
    images = images.map {
        PostImageResponse(
            id = it.id,
            imageKey = it.imageKey,
            thumbnailKey = it.thumbnailKey,
            imageUrl = it.imageUrl,
            thumbnailUrl = it.thumbnailUrl,
            displayOrder = it.displayOrder
        )
    },
    mentionedUserIds = mentionedUserIds,
    mentionedKitchenIds = mentionedKitchenIds,
    mentions = mentions,
    createdAt = createdAt,
    editedAt = editedAt,
    isEdited = isEdited,
    isLikedByMe = isLiked,
    isBookmarked = isBookmarked,
    title = title,
    repostsCount = repostsCount,
    quotesCount = quotesCount,
    isRepostedByMe = isRepostedByMe,
    hasQuotedPost = hasQuotedPost,
    quotedPost = quotedPost
)

/** Canonical deep-link URL matching AndroidManifest's `tab5a://community/posts` filter. */
fun canonicalPostUrl(postId: Long): String = "tab5a://community/posts/$postId"
