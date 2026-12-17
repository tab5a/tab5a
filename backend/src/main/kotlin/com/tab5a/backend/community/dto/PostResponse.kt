package com.tab5a.backend.community.dto
import java.time.Instant
import com.tab5a.backend.community.model.PostCategory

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
    val isLiked: Boolean = false,
    val isBookmarked: Boolean = false,
    val images: List<PostImageResponse>,
    val mentionedUserIds: List<Long>,
    val mentionedKitchenIds: List<Long>,
    val createdAt: Instant
)