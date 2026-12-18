package com.tab5a.backend.community.dto

import com.tab5a.backend.community.model.FollowStatus
import java.time.Instant
import com.tab5a.backend.community.model.PostCategory

data class MentionSummaryDto(
    val id: Long,
    val name: String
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
    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList(),
    val mentionedUsers: List<MentionSummaryDto> = emptyList(),
    val mentionedKitchens: List<MentionSummaryDto> = emptyList(),
    val createdAt: Instant,
    val isLikedByMe: Boolean = false,
    val isBookmarked: Boolean = false,
    val followStatus: FollowStatus? = null,
    val topComment: CommentResponse? = null
)
