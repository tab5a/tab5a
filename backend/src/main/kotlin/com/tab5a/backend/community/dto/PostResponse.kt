package com.tab5a.backend.community.dto
import java.time.Instant
import com.tab5a.backend.community.model.PostCategory

data class PostMentionDto(
    val targetType: String, // "USER" or "KITCHEN"
    val targetId: Long,
    val label: String,
    val displayName: String? = null,
    val handle: String? = null,
    val isActive: Boolean = true
)

data class QuotedPostSummaryDto(
    val id: Long,
    val authorId: Long,
    val author: AuthorSummaryDto? = null,
    val category: PostCategory,
    val title: String? = null,
    val caption: String? = null,
    val isPublic: Boolean = true,
    val thumbnailUrl: String? = null,
    val imageCount: Int = 0,
    val mentions: List<PostMentionDto> = emptyList(),
    val createdAt: Instant,
    val editedAt: Instant? = null,
    val isEdited: Boolean = editedAt != null
)

data class PostResponse(
    val id: Long,
    val authorId: Long,
    val author: AuthorSummaryDto? = null,
    val category: PostCategory,
    val title: String? = null,
    val caption: String?,
    val isPublic: Boolean,
    val prepTimeBadge: String?,
    val kitchenId: Long?,
    val isRecommended: Boolean?,
    val likesCount: Int,
    val commentsCount: Int,
    val images: List<PostImageResponse>,
    val mentionedUserIds: List<Long>,
    val mentionedKitchenIds: List<Long>,
    val mentions: List<PostMentionDto> = emptyList(),
    val createdAt: Instant,
    val editedAt: Instant? = null,
    val isEdited: Boolean = editedAt != null,
    val isLikedByMe: Boolean = false,
    val isBookmarked: Boolean = false,
    val topComment: CommentResponse? = null,
    val authorFollowStatus: String? = null,
    val repostsCount: Int = 0,
    val quotesCount: Int = 0,
    val isRepostedByMe: Boolean = false,
    val hasQuotedPost: Boolean = false,
    val quotedPost: QuotedPostSummaryDto? = null,
    val repostedBy: AuthorSummaryDto? = null,
    val repostedAt: Instant? = null,
    val feedItemKey: String = "post_$id"
)
